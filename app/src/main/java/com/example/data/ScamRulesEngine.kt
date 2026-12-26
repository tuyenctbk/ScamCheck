package com.example.data

import java.net.URI
import java.util.Locale

/**
 * Tier 0 deterministic on-device scam, phishing, URL, and QR rules engine.
 * Always runs first (<200ms, zero network) and acts as the guaranteed fallback
 * whenever cloud AI is offline, slow, or disabled.
 */
object ScamRulesEngine {

    private val URL_REGEX = Regex(
        """(?i)\b((?:https?://)?(?:www\.)?(?:\d{1,3}(?:\.\d{1,3}){3}|[a-z0-9](?:[a-z0-9\-]{0,61}[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9\-]{0,61}[a-z0-9])?)+)(?::\d{2,5})?(?:/[^\s"'<>)]*)?)"""
    )

    private val URL_SHORTENERS = setOf(
        "bit.ly", "tinyurl.com", "t.co", "cutt.ly", "is.gd", "rb.gy",
        "rebrand.ly", "shorturl.at", "ow.ly", "tiny.cc", "buff.ly",
        "goo.gl", "s.id", "t.ly", "v.gd", "clk.sh", "bl.ink"
    )

    private val RISKY_TLDS = setOf(
        "top", "xyz", "click", "icu", "vip", "shop", "buzz", "info",
        "zip", "tk", "ml", "ga", "cf", "gq", "rest", "sbs", "cfd",
        "support", "work", "loan", "win", "bid", "live", "monster", "club"
    )

    private val BRAND_HOSTS = mapOf(
        "usps" to listOf("usps.com"),
        "ups" to listOf("ups.com"),
        "fedex" to listOf("fedex.com"),
        "dhl" to listOf("dhl.com"),
        "royalmail" to listOf("royalmail.com"),
        "royal-mail" to listOf("royalmail.com"),
        "auspost" to listOf("auspost.com.au"),
        "singpost" to listOf("singpost.com"),
        "amazon" to listOf("amazon.com", "amazon.co.uk", "amazon.com.au", "amazon.sg", "amazon.in"),
        "paypal" to listOf("paypal.com"),
        "apple" to listOf("apple.com", "icloud.com"),
        "netflix" to listOf("netflix.com"),
        "chase" to listOf("chase.com"),
        "wellsfargo" to listOf("wellsfargo.com"),
        "bankofamerica" to listOf("bankofamerica.com"),
        "irs" to listOf("irs.gov"),
        "hmrc" to listOf("gov.uk"),
        "mygov" to listOf("my.gov.au"),
        "vietcombank" to listOf("vietcombank.com.vn"),
        "techcombank" to listOf("techcombank.com", "techcombank.com.vn"),
        "momo" to listOf("momo.vn"),
        "zalopay" to listOf("zalopay.vn"),
        "dbs" to listOf("dbs.com", "dbs.com.sg"),
        "commbank" to listOf("commbank.com.au")
    )

    private val IP_HOST_REGEX = Regex("""^\d{1,3}(?:\.\d{1,3}){3}$""")

    private data class SignalRule(
        val id: String,
        val weight: Int,
        val flagTextEn: String,
        val flagTextVi: String,
        val pattern: Regex
    ) {
        fun localizedFlag(isVi: Boolean): String = if (isVi) flagTextVi else flagTextEn
    }

    private val RULES = listOf(
        SignalRule(
            id = "otp_request",
            weight = 40,
            flagTextEn = "Asks for a one-time passcode (OTP), PIN, password, or CVV security code.",
            flagTextVi = "Yêu cầu mã OTP một lần, mã PIN, mật khẩu hoặc mã bảo mật CVV.",
            pattern = Regex("""(?i)\b(otp|one[- ]time\s+(?:code|passcode|password)|6[- ]digit\s+code|verification\s+code|reply\s+with\s+.*code|share\s+(?:your|the)\s+(?:code|pin|password)|cvv|cvc)\b""")
        ),
        SignalRule(
            id = "urgency_threat",
            weight = 28,
            flagTextEn = "Uses urgent pressure or threats (account suspended, arrest, final notice, act within hours).",
            flagTextVi = "Thúc ép khẩn cấp hoặc đe dọa (khóa tài khoản, bắt giữ, thông báo cuối, phải làm trong vài giờ).",
            pattern = Regex("""(?i)\b(urgent|immediately|right\s+away|final\s+notice|last\s+warning|within\s+\d+\s*(?:min|mins|minutes|hr|hrs|hours)|account\s+(?:will\s+be|has\s+been|is)\s+(?:suspended|locked|closed|blocked|frozen)|permanently\s+suspended|legal\s+action|warrant|arrest|disconnected\s+today)\b""")
        ),
        SignalRule(
            id = "payment_trick",
            weight = 32,
            flagTextEn = "Requests unusual payment methods (gift cards, crypto, wire transfer, or upfront insurance/customs fee).",
            flagTextVi = "Đòi thanh toán bất thường (thẻ quà tặng, tiền ảo, chuyển khoản gấp, phí bảo hiểm hoặc hải quan).",
            pattern = Regex("""(?i)\b(gift\s*card|google\s*play\s*card|apple\s*card|steam\s*card|bitcoin|crypto|usdt|wallet\s+address|western\s+union|wire\s+transfer|moneygram|insurance\s+fee|release\s+the\s+funds|customs\s+fee|redelivery\s+fee|upgrade\s+your\s+account\s+to\s+business)\b""")
        ),
        SignalRule(
            id = "remote_access",
            weight = 42,
            flagTextEn = "Asks you to install a remote-control app (lets scammers see and control your phone).",
            flagTextVi = "Yêu cầu cài ứng dụng điều khiển từ xa (kẻ gian có thể nhìn và chiếm quyền điện thoại).",
            pattern = Regex("""(?i)\b(anydesk|teamviewer|rustdesk|quicksupport|ultraviewer|screen\s+share\s+app)\b""")
        ),
        SignalRule(
            id = "delivery_lure",
            weight = 22,
            flagTextEn = "Mentions a delivery problem, missing address, or small unpaid parcel fee.",
            flagTextVi = "Nhắc đến đơn hàng gặp sự cố, thiếu địa chỉ hoặc phí giao lại nhỏ.",
            pattern = Regex("""(?i)\b(package|parcel|delivery|redelivery|incomplete\s+address|could\s+not\s+be\s+delivered|held\s+at\s+(?:warehouse|customs)|usps|dhl|fedex|royal\s*mail|auspost|singpost|evri)\b""")
        ),
        SignalRule(
            id = "marketplace_buyer",
            weight = 26,
            flagTextEn = "Matches a common marketplace buyer scam (cousin/courier pickup, overpayment, or fake PayID/Zelle email).",
            flagTextVi = "Giống chiêu người mua hàng lừa đảo (nhờ người quen đến lấy, chuyển dư tiền hoặc email PayID/Zelle giả).",
            pattern = Regex("""(?i)\b(my\s+cousin|my\s+brother|courier\s+will\s+pick|already\s+sent\s+payment|check\s+your\s+(?:email\s+)?spam|payid|zelle|overpaid|business\s+account\s+limit)\b""")
        ),
        SignalRule(
            id = "prize_job_lure",
            weight = 24,
            flagTextEn = "Promises easy money, surprise prizes, lottery winnings, or daily task commissions.",
            flagTextVi = "Hứa hẹn kiếm tiền dễ, trúng thưởng bất ngờ hoặc làm nhiệm vụ nhận hoa hồng mỗi ngày.",
            pattern = Regex("""(?i)\b(you\s+(?:have\s+)?won|congratulations|lottery|unclaimed\s+prize|claim\s+your\s+reward|earn\s+\$?\d+\s*(?:a|per)\s*day|like\s+and\s+subscribe|part[- ]time\s+task|commission\s+daily)\b""")
        ),
        SignalRule(
            id = "family_impersonation",
            weight = 30,
            flagTextEn = "Sounds like a 'new phone number' message asking a parent or relative for help or money.",
            flagTextVi = "Giống tin nhắn 'máy hỏng / số mới' giả làm con cháu hỏi vay hoặc nhờ trả tiền gấp.",
            pattern = Regex("""(?i)(?:\b(?:hi\s+(?:mum|mom|dad)\b.{0,80}\b(?:new\s+number|lost\s+my\s+phone|dropped\s+my\s+phone|broken\s+phone|pay\s+a\s+bill|send\s+money|transfer|emergency))|\b(?:this\s+is\s+my\s+new\s+number|lost\s+my\s+phone|dropped\s+my\s+phone|can\s+you\s+pay\s+a\s+bill|emergency.*send\s+money)\b)""")
        ),
        SignalRule(
            id = "voice_clone_emergency",
            weight = 34,
            flagTextEn = "Matches an emergency or AI voice-cloning scam (claims a loved one crashed, was arrested, or needs urgent bail money).",
            flagTextVi = "Giống chiêu giả giọng nói người thân gặp nạn (tai nạn, bị bắt, cần tiền bảo lãnh hoặc cấp cứu gấp).",
            pattern = Regex("""(?i)(?:\b(?:bail\s+money|car\s+crash|car\s+accident|grandchild\s+in\s+(?:trouble|jail)|in\s+jail|kidnapped|voice\s+sounded|sounded\s+like\s+my)\b|(?:tai\s*nạn\s*gấp|bị\s*công\s*an\s*giữ|tiền\s*bảo\s*lãnh|giọng\s*giống\s*(?:con|cháu)|cấp\s*cứu\s*chuyển\s*tiền))""")
        ),
        SignalRule(
            id = "fake_invoice_renewal",
            weight = 30,
            flagTextEn = "Looks like a fake subscription renewal or invoice scam urging you to call a phone number to cancel a large charge.",
            flagTextVi = "Giống hóa đơn gia hạn tự động giả (Geek Squad, Norton, PayPal...) dụ gọi lại số lạ để hủy khoản trừ tiền lớn.",
            pattern = Regex("""(?i)(?:\b(?:geek\s+squad|norton|mcafee|auto[- ]?renew(?:al|ed)?)\b.{0,90}\b(?:charge|invoice|bill|cancel|refund|call)\b|\b(?:subscription\s+will\s+be\s+charged|call\s+.*\s+to\s+cancel|call\s+for\s+refund)\b|(?:gia\s*hạn\s*tự\s*động|trừ\s*tiền\s*tự\s*động|gọi\s*để\s*hủy\s*gói))""")
        ),
        SignalRule(
            id = "investment_crypto_lure",
            weight = 32,
            flagTextEn = "Promises guaranteed investment returns, VIP trading groups, or crypto/gold deposits.",
            flagTextVi = "Dụ đầu tư cam kết lãi cao, vào nhóm VIP chứng khoán/tiền ảo hoặc nạp tiền nhận thưởng.",
            pattern = Regex("""(?i)(?:\b(?:guaranteed\s+(?:profit|return|income)|double\s+your\s+money|vip\s+trading|crypto\s+profit|forex\s+group|pig\s+butchering)\b|(?:lợi\s*nhuận\s*cam\s*kết|cam\s*kết\s*sinh\s*lời|nhóm\s*vip\s*(?:chứng\s*khoán|đầu\s*tư)|sàn\s*tiền\s*ảo|nạp\s*tiền\s*nhận\s*lãi))""")
        ),
        SignalRule(
            id = "bank_gov_impersonation",
            weight = 18,
            flagTextEn = "Claims to be a bank, tax office, police, or official agency requesting action.",
            flagTextVi = "Tự xưng ngân hàng, cơ quan thuế, công an hoặc cơ quan nhà nước yêu cầu xử lý.",
            pattern = Regex("""(?i)\b(suspicious\s+(?:login|activity|transaction)|unauthorized\s+charge|irs|hmrc|ato|police|court\s+summons|bank\s+alert|verify\s+(?:your\s+)?(?:account|identity|kyc)|kyc\s+expir)\b""")
        ),
        SignalRule(
            id = "secrecy",
            weight = 26,
            flagTextEn = "Asks you to keep this secret or not tell your family or bank.",
            flagTextVi = "Yêu cầu giữ bí mật, không được nói cho người thân hay nhân viên ngân hàng biết.",
            pattern = Regex("""(?i)(?:\b(?:do\s+not\s+tell|don't\s+tell\s+anyone|keep\s+this\s+confidential|stay\s+on\s+the\s+line|secret\s+investigation)\b|không\s*nói\s*cho\s*người\s*thân|giữ\s*bí\s*mật\s*điều\s*tra)""")
        ),
        SignalRule(
            id = "vietnamese_scam_cues",
            weight = 30,
            flagTextEn = "Contains high-risk Vietnamese banking/courier/job scam phrasing.",
            flagTextVi = "Chứa cụm từ lừa đảo ngân hàng, giao hàng hoặc việc làm phổ biến tại Việt Nam.",
            pattern = Regex("""(?i)(mã\s*otp|khóa\s*tài\s*khoản|công\s*an|viện\s*kiểm\s*sát|đơn\s*hàng.{0,24}bị\s*giữ|phí\s*(?:vận\s*chuyển|giao\s*hàng|giao\s*lại)|nhận\s*thưởng|việc\s*nhẹ\s*lương\s*cao|cập\s*nhật\s*sinh\s*trắc|tài\s*khoản\s*an\s*toàn|chuyển\s*tiền\s*xác\s*minh|vneid|khẩn\s*cấp)""")
        ),
        SignalRule(
            id = "vishing_safe_account",
            weight = 40,
            flagTextEn = "Caller asks you to move money to a 'safe' or 'verification' account — real police and banks never ask this.",
            flagTextVi = "Người gọi bảo chuyển tiền sang 'tài khoản an toàn' để xác minh — công an và ngân hàng thật không bao giờ yêu cầu vậy.",
            pattern = Regex("""(?i)(\bsafe\s+account\b|\bprotection\s+account\b|\bverification\s+account\b|move\s+(?:your\s+)?money\s+to\s+protect|transfer\s+to\s+(?:a\s+)?secure\s+account|tài\s*khoản\s*an\s*toàn|tài\s*khoản\s*tạm\s*giữ|chuyển\s*tiền\s*(?:để\s*)?xác\s*minh)""")
        ),
        SignalRule(
            id = "vishing_call_pressure",
            weight = 30,
            flagTextEn = "Caller uses classic phone-scam tactics (stay on the line, video call police check, or spoofed agency threats).",
            flagTextVi = "Người gọi dùng chiêu trò ép giữ máy liên tục, gọi video giả danh công an hoặc đe dọa điều tra.",
            pattern = Regex("""(?i)(\b(?:caller|phone\s+call)\b.{0,120}\b(?:police|vneid|court|bank|otp|video\s+call|stay\s+on\s+the\s+line|don't\s+hang\s+up|do\s+not\s+hang\s+up|tell\s+no\s+one)\b|gọi\s*video\s*(?:xác\s*minh|làm\s*việc)|không\s*được\s*cúp\s*máy|giữ\s*máy\s*liên\s*tục)""")
        )
    )

    fun extractLinks(
        text: String,
        qrValues: List<String> = emptyList(),
        isVi: Boolean = false
    ): List<LinkFinding> {
        val findings = mutableListOf<LinkFinding>()
        val seen = mutableSetOf<String>()

        qrValues.filter { it.isNotBlank() }.forEach { qr ->
            val trimmed = qr.trim()
            if (seen.add("QR:$trimmed")) {
                findings.add(inspectSingleValue(trimmed, isQrCode = true, isVi = isVi))
            }
        }

        URL_REGEX.findAll(text).forEach { match ->
            val candidate = match.groupValues[1].trimEnd('.', ',', ';', '!', '?')
            val hasAlphaTld = candidate.substringBefore('/').substringAfterLast('.').any { it.isLetter() }
            val looksLikeIp = IP_HOST_REGEX.matches(candidate.removePrefix("http://").removePrefix("https://").substringBefore('/'))
            val lower = candidate.lowercase(Locale.ROOT)
            val isFileOrNoise = lower.endsWith(".jpg") || lower.endsWith(".png") || lower.endsWith(".pdf")
            if (!isFileOrNoise && (hasAlphaTld || looksLikeIp) && candidate.length >= 6 && seen.add(lower)) {
                val host = extractHost(candidate)
                val tld = host.substringAfterLast('.', "")
                val likelyDomain = candidate.contains("://") ||
                    candidate.contains('/') ||
                    looksLikeIp ||
                    host in URL_SHORTENERS ||
                    tld in RISKY_TLDS ||
                    tld in setOf("com", "net", "org", "gov", "edu", "io", "co", "uk", "au", "sg", "vn", "in", "app", "me", "ly")
                if (likelyDomain) {
                    findings.add(inspectSingleValue(candidate, isQrCode = false, isVi = isVi))
                }
            }
        }

        return findings
    }

    fun extractHost(rawUrl: String): String {
        val withScheme = if (rawUrl.startsWith("http://", true) || rawUrl.startsWith("https://", true)) {
            rawUrl
        } else {
            "https://$rawUrl"
        }
        return runCatching {
            URI(withScheme).host?.lowercase(Locale.ROOT)?.removePrefix("www.")
        }.getOrNull() ?: rawUrl.removePrefix("http://").removePrefix("https://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore(':')
            .lowercase(Locale.ROOT)
    }

    fun isShortenerHost(host: String): Boolean {
        val clean = host.trim().lowercase(Locale.ROOT).removePrefix("www.")
        return clean.isNotBlank() && URL_SHORTENERS.any { clean == it || clean.endsWith(".$it") }
    }

    fun isShortenerUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return false
        val host = extractHost(trimmed)
        return isShortenerHost(host)
    }

    fun inspectExternalUrl(
        rawValue: String,
        isQrCode: Boolean = false,
        isVi: Boolean = false
    ): LinkFinding = inspectSingleValue(rawValue, isQrCode, isVi)

    private fun inspectSingleValue(rawValue: String, isQrCode: Boolean, isVi: Boolean): LinkFinding {
        val lower = rawValue.lowercase(Locale.ROOT)
        if (isQrCode && !lower.startsWith("http") && !URL_REGEX.containsMatchIn(rawValue)) {
            val isPaymentQr = lower.startsWith("upi://") || lower.startsWith("000201")
            return LinkFinding(
                value = rawValue,
                isQrCode = true,
                riskLevel = if (isPaymentQr) VerdictLevel.YELLOW else VerdictLevel.GREEN,
                reason = if (isPaymentQr) {
                    if (isVi) {
                        "Phát hiện mã QR chuyển tiền. Hãy kiểm tra đúng tên người nhận trước khi thanh toán."
                    } else {
                        "Payment QR code found. Confirm the recipient name before sending money."
                    }
                } else {
                    if (isVi) {
                        "Đọc được nội dung từ mã QR — hãy kiểm tra kỹ trước khi làm theo."
                    } else {
                        "QR code text detected — verify before acting."
                    }
                }
            )
        }

        val host = extractHost(rawValue)
        val tld = host.substringAfterLast('.', "")
        val reasons = mutableListOf<String>()
        var riskScore = 0

        if (lower.startsWith("http://")) {
            riskScore += 15
            reasons.add(if (isVi) "Liên kết http:// không mã hóa" else "Unencrypted http:// link")
        }
        if (rawValue.contains("@") && lower.contains("http")) {
            riskScore += 45
            reasons.add(if (isVi) "Dùng ký tự '@' để che giấu trang web thật" else "Uses '@' trick to hide the real website")
        }
        if (IP_HOST_REGEX.matches(host)) {
            riskScore += 45
            reasons.add(if (isVi) "Dùng dãy số IP thay vì tên công ty thật" else "Uses a raw IP address instead of a real company name")
        }
        if (URL_SHORTENERS.any { host == it || host.endsWith(".$it") }) {
            riskScore += 30
            reasons.add(if (isVi) "Liên kết rút gọn che giấu địa chỉ thật" else "Shortened link hides the true destination")
        }
        if (tld in RISKY_TLDS) {
            riskScore += 30
            reasons.add(if (isVi) "Dùng đuôi tên miền '.$tld' thường gặp ở web lừa đảo" else "Uses a '.$tld' domain commonly used by scam sites")
        }
        BRAND_HOSTS.forEach { (brand, officialDomains) ->
            if (host.contains(brand) || lower.contains("-$brand") || lower.contains("${brand}-")) {
                val isOfficial = officialDomains.any { host == it || host.endsWith(".$it") }
                if (!isOfficial) {
                    riskScore += 42
                    reasons.add(
                        if (isVi) {
                            "Nhắc tên '$brand' nhưng KHÔNG phải trang chính thức ${officialDomains.first()}"
                        } else {
                            "Mentions '$brand' but is NOT an official ${officialDomains.first()} website"
                        }
                    )
                }
            }
        }
        if (host.count { it == '-' } >= 2 || host.count { it == '.' } >= 3) {
            riskScore += 20
            reasons.add(if (isVi) "Địa chỉ web phức tạp có nhiều dấu gạch ngang hoặc tên miền phụ" else "Complex web address with extra dashes or subdomains")
        }
        if (lower.contains("login") || lower.contains("verify") || lower.contains("secure") || lower.contains("update") || lower.contains("track")) {
            if (riskScore > 0) {
                riskScore += 10
            }
        }
        if (lower.contains("-top") || lower.contains(".top/") || lower.contains(".xyz/")) {
            riskScore += 18
            if (reasons.none { it.contains("domain") || it.contains("miền") }) {
                reasons.add(if (isVi) "Chứa mẫu đuôi tên miền đáng ngờ" else "Contains suspicious domain suffix pattern")
            }
        }

        val level = when {
            riskScore >= 40 -> VerdictLevel.RED
            riskScore >= 18 -> VerdictLevel.YELLOW
            else -> VerdictLevel.GREEN
        }

        val reason = when {
            reasons.isNotEmpty() -> reasons.joinToString(" • ")
            isQrCode -> if (isVi) {
                "Mã QR dẫn tới $host — hãy kiểm tra xem bạn có quen trang này không."
            } else {
                "QR code links to $host — check that you recognize this site."
            }
            else -> if (isVi) {
                "Địa chỉ dẫn tới $host — chưa thấy dấu hiệu giả mạo rõ ràng."
            } else {
                "Web address points to $host — no obvious link trick detected."
            }
        }

        return LinkFinding(
            value = rawValue,
            isQrCode = isQrCode,
            riskLevel = level,
            reason = reason
        )
    }

    private val HARD_SCAM_RULE_IDS = setOf(
        "otp_request",
        "remote_access",
        "vishing_safe_account",
        "payment_trick",
        "vishing_call_pressure",
        "family_impersonation",
        "voice_clone_emergency",
        "fake_invoice_renewal",
        "investment_crypto_lure",
        "vietnamese_scam_cues",
        "secrecy"
    )

    private fun findMatchedSafeItems(
        combinedText: String,
        links: List<LinkFinding>,
        trustedSafeItems: List<String>
    ): List<String> {
        if (trustedSafeItems.isEmpty()) return emptyList()
        val lowerText = combinedText.lowercase(Locale.ROOT)
        val textDigits = combinedText.filter { it.isDigit() }
        val hosts = links.map { extractHost(it.value) }.filter { it.isNotBlank() }

        return trustedSafeItems.mapNotNull { raw ->
            val display = raw.trim()
            val normalized = GuardianPinHelper.normalizeSafeItem(display)
                .lowercase(Locale.ROOT)
                .removePrefix("www.")
            if (normalized.isBlank()) return@mapNotNull null

            val itemDigits = display.filter { it.isDigit() }
            val matchesHost = hosts.any { host ->
                host == normalized || host.endsWith(".$normalized")
            }
            val matchesText = normalized.length >= 4 && lowerText.contains(normalized)
            val matchesDigits = itemDigits.length >= 7 && textDigits.contains(itemDigits)
            if (matchesHost || matchesText || matchesDigits) display else null
        }.distinct()
    }

    private fun isLinkTrustedBySafeList(
        link: LinkFinding,
        trustedSafeItems: List<String>
    ): Boolean {
        if (trustedSafeItems.isEmpty()) return false
        val host = extractHost(link.value)
        if (host.isBlank()) return false
        return trustedSafeItems.any { raw ->
            val clean = GuardianPinHelper.normalizeSafeItem(raw)
                .lowercase(Locale.ROOT)
                .removePrefix("www.")
            clean.length >= 3 && (host == clean || host.endsWith(".$clean"))
        }
    }

    fun analyzeOffline(
        extractedText: String,
        qrValues: List<String> = emptyList(),
        region: RegionPreset = RegionPreset.GLOBAL,
        language: VerdictLanguage = VerdictLanguage.AUTO,
        trustedSafeItems: List<String> = emptyList(),
        screenshotCachePath: String? = null,
        fallbackNotice: String? = null,
        aiErrorDetail: String? = null
    ): ScanReport {
        val effectiveLang = language.resolveEffective()
        val isVi = effectiveLang == VerdictLanguage.VI
        val trimmed = extractedText.trim()
        val combinedText = if (qrValues.isNotEmpty()) {
            (trimmed + "\n" + qrValues.joinToString("\n")).trim()
        } else {
            trimmed
        }

        val redaction = PiiRedactor.redact(combinedText)
        val links = extractLinks(trimmed, qrValues, isVi = isVi)
        val matchedSafeItems = findMatchedSafeItems(combinedText, links, trustedSafeItems)

        var score = 0
        val flags = mutableListOf<String>()
        val matchedIds = mutableSetOf<String>()

        RULES.forEach { rule ->
            if (rule.pattern.containsMatchIn(combinedText)) {
                score += rule.weight
                flags.add(rule.localizedFlag(isVi))
                matchedIds.add(rule.id)
            }
        }

        links.forEach { link ->
            when (link.riskLevel) {
                VerdictLevel.RED -> {
                    score += 40
                    flags.add(
                        if (isVi) {
                            "Liên kết đáng ngờ: ${link.reason}"
                        } else {
                            "Suspicious link: ${link.reason}"
                        }
                    )
                }
                VerdictLevel.YELLOW -> {
                    if (!isLinkTrustedBySafeList(link, trustedSafeItems)) {
                        score += 24
                        flags.add(
                            if (isVi) {
                                "Liên kết chưa kiểm chứng: ${link.reason}"
                            } else {
                                "Unverified link: ${link.reason}"
                            }
                        )
                    }
                }
                VerdictLevel.GREEN -> Unit
            }
        }

        if ("urgency_threat" in matchedIds && (links.isNotEmpty() || "payment_trick" in matchedIds || "delivery_lure" in matchedIds)) {
            score += 18
        }

        val hasHardScamSignal = matchedIds.any { it in HARD_SCAM_RULE_IDS } ||
            links.any { it.riskLevel == VerdictLevel.RED }

        var verdict = when {
            score >= 55 -> VerdictLevel.RED
            score >= 22 -> VerdictLevel.YELLOW
            else -> VerdictLevel.GREEN
        }

        if (matchedSafeItems.isNotEmpty()) {
            val joined = matchedSafeItems.joinToString(", ")
            if (!hasHardScamSignal && verdict == VerdictLevel.YELLOW) {
                verdict = VerdictLevel.GREEN
            }
            val safeNote = if (hasHardScamSignal) {
                if (isVi) {
                    "Có tên trong Danh sách Tin cậy ($joined), NHƯNG vẫn phát hiện dấu hiệu lừa đảo nguy hiểm — tuyệt đối không tin ngay!"
                } else {
                    "Mentions your Safe List ($joined), yet dangerous scam warning signs were STILL spotted — do not trust blindly!"
                }
            } else {
                if (isVi) {
                    "Khớp Danh sách Tin cậy của bạn: $joined"
                } else {
                    "Matches your Safe List: $joined"
                }
            }
            flags.add(0, safeNote)
        }

        val scamType = localizedScamType(
            matchedIds = matchedIds,
            verdict = verdict,
            matchedSafe = matchedSafeItems.isNotEmpty() && !hasHardScamSignal,
            isVi = isVi
        )

        val (headline, summary, nextSteps) = if (isVi) {
            when (verdict) {
                VerdictLevel.RED -> Triple(
                    "Có dấu hiệu lừa đảo — Dừng lại",
                    "Tin nhắn này mang nhiều dấu hiệu của $scamType. Không bấm liên kết, không gọi lại và không chuyển tiền hay gửi mã OTP.",
                    listOf(
                        "KHÔNG bấm vào liên kết hoặc quét mã QR.",
                        "KHÔNG gửi tiền, thẻ cào hoặc mã xác nhận OTP.",
                        "Hãy tự mở ứng dụng ngân hàng chính thức hoặc gọi số trên thẻ để kiểm tra.",
                        "Gửi kết quả này cho người thân tin cậy qua WhatsApp hoặc tin nhắn SMS để hỏi ý kiến."
                    )
                )
                VerdictLevel.YELLOW -> Triple(
                    "Cần hết sức cẩn thận",
                    "Phát hiện một vài dấu hiệu bất thường ($scamType). Hãy xác minh lại qua kênh chính thức trước khi làm theo.",
                    listOf(
                        "Chậm lại — ngân hàng và đơn vị giao hàng thật không ép bạn hành động gấp.",
                        "Tự kiểm tra qua số điện thoại hoặc ứng dụng chính thức.",
                        "Nhờ người thân xem giúp trước khi trả lời tin nhắn."
                    )
                )
                VerdictLevel.GREEN -> Triple(
                    "Chưa thấy dấu hiệu lừa đảo rõ ràng",
                    "Kiểm tra nhanh trên máy chưa phát hiện chiêu trò phổ biến, nhưng không công cụ nào bảo đảm an toàn 100%.",
                    listOf(
                        "Vẫn cần cẩn trọng với các yêu cầu tiền bạc hoặc thông tin cá nhân bất ngờ.",
                        "Không bao giờ chia sẻ mật khẩu, mã PIN hoặc mã OTP.",
                        "Nếu thấy nghi ngờ, hãy gửi cho người thân kiểm tra giúp."
                    )
                )
            }
        } else {
            when (verdict) {
                VerdictLevel.RED -> Triple(
                    "Likely a Scam — Stop",
                    "This message shows strong warning signs of a $scamType. Do not reply, click any links, or share codes.",
                    listOf(
                        "Do NOT tap any link or scan the QR code.",
                        "Do NOT send money, gift cards, or one-time codes (OTP).",
                        "If worried about a bank or parcel, open the official app yourself or call the number on the back of your card.",
                        "Send this result to a trusted family member to double-check."
                    )
                )
                VerdictLevel.YELLOW -> Triple(
                    "Be Very Careful",
                    "We spotted unusual signs in this message that match some scams. Verify it using an official channel before acting.",
                    listOf(
                        "Pause — real banks and couriers do not pressure you to rush.",
                        "Check independently by typing the official website or calling a known number.",
                        "Ask a trusted family member for a second opinion before replying."
                    )
                )
                VerdictLevel.GREEN -> Triple(
                    "No Obvious Scam Signs Found",
                    "Our instant check did not spot common scam tricks, but no automated check is 100% guarantee.",
                    listOf(
                        "Still be careful with unexpected requests for money or personal details.",
                        "Never share passwords, PINs, or one-time verification codes.",
                        "If something feels off, double-check with a trusted family member."
                    )
                )
            }
        }

        val dedupedFlags = if (flags.isNotEmpty()) {
            flags.distinct().take(6)
        } else if (isVi) {
            listOf("Quy tắc kiểm tra trên máy chưa thấy dấu hiệu đe dọa gấp, yêu cầu OTP hay liên kết đáng ngờ.")
        } else {
            listOf("No obvious urgency threats, OTP requests, or suspicious links were spotted by offline rules.")
        }

        return ScanReport(
            verdict = verdict,
            headline = headline,
            summary = summary,
            scamType = scamType,
            redFlags = dedupedFlags,
            nextSteps = nextSteps,
            links = links,
            extractedText = trimmed,
            redactedText = redaction.redactedText,
            piiMaskedCount = redaction.maskedCount,
            source = AnalysisSource.OFFLINE_RULES,
            fallbackNotice = fallbackNotice,
            aiErrorDetail = aiErrorDetail,
            screenshotCachePath = screenshotCachePath,
            regionCode = region.code
        )
    }

    private fun localizedScamType(
        matchedIds: Set<String>,
        verdict: VerdictLevel,
        matchedSafe: Boolean,
        isVi: Boolean
    ): String {
        if (isVi) {
            return when {
                "remote_access" in matchedIds -> "Lừa đảo chiếm quyền điện thoại từ xa"
                "vishing_safe_account" in matchedIds -> "Lừa đảo gọi điện chuyển tiền xác minh"
                "voice_clone_emergency" in matchedIds -> "Lừa đảo giả giọng người thân gặp nạn"
                "otp_request" in matchedIds -> "Chiếm đoạt tài khoản / Lừa lấy mã OTP"
                "fake_invoice_renewal" in matchedIds -> "Hóa đơn gia hạn giả / Lừa gọi hủy gói"
                "investment_crypto_lure" in matchedIds -> "Lừa đảo đầu tư / Tiền ảo lợi nhuận cao"
                "marketplace_buyer" in matchedIds -> "Lừa đảo mua bán hàng trên mạng"
                "delivery_lure" in matchedIds -> "Lừa đảo đơn hàng / Thu phí giao lại"
                "family_impersonation" in matchedIds -> "Giả mạo người thân đổi số mới"
                "prize_job_lure" in matchedIds -> "Lừa trúng thưởng / Việc nhẹ lương cao"
                "vietnamese_scam_cues" in matchedIds -> "Lừa đảo mạo danh cơ quan / Ngân hàng"
                "bank_gov_impersonation" in matchedIds -> "Mạo danh ngân hàng hoặc cơ quan chức năng"
                verdict == VerdictLevel.RED -> "Tin nhắn nghi lừa đảo / Giả mạo"
                verdict == VerdictLevel.YELLOW -> "Tin nhắn cần thận trọng"
                matchedSafe -> "Khớp Danh sách Tin cậy"
                else -> "Chưa thấy mẫu lừa đảo quen thuộc"
            }
        }
        return when {
            "remote_access" in matchedIds -> "Remote Control Phone Scam"
            "vishing_safe_account" in matchedIds -> "Safe-Account Phone Transfer Scam"
            "voice_clone_emergency" in matchedIds -> "Emergency / Voice-Clone Family Scam"
            "otp_request" in matchedIds -> "Account Takeover / OTP Scam"
            "fake_invoice_renewal" in matchedIds -> "Fake Renewal / Refund Invoice Scam"
            "investment_crypto_lure" in matchedIds -> "Crypto / Guaranteed-Profit Investment Scam"
            "marketplace_buyer" in matchedIds -> "Marketplace Buyer / Payment Scam"
            "delivery_lure" in matchedIds -> "Fake Parcel / Delivery Fee Scam"
            "family_impersonation" in matchedIds -> "Family Impersonation Scam"
            "prize_job_lure" in matchedIds -> "Prize / Easy-Money Job Scam"
            "vietnamese_scam_cues" in matchedIds -> "Local Impersonation / Phishing Scam"
            "bank_gov_impersonation" in matchedIds -> "Bank or Government Impersonation"
            verdict == VerdictLevel.RED -> "Likely Phishing Attempt"
            verdict == VerdictLevel.YELLOW -> "Suspicious Message"
            matchedSafe -> "Matches Your Safe List"
            else -> "No Known Scam Pattern"
        }
    }

    /**
     * Builds a ready-to-copy prompt wrapping locally extracted OCR text (PII redacted)
     * so users can manually paste it into any assistant if cloud AI is unreachable.
     */
    fun buildManualPrompt(
        report: ScanReport,
        region: RegionPreset,
        language: VerdictLanguage = VerdictLanguage.AUTO
    ): String {
        val isVi = language.resolveEffective() == VerdictLanguage.VI
        val textToShare = report.redactedText.ifBlank { report.extractedText }
        val linkBlock = if (report.links.isNotEmpty()) {
            val header = if (isVi) "\n\nLiên kết / mã QR phát hiện:\n" else "\n\nLinks/QR codes spotted:\n"
            header + report.links.joinToString("\n") { link ->
                val dest = link.resolvedUrl?.let { " -> $it" }.orEmpty()
                "- ${link.value}$dest (${link.reason})"
            }
        } else {
            ""
        }
        return if (isVi) {
            """
Hãy giúp kiểm tra xem tin nhắn này có phải lừa đảo hay giả mạo không. Vui lòng trả lời bằng tiếng Việt thật đơn giản cho người lớn tuổi với mức Đỏ / Vàng / Xanh, nêu rõ các dấu hiệu đáng ngờ và các bước an toàn tiếp theo.

Ngữ cảnh khu vực: ${region.displayName} (${region.contextHint})

Nội dung tin nhắn (đã che các số nhạy cảm):
\"\"\"
$textToShare
\"\"\"$linkBlock
""".trim()
        } else {
            """
Please check if this message is a scam or phishing attempt. Give a simple Red / Yellow / Green verdict, explain the warning signs in plain language for a senior, and list safe next steps.

Region context: ${region.displayName} (${region.contextHint})

Message text (sensitive numbers hidden):
\"\"\"
$textToShare
\"\"\"$linkBlock
""".trim()
        }
    }

    fun applyUnshortenedLinks(
        report: ScanReport,
        resolutions: Map<String, UrlResolutionResult>,
        trustedSafeItems: List<String> = emptyList(),
        isVi: Boolean = false
    ): ScanReport {
        if (resolutions.isEmpty() || report.links.isEmpty()) return report

        var changed = false
        val extraFlags = mutableListOf<String>()
        var worstDestinationRisk: VerdictLevel? = null

        val updatedLinks = report.links.map { link ->
            val res = resolutions[link.value.trim()] ?: return@map link
            changed = true
            val inspectedDest = inspectSingleValue(res.finalUrl, isQrCode = link.isQrCode, isVi = isVi)
            val destHost = extractHost(res.finalUrl)
            val destTrusted = inspectedDest.riskLevel != VerdictLevel.RED &&
                isLinkTrustedBySafeList(inspectedDest, trustedSafeItems)

            val finalDestRisk = if (destTrusted) VerdictLevel.GREEN else inspectedDest.riskLevel
            val finalDestReason = if (destTrusted) {
                if (isVi) {
                    "Điểm đến thực sự ($destHost) khớp Danh sách Tin cậy của bạn."
                } else {
                    "Revealed destination ($destHost) matches your Trusted Safe List."
                }
            } else {
                inspectedDest.reason
            }

            when (finalDestRisk) {
                VerdictLevel.RED -> {
                    worstDestinationRisk = VerdictLevel.RED
                    extraFlags.add(
                        if (isVi) {
                            "Liên kết rút gọn dẫn tới trang web nguy hiểm ($destHost): $finalDestReason"
                        } else {
                            "Shortened link hides a high-risk website ($destHost): $finalDestReason"
                        }
                    )
                }
                VerdictLevel.YELLOW -> {
                    if (worstDestinationRisk != VerdictLevel.RED) {
                        worstDestinationRisk = VerdictLevel.YELLOW
                    }
                    extraFlags.add(
                        if (isVi) {
                            "Đã mở rộng liên kết rút gọn — điểm đến thực sự là $destHost ($finalDestReason)"
                        } else {
                            "Shortened link traced — real destination is $destHost ($finalDestReason)"
                        }
                    )
                }
                VerdictLevel.GREEN -> Unit
            }

            link.copy(
                resolvedUrl = res.finalUrl,
                resolvedRiskLevel = finalDestRisk,
                resolvedReason = finalDestReason
            )
        }

        if (!changed) return report

        val escalatedVerdict = when {
            worstDestinationRisk == VerdictLevel.RED -> VerdictLevel.RED
            worstDestinationRisk == VerdictLevel.YELLOW && report.verdict == VerdictLevel.GREEN -> VerdictLevel.YELLOW
            else -> report.verdict
        }

        val escalatedHeadline = when {
            escalatedVerdict == report.verdict -> report.headline
            escalatedVerdict == VerdictLevel.RED -> if (isVi) {
                "Nguy cơ Lừa đảo Cao — Link ẩn"
            } else {
                "Likely a Scam — Hidden Link"
            }
            else -> if (isVi) {
                "Hãy Rất Cẩn Thận — Kiểm Tra Link"
            } else {
                "Be Very Careful — Check Link"
            }
        }

        return report.copy(
            verdict = escalatedVerdict,
            headline = escalatedHeadline,
            redFlags = (extraFlags + report.redFlags).distinct(),
            links = updatedLinks
        )
    }
}
