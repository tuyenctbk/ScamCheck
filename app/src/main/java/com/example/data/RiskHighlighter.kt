package com.example.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration

data class HighlightSpan(
    val start: Int,
    val end: Int,
    val severity: VerdictLevel
)

/**
 * Pure-Kotlin phrase & URL highlighter for showing parents the exact suspicious
 * words, OTP demands, urgency cues, and risky links inline inside the message text.
 */
object RiskHighlighter {

    private val HIGH_RISK_PATTERNS = listOf(
        Regex("""(?i)\b(otp|one[- ]time\s+(?:code|passcode|password)|6[- ]digit\s+code|verification\s+code|pin|password|cvv|cvc)\b"""),
        Regex("""(?i)\b(anydesk|teamviewer|rustdesk|quicksupport|ultraviewer|screen\s+share\s+app)\b"""),
        Regex("""(?i)\b(gift\s*card|google\s*play\s*card|apple\s*card|steam\s*card|bitcoin|crypto|usdt|western\s+union|wire\s+transfer|moneygram|insurance\s+fee|redelivery\s+fee|customs\s+fee|safe\s+account|verification\s+account|bail\s+money)\b"""),
        Regex("""(?i)(mã\s*otp|mật\s*khẩu|chuyển\s*tiền|khóa\s*tài\s*khoản|công\s*an|viện\s*kiểm\s*sát|tài\s*khoản\s*an\s*toàn|chuyển\s*tiền\s*xác\s*minh|vneid|tiền\s*bảo\s*lãnh|sàn\s*tiền\s*ảo)""")
    )

    private val CAUTION_PATTERNS = listOf(
        Regex("""(?i)\b(urgent|immediately|right\s+away|final\s+notice|last\s+warning|within\s+\d+\s*(?:min|mins|minutes|hr|hrs|hours)|permanently\s+suspended|suspended|locked|blocked|frozen|legal\s+action|warrant|arrest|stay\s+on\s+the\s+line|don't\s+hang\s+up|do\s+not\s+hang\s+up|video\s+call)\b"""),
        Regex("""(?i)\b(package|parcel|delivery|redelivery|incomplete\s+address|could\s+not\s+be\s+delivered|spam|payid|zelle|overpaid|cousin|courier\s+will\s+pick)\b"""),
        Regex("""(?i)\b(you\s+(?:have\s+)?won|congratulations|lottery|unclaimed\s+prize|claim\s+your\s+reward|commission\s+daily|do\s+not\s+tell|don't\s+tell\s+anyone|new\s+number|lost\s+my\s+phone)\b"""),
        Regex("""(?i)\b(geek\s+squad|norton|mcafee|auto[- ]?renew(?:al|ed)?|call\s+to\s+cancel|guaranteed\s+(?:profit|return)|vip\s+trading|car\s+crash|grandchild\s+in\s+trouble)\b"""),
        Regex("""(?i)(đơn\s*hàng.{0,24}bị\s*giữ|phí\s*(?:vận\s*chuyển|giao\s*hàng|giao\s*lại)|nhận\s*thưởng|việc\s*nhẹ\s*lương\s*cao|cập\s*nhật\s*sinh\s*trắc|gọi\s*video|giữ\s*máy|không\s*được\s*cúp\s*máy|khẩn\s*cấp|lợi\s*nhuận\s*cam\s*kết|gia\s*hạn\s*tự\s*động|tai\s*nạn)""")
    )

    /**
     * Computes non-overlapping character highlight spans. High-risk spans take precedence
     * over caution spans when matches overlap.
     */
    fun findSpans(text: String, links: List<LinkFinding> = emptyList()): List<HighlightSpan> {
        if (text.isBlank()) return emptyList()
        val raw = mutableListOf<HighlightSpan>()

        links.forEach { link ->
            val needle = link.value.trim()
            if (needle.length >= 4 && !link.isQrCode) {
                val severity = if (link.riskLevel == VerdictLevel.RED) VerdictLevel.RED else VerdictLevel.YELLOW
                var idx = text.indexOf(needle, startIndex = 0, ignoreCase = true)
                while (idx >= 0) {
                    raw.add(HighlightSpan(idx, idx + needle.length, severity))
                    idx = text.indexOf(needle, startIndex = idx + needle.length, ignoreCase = true)
                }
            }
        }

        HIGH_RISK_PATTERNS.forEach { regex ->
            regex.findAll(text).forEach { match ->
                raw.add(HighlightSpan(match.range.first, match.range.last + 1, VerdictLevel.RED))
            }
        }

        CAUTION_PATTERNS.forEach { regex ->
            regex.findAll(text).forEach { match ->
                raw.add(HighlightSpan(match.range.first, match.range.last + 1, VerdictLevel.YELLOW))
            }
        }

        if (raw.isEmpty()) return emptyList()

        // Prefer RED over YELLOW, then earlier start, then longer match
        val prioritized = raw.sortedWith(
            compareBy<HighlightSpan> { if (it.severity == VerdictLevel.RED) 0 else 1 }
                .thenBy { it.start }
                .thenByDescending { it.end - it.start }
        )

        val accepted = mutableListOf<HighlightSpan>()
        for (candidate in prioritized) {
            val overlaps = accepted.any { existing ->
                candidate.start < existing.end && candidate.end > existing.start
            }
            if (!overlaps) {
                accepted.add(candidate)
            }
        }
        return accepted.sortedBy { it.start }
    }

    fun buildHighlightedText(
        text: String,
        links: List<LinkFinding>,
        redBg: Color,
        redFg: Color,
        yellowBg: Color,
        yellowFg: Color
    ): Pair<AnnotatedString, Int> {
        val spans = findSpans(text, links)
        if (spans.isEmpty()) return AnnotatedString(text) to 0

        val annotated = buildAnnotatedString {
            append(text)
            spans.forEach { span ->
                val bg = if (span.severity == VerdictLevel.RED) redBg else yellowBg
                val fg = if (span.severity == VerdictLevel.RED) redFg else yellowFg
                val isUrl = links.any {
                    !it.isQrCode && text.substring(span.start, span.end).equals(it.value.trim(), ignoreCase = true)
                }
                addStyle(
                    style = SpanStyle(
                        background = bg,
                        color = fg,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (isUrl) TextDecoration.Underline else null
                    ),
                    start = span.start,
                    end = span.end
                )
            }
        }
        return annotated to spans.size
    }
}

/**
 * Calm, actionable emergency recovery checklists tailored to what the parent may have done.
 */
object RecoveryChecklist {
    fun stepsFor(report: ScanReport, language: VerdictLanguage): List<String> {
        val isVi = language.resolveEffective() == VerdictLanguage.VI
        val typeLower = report.scamType.lowercase()
        val combinedText = (report.extractedText + " " + report.redFlags.joinToString(" ")).lowercase()

        val mentionsRemote = "remote" in typeLower || "anydesk" in combinedText || "teamviewer" in combinedText || "ultraviewer" in combinedText
        val mentionsOtp = "otp" in typeLower || "account takeover" in typeLower || "password" in combinedText || "code" in combinedText
        val mentionsMoney = "payment" in combinedText || "gift card" in combinedText || "crypto" in combinedText || "fee" in combinedText || "bank" in typeLower || "delivery" in typeLower || "marketplace" in typeLower || "chuyển" in combinedText

        return if (isVi) {
            buildList {
                if (mentionsRemote) {
                    add("Tắt Wi-Fi và dữ liệu di động ngay lập tức để ngắt quyền điều khiển từ xa, sau đó gỡ ứng dụng vừa cài.")
                }
                if (mentionsMoney) {
                    add("Gọi ngay tổng đài khẩn cấp in trên mặt sau thẻ ngân hàng để khóa thẻ hoặc yêu cầu hoàn/chặn giao dịch.")
                }
                if (mentionsOtp) {
                    add("Đổi mật khẩu tài khoản ngân hàng, email và Zalo/WhatsApp bằng thiết bị khác an toàn.")
                }
                add("Không trả lời thêm, không gọi lại số lạ và chụp màn hình giữ bằng chứng.")
                add("Gọi ngay cho người thân tin cậy để được hỗ trợ bình tĩnh từng bước.")
            }
        } else {
            buildList {
                if (mentionsRemote) {
                    add("Turn off Wi-Fi and mobile data right away to disconnect remote access, then uninstall the app they asked you to install.")
                }
                if (mentionsMoney) {
                    add("Call the fraud number printed on the back of your bank card immediately to freeze your card or stop the payment.")
                }
                if (mentionsOtp) {
                    add("Change your bank, email, and messaging passwords right away from a safe device, and turn on 2-step verification.")
                }
                add("If you already clicked a link, close the page and do not type any password or card number.")
                add("Stop replying, block the sender, and call your trusted family member right now — you are not alone.")
            }
        }
    }
}
