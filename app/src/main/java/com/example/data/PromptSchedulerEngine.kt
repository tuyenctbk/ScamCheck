package com.example.data

enum class AppEventType(val code: String) {
    APP_OPEN("app_open"),
    CHECK_STARTED("check_started"),
    CHECK_COMPLETED_GREEN("check_completed_green"),
    CHECK_COMPLETED_YELLOW("check_completed_yellow"),
    CHECK_COMPLETED_RED("check_completed_red"),
    FOLLOW_UP_ASKED("follow_up_asked"),
    SAFE_REPLY_COPIED("safe_reply_copied"),
    FAMILY_SHARED("family_shared"),
    GUIDE_QUIZ_COMPLETED("guide_quiz_completed"),
    CHECK_ERROR("check_error"),
    REPORT_FLAGGED_BAD("report_flagged_bad"),
    PROMPT_SHOWN_UPDATE("prompt_shown_update"),
    PROMPT_SHOWN_RATE("prompt_shown_rate"),
    PROMPT_SHOWN_SHARE("prompt_shown_share"),
    PROMPT_ACCEPTED_UPDATE("prompt_accepted_update"),
    PROMPT_ACCEPTED_RATE("prompt_accepted_rate"),
    PROMPT_ACCEPTED_SHARE("prompt_accepted_share"),
    PROMPT_SNOOZED_UPDATE("prompt_snoozed_update"),
    PROMPT_SNOOZED_RATE("prompt_snoozed_rate"),
    PROMPT_SNOOZED_SHARE("prompt_snoozed_share"),
    PROMPT_OPT_OUT_UPDATE("prompt_opt_out_update"),
    PROMPT_OPT_OUT_RATE("prompt_opt_out_rate"),
    PROMPT_OPT_OUT_SHARE("prompt_opt_out_share");

    companion object {
        fun fromCode(code: String?): AppEventType? =
            entries.firstOrNull { it.code == code }
    }
}

data class AppEventRecord(
    val timestampMs: Long,
    val type: AppEventType,
    val detail: String = ""
)

enum class SuggestionType {
    UPDATE,
    RATE_APP,
    SHARE_APP
}

enum class PromptOutcome {
    ACCEPTED,
    SNOOZED,
    NEVER_ASK
}

enum class PromptOpportunity {
    APP_START,
    CALM_HOME_RETURN,
    POST_QUIZ_COMPLETION,
    POST_FAMILY_HELP
}

data class AvailableUpdateInfo(
    val isUpdateAvailable: Boolean,
    val availableVersionCode: Int,
    val stalenessDays: Int = 0,
    val isImmediateRecommended: Boolean = false
)

data class EngagementState(
    val firstSeenMs: Long = 0L,
    val appOpenCount: Int = 0,
    val completedChecksCount: Int = 0,
    val calmPositiveActionsCount: Int = 0,
    val lastNegativeFrictionMs: Long = 0L,
    val lastAnyPromptShownMs: Long = 0L,
    val rateShowCount: Int = 0,
    val lastRateShownMs: Long = 0L,
    val rateAccepted: Boolean = false,
    val rateNeverAskAgain: Boolean = false,
    val shareShowCount: Int = 0,
    val lastShareShownMs: Long = 0L,
    val shareAcceptedCount: Int = 0,
    val shareNeverAskAgain: Boolean = false,
    val updateShowCountForVersion: Int = 0,
    val lastUpdateVersionCode: Int = 0,
    val lastUpdateShownMs: Long = 0L,
    val updateOptOutVersionCode: Int = 0
)

data class PromptDecision(
    val type: SuggestionType,
    val score: Int,
    val reason: String
)

/**
 * Pure-Kotlin anti-annoyance scheduler for Update, Rate App, and Share App suggestions.
 *
 * Strictly prevents:
 * - Any popup on APP_START, onboarding, loading, or error states
 * - Showing multiple popups in the same session
 * - Back-to-back popups across different types (14-day global cooldown)
 * - Asking for ratings/shares right after a RED scam scare, error, or flagged result (24h cooloff)
 * - Repeated nagging (30-day snooze cooldown, max 2 lifetime Rate/Share prompts, permanent Never Ask)
 */
object PromptSchedulerEngine {

    const val DAY_MS = 24L * 60L * 60L * 1000L
    const val GLOBAL_COOLDOWN_MS = 14L * DAY_MS
    const val RATE_SNOOZE_COOLDOWN_MS = 30L * DAY_MS
    const val SHARE_SNOOZE_COOLDOWN_MS = 30L * DAY_MS
    const val UPDATE_COOLDOWN_MS = 7L * DAY_MS
    const val NEGATIVE_FRICTION_COOLDOWN_MS = 1L * DAY_MS

    const val MIN_AGE_FOR_RATE_MS = 2L * DAY_MS
    const val MIN_AGE_FOR_SHARE_MS = 3L * DAY_MS
    const val MIN_SESSIONS_FOR_RATE = 3
    const val MIN_CHECKS_FOR_RATE = 5
    const val MIN_POSITIVE_FOR_RATE = 2

    const val MIN_SESSIONS_FOR_SHARE = 4
    const val MIN_CHECKS_FOR_SHARE = 6
    const val MIN_POSITIVE_FOR_SHARE = 3

    const val MAX_LIFETIME_RATE_PROMPTS = 2
    const val MAX_LIFETIME_SHARE_PROMPTS = 2
    const val MAX_UPDATE_PROMPTS_PER_VERSION = 3

    fun evaluate(
        state: EngagementState,
        opportunity: PromptOpportunity,
        availableUpdate: AvailableUpdateInfo?,
        shownInCurrentSession: Boolean,
        isOnboardingOrBusy: Boolean,
        nowMs: Long
    ): PromptDecision? {
        if (shownInCurrentSession) return null
        if (isOnboardingOrBusy) return null
        if (opportunity == PromptOpportunity.APP_START) return null

        // Never show any auto-popup within 14 days of showing another auto-popup
        if (state.lastAnyPromptShownMs > 0L && (nowMs - state.lastAnyPromptShownMs) < GLOBAL_COOLDOWN_MS) {
            return null
        }

        val inNegativeFrictionCooldown = state.lastNegativeFrictionMs > 0L &&
            (nowMs - state.lastNegativeFrictionMs) < NEGATIVE_FRICTION_COOLDOWN_MS

        val candidates = mutableListOf<PromptDecision>()

        // 1. Real Play Store Update Available
        if (availableUpdate != null && availableUpdate.isUpdateAvailable && availableUpdate.availableVersionCode > 0) {
            val sameVersionOptOut = state.updateOptOutVersionCode == availableUpdate.availableVersionCode
            val versionShowCount = if (state.lastUpdateVersionCode == availableUpdate.availableVersionCode) {
                state.updateShowCountForVersion
            } else {
                0
            }
            val updateCooldownOk = state.lastUpdateShownMs == 0L ||
                (nowMs - state.lastUpdateShownMs) >= UPDATE_COOLDOWN_MS
            val matureEnoughForUpdate = state.appOpenCount >= 2 || availableUpdate.stalenessDays >= 7

            if (!sameVersionOptOut &&
                versionShowCount < MAX_UPDATE_PROMPTS_PER_VERSION &&
                updateCooldownOk &&
                matureEnoughForUpdate &&
                (!inNegativeFrictionCooldown || availableUpdate.stalenessDays >= 7)
            ) {
                val stalenessBonus = (availableUpdate.stalenessDays * 3).coerceIn(0, 25)
                val immediateBonus = if (availableUpdate.isImmediateRecommended) 10 else 0
                candidates.add(
                    PromptDecision(
                        type = SuggestionType.UPDATE,
                        score = 70 + stalenessBonus + immediateBonus,
                        reason = "Real update available (v${availableUpdate.availableVersionCode}, stale ${availableUpdate.stalenessDays}d)"
                    )
                )
            }
        }

        // 2. Rate App Suggestion (suppressed during negative friction cooldown)
        if (!inNegativeFrictionCooldown &&
            !state.rateAccepted &&
            !state.rateNeverAskAgain &&
            state.rateShowCount < MAX_LIFETIME_RATE_PROMPTS
        ) {
            val ageMs = if (state.firstSeenMs > 0L) nowMs - state.firstSeenMs else 0L
            val rateCooldownOk = state.lastRateShownMs == 0L ||
                (nowMs - state.lastRateShownMs) >= RATE_SNOOZE_COOLDOWN_MS

            if (ageMs >= MIN_AGE_FOR_RATE_MS &&
                state.appOpenCount >= MIN_SESSIONS_FOR_RATE &&
                state.completedChecksCount >= MIN_CHECKS_FOR_RATE &&
                state.calmPositiveActionsCount >= MIN_POSITIVE_FOR_RATE &&
                rateCooldownOk
            ) {
                val oppBonus = when (opportunity) {
                    PromptOpportunity.POST_QUIZ_COMPLETION -> 20
                    PromptOpportunity.POST_FAMILY_HELP -> 15
                    PromptOpportunity.CALM_HOME_RETURN -> 12
                    PromptOpportunity.APP_START -> 0
                }
                val maturityBonus = if (state.completedChecksCount >= 10) 10 else 0
                candidates.add(
                    PromptDecision(
                        type = SuggestionType.RATE_APP,
                        score = 50 + oppBonus + maturityBonus,
                        reason = "Calm milestone after ${state.completedChecksCount} checks & ${state.appOpenCount} sessions"
                    )
                )
            }
        }

        // 3. Share App Suggestion (suppressed during negative friction cooldown)
        if (!inNegativeFrictionCooldown &&
            !state.shareNeverAskAgain &&
            state.shareAcceptedCount == 0 &&
            state.shareShowCount < MAX_LIFETIME_SHARE_PROMPTS
        ) {
            val ageMs = if (state.firstSeenMs > 0L) nowMs - state.firstSeenMs else 0L
            val shareCooldownOk = state.lastShareShownMs == 0L ||
                (nowMs - state.lastShareShownMs) >= SHARE_SNOOZE_COOLDOWN_MS

            if (ageMs >= MIN_AGE_FOR_SHARE_MS &&
                state.appOpenCount >= MIN_SESSIONS_FOR_SHARE &&
                state.completedChecksCount >= MIN_CHECKS_FOR_SHARE &&
                state.calmPositiveActionsCount >= MIN_POSITIVE_FOR_SHARE &&
                shareCooldownOk
            ) {
                val ratedBonus = if (state.rateAccepted) 18 else 0
                val oppBonus = when (opportunity) {
                    PromptOpportunity.POST_FAMILY_HELP -> 16
                    PromptOpportunity.POST_QUIZ_COMPLETION -> 12
                    PromptOpportunity.CALM_HOME_RETURN -> 10
                    PromptOpportunity.APP_START -> 0
                }
                candidates.add(
                    PromptDecision(
                        type = SuggestionType.SHARE_APP,
                        score = 44 + ratedBonus + oppBonus,
                        reason = "High trust milestone after ${state.completedChecksCount} checks"
                    )
                )
            }
        }

        return candidates.maxByOrNull { it.score }
    }
}
