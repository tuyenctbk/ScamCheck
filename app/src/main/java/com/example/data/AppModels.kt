package com.example.data

enum class VerdictLevel(val storageValue: String) {
    RED("RED"),
    YELLOW("YELLOW"),
    GREEN("GREEN");

    fun labelRes(): Int = when (this) {
        RED -> com.example.R.string.verdict_short_red
        YELLOW -> com.example.R.string.verdict_short_yellow
        GREEN -> com.example.R.string.verdict_short_green
    }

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

    fun displayNameRes(): Int = when (this) {
        GLOBAL -> com.example.R.string.region_global
        US -> com.example.R.string.region_us
        UK -> com.example.R.string.region_uk
        VN -> com.example.R.string.region_vn
        SG -> com.example.R.string.region_sg
        AU -> com.example.R.string.region_au
        IN -> com.example.R.string.region_in
    }

    fun contextHintRes(): Int = when (this) {
        GLOBAL -> com.example.R.string.region_hint_global
        US -> com.example.R.string.region_hint_us
        UK -> com.example.R.string.region_hint_uk
        VN -> com.example.R.string.region_hint_vn
        SG -> com.example.R.string.region_hint_sg
        AU -> com.example.R.string.region_hint_au
        IN -> com.example.R.string.region_hint_in
    }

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
            FIL -> java.util.Locale.forLanguageTag("fil")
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
