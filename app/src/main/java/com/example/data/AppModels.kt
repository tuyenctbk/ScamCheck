package com.example.data

enum class VerdictLevel(val storageValue: String) {
    RED("RED"),
    YELLOW("YELLOW"),
    GREEN("GREEN");

    companion object {
        fun fromStorage(value: String?): VerdictLevel = when (value?.uppercase()) {
            "RED", "HIGH", "SCAM", "DANGEROUS" -> RED
            "YELLOW", "CAUTION", "SUSPICIOUS", "MEDIUM" -> YELLOW
            else -> GREEN
        }
    }
}

enum class EngineMode(val storageValue: String, val label: String) {
    AUTO("AUTO", "Auto (Recommended)"),
    PRIVACY_TEXT_ONLY("PRIVACY_TEXT_ONLY", "Privacy Mode"),
    OFFLINE_ONLY("OFFLINE_ONLY", "Offline Only");

    companion object {
        fun fromStorage(value: String?): EngineMode =
            entries.firstOrNull { it.storageValue == value } ?: AUTO
    }
}

enum class AnalysisSource(val label: String, val labelVi: String) {
    CLOUD_VISION_PRIMARY("Cloud AI Vision", "AI Thị giác (Đám mây)"),
    CLOUD_VISION_BACKUP("Backup Cloud AI Vision", "AI Thị giác dự phòng"),
    CLOUD_TEXT_REDACTED("Cloud AI (Redacted Text)", "AI (Chữ đã che số)"),
    CLOUD_TEXT_BACKUP("Backup Cloud AI (Text)", "AI dự phòng (Chữ)"),
    OFFLINE_RULES("On-Device Instant Scan", "Quét nhanh trên máy");

    fun localizedLabel(isVi: Boolean): String = if (isVi) labelVi else label

    fun labelRes(): Int = when (this) {
        CLOUD_VISION_PRIMARY -> com.example.R.string.source_cloud_vision_primary
        CLOUD_VISION_BACKUP -> com.example.R.string.source_cloud_vision_backup
        CLOUD_TEXT_REDACTED -> com.example.R.string.source_cloud_text_redacted
        CLOUD_TEXT_BACKUP -> com.example.R.string.source_cloud_text_backup
        OFFLINE_RULES -> com.example.R.string.source_offline_rules
    }
}

enum class RegionPreset(val code: String, val displayName: String, val contextHint: String) {
    GLOBAL("GLOBAL", "Global / International", "Common SMS, WhatsApp, email, courier, bank, and marketplace scams worldwide."),
    US("US", "United States", "USPS/UPS/FedEx fee texts, IRS/Social Security threats, Zelle/Venmo/CashApp scams, Chase/Wells Fargo/Bank of America alerts, Medicare scams."),
    UK("UK", "United Kingdom", "Royal Mail/Evri/DPD parcel scams, HMRC tax threats, NHS texts, 'Hi Mum' WhatsApp scams, Faster Payments fraud."),
    VN("VN", "Vietnam", "Fake VCB/Techcombank/BIDV/MB/ACB alerts, MoMo/ZaloPay scams, VNPost/GHN/GHTK delivery fees, fake police/VNeID calls, job task scams."),
    SG("SG", "Singapore", "SingPost/DHL delivery scams, DBS/OCBC/UOB alerts, Gov.sg impersonation, PayNow fake screenshots, job commission scams."),
    AU("AU", "Australia", "AusPost/Toll parcel texts, myGov/ATO/Linkt toll scams, CommBank/Westpac/ANZ impersonation, PayID marketplace buyer scams."),
    IN("IN", "India", "UPI/PhonePe/GPay collect scams, India Post/KYC expiry SMS, electricity bill disconnection threats, SBI/HDFC/ICICI impersonation.");

    companion object {
        fun fromCode(code: String?): RegionPreset =
            entries.firstOrNull { it.code == code } ?: GLOBAL
    }
}

data class LinkFinding(
    val value: String,
    val isQrCode: Boolean = false,
    val riskLevel: VerdictLevel = VerdictLevel.GREEN,
    val reason: String,
    val resolvedUrl: String? = null,
    val resolvedRiskLevel: VerdictLevel? = null,
    val resolvedReason: String? = null
)

data class RedactionResult(
    val redactedText: String,
    val maskedCount: Int
)

data class ScanReport(
    val id: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis(),
    val verdict: VerdictLevel,
    val headline: String,
    val summary: String,
    val scamType: String,
    val redFlags: List<String>,
    val nextSteps: List<String>,
    val links: List<LinkFinding>,
    val extractedText: String,
    val redactedText: String,
    val piiMaskedCount: Int,
    val source: AnalysisSource,
    val fallbackNotice: String? = null,
    val aiErrorDetail: String? = null,
    val screenshotCachePath: String? = null,
    val isReported: Boolean = false,
    val regionCode: String = RegionPreset.GLOBAL.code
)

enum class VerdictLanguage(
    val code: String,
    val displayName: String,
    val languageTag: String
) {
    AUTO("AUTO", "Auto (Phone)", ""),
    EN("EN", "English", "en-US"),
    VI("VI", "Tiếng Việt", "vi-VN"),
    ES("ES", "Español", "es-ES"),
    FR("FR", "Français", "fr-FR"),
    DE("DE", "Deutsch", "de-DE"),
    IT("IT", "Italiano", "it-IT"),
    PT("PT", "Português", "pt-BR"),
    NL("NL", "Nederlands", "nl-NL"),
    PL("PL", "Polski", "pl-PL"),
    TR("TR", "Türkçe", "tr-TR"),
    RU("RU", "Русский", "ru-RU"),
    UK("UK", "Українська", "uk-UA"),
    AR("AR", "العربية", "ar-SA"),
    HI("HI", "हिन्दी", "hi-IN"),
    ID("ID", "Bahasa Indonesia", "id-ID"),
    TH("TH", "ไทย", "th-TH"),
    FIL("FIL", "Filipino", "fil-PH"),
    JA("JA", "日本語", "ja-JP"),
    KO("KO", "한국어", "ko-KR"),
    ZH("ZH", "中文 (简体)", "zh-CN");

    fun resolveEffective(deviceLocale: java.util.Locale = java.util.Locale.getDefault()): VerdictLanguage {
        if (this != AUTO) return this
        val lang = deviceLocale.language.lowercase(java.util.Locale.ROOT)
        return when (lang) {
            "vi" -> VI
            "es" -> ES
            "fr" -> FR
            "de" -> DE
            "it" -> IT
            "pt" -> PT
            "nl" -> NL
            "pl" -> PL
            "tr" -> TR
            "ru" -> RU
            "uk" -> UK
            "ar" -> AR
            "hi" -> HI
            "id", "in" -> ID
            "th" -> TH
            "fil", "tl" -> FIL
            "ja" -> JA
            "ko" -> KO
            "zh" -> ZH
            else -> EN
        }
    }

    fun toUiLocale(deviceLocale: java.util.Locale = java.util.Locale.getDefault()): java.util.Locale {
        return when (resolveEffective(deviceLocale)) {
            EN -> java.util.Locale.ENGLISH
            VI -> java.util.Locale.forLanguageTag("vi")
            ES -> java.util.Locale.forLanguageTag("es")
            FR -> java.util.Locale.FRENCH
            DE -> java.util.Locale.GERMAN
            IT -> java.util.Locale.ITALIAN
            PT -> java.util.Locale.forLanguageTag("pt-BR")
            NL -> java.util.Locale.forLanguageTag("nl")
            PL -> java.util.Locale.forLanguageTag("pl")
            TR -> java.util.Locale.forLanguageTag("tr")
            RU -> java.util.Locale.forLanguageTag("ru")
            UK -> java.util.Locale.forLanguageTag("uk")
            AR -> java.util.Locale.forLanguageTag("ar")
            HI -> java.util.Locale.forLanguageTag("hi")
            ID -> java.util.Locale.forLanguageTag("id")
            TH -> java.util.Locale.forLanguageTag("th")
            FIL -> java.util.Locale.forLanguageTag("tl")
            JA -> java.util.Locale.JAPANESE
            KO -> java.util.Locale.KOREAN
            ZH -> java.util.Locale.SIMPLIFIED_CHINESE
            AUTO -> java.util.Locale.ENGLISH
        }
    }

    fun effectiveTag(deviceLocale: java.util.Locale = java.util.Locale.getDefault()): String {
        val effective = resolveEffective(deviceLocale)
        return effective.languageTag.ifBlank { deviceLocale.toLanguageTag() }
    }

    companion object {
        fun fromCode(code: String?): VerdictLanguage =
            entries.firstOrNull { it.code == code } ?: AUTO
    }
}

data class UserPreferences(
    val familyName: String = "",
    val familyPhone: String = "",
    val backupFamilyName: String = "",
    val backupFamilyPhone: String = "",
    val engineMode: EngineMode = EngineMode.AUTO,
    val redactPiiBeforeCloud: Boolean = true,
    val region: RegionPreset = RegionPreset.GLOBAL,
    val verdictLanguage: VerdictLanguage = VerdictLanguage.AUTO,
    val slowSpeech: Boolean = true,
    val autoReadWarnings: Boolean = true,
    val seniorComfortMode: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val guardianPinHash: String = "",
    val trustedSafeItems: List<String> = emptyList()
) {
    val hasBackupFamilyContact: Boolean
        get() = backupFamilyName.isNotBlank() || backupFamilyPhone.isNotBlank()

    val hasGuardianPin: Boolean
        get() = guardianPinHash.isNotBlank()
}

data class SampleScam(
    val id: String,
    val title: String,
    val subtitle: String,
    val text: String
)

object SampleScamCatalog {
    fun forContext(region: RegionPreset, language: VerdictLanguage): List<SampleScam> {
        val isVi = language.resolveEffective() == VerdictLanguage.VI
        if (isVi) {
            return listOf(
                SampleScam(
                    id = "courier",
                    title = "Tin nhắn giao hàng giả",
                    subtitle = "Thu phí 15.000đ + link .top",
                    text = "GHN THÔNG BÁO: Đơn hàng của bạn bị giữ tại kho do thiếu địa chỉ. " +
                        "Vui lòng cập nhật trong 12 giờ và thanh toán phí giao lại 15.000đ tại: https://bit.ly/ghn-xac-nhan-top"
                ),
                SampleScam(
                    id = "bank",
                    title = "Cảnh báo khóa tài khoản",
                    subtitle = "Giả Vietcombank đòi mã OTP",
                    text = "KHẨN CẤP Vietcombank: Phát hiện đăng nhập lạ. Tài khoản sẽ bị khóa sau 30 phút nếu không " +
                        "cập nhật sinh trắc học và gửi mã OTP 6 số tại http://vcb-verify-secure.top/login"
                ),
                SampleScam(
                    id = "buyer",
                    title = "Giả Công an / VNeID",
                    subtitle = "Dọa chuyển tiền xác minh",
                    text = "Người gọi tự xưng công an điều tra VNeID yêu cầu gọi video xác minh, không được cúp máy, " +
                        "không nói cho người thân và chuyển tiền sang tài khoản an toàn để kiểm tra."
                )
            )
        }

        return when (region) {
            RegionPreset.UK -> listOf(
                SampleScam(
                    id = "courier",
                    title = "Royal Mail Fee SMS",
                    subtitle = "Fake parcel redelivery link",
                    text = "Royal Mail: Your parcel has an unpaid £1.99 shipping fee and will be returned today. " +
                        "Pay immediately to reschedule: https://bit.ly/royal-mail-fee-top"
                ),
                SampleScam(
                    id = "bank",
                    title = "Urgent Bank OTP",
                    subtitle = "Account frozen scare",
                    text = "URGENT ALERT: Suspicious login detected on your UK bank account. Your card will be locked in 30 minutes. " +
                        "Reply with your 6-digit OTP code or verify at http://secure-ukbank-verify.top/login"
                ),
                SampleScam(
                    id = "buyer",
                    title = "Hi Mum WhatsApp",
                    subtitle = "New number emergency trick",
                    text = "Hi Mum, I dropped my phone and this is my new number. Can you pay an urgent £450 bill for me right away? Don't call my old number."
                )
            )

            RegionPreset.AU -> listOf(
                SampleScam(
                    id = "courier",
                    title = "AusPost / Toll Fee",
                    subtitle = "Fake parcel & toll link",
                    text = "AusPost Notice: Your parcel could not be delivered due to an incomplete address. " +
                        "Update details within 12 hours: https://bit.ly/auspost-track-top"
                ),
                SampleScam(
                    id = "bank",
                    title = "Urgent Bank OTP",
                    subtitle = "Account suspended alert",
                    text = "URGENT ALERT: Suspicious login detected on your CommBank account. Your account will be suspended in 30 minutes. " +
                        "Reply with the 6-digit OTP code or verify at http://secure-bank-verify.top/login"
                ),
                SampleScam(
                    id = "buyer",
                    title = "PayID Marketplace",
                    subtitle = "Fake business upgrade fee",
                    text = "Hi, I want to buy your sofa! I sent payment via PayID — check your email spam folder and send $150 to upgrade your account to business to release the funds."
                )
            )

            RegionPreset.SG -> listOf(
                SampleScam(
                    id = "courier",
                    title = "SingPost Parcel Fee",
                    subtitle = "Fake redelivery link",
                    text = "SingPost Alert: Your parcel is held at warehouse due to incomplete address. " +
                        "Pay $1.99 redelivery fee within 12 hours at https://bit.ly/singpost-fee-top"
                ),
                SampleScam(
                    id = "bank",
                    title = "DBS / OCBC OTP Scare",
                    subtitle = "Account locked alert",
                    text = "URGENT: Unauthorized login detected on your DBS account. Verify within 30 minutes with your OTP code at http://dbs-secure-check.top/login"
                ),
                SampleScam(
                    id = "buyer",
                    title = "Fake Police / Safe Acct",
                    subtitle = "Caller asks to transfer funds",
                    text = "Caller claimed to be police and asked me to stay on the line, tell no one, and transfer money to a verification safe account."
                )
            )

            RegionPreset.IN -> listOf(
                SampleScam(
                    id = "courier",
                    title = "India Post / KYC SMS",
                    subtitle = "Fake address update link",
                    text = "India Post: Your parcel could not be delivered due to incomplete address. Update within 12 hours at https://bit.ly/indiapost-kyc-top"
                ),
                SampleScam(
                    id = "bank",
                    title = "Bank KYC / OTP Alert",
                    subtitle = "Account blocked scare",
                    text = "URGENT: Your SBI/HDFC KYC is expiring today and electricity will be disconnected today. Share 6-digit OTP code or verify at http://kyc-update-bank.top/login"
                ),
                SampleScam(
                    id = "buyer",
                    title = "UPI Marketplace Buyer",
                    subtitle = "Fake QR / collect request",
                    text = "Hi, I am buying your item now. Scan this UPI QR code and enter your PIN to receive the payment immediately."
                )
            )

            else -> SampleScams
        }
    }
}

val SampleScams = listOf(
    SampleScam(
        id = "courier",
        title = "Delivery Fee SMS",
        subtitle = "Fake parcel hold link",
        text = "USPS Notice: Your package could not be delivered due to an incomplete address. " +
            "Update your address within 12 hours or it will be returned to sender. " +
            "Pay small \$1.99 redelivery fee here: https://bit.ly/3x-usps-track-top"
    ),
    SampleScam(
        id = "bank",
        title = "Urgent Bank OTP",
        subtitle = "Account locked scare",
        text = "URGENT ALERT: Suspicious login detected on your bank account from a new device. " +
            "Your account will be permanently suspended in 30 minutes. Reply with the 6-digit OTP code " +
            "or verify immediately at http://secure-bank-verify.top/login?id=49102"
    ),
    SampleScam(
        id = "buyer",
        title = "Marketplace Buyer",
        subtitle = "Overpayment + courier trick",
        text = "Hi, I want to buy your sofa right away for asking price! I am traveling so my cousin's " +
            "FedEx courier will pick it up. I already sent payment via PayID/Zelle — check your email spam " +
            "folder and send \$150 insurance fee to the courier to release the funds."
    )
)
