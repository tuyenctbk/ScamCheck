package com.example.data

import java.security.MessageDigest
import java.util.Locale

/**
 * Pure-Kotlin helper for optional 4-digit Guardian Lock PIN hashing, verification,
 * phone-based recovery, and Safe List entry normalization.
 * Plaintext PINs are never persisted.
 */
object GuardianPinHelper {

    private const val SALT = "scamcheck_guardian_v1:"

    fun isValidPinFormat(pin: String): Boolean {
        return pin.length == 4 && pin.all { it.isDigit() }
    }

    fun hashPin(pin: String): String {
        require(isValidPinFormat(pin)) { "PIN must be exactly 4 digits" }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest((SALT + pin).toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    fun verifyPin(pin: String, storedHash: String): Boolean {
        if (!isValidPinFormat(pin) || storedHash.isBlank()) return false
        return MessageDigest.isEqual(
            hashPin(pin).toByteArray(Charsets.UTF_8),
            storedHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun hasResetPhoneAvailable(preferences: UserPreferences): Boolean {
        val backupDigits = preferences.backupFamilyPhone.filter { it.isDigit() }
        val primaryDigits = preferences.familyPhone.filter { it.isDigit() }
        return backupDigits.length >= 4 || primaryDigits.length >= 4
    }

    fun matchesResetPhoneLast4(enteredDigits: String, preferences: UserPreferences): Boolean {
        val last4 = enteredDigits.filter { it.isDigit() }
        if (last4.length != 4) return false
        val backupDigits = preferences.backupFamilyPhone.filter { it.isDigit() }
        val primaryDigits = preferences.familyPhone.filter { it.isDigit() }
        val matchesBackup = backupDigits.length >= 4 && backupDigits.takeLast(4) == last4
        val matchesPrimary = primaryDigits.length >= 4 && primaryDigits.takeLast(4) == last4
        return matchesBackup || matchesPrimary
    }

    fun normalizeSafeItem(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.length < 3) return ""
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            val host = lower.removePrefix("http://")
                .removePrefix("https://")
                .removePrefix("www.")
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore(':')
                .trim()
            return if (host.length >= 3) host else ""
        }
        return trimmed
    }
}
