package com.example.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

private val Context.engagementDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "scamcheck_engagement"
)

/**
 * Local privacy-first app event logger and engagement state store.
 * Stores structured event records in a capped JSONL ring buffer (`app_events.jsonl`)
 * and persistent scheduling counters in DataStore — zero PII or message text is ever logged.
 */
class EngagementRepository(private val context: Context) {

    private companion object {
        const val TAG = "EngagementRepository"
        const val EVENT_LOG_FILENAME = "app_events.jsonl"
        const val MAX_LOG_EVENTS = 250
    }

    private object Keys {
        val FIRST_SEEN_MS = longPreferencesKey("first_seen_ms")
        val APP_OPEN_COUNT = intPreferencesKey("app_open_count")
        val COMPLETED_CHECKS_COUNT = intPreferencesKey("completed_checks_count")
        val CALM_POSITIVE_COUNT = intPreferencesKey("calm_positive_count")
        val LAST_NEGATIVE_FRICTION_MS = longPreferencesKey("last_negative_friction_ms")
        val LAST_ANY_PROMPT_MS = longPreferencesKey("last_any_prompt_ms")

        val RATE_SHOW_COUNT = intPreferencesKey("rate_show_count")
        val LAST_RATE_SHOWN_MS = longPreferencesKey("last_rate_shown_ms")
        val RATE_ACCEPTED = booleanPreferencesKey("rate_accepted")
        val RATE_NEVER_ASK = booleanPreferencesKey("rate_never_ask")

        val SHARE_SHOW_COUNT = intPreferencesKey("share_show_count")
        val LAST_SHARE_SHOWN_MS = longPreferencesKey("last_share_shown_ms")
        val SHARE_ACCEPTED_COUNT = intPreferencesKey("share_accepted_count")
        val SHARE_NEVER_ASK = booleanPreferencesKey("share_never_ask")

        val UPDATE_SHOW_COUNT = intPreferencesKey("update_show_count")
        val LAST_UPDATE_VERSION_CODE = intPreferencesKey("last_update_version_code")
        val LAST_UPDATE_SHOWN_MS = longPreferencesKey("last_update_shown_ms")
        val UPDATE_OPT_OUT_VERSION = intPreferencesKey("update_opt_out_version")
    }

    private val _recentEvents = MutableStateFlow<List<AppEventRecord>>(emptyList())
    val recentEvents: Flow<List<AppEventRecord>> = _recentEvents.asStateFlow()

    val engagementState: Flow<EngagementState> = context.engagementDataStore.data.map { prefs ->
        EngagementState(
            firstSeenMs = prefs[Keys.FIRST_SEEN_MS] ?: 0L,
            appOpenCount = prefs[Keys.APP_OPEN_COUNT] ?: 0,
            completedChecksCount = prefs[Keys.COMPLETED_CHECKS_COUNT] ?: 0,
            calmPositiveActionsCount = prefs[Keys.CALM_POSITIVE_COUNT] ?: 0,
            lastNegativeFrictionMs = prefs[Keys.LAST_NEGATIVE_FRICTION_MS] ?: 0L,
            lastAnyPromptShownMs = prefs[Keys.LAST_ANY_PROMPT_MS] ?: 0L,
            rateShowCount = prefs[Keys.RATE_SHOW_COUNT] ?: 0,
            lastRateShownMs = prefs[Keys.LAST_RATE_SHOWN_MS] ?: 0L,
            rateAccepted = prefs[Keys.RATE_ACCEPTED] ?: false,
            rateNeverAskAgain = prefs[Keys.RATE_NEVER_ASK] ?: false,
            shareShowCount = prefs[Keys.SHARE_SHOW_COUNT] ?: 0,
            lastShareShownMs = prefs[Keys.LAST_SHARE_SHOWN_MS] ?: 0L,
            shareAcceptedCount = prefs[Keys.SHARE_ACCEPTED_COUNT] ?: 0,
            shareNeverAskAgain = prefs[Keys.SHARE_NEVER_ASK] ?: false,
            updateShowCountForVersion = prefs[Keys.UPDATE_SHOW_COUNT] ?: 0,
            lastUpdateVersionCode = prefs[Keys.LAST_UPDATE_VERSION_CODE] ?: 0,
            lastUpdateShownMs = prefs[Keys.LAST_UPDATE_SHOWN_MS] ?: 0L,
            updateOptOutVersionCode = prefs[Keys.UPDATE_OPT_OUT_VERSION] ?: 0
        )
    }

    suspend fun loadInitialEvents() {
        val loaded = readEventsFromDisk()
        _recentEvents.value = loaded
    }

    suspend fun recordEvent(
        type: AppEventType,
        detail: String = "",
        nowMs: Long = System.currentTimeMillis()
    ) {
        appendEventToDisk(AppEventRecord(timestampMs = nowMs, type = type, detail = detail.take(80)))

        context.engagementDataStore.edit { prefs ->
            if ((prefs[Keys.FIRST_SEEN_MS] ?: 0L) == 0L) {
                prefs[Keys.FIRST_SEEN_MS] = nowMs
            }
            when (type) {
                AppEventType.APP_OPEN -> {
                    prefs[Keys.APP_OPEN_COUNT] = (prefs[Keys.APP_OPEN_COUNT] ?: 0) + 1
                }
                AppEventType.CHECK_COMPLETED_GREEN -> {
                    prefs[Keys.COMPLETED_CHECKS_COUNT] = (prefs[Keys.COMPLETED_CHECKS_COUNT] ?: 0) + 1
                    prefs[Keys.CALM_POSITIVE_COUNT] = (prefs[Keys.CALM_POSITIVE_COUNT] ?: 0) + 1
                }
                AppEventType.CHECK_COMPLETED_YELLOW -> {
                    prefs[Keys.COMPLETED_CHECKS_COUNT] = (prefs[Keys.COMPLETED_CHECKS_COUNT] ?: 0) + 1
                }
                AppEventType.CHECK_COMPLETED_RED -> {
                    prefs[Keys.COMPLETED_CHECKS_COUNT] = (prefs[Keys.COMPLETED_CHECKS_COUNT] ?: 0) + 1
                    // Protect user from immediate rating/sharing popups right after a RED scam scare
                    prefs[Keys.LAST_NEGATIVE_FRICTION_MS] = nowMs
                }
                AppEventType.SAFE_REPLY_COPIED,
                AppEventType.FAMILY_SHARED,
                AppEventType.GUIDE_QUIZ_COMPLETED -> {
                    prefs[Keys.CALM_POSITIVE_COUNT] = (prefs[Keys.CALM_POSITIVE_COUNT] ?: 0) + 1
                }
                AppEventType.CHECK_ERROR,
                AppEventType.REPORT_FLAGGED_BAD -> {
                    prefs[Keys.LAST_NEGATIVE_FRICTION_MS] = nowMs
                }
                else -> Unit
            }
        }
    }

    suspend fun recordPromptShown(
        type: SuggestionType,
        updateVersionCode: Int = 0,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val eventType = when (type) {
            SuggestionType.UPDATE -> AppEventType.PROMPT_SHOWN_UPDATE
            SuggestionType.RATE_APP -> AppEventType.PROMPT_SHOWN_RATE
            SuggestionType.SHARE_APP -> AppEventType.PROMPT_SHOWN_SHARE
        }
        val detail = if (type == SuggestionType.UPDATE && updateVersionCode > 0) "v$updateVersionCode" else ""
        appendEventToDisk(AppEventRecord(timestampMs = nowMs, type = eventType, detail = detail))

        context.engagementDataStore.edit { prefs ->
            prefs[Keys.LAST_ANY_PROMPT_MS] = nowMs
            when (type) {
                SuggestionType.RATE_APP -> {
                    prefs[Keys.RATE_SHOW_COUNT] = (prefs[Keys.RATE_SHOW_COUNT] ?: 0) + 1
                    prefs[Keys.LAST_RATE_SHOWN_MS] = nowMs
                }
                SuggestionType.SHARE_APP -> {
                    prefs[Keys.SHARE_SHOW_COUNT] = (prefs[Keys.SHARE_SHOW_COUNT] ?: 0) + 1
                    prefs[Keys.LAST_SHARE_SHOWN_MS] = nowMs
                }
                SuggestionType.UPDATE -> {
                    val prevVersion = prefs[Keys.LAST_UPDATE_VERSION_CODE] ?: 0
                    val prevCount = if (prevVersion == updateVersionCode) (prefs[Keys.UPDATE_SHOW_COUNT] ?: 0) else 0
                    prefs[Keys.LAST_UPDATE_VERSION_CODE] = updateVersionCode
                    prefs[Keys.UPDATE_SHOW_COUNT] = prevCount + 1
                    prefs[Keys.LAST_UPDATE_SHOWN_MS] = nowMs
                }
            }
        }
    }

    suspend fun recordPromptOutcome(
        type: SuggestionType,
        outcome: PromptOutcome,
        updateVersionCode: Int = 0,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val eventType = when (type) {
            SuggestionType.UPDATE -> when (outcome) {
                PromptOutcome.ACCEPTED -> AppEventType.PROMPT_ACCEPTED_UPDATE
                PromptOutcome.SNOOZED -> AppEventType.PROMPT_SNOOZED_UPDATE
                PromptOutcome.NEVER_ASK -> AppEventType.PROMPT_OPT_OUT_UPDATE
            }
            SuggestionType.RATE_APP -> when (outcome) {
                PromptOutcome.ACCEPTED -> AppEventType.PROMPT_ACCEPTED_RATE
                PromptOutcome.SNOOZED -> AppEventType.PROMPT_SNOOZED_RATE
                PromptOutcome.NEVER_ASK -> AppEventType.PROMPT_OPT_OUT_RATE
            }
            SuggestionType.SHARE_APP -> when (outcome) {
                PromptOutcome.ACCEPTED -> AppEventType.PROMPT_ACCEPTED_SHARE
                PromptOutcome.SNOOZED -> AppEventType.PROMPT_SNOOZED_SHARE
                PromptOutcome.NEVER_ASK -> AppEventType.PROMPT_OPT_OUT_SHARE
            }
        }
        appendEventToDisk(AppEventRecord(timestampMs = nowMs, type = eventType))

        context.engagementDataStore.edit { prefs ->
            when (type) {
                SuggestionType.RATE_APP -> when (outcome) {
                    PromptOutcome.ACCEPTED -> prefs[Keys.RATE_ACCEPTED] = true
                    PromptOutcome.NEVER_ASK -> prefs[Keys.RATE_NEVER_ASK] = true
                    PromptOutcome.SNOOZED -> prefs[Keys.LAST_RATE_SHOWN_MS] = nowMs
                }
                SuggestionType.SHARE_APP -> when (outcome) {
                    PromptOutcome.ACCEPTED -> prefs[Keys.SHARE_ACCEPTED_COUNT] = (prefs[Keys.SHARE_ACCEPTED_COUNT] ?: 0) + 1
                    PromptOutcome.NEVER_ASK -> prefs[Keys.SHARE_NEVER_ASK] = true
                    PromptOutcome.SNOOZED -> prefs[Keys.LAST_SHARE_SHOWN_MS] = nowMs
                }
                SuggestionType.UPDATE -> when (outcome) {
                    PromptOutcome.NEVER_ASK -> if (updateVersionCode > 0) {
                        prefs[Keys.UPDATE_OPT_OUT_VERSION] = updateVersionCode
                    }
                    PromptOutcome.ACCEPTED, PromptOutcome.SNOOZED -> {
                        prefs[Keys.LAST_UPDATE_SHOWN_MS] = nowMs
                    }
                }
            }
        }
    }

    suspend fun clearEventLog() {
        withContext(Dispatchers.IO) {
            runCatching {
                File(context.filesDir, EVENT_LOG_FILENAME).delete()
            }
        }
        _recentEvents.value = emptyList()
    }

    private suspend fun appendEventToDisk(record: AppEventRecord) {
        val updated = withContext(Dispatchers.IO) {
            val current = readEventsFromDiskInternal().toMutableList()
            current.add(0, record)
            val trimmed = current.take(MAX_LOG_EVENTS)
            writeEventsToDiskInternal(trimmed)
            trimmed
        }
        _recentEvents.value = updated
    }

    private suspend fun readEventsFromDisk(): List<AppEventRecord> = withContext(Dispatchers.IO) {
        readEventsFromDiskInternal()
    }

    private fun readEventsFromDiskInternal(): List<AppEventRecord> {
        val file = File(context.filesDir, EVENT_LOG_FILENAME)
        if (!file.exists()) return emptyList()
        return runCatching {
            file.readLines()
                .mapNotNull { line -> parseEventLine(line) }
                .sortedByDescending { it.timestampMs }
                .take(MAX_LOG_EVENTS)
        }.onFailure {
            Log.w(TAG, "Could not read event log", it)
        }.getOrDefault(emptyList())
    }

    private fun writeEventsToDiskInternal(records: List<AppEventRecord>) {
        runCatching {
            val file = File(context.filesDir, EVENT_LOG_FILENAME)
            val content = records.joinToString("\n") { rec ->
                JSONObject().apply {
                    put("ts", rec.timestampMs)
                    put("type", rec.type.code)
                    if (rec.detail.isNotBlank()) put("detail", rec.detail)
                }.toString()
            }
            file.writeText(content)
        }.onFailure {
            Log.w(TAG, "Could not persist event log", it)
        }
    }

    private fun parseEventLine(line: String): AppEventRecord? {
        if (line.isBlank()) return null
        return runCatching {
            val obj = JSONObject(line)
            val ts = obj.optLong("ts", 0L)
            val type = AppEventType.fromCode(obj.optString("type")) ?: return null
            val detail = obj.optString("detail", "")
            AppEventRecord(timestampMs = ts, type = type, detail = detail)
        }.getOrNull()
    }
}
