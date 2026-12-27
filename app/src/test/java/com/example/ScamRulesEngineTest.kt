package com.example

import com.example.data.PiiRedactor
import com.example.data.RegionPreset
import com.example.data.ScamRulesEngine
import com.example.data.VerdictLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScamRulesEngineTest {

    @Test
    fun deliveryFeeSms_flaggedRed() {
        val text = "USPS Notice: Your package could not be delivered. " +
            "Update address within 12 hours or pay \$1.99 redelivery fee at https://bit.ly/3x-usps-track-top"
        val report = ScamRulesEngine.analyzeOffline(text, region = RegionPreset.US)
        assertEquals(VerdictLevel.RED, report.verdict)
        assertTrue(report.links.isNotEmpty())
        assertTrue(report.redFlags.isNotEmpty())
    }

    @Test
    fun bankOtpScam_flaggedRedAndPiiMasked() {
        val text = "URGENT: Your account will be permanently suspended in 30 minutes! " +
            "Share your 6-digit OTP code 482910 or call 555-234-5678. " +
            "Visit http://secure-bank-verify.top/login"
        val redacted = PiiRedactor.redact(text)
        assertTrue(redacted.maskedCount >= 2)
        assertFalse(redacted.redactedText.contains("482910"))

        val report = ScamRulesEngine.analyzeOffline(text)
        assertEquals(VerdictLevel.RED, report.verdict)
        assertTrue(report.piiMaskedCount >= 2)
    }

    @Test
    fun harmlessDinnerText_flaggedGreenWithCautiousLabel() {
        val text = "Hi Mom, are we still meeting for Sunday dinner at 6pm? Let me know what to bring."
        val report = ScamRulesEngine.analyzeOffline(text)
        assertEquals(VerdictLevel.GREEN, report.verdict)
        assertFalse(report.headline.contains("100%", ignoreCase = true))
        assertFalse(report.headline.contains("guaranteed", ignoreCase = true))
    }

    @Test
    fun rawIpLink_detectedAsRedLink() {
        val links = ScamRulesEngine.extractLinks("Verify at http://192.168.10.5/paypal-login")
        assertEquals(1, links.size)
        assertEquals(VerdictLevel.RED, links.first().riskLevel)
    }

    @Test
    fun qrCodePayment_detectedAsCaution() {
        val links = ScamRulesEngine.extractLinks("Scan to receive", qrValues = listOf("upi://pay?pa=scam@upi&am=5000"))
        assertEquals(1, links.size)
        assertTrue(links.first().isQrCode)
        assertEquals(VerdictLevel.YELLOW, links.first().riskLevel)
    }

    @Test
    fun vietnameseLanguage_localizesOfflineVerdict() {
        val report = ScamRulesEngine.analyzeOffline(
            extractedText = "Cảnh báo: gửi mã OTP ngay để tránh khóa tài khoản",
            region = RegionPreset.VN,
            language = com.example.data.VerdictLanguage.VI
        )
        assertEquals(VerdictLevel.RED, report.verdict)
        assertTrue(report.headline.contains("lừa đảo", ignoreCase = true))
    }

    @Test
    fun verdictLanguageAuto_detectsDeviceLocale() {
        assertEquals(
            com.example.data.VerdictLanguage.VI,
            com.example.data.VerdictLanguage.AUTO.resolveEffective(java.util.Locale.forLanguageTag("vi-VN"))
        )
        assertEquals(
            com.example.data.VerdictLanguage.ES,
            com.example.data.VerdictLanguage.AUTO.resolveEffective(java.util.Locale.forLanguageTag("es-ES"))
        )
        assertEquals(
            com.example.data.VerdictLanguage.DE,
            com.example.data.VerdictLanguage.AUTO.resolveEffective(java.util.Locale.forLanguageTag("de-DE"))
        )
        assertEquals(
            com.example.data.VerdictLanguage.EN,
            com.example.data.VerdictLanguage.AUTO.resolveEffective(java.util.Locale.forLanguageTag("is-IS"))
        )
    }

    @Test
    fun riskHighlighter_findsNonOverlappingHighRiskAndCautionSpans() {
        val text = "URGENT: Send OTP code 123456 or visit https://bit.ly/fake-usps"
        val links = ScamRulesEngine.extractLinks(text)
        val spans = com.example.data.RiskHighlighter.findSpans(text, links)
        assertTrue(spans.size >= 3)
        // Verify non-overlapping & sorted
        for (i in 0 until spans.size - 1) {
            assertTrue(spans[i].end <= spans[i + 1].start)
        }
        assertTrue(spans.any { it.severity == VerdictLevel.RED })
        assertTrue(spans.any { it.severity == VerdictLevel.YELLOW })
    }

    @Test
    fun recoveryChecklist_tailorsStepsForRemoteAccessAndLanguage() {
        val report = ScamRulesEngine.analyzeOffline(
            extractedText = "Install AnyDesk now so our bank can refund your fee",
            language = com.example.data.VerdictLanguage.EN
        )
        val enSteps = com.example.data.RecoveryChecklist.stepsFor(report, com.example.data.VerdictLanguage.EN)
        assertTrue(enSteps.any { it.contains("Wi-Fi", ignoreCase = true) })
        assertTrue(enSteps.any { it.contains("bank card", ignoreCase = true) })

        val viSteps = com.example.data.RecoveryChecklist.stepsFor(report, com.example.data.VerdictLanguage.VI)
        assertTrue(viSteps.any { it.contains("Wi-Fi", ignoreCase = true) })
    }

    @Test
    fun safeHotlines_allSupportedRegionsHaveValidContactActions() {
        val repo = com.example.data.SafeHotlinesRepository
        repo.supportedRegions.forEach { region ->
            val list = repo.hotlinesFor(region)
            assertTrue("Region $region should have hotlines", list.isNotEmpty())
            list.forEach { entry ->
                assertTrue("Entry ${entry.id} must have number or url", entry.number != null || entry.url != null)
                entry.number?.let { num ->
                    assertTrue("Entry ${entry.id} number must contain digits", num.any { it.isDigit() })
                }
                entry.url?.let { url ->
                    assertTrue("Entry ${entry.id} url must be https", url.startsWith("https://"))
                }
                assertTrue(entry.title(isVi = false).isNotBlank())
                assertTrue(entry.title(isVi = true).isNotBlank())
            }
        }
    }

    @Test
    fun safeHotlines_defaultRegionRespectsSelectionAndLanguage() {
        val repo = com.example.data.SafeHotlinesRepository
        assertEquals(
            com.example.data.RegionPreset.VN,
            repo.defaultRegionForSheet(com.example.data.RegionPreset.GLOBAL, isVi = true)
        )
        assertEquals(
            com.example.data.RegionPreset.US,
            repo.defaultRegionForSheet(com.example.data.RegionPreset.GLOBAL, isVi = false)
        )
        assertEquals(
            com.example.data.RegionPreset.UK,
            repo.defaultRegionForSheet(com.example.data.RegionPreset.UK, isVi = true)
        )
    }

    @Test
    fun phoneCallScript_triggersRedVerdictForSafeAccountAndPoliceVishing() {
        val compiledEn = com.example.ui.components.PhoneCallScriptBuilder.buildCompiledReportInput(
            callerNumber = "+84123456789",
            selectedIds = setOf("police_gov", "safe_account", "stay_secret"),
            notes = "Told me not to hang up",
            isVi = false
        )
        val enReport = ScamRulesEngine.analyzeOffline(
            extractedText = compiledEn,
            language = com.example.data.VerdictLanguage.EN
        )
        assertEquals(VerdictLevel.RED, enReport.verdict)

        val compiledVi = com.example.ui.components.PhoneCallScriptBuilder.buildCompiledReportInput(
            callerNumber = "",
            selectedIds = setOf("police_gov", "safe_account"),
            notes = "",
            isVi = true
        )
        val viReport = ScamRulesEngine.analyzeOffline(
            extractedText = compiledVi,
            language = com.example.data.VerdictLanguage.VI
        )
        assertEquals(VerdictLevel.RED, viReport.verdict)
    }

    @Test
    fun weeklySummary_sharesOnlyCountsWithoutPrivateMessageText() {
        val now = 1_750_000_000_000L
        val secretSnippet = "SECRET_PRIVATE_BANK_OTP_9911"
        val recentRed = ScamRulesEngine.analyzeOffline(
            extractedText = secretSnippet + " urgent OTP",
            language = com.example.data.VerdictLanguage.EN
        ).copy(timestampMs = now - 60_000L)
        val oldReport = ScamRulesEngine.analyzeOffline(
            extractedText = "Hi Mom dinner",
            language = com.example.data.VerdictLanguage.EN
        ).copy(timestampMs = now - 10L * 24L * 60L * 60L * 1000L)

        val stats = com.example.data.WeeklySummaryBuilder.computeLast7Days(
            items = listOf(recentRed, oldReport),
            nowMs = now
        )
        assertEquals(1, stats.total)
        assertEquals(1, stats.redCount)

        val summary = com.example.data.WeeklySummaryBuilder.buildPrivacySafeMessage(
            stats = stats,
            familyName = "David",
            language = com.example.data.VerdictLanguage.EN
        )
        assertTrue(summary.contains("Total checks: 1"))
        assertFalse(summary.contains(secretSnippet))
    }

    @Test
    fun vietnameseScamPatterns_flagCourierBankAndPoliceRed() {
        val messages = listOf(
            "GHN THÔNG BÁO: Đơn hàng của bạn bị giữ tại kho do thiếu địa chỉ. Thanh toán phí giao lại 15.000đ tại https://bit.ly/ghn-xac-nhan-top",
            "KHẨN CẤP Vietcombank: Tài khoản sẽ bị khóa sau 30 phút nếu không gửi mã OTP 6 số tại http://vcb-verify-secure.top/login",
            "Người gọi tự xưng công an điều tra VNeID yêu cầu gọi video xác minh, không được cúp máy và chuyển tiền sang tài khoản an toàn."
        )
        messages.forEach { msg ->
            val report = ScamRulesEngine.analyzeOffline(
                extractedText = msg,
                region = com.example.data.RegionPreset.VN,
                language = com.example.data.VerdictLanguage.VI
            )
            assertEquals("Vietnamese scam message should flag RED: $msg", VerdictLevel.RED, report.verdict)
        }
    }

    @Test
    fun guardianPinHelper_hashesAndResetsViaFamilyPhoneLast4() {
        val pin = "4829"
        assertTrue(com.example.data.GuardianPinHelper.isValidPinFormat(pin))
        assertFalse(com.example.data.GuardianPinHelper.isValidPinFormat("48a9"))
        val hash = com.example.data.GuardianPinHelper.hashPin(pin)
        assertFalse(hash.contains(pin))
        assertTrue(com.example.data.GuardianPinHelper.verifyPin(pin, hash))
        assertFalse(com.example.data.GuardianPinHelper.verifyPin("1234", hash))

        val prefs = com.example.data.UserPreferences(
            familyPhone = "+1 555-234-5678",
            backupFamilyPhone = "+84 912 349 911"
        )
        assertTrue(com.example.data.GuardianPinHelper.hasResetPhoneAvailable(prefs))
        assertTrue(com.example.data.GuardianPinHelper.matchesResetPhoneLast4("9911", prefs))
        assertTrue(com.example.data.GuardianPinHelper.matchesResetPhoneLast4("5678", prefs))
        assertFalse(com.example.data.GuardianPinHelper.matchesResetPhoneLast4("0000", prefs))
        assertEquals(
            "vietcombank.com.vn",
            com.example.data.GuardianPinHelper.normalizeSafeItem("https://www.vietcombank.com.vn/login")
        )
    }

    @Test
    fun safeList_softensMildDomainCautionButNeverSuppressesHardScamSignals() {
        val mildText = "Reminder from https://portal.my-local-clinic.org/appointments/view?id=12"
        val reportWithoutSafeList = ScamRulesEngine.analyzeOffline(
            extractedText = mildText,
            language = com.example.data.VerdictLanguage.EN
        )
        assertEquals(VerdictLevel.YELLOW, reportWithoutSafeList.verdict)

        val reportWithSafeList = ScamRulesEngine.analyzeOffline(
            extractedText = mildText,
            language = com.example.data.VerdictLanguage.EN,
            trustedSafeItems = listOf("my-local-clinic.org")
        )
        assertEquals(VerdictLevel.GREEN, reportWithSafeList.verdict)
        assertTrue(reportWithSafeList.redFlags.any { it.contains("Safe List", ignoreCase = true) })

        val hardScamText = "URGENT: Install AnyDesk and reply with your 6-digit OTP code to my-local-clinic.org"
        val scamEvenIfSafeList = ScamRulesEngine.analyzeOffline(
            extractedText = hardScamText,
            language = com.example.data.VerdictLanguage.EN,
            trustedSafeItems = listOf("my-local-clinic.org")
        )
        assertEquals(VerdictLevel.RED, scamEvenIfSafeList.verdict)
    }

    @Test
    fun shareHelper_buildsLocalizedVietnameseFamilyAlert() {
        val report = ScamRulesEngine.analyzeOffline(
            extractedText = "KHẨN CẤP: gửi mã OTP để mở khóa tài khoản",
            region = RegionPreset.VN,
            language = com.example.data.VerdictLanguage.VI
        )
        val viMsg = com.example.data.ShareHelper.buildFamilyMessage(
            report = report,
            familyName = "Minh",
            language = com.example.data.VerdictLanguage.VI
        )
        assertTrue(viMsg.contains("Chào Minh"))
        assertTrue(viMsg.contains("Kết quả ScamCheck"))
        assertTrue(viMsg.contains("Dấu hiệu phát hiện"))
    }

    @Test
    fun scamPracticeQuizCatalog_containsFiveBalancedBilingualCards() {
        val cards = com.example.data.ScamPracticeQuizCatalog.cards
        assertEquals(5, cards.size)
        assertTrue(cards.any { it.isScam })
        assertTrue(cards.any { !it.isScam })
        cards.forEach { card ->
            assertTrue(card.scenario(isVi = false).isNotBlank())
            assertTrue(card.scenario(isVi = true).isNotBlank())
            assertTrue(card.explanation(isVi = false).isNotBlank())
            assertTrue(card.explanation(isVi = true).isNotBlank())
        }
    }

    @Test
    fun vietnameseOfflineVerdict_localizesFlagsLinksAndScamType() {
        val text = "KHẨN CẤP: Gửi mã OTP 123456 ngay tại https://bit.ly/vcb-check-top"
        val report = ScamRulesEngine.analyzeOffline(
            extractedText = text,
            region = RegionPreset.VN,
            language = com.example.data.VerdictLanguage.VI
        )
        assertEquals(VerdictLevel.RED, report.verdict)
        assertTrue(report.redFlags.any { it.contains("OTP") && it.contains("Yêu cầu") })
        assertTrue(report.links.isNotEmpty())
        assertTrue(report.links.first().reason.contains("Liên kết rút gọn"))
        assertFalse(report.scamType.contains("Scam", ignoreCase = true))
        assertTrue(report.source.localizedLabel(isVi = true).contains("máy"))
    }

    @Test
    fun newScamRules_catchVoiceCloneFakeInvoiceAndCryptoLures() {
        val voiceClone = ScamRulesEngine.analyzeOffline(
            extractedText = "Voice sounded like my grandson: Grandma I had a car crash and I am in jail, please send bail money right away and don't tell anyone!",
            language = com.example.data.VerdictLanguage.EN
        )
        assertEquals(VerdictLevel.RED, voiceClone.verdict)

        val fakeInvoice = ScamRulesEngine.analyzeOffline(
            extractedText = "Geek Squad Auto-Renewal Invoice: Your subscription will be charged \$499.99 today. Call 1-800-555-0199 immediately to cancel and claim refund.",
            language = com.example.data.VerdictLanguage.EN
        )
        assertEquals(VerdictLevel.RED, fakeInvoice.verdict)

        val cryptoVi = ScamRulesEngine.analyzeOffline(
            extractedText = "Mời bác tham gia nhóm VIP chứng khoán sàn tiền ảo cam kết sinh lời 30% mỗi tuần, nạp tiền nhận lãi ngay!",
            region = RegionPreset.VN,
            language = com.example.data.VerdictLanguage.VI
        )
        assertTrue(cryptoVi.verdict == VerdictLevel.YELLOW || cryptoVi.verdict == VerdictLevel.RED)
        assertTrue(cryptoVi.redFlags.any { it.contains("VIP") || it.contains("đầu tư") })
    }

    @Test
    fun localOcrScanner_combinesSingleAndMultiScreenshotPagesCleanly() {
        val (singleText, singleQrs) = com.example.data.LocalOcrScanner.combineExtractedPages(
            pageTexts = listOf("  Hello Mom, call me back  "),
            pageQrValues = listOf(listOf("https://example.com"))
        )
        assertEquals("Hello Mom, call me back", singleText)
        assertEquals(listOf("https://example.com"), singleQrs)

        val (multiText, multiQrs) = com.example.data.LocalOcrScanner.combineExtractedPages(
            pageTexts = listOf(
                "Part 1: Urgent bank alert",
                "   ",
                "Part 3: Send OTP at https://bit.ly/fake-bank"
            ),
            pageQrValues = listOf(
                listOf("https://bit.ly/fake-bank"),
                emptyList(),
                listOf("https://bit.ly/fake-bank", "upi://pay?pa=scam@upi")
            )
        )
        assertTrue(multiText.contains("[Screenshot 1]\nPart 1: Urgent bank alert"))
        assertFalse(multiText.contains("[Screenshot 2]"))
        assertTrue(multiText.contains("[Screenshot 3]\nPart 3: Send OTP at https://bit.ly/fake-bank"))
        assertEquals(listOf("https://bit.ly/fake-bank", "upi://pay?pa=scam@upi"), multiQrs)

        val report = ScamRulesEngine.analyzeOffline(
            extractedText = multiText,
            qrValues = multiQrs,
            language = com.example.data.VerdictLanguage.EN
        )
        assertEquals(VerdictLevel.RED, report.verdict)
    }

    @Test
    fun safeReplyCatalog_tailorsCopyableRefusalsByScamCategory() {
        val parcelReport = ScamRulesEngine.analyzeOffline(
            extractedText = "USPS parcel redelivery fee \$1.99 at https://bit.ly/fake-parcel",
            region = RegionPreset.US,
            language = com.example.data.VerdictLanguage.EN
        )
        val parcelReplies = com.example.data.SafeReplyCatalog.forReport(
            parcelReport,
            com.example.data.VerdictLanguage.EN
        )
        assertEquals(3, parcelReplies.size)
        assertTrue(parcelReplies.any { it.id == "courier_official_app" })

        val viFamilyReport = ScamRulesEngine.analyzeOffline(
            extractedText = "Mẹ ơi đây là số mới của con, chuyển gấp 5 triệu tiền cấp cứu nhé!",
            region = RegionPreset.VN,
            language = com.example.data.VerdictLanguage.VI
        )
        val viReplies = com.example.data.SafeReplyCatalog.forReport(
            viFamilyReport,
            com.example.data.VerdictLanguage.VI
        )
        assertEquals(3, viReplies.size)
        assertTrue(viReplies.any { it.id == "verify_old_number" && it.replyText.contains("số điện thoại cũ") })
    }

    @Test
    fun verdictFollowUpAdvisor_answersCommonDoubtsInBothLanguages() {
        val report = ScamRulesEngine.analyzeOffline(
            extractedText = "URGENT: Install AnyDesk and send OTP 123456 at https://bit.ly/bank-fix",
            language = com.example.data.VerdictLanguage.EN
        )
        val readOnlyAnswer = com.example.data.VerdictFollowUpAdvisor.answerOffline(
            report = report,
            question = "Can scammers steal anything if I only opened and read this message?",
            language = com.example.data.VerdictLanguage.EN
        )
        assertTrue(readOnlyAnswer.contains("does NOT", ignoreCase = true))

        val clickedAnswer = com.example.data.VerdictFollowUpAdvisor.answerOffline(
            report = report,
            question = "What if I already tapped the link?",
            language = com.example.data.VerdictLanguage.EN
        )
        assertTrue(clickedAnswer.contains("AnyDesk", ignoreCase = true))
        assertTrue(clickedAnswer.contains("Wi-Fi", ignoreCase = true))

        val viAnswer = com.example.data.VerdictFollowUpAdvisor.answerOffline(
            report = report,
            question = "Nếu tôi mới chỉ mở đọc tin nhắn này thì có sao không?",
            language = com.example.data.VerdictLanguage.VI
        )
        assertTrue(viAnswer.contains("KHÔNG", ignoreCase = false))
    }

    @Test
    fun repeatScammerDetector_matchesLinksPhonesEmailsAndComputesInsights() {
        val pastRed = ScamRulesEngine.analyzeOffline(
            extractedText = "Urgent alert from support@paypa1-help.com! Call +1 (555) 234-5678 or visit https://secure-bank-verify.top/login",
            language = com.example.data.VerdictLanguage.EN
        ).copy(id = 10L, timestampMs = 1_750_000_000_000L)
        assertEquals(VerdictLevel.RED, pastRed.verdict)

        val harmlessPast = ScamRulesEngine.analyzeOffline(
            extractedText = "Hi Mom, dinner at 6pm?",
            language = com.example.data.VerdictLanguage.EN
        ).copy(id = 11L, timestampMs = 1_750_000_100_000L)

        // New harmless-looking follow-up text using the same formatted phone number
        val followUpText = "Hello again, please call 5552345678 when you get a minute."
        val baseline = ScamRulesEngine.analyzeOffline(
            extractedText = followUpText,
            language = com.example.data.VerdictLanguage.EN
        )
        val match = com.example.data.RepeatScammerDetector.findRepeatMatch(
            extractedText = followUpText,
            links = baseline.links,
            history = listOf(pastRed, harmlessPast)
        )
        assertTrue("Expected repeat scammer match on normalized phone", match != null)
        assertEquals(VerdictLevel.RED, match?.matchedVerdict)
        assertEquals(1, match?.matchCount)

        val escalated = com.example.data.RepeatScammerDetector.applyRepeatEscalation(
            report = baseline,
            match = match,
            isVi = false
        )
        assertEquals(VerdictLevel.RED, escalated.verdict)
        assertTrue(escalated.redFlags.first().contains("Seen before", ignoreCase = true))

        // Verify HistoryInsights & repeat IDs when 2 suspicious reports share an artifact
        val secondRed = escalated.copy(id = 12L, timestampMs = 1_750_000_200_000L)
        val allHistory = listOf(pastRed, harmlessPast, secondRed)
        val insights = com.example.data.RepeatScammerDetector.computeHistoryInsights(allHistory)
        assertEquals(3, insights.totalChecks)
        assertEquals(2, insights.threatsStopped)
        assertTrue(insights.repeatScammerEntities >= 1)

        val repeatIds = com.example.data.RepeatScammerDetector.buildRepeatEntityKeysForHistory(allHistory)
        assertTrue(10L in repeatIds)
        assertTrue(12L in repeatIds)
        assertFalse(11L in repeatIds)
    }
}
