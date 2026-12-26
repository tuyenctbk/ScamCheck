package com.example.data

import java.util.Locale

data class SafeReplyScript(
    val id: String,
    val label: String,
    val replyText: String
)

data class FollowUpSuggestion(
    val id: String,
    val label: String,
    val question: String
)

/**
 * Provides calm, polite, copyable refusal & verification replies tailored to the
 * detected scam cues, so parents can shut down pressure without arguing or guessing.
 */
object SafeReplyCatalog {

    fun forReport(
        report: ScanReport,
        language: VerdictLanguage = VerdictLanguage.AUTO
    ): List<SafeReplyScript> {
        val isVi = language.resolveEffective() == VerdictLanguage.VI
        val combined = buildString {
            append(report.scamType).append(' ')
            append(report.extractedText).append(' ')
            append(report.redFlags.joinToString(" "))
        }.lowercase(Locale.ROOT)

        val tailored = when {
            containsAny(
                combined,
                "new number", "số mới", "grandma", "grandpa", "mom", "dad",
                "mẹ ơi", "bố ơi", "con đây", "bail", "bảo lãnh", "cấp cứu", "hospital", "bệnh viện"
            ) -> {
                if (isVi) {
                    SafeReplyScript(
                        id = "verify_old_number",
                        label = "Gọi lại số cũ trước",
                        replyText = "Khoan đã — để tôi gọi lại vào số điện thoại cũ của con ngay bây giờ để xác nhận nhé."
                    )
                } else {
                    SafeReplyScript(
                        id = "verify_old_number",
                        label = "Call Old Number First",
                        replyText = "Wait — I am calling your old phone number right now to make sure it is really you."
                    )
                }
            }

            containsAny(
                combined,
                "parcel", "delivery", "package", "usps", "fedex", "ups", "dhl", "courier",
                "giao hàng", "bưu điện", "bưu kiện", "đơn hàng", "ghn", "viettel post"
            ) -> {
                if (isVi) {
                    SafeReplyScript(
                        id = "courier_official_app",
                        label = "Kiểm tra app giao hàng thật",
                        replyText = "Tôi sẽ tự kiểm tra đơn hàng trong ứng dụng giao hàng chính thức, không thanh toán qua đường link."
                    )
                } else {
                    SafeReplyScript(
                        id = "courier_official_app",
                        label = "Check Official Courier App",
                        replyText = "I will check my delivery directly inside the official courier app. I do not pay fees through links."
                    )
                }
            }

            containsAny(
                combined,
                "phone call", "caller", "vishing", "cuộc gọi", "công an", "police",
                "tòa án", "court", "thuế", "tax", "safe account", "tài khoản an toàn"
            ) -> {
                if (isVi) {
                    SafeReplyScript(
                        id = "hangup_official_line",
                        label = "Cúp máy & gọi số chính thức",
                        replyText = "Tôi xin phép cúp máy và tự gọi lại vào đường dây nóng chính thức để kiểm tra."
                    )
                } else {
                    SafeReplyScript(
                        id = "hangup_official_line",
                        label = "Hang Up & Call Official Line",
                        replyText = "I am hanging up now and calling the official hotline directly to verify this."
                    )
                }
            }

            containsAny(
                combined,
                "marketplace", "buyer", "seller", "payid", "zelle", "người mua",
                "đặt cọc", "quét mã", "qr"
            ) || report.links.any { it.isQrCode } -> {
                if (isVi) {
                    SafeReplyScript(
                        id = "marketplace_no_qr",
                        label = "Không qua link hay QR ngoài",
                        replyText = "Tôi chỉ giao dịch trực tiếp hoặc thanh toán trong ứng dụng chính thức, không bấm link ngoài hay quét mã QR."
                    )
                } else {
                    SafeReplyScript(
                        id = "marketplace_no_qr",
                        label = "No Outside Links or QR",
                        replyText = "I only accept cash on pickup or official in-app payment. I do not use outside links or QR codes."
                    )
                }
            }

            else -> {
                if (isVi) {
                    SafeReplyScript(
                        id = "bank_card_number",
                        label = "Tự gọi số trên thẻ ngân hàng",
                        replyText = "Tôi sẽ tự gọi vào số chính thức in trên thẻ ngân hàng để xác minh. Vui lòng không nhắn yêu cầu qua đây."
                    )
                } else {
                    SafeReplyScript(
                        id = "bank_card_number",
                        label = "Call Number on Bank Card",
                        replyText = "I will verify this directly by calling the official number on the back of my card. Please do not contact me here."
                    )
                }
            }
        }

        val noOtpBoundary = if (isVi) {
            SafeReplyScript(
                id = "never_share_otp",
                label = "Từ chối gửi OTP / PIN",
                replyText = "Tôi không bao giờ chia sẻ mã OTP, mã PIN hay mật khẩu qua tin nhắn hoặc cuộc gọi."
            )
        } else {
            SafeReplyScript(
                id = "never_share_otp",
                label = "Refuse OTP / PIN Codes",
                replyText = "I never share one-time codes, PINs, or passwords over text messages or phone calls."
            )
        }

        val askFamilyBoundary = if (isVi) {
            SafeReplyScript(
                id = "check_with_family",
                label = "Hỏi người thân trước",
                replyText = "Tôi không chuyển tiền hay xác nhận gấp khi chưa hỏi ý kiến người thân trong gia đình."
            )
        } else {
            SafeReplyScript(
                id = "check_with_family",
                label = "Check With Family First",
                replyText = "I do not send money or confirm urgent requests without checking with my family first."
            )
        }

        return listOf(tailored, noOtpBoundary, askFamilyBoundary)
    }

    private fun containsAny(text: String, vararg needles: String): Boolean =
        needles.any { text.contains(it) }
}

/**
 * Generates instant, context-aware offline follow-up answers so every parent question
 * gets a calm, accurate answer even without internet or AI connectivity.
 */
object VerdictFollowUpAdvisor {

    fun suggestions(
        report: ScanReport,
        language: VerdictLanguage = VerdictLanguage.AUTO
    ): List<FollowUpSuggestion> {
        val isVi = language.resolveEffective() == VerdictLanguage.VI
        val hasLink = report.links.isNotEmpty()
        return if (isVi) {
            listOf(
                FollowUpSuggestion(
                    id = "opened_only",
                    label = "Mới chỉ mở đọc thì sao?",
                    question = "Nếu tôi mới chỉ mở đọc tin nhắn này mà chưa bấm gì thì có sao không?"
                ),
                FollowUpSuggestion(
                    id = "clicked_link",
                    label = if (hasLink) "Lỡ bấm vào link rồi?" else "Lỡ trả lời họ rồi?",
                    question = if (hasLink) {
                        "Nếu tôi đã lỡ bấm vào liên kết hoặc quét mã QR trong tin này thì phải làm gì?"
                    } else {
                        "Nếu tôi đã lỡ trả lời hoặc làm theo yêu cầu trong tin này thì phải làm gì?"
                    }
                ),
                FollowUpSuggestion(
                    id = "is_real",
                    label = "Cách tự kiểm tra cho chắc?",
                    question = "Làm sao để tự kiểm tra xem công ty hoặc người gửi này có phải thật không?"
                )
            )
        } else {
            listOf(
                FollowUpSuggestion(
                    id = "opened_only",
                    label = "What if I only read it?",
                    question = "Can scammers steal anything if I only opened and read this message?"
                ),
                FollowUpSuggestion(
                    id = "clicked_link",
                    label = if (hasLink) "I tapped the link — now what?" else "I already replied — now what?",
                    question = if (hasLink) {
                        "What should I do if I already tapped the link or scanned the QR code?"
                    } else {
                        "What should I do if I already replied or followed their instructions?"
                    }
                ),
                FollowUpSuggestion(
                    id = "is_real",
                    label = "How do I verify safely?",
                    question = "How can I safely check if this is really from my bank, courier, or family?"
                )
            )
        }
    }

    fun answerOffline(
        report: ScanReport,
        question: String,
        language: VerdictLanguage = VerdictLanguage.AUTO
    ): String {
        val isVi = language.resolveEffective() == VerdictLanguage.VI
        val q = question.lowercase(Locale.ROOT)
        val combinedReport = (report.extractedText + " " + report.redFlags.joinToString(" ")).lowercase(Locale.ROOT)
        val hasRemoteApp = combinedReport.contains("anydesk") ||
            combinedReport.contains("teamviewer") ||
            combinedReport.contains("quicksupport") ||
            combinedReport.contains("từ xa")
        val hasOtp = combinedReport.contains("otp") ||
            combinedReport.contains("pin") ||
            combinedReport.contains("password") ||
            combinedReport.contains("mật khẩu")

        return when {
            containsAny(q, "only open", "only read", "just read", "opened", "mới chỉ mở", "chỉ đọc", "mở đọc") -> {
                if (isVi) {
                    "Chỉ mở đọc tin nhắn hoặc xem ảnh chụp màn hình thường KHÔNG thể làm mất tiền hay lộ mật khẩu. Kẻ gian chỉ gây hại được khi bạn bấm vào link lạ, đọc mã OTP, cài ứng dụng lạ hoặc tự chuyển tiền. Bạn chỉ cần xóa tin nhắn và chặn người gửi là an toàn."
                } else {
                    "Simply opening or reading a text message does NOT give scammers access to your phone or bank account. Scammers need you to tap a link, enter passwords/OTP codes, install an app, or send money. You are safe if you close it, block the sender, and do not reply."
                }
            }

            containsAny(
                q,
                "click", "tap", "scanned", "replied", "already", "paid", "sent", "gave",
                "lỡ bấm", "đã bấm", "lỡ trả lời", "lỡ chuyển", "đã gửi", "quét mã"
            ) -> {
                if (isVi) {
                    buildString {
                        append("Hãy giữ bình tĩnh và xử lý ngay theo 3 bước: ")
                        if (hasRemoteApp) {
                            append("1) Tắt Wi-Fi/4G ngay và gỡ ngay ứng dụng điều khiển từ xa (AnyDesk/TeamViewer). ")
                        } else {
                            append("1) Đóng trang web lạ ngay, không nhập thêm bất kỳ thông tin nào. ")
                        }
                        if (hasOtp || report.verdict == VerdictLevel.RED) {
                            append("2) Gọi ngay số hotline in trên mặt sau thẻ ngân hàng để khóa thẻ/tài khoản tạm thời và đổi mật khẩu. ")
                        } else {
                            append("2) Nếu bạn có nhập mật khẩu hoặc số thẻ, hãy đổi mật khẩu và báo ngân hàng ngay. ")
                        }
                        append("3) Nhắn hoặc gọi ngay cho người thân tin cậy để cùng rà soát lại.")
                    }
                } else {
                    buildString {
                        append("Stay calm and take these steps right now: ")
                        if (hasRemoteApp) {
                            append("1) Turn off Wi-Fi and mobile data immediately, then uninstall any remote-control app (AnyDesk/TeamViewer). ")
                        } else {
                            append("1) Close the page immediately and do not type anything else into it. ")
                        }
                        if (hasOtp || report.verdict == VerdictLevel.RED) {
                            append("2) Call the official fraud number on the back of your bank card right away to freeze your card and change your password. ")
                        } else {
                            append("2) If you entered a password, OTP, or card detail, change that password and alert your bank right away. ")
                        }
                        append("3) Call your trusted family contact so they can double-check with you.")
                    }
                }
            }

            containsAny(
                q,
                "real", "verify", "legit", "bank", "courier", "family", "company",
                "thật", "xác minh", "kiểm tra", "ngân hàng", "bưu điện", "người thân"
            ) -> {
                if (isVi) {
                    "Không bao giờ dùng số điện thoại hoặc đường link nằm trong tin nhắn đáng ngờ để kiểm tra. Hãy tự mở ứng dụng chính thức của ngân hàng/đơn vị giao hàng, hoặc gọi số tổng đài in trên mặt sau thẻ ngân hàng. Nếu tin nhắn xưng là người thân dùng số mới, hãy gọi lại số điện thoại cũ của họ trước."
                } else {
                    "Never verify using a link or phone number written inside the suspicious message. Instead, open your bank or delivery company's official app directly, dial the number printed on the back of your card, or use Official Safe Hotlines in ScamCheck. If someone claims to be family from a new number, call their old number first."
                }
            }

            else -> {
                if (isVi) {
                    when (report.verdict) {
                        VerdictLevel.RED ->
                            "Tin này mang dấu hiệu rủi ro cao (${report.scamType}). Bạn không nên bấm link, không gọi lại số trong tin và không chia sẻ mã OTP hay tiền. Hãy dùng nút gửi người thân ở trên để xác nhận thêm."
                        VerdictLevel.YELLOW ->
                            "Tin này có điểm cần thận trọng (${report.scamType}). Trước khi làm theo bất kỳ yêu cầu nào, hãy tự mở ứng dụng chính thức hoặc hỏi người thân tin cậy để kiểm tra chéo."
                        VerdictLevel.GREEN ->
                            "ScamCheck chưa thấy dấu hiệu lừa đảo rõ ràng trong nội dung này, nhưng không có công cụ nào đúng 100%. Nếu người gửi hỏi mã OTP, mật khẩu hoặc thúc ép chuyển tiền, hãy dừng lại và gọi xác minh trực tiếp."
                    }
                } else {
                    when (report.verdict) {
                        VerdictLevel.RED ->
                            "This shows strong scam warning signs (${report.scamType}). Do not tap links, call numbers inside the message, or share codes or money — block the sender and check with your trusted family contact."
                        VerdictLevel.YELLOW ->
                            "This has caution signs (${report.scamType}). Before acting on it, verify through an official app or card hotline, or tap a family button above for a second pair of eyes."
                        VerdictLevel.GREEN ->
                            "No obvious scam signs were spotted here, though automatic checks can miss subtle tricks. Still pause if anyone asks for a code, password, remote app, or urgent payment."
                    }
                }
            }
        }
    }

    private fun containsAny(text: String, vararg needles: String): Boolean =
        needles.any { text.contains(it) }
}
