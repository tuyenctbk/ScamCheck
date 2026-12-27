package com.example

import com.example.data.RepeatScammerDetector
import com.example.data.ScamRulesEngine
import com.example.data.UrlResolutionResult
import com.example.data.UrlUnshortener
import com.example.data.VerdictLanguage
import com.example.data.VerdictLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUnshortenerAndRulesTest {

    @Test
    fun urlUnshortener_blocksLocalhostPrivateIpsAndNonHttpSchemes() {
        assertFalse(UrlUnshortener.isPublicHttpUrl("http://127.0.0.1/test"))
        assertFalse(UrlUnshortener.isPublicHttpUrl("http://localhost:8080/admin"))
        assertFalse(UrlUnshortener.isPublicHttpUrl("http://192.168.1.1/router"))
        assertFalse(UrlUnshortener.isPublicHttpUrl("http://10.0.0.5/internal"))
        assertFalse(UrlUnshortener.isPublicHttpUrl("http://172.16.0.4/internal"))
        assertFalse(UrlUnshortener.isPublicHttpUrl("http://169.254.169.254/latest/meta-data"))
        assertFalse(UrlUnshortener.isPublicHttpUrl("file:///etc/passwd"))
        assertFalse(UrlUnshortener.isPublicHttpUrl("javascript:alert(1)"))
        assertTrue(UrlUnshortener.isPublicHttpUrl("https://example.com/safe-check"))

        assertNull(UrlUnshortener.resolveRelativeLocation("https://bit.ly/a", "javascript:alert(1)"))
        assertEquals(
            "https://bit.ly/next/step",
            UrlUnshortener.resolveRelativeLocation("https://bit.ly/a", "/next/step")
        )
    }

    @Test
    fun scamRulesEngine_identifiesShortenersAndEscalatesHiddenPhishingDestination() {
        assertTrue(ScamRulesEngine.isShortenerUrl("https://bit.ly/3x9abc"))
        assertTrue(ScamRulesEngine.isShortenerUrl("tinyurl.com/abc123"))
        assertFalse(ScamRulesEngine.isShortenerUrl("https://www.usps.com/help"))

        val baseline = ScamRulesEngine.analyzeOffline(
            extractedText = "See your notice here: https://bit.ly/3x9abc",
            language = VerdictLanguage.EN
        )
        assertEquals(VerdictLevel.YELLOW, baseline.verdict)

        val resolutions = mapOf(
            "https://bit.ly/3x9abc" to UrlResolutionResult(
                originalUrl = "https://bit.ly/3x9abc",
                finalUrl = "https://vietcombank-login-check.top/verify",
                hopCount = 2
            )
        )
        val escalated = ScamRulesEngine.applyUnshortenedLinks(
            report = baseline,
            resolutions = resolutions,
            isVi = false
        )
        assertEquals(VerdictLevel.RED, escalated.verdict)
        val enrichedLink = escalated.links.first()
        assertEquals("https://vietcombank-login-check.top/verify", enrichedLink.resolvedUrl)
        assertEquals(VerdictLevel.RED, enrichedLink.resolvedRiskLevel)
        assertTrue(escalated.redFlags.first().contains("vietcombank-login-check.top"))

        // Vietnamese localization check
        val viBaseline = ScamRulesEngine.analyzeOffline(
            extractedText = "Xem thông báo tại https://bit.ly/3x9abc",
            language = VerdictLanguage.VI
        )
        val viEscalated = ScamRulesEngine.applyUnshortenedLinks(
            report = viBaseline,
            resolutions = resolutions,
            isVi = true
        )
        assertEquals(VerdictLevel.RED, viEscalated.verdict)
        assertTrue(viEscalated.redFlags.first().contains("Liên kết rút gọn dẫn tới trang web nguy hiểm"))
    }

    @Test
    fun repeatScammerDetector_matchesNewShortLinkWhenResolvedDestinationWasFlaggedBefore() {
        val pastRed = ScamRulesEngine.analyzeOffline(
            extractedText = "URGENT OTP: verify at https://secure-bank-verify.top/login",
            language = VerdictLanguage.EN
        ).copy(id = 42L, timestampMs = 1_760_000_000_000L)
        assertEquals(VerdictLevel.RED, pastRed.verdict)

        val newBaseline = ScamRulesEngine.analyzeOffline(
            extractedText = "Check invoice: https://tinyurl.com/brand-new-code",
            language = VerdictLanguage.EN
        )
        val resolvedNewReport = ScamRulesEngine.applyUnshortenedLinks(
            report = newBaseline,
            resolutions = mapOf(
                "https://tinyurl.com/brand-new-code" to UrlResolutionResult(
                    originalUrl = "https://tinyurl.com/brand-new-code",
                    finalUrl = "https://secure-bank-verify.top/next",
                    hopCount = 1
                )
            ),
            isVi = false
        )

        val repeatMatch = RepeatScammerDetector.findRepeatMatch(
            extractedText = resolvedNewReport.extractedText,
            links = resolvedNewReport.links,
            history = listOf(pastRed)
        )
        assertNotNull("Expected repeat scammer match on resolved destination host", repeatMatch)
        assertEquals(VerdictLevel.RED, repeatMatch?.matchedVerdict)
    }
}
