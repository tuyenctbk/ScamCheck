package com.example.data

enum class HotlineCategory {
    EMERGENCY,
    FRAUD_REPORT,
    BANK
}

data class SafeHotlineEntry(
    val id: String,
    val titleEn: String,
    val titleVi: String,
    val number: String? = null,
    val url: String? = null,
    val noteEn: String,
    val noteVi: String,
    val category: HotlineCategory
) {
    fun title(isVi: Boolean): String = if (isVi) titleVi else titleEn
    fun note(isVi: Boolean): String = if (isVi) noteVi else noteEn
}

/**
 * Curated, verified official fraud reporting and bank safety contacts by region.
 * Never includes unverified third-party "recovery" services.
 */
object SafeHotlinesRepository {

    val supportedRegions: List<RegionPreset> = listOf(
        RegionPreset.VN,
        RegionPreset.US,
        RegionPreset.UK,
        RegionPreset.SG,
        RegionPreset.AU,
        RegionPreset.IN
    )

    fun defaultRegionForSheet(selected: RegionPreset, isVi: Boolean): RegionPreset {
        return when {
            selected != RegionPreset.GLOBAL -> selected
            isVi -> RegionPreset.VN
            else -> RegionPreset.US
        }
    }

    fun hotlinesFor(region: RegionPreset): List<SafeHotlineEntry> = when (region) {
        RegionPreset.VN -> listOf(
            SafeHotlineEntry(
                id = "vn_police",
                titleEn = "Police Emergency",
                titleVi = "Công an khẩn cấp",
                number = "113",
                noteEn = "Free 24/7 emergency police line in Vietnam.",
                noteVi = "Đường dây nóng công an miễn phí 24/7.",
                category = HotlineCategory.EMERGENCY
            ),
            SafeHotlineEntry(
                id = "vn_156",
                titleEn = "National Anti-Fraud Switchboard",
                titleVi = "Tổng đài chống lừa đảo & tin rác",
                number = "156",
                noteEn = "Free call to report scam calls/SMS, or text LD [number] [content] to 5656.",
                noteVi = "Gọi miễn phí báo cuộc gọi/SMS lừa đảo, hoặc nhắn LD [số] [nội dung] gửi 5656.",
                category = HotlineCategory.FRAUD_REPORT
            ),
            SafeHotlineEntry(
                id = "vn_vcb",
                titleEn = "Vietcombank 24/7",
                titleVi = "Vietcombank 24/7",
                number = "1900 54 54 13",
                noteEn = "Official card & Digibank lock line (SMS: VCB KHOA DIGIBANK to 6167).",
                noteVi = "Khóa thẻ & Digibank chính thức (SMS: VCB KHOA DIGIBANK gửi 6167).",
                category = HotlineCategory.BANK
            ),
            SafeHotlineEntry(
                id = "vn_tcb",
                titleEn = "Techcombank 24/7",
                titleVi = "Techcombank 24/7",
                number = "1800 588 822",
                noteEn = "Toll-free domestic hotline for fraud or account freezing.",
                noteVi = "Tổng đài trong nước miễn phí khóa thẻ, báo lừa đảo.",
                category = HotlineCategory.BANK
            ),
            SafeHotlineEntry(
                id = "vn_bidv",
                titleEn = "BIDV 24/7",
                titleVi = "BIDV 24/7",
                number = "1900 9247",
                noteEn = "Official BIDV customer service & urgent card lock line.",
                noteVi = "Tổng đài chính thức hỗ trợ khóa thẻ khẩn cấp BIDV.",
                category = HotlineCategory.BANK
            ),
            SafeHotlineEntry(
                id = "vn_acb",
                titleEn = "ACB 24/7",
                titleVi = "ACB 24/7",
                number = "1900 54 54 15",
                noteEn = "Official Asia Commercial Bank support & fraud line.",
                noteVi = "Tổng đài chính thức hỗ trợ bảo mật ACB.",
                category = HotlineCategory.BANK
            ),
            SafeHotlineEntry(
                id = "vn_mb",
                titleEn = "MB Bank 24/7",
                titleVi = "MB Bank 24/7",
                number = "1900 545426",
                noteEn = "Official Military Bank fraud & account protection line.",
                noteVi = "Tổng đài chính thức báo giao dịch bất thường MB Bank.",
                category = HotlineCategory.BANK
            )
        )

        RegionPreset.US -> listOf(
            SafeHotlineEntry(
                id = "us_ftc",
                titleEn = "FTC Scam & Fraud Helpline",
                titleVi = "Đường dây báo lừa đảo FTC (Mỹ)",
                number = "1-877-382-4357",
                noteEn = "Official Federal Trade Commission hotline (1-877-FTC-HELP).",
                noteVi = "Đường dây chính thức của Ủy ban Thương mại Liên bang Mỹ.",
                category = HotlineCategory.FRAUD_REPORT
            ),
            SafeHotlineEntry(
                id = "us_ftc_web",
                titleEn = "ReportFraud.ftc.gov",
                titleVi = "Cổng báo cáo ReportFraud.ftc.gov",
                url = "https://reportfraud.ftc.gov",
                noteEn = "File an official scam report online with the U.S. government.",
                noteVi = "Gửi báo cáo lừa đảo trực tuyến chính thức tới chính phủ Mỹ.",
                category = HotlineCategory.FRAUD_REPORT
            )
        )

        RegionPreset.UK -> listOf(
            SafeHotlineEntry(
                id = "uk_159",
                titleEn = "159 Bank Fraud Line",
                titleVi = "Đường dây ngân hàng an toàn 159 (Anh)",
                number = "159",
                noteEn = "Connects directly and safely to participating UK banks.",
                noteVi = "Kết nối trực tiếp, an toàn tới các ngân hàng tham gia tại Anh.",
                category = HotlineCategory.BANK
            ),
            SafeHotlineEntry(
                id = "uk_action_fraud",
                titleEn = "Action Fraud / Report Fraud",
                titleVi = "Trung tâm báo cáo gian lận Action Fraud",
                number = "0300 123 2040",
                noteEn = "UK national fraud and cybercrime reporting centre.",
                noteVi = "Trung tâm báo cáo lừa đảo & tội phạm mạng quốc gia Anh.",
                category = HotlineCategory.FRAUD_REPORT
            ),
            SafeHotlineEntry(
                id = "uk_report_web",
                titleEn = "ReportFraud.police.uk",
                titleVi = "Cổng báo cáo cảnh sát Anh",
                url = "https://reportfraud.police.uk",
                noteEn = "Official UK police online fraud reporting website.",
                noteVi = "Trang web báo cáo gian lận trực tuyến chính thức của cảnh sát Anh.",
                category = HotlineCategory.FRAUD_REPORT
            )
        )

        RegionPreset.SG -> listOf(
            SafeHotlineEntry(
                id = "sg_1799",
                titleEn = "ScamShield Helpline",
                titleVi = "Đường dây chống lừa đảo ScamShield",
                number = "1799",
                noteEn = "24/7 Singapore Police Force & NCPC anti-scam helpline.",
                noteVi = "Đường dây nóng 24/7 của Cảnh sát Singapore & NCPC.",
                category = HotlineCategory.FRAUD_REPORT
            ),
            SafeHotlineEntry(
                id = "sg_web",
                titleEn = "ScamShield.gov.sg",
                titleVi = "Cổng chính thức ScamShield.gov.sg",
                url = "https://www.scamshield.gov.sg",
                noteEn = "Check and report suspected scams officially in Singapore.",
                noteVi = "Kiểm tra và báo cáo lừa đảo chính thức tại Singapore.",
                category = HotlineCategory.FRAUD_REPORT
            )
        )

        RegionPreset.AU -> listOf(
            SafeHotlineEntry(
                id = "au_cyber",
                titleEn = "Australian Cyber Security Hotline",
                titleVi = "Đường dây an ninh mạng Úc",
                number = "1300 292 371",
                noteEn = "Official hotline for cybercrime & identity theft (ReportCyber).",
                noteVi = "Đường dây chính thức báo tội phạm mạng & đánh cắp danh tính.",
                category = HotlineCategory.FRAUD_REPORT
            ),
            SafeHotlineEntry(
                id = "au_scamwatch",
                titleEn = "Scamwatch.gov.au",
                titleVi = "Cổng báo cáo Scamwatch.gov.au",
                url = "https://www.scamwatch.gov.au",
                noteEn = "Official ACCC / National Anti-Scam Centre reporting portal.",
                noteVi = "Cổng báo cáo chính thức của Trung tâm Chống lừa đảo Quốc gia Úc.",
                category = HotlineCategory.FRAUD_REPORT
            )
        )

        RegionPreset.IN -> listOf(
            SafeHotlineEntry(
                id = "in_1930",
                titleEn = "National Cybercrime Helpline",
                titleVi = "Đường dây tội phạm mạng Ấn Độ",
                number = "1930",
                noteEn = "24/7 toll-free helpline to report financial cyber fraud fast.",
                noteVi = "Đường dây nóng miễn phí 24/7 báo lừa đảo tài chính trực tuyến.",
                category = HotlineCategory.EMERGENCY
            ),
            SafeHotlineEntry(
                id = "in_portal",
                titleEn = "Cybercrime.gov.in",
                titleVi = "Cổng chính thức Cybercrime.gov.in",
                url = "https://www.cybercrime.gov.in",
                noteEn = "Official Ministry of Home Affairs cybercrime portal.",
                noteVi = "Cổng báo cáo tội phạm mạng chính thức của Bộ Nội vụ Ấn Độ.",
                category = HotlineCategory.FRAUD_REPORT
            )
        )

        RegionPreset.GLOBAL -> hotlinesFor(RegionPreset.US)
    }
}
