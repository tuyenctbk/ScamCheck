package com.example.data

/**
 * On-device regex PII redactor. Masks sensitive digits (cards, OTPs, phone numbers,
 * emails, ID numbers) before text is transmitted to cloud AI services.
 */
object PiiRedactor {
    private val CARD_PATTERN = Regex("""\b(?:\d[ -]*?){13,19}\b""")
    private val EMAIL_PATTERN = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val PHONE_PATTERN = Regex("""(?<!\d)(?:\+?\d{1,3}[\s.\-]?)?(?:\(?\d{2,4}\)?[\s.\-])\d{3,4}[\s.\-]?\d{3,4}(?!\d)""")
    private val OTP_CONTEXT_PATTERN = Regex(
        """(?i)\b(otp|code|pin|passcode|verification|2fa|cvv|cvc)\b([^0-9\n]{0,18})(\d{4,8})\b"""
    )
    private val SSN_PATTERN = Regex("""\b\d{3}-\d{2}-\d{4}\b""")

    fun redact(raw: String): RedactionResult {
        if (raw.isBlank()) return RedactionResult("", 0)
        var text = raw
        var count = 0

        text = CARD_PATTERN.replace(text) {
            count++
            "[CARD-HIDDEN]"
        }
        text = SSN_PATTERN.replace(text) {
            count++
            "[ID-HIDDEN]"
        }
        text = OTP_CONTEXT_PATTERN.replace(text) { match ->
            count++
            "${match.groupValues[1]}${match.groupValues[2]}[CODE-HIDDEN]"
        }
        text = EMAIL_PATTERN.replace(text) {
            count++
            "[EMAIL-HIDDEN]"
        }
        text = PHONE_PATTERN.replace(text) { match ->
            val digits = match.value.count { it.isDigit() }
            if (digits in 8..15) {
                count++
                "[PHONE-HIDDEN]"
            } else {
                match.value
            }
        }
        return RedactionResult(text, count)
    }
}
