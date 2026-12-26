package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.scamCheckDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "scamcheck_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val FAMILY_NAME = stringPreferencesKey("family_name")
        val FAMILY_PHONE = stringPreferencesKey("family_phone")
        val BACKUP_FAMILY_NAME = stringPreferencesKey("backup_family_name")
        val BACKUP_FAMILY_PHONE = stringPreferencesKey("backup_family_phone")
        val ENGINE_MODE = stringPreferencesKey("engine_mode")
        val REDACT_PII = booleanPreferencesKey("redact_pii")
        val REGION_CODE = stringPreferencesKey("region_code")
        val VERDICT_LANGUAGE = stringPreferencesKey("verdict_language")
        val SLOW_SPEECH = booleanPreferencesKey("slow_speech")
        val AUTO_READ_WARNINGS = booleanPreferencesKey("auto_read_warnings")
        val SENIOR_COMFORT_MODE = booleanPreferencesKey("senior_comfort_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val GUARDIAN_PIN_HASH = stringPreferencesKey("guardian_pin_hash")
        val TRUSTED_SAFE_ITEMS = stringSetPreferencesKey("trusted_safe_items")
    }

    val preferences: Flow<UserPreferences> = context.scamCheckDataStore.data.map { prefs ->
        UserPreferences(
            familyName = prefs[Keys.FAMILY_NAME].orEmpty(),
            familyPhone = prefs[Keys.FAMILY_PHONE].orEmpty(),
            backupFamilyName = prefs[Keys.BACKUP_FAMILY_NAME].orEmpty(),
            backupFamilyPhone = prefs[Keys.BACKUP_FAMILY_PHONE].orEmpty(),
            engineMode = EngineMode.fromStorage(prefs[Keys.ENGINE_MODE]),
            redactPiiBeforeCloud = prefs[Keys.REDACT_PII] ?: true,
            region = RegionPreset.fromCode(prefs[Keys.REGION_CODE]),
            verdictLanguage = VerdictLanguage.fromCode(prefs[Keys.VERDICT_LANGUAGE]),
            slowSpeech = prefs[Keys.SLOW_SPEECH] ?: true,
            autoReadWarnings = prefs[Keys.AUTO_READ_WARNINGS] ?: true,
            seniorComfortMode = prefs[Keys.SENIOR_COMFORT_MODE] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            guardianPinHash = prefs[Keys.GUARDIAN_PIN_HASH].orEmpty(),
            trustedSafeItems = prefs[Keys.TRUSTED_SAFE_ITEMS]
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.sortedBy { it.lowercase(Locale.ROOT) }
                ?: emptyList()
        )
    }

    suspend fun saveFamilyContact(
        name: String,
        phone: String,
        backupName: String = "",
        backupPhone: String = ""
    ) {
        context.scamCheckDataStore.edit { prefs ->
            prefs[Keys.FAMILY_NAME] = name.trim()
            prefs[Keys.FAMILY_PHONE] = phone.trim()
            prefs[Keys.BACKUP_FAMILY_NAME] = backupName.trim()
            prefs[Keys.BACKUP_FAMILY_PHONE] = backupPhone.trim()
        }
    }

    suspend fun setEngineMode(mode: EngineMode) {
        context.scamCheckDataStore.edit { prefs ->
            prefs[Keys.ENGINE_MODE] = mode.storageValue
        }
    }

    suspend fun setRedactPii(enabled: Boolean) {
        context.scamCheckDataStore.edit { prefs ->
            prefs[Keys.REDACT_PII] = enabled
        }
    }

    suspend fun setRegion(region: RegionPreset) {
        context.scamCheckDataStore.edit { prefs ->
            prefs[Keys.REGION_CODE] = region.code
        }
    }

    suspend fun setVerdictLanguage(language: VerdictLanguage) {
        context.scamCheckDataStore.edit { prefs ->
            prefs[Keys.VERDICT_LANGUAGE] = language.code
        }
    }

    suspend fun setSlowSpeech(enabled: Boolean) {
        context.scamCheckDataStore.edit { prefs ->
            prefs[Keys.SLOW_SPEECH] = enabled
        }
    }

    suspend fun setAutoReadWarnings(enabled: Boolean) {
        context.scamCheckDataStore.edit { prefs ->
            prefs[Keys.AUTO_READ_WARNINGS] = enabled
        }
    }

    suspend fun setSeniorComfortMode(enabled: Boolean) {
        context.scamCheckDataStore.edit { prefs ->
            prefs[Keys.SENIOR_COMFORT_MODE] = enabled
        }
    }

    suspend fun setGuardianPinHash(hash: String) {
        context.scamCheckDataStore.edit { prefs ->
            prefs[Keys.GUARDIAN_PIN_HASH] = hash.trim()
        }
    }

    suspend fun addTrustedSafeItem(rawItem: String): Boolean {
        val normalized = GuardianPinHelper.normalizeSafeItem(rawItem)
        if (normalized.isBlank()) return false
        context.scamCheckDataStore.edit { prefs ->
            val current = prefs[Keys.TRUSTED_SAFE_ITEMS].orEmpty().toMutableSet()
            current.removeAll { it.equals(normalized, ignoreCase = true) }
            current.add(normalized)
            prefs[Keys.TRUSTED_SAFE_ITEMS] = current
        }
        return true
    }

    suspend fun removeTrustedSafeItem(item: String) {
        context.scamCheckDataStore.edit { prefs ->
            val current = prefs[Keys.TRUSTED_SAFE_ITEMS].orEmpty().toMutableSet()
            current.removeAll { it.equals(item, ignoreCase = true) }
            prefs[Keys.TRUSTED_SAFE_ITEMS] = current
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.scamCheckDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun completeOnboarding(
        familyName: String,
        familyPhone: String,
        backupFamilyName: String = "",
        backupFamilyPhone: String = "",
        region: RegionPreset,
        verdictLanguage: VerdictLanguage
    ) {
        context.scamCheckDataStore.edit { prefs ->
            prefs[Keys.FAMILY_NAME] = familyName.trim()
            prefs[Keys.FAMILY_PHONE] = familyPhone.trim()
            prefs[Keys.BACKUP_FAMILY_NAME] = backupFamilyName.trim()
            prefs[Keys.BACKUP_FAMILY_PHONE] = backupFamilyPhone.trim()
            prefs[Keys.REGION_CODE] = region.code
            prefs[Keys.VERDICT_LANGUAGE] = verdictLanguage.code
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }
}
