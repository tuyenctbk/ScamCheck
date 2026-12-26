package com.example.data

data class ScamPracticeCard(
    val id: String,
    val scenarioEn: String,
    val scenarioVi: String,
    val isScam: Boolean,
    val explanationEn: String,
    val explanationVi: String
) {
    fun scenario(isVi: Boolean): String = if (isVi) scenarioVi else scenarioEn
    fun explanation(isVi: Boolean): String = if (isVi) explanationVi else explanationEn
}

object ScamPracticeQuizCatalog {
    val cards: List<ScamPracticeCard> = listOf(
        ScamPracticeCard(
            id = "parcel_fee_link",
            scenarioEn = "Text message: \"Your parcel is held due to an incomplete address. Pay a \$1.99 redelivery fee within 12 hours at bit.ly/parcel-top\"",
            scenarioVi = "Tin nhắn: \"Đơn hàng của bạn bị giữ vì thiếu địa chỉ. Vui lòng thanh toán phí giao lại 15.000đ trong 12 giờ tại bit.ly/ghn-top\"",
            isScam = true,
            explanationEn = "This is a classic delivery scam. Real couriers do not ask for small fees through shortened bit.ly or .top links with a short countdown.",
            explanationVi = "Đây là chiêu lừa giao hàng giả. Đơn vị giao hàng thật không thu phí qua đường dẫn rút gọn bit.ly hay đuôi .top kèm đe dọa đếm ngược."
        ),
        ScamPracticeCard(
            id = "family_dinner_safe",
            scenarioEn = "Text from saved daughter's contact: \"Hi Mom, I'm bringing soup over around 6 PM for Sunday dinner. Call me when you wake up!\"",
            scenarioVi = "Tin nhắn từ số con gái đã lưu: \"Mẹ ơi, chiều nay 6h con mang canh sang ăn cơm tối nhé. Mẹ dậy rồi gọi lại cho con nha!\"",
            isScam = false,
            explanationEn = "This looks safe. There is no rush, no money request, no secret, and no suspicious link — and you can always tap Call on her saved contact.",
            explanationVi = "Tin nhắn này bình thường. Không có thúc ép, không hỏi tiền hay mã OTP và không có liên kết lạ."
        ),
        ScamPracticeCard(
            id = "police_safe_account",
            scenarioEn = "Phone caller says: \"I am calling from the Police / Bank Fraud team. Stay on the line, tell nobody, and move your savings to a safe verification account.\"",
            scenarioVi = "Cuộc gọi lạ nói: \"Tôi là công an điều tra / nhân viên ngân hàng. Không được cúp máy, không nói cho người thân và hãy chuyển tiền sang tài khoản an toàn để xác minh.\"",
            isScam = true,
            explanationEn = "Definite phone scam. Real police and banks NEVER ask you to keep secrets from family or move money to a 'safe' account. Hang up immediately.",
            explanationVi = "Chắc chắn là lừa đảo. Công an và ngân hàng thật KHÔNG BAO GIỜ yêu cầu giữ bí mật với gia đình hoặc chuyển tiền sang tài khoản tạm giữ."
        ),
        ScamPracticeCard(
            id = "pharmacy_pickup_safe",
            scenarioEn = "SMS alert: \"City Pharmacy: Your prescription is ready for pickup today until 6 PM. Questions? Call the phone number printed on your prescription bottle.\"",
            scenarioVi = "Tin nhắn nhà thuốc: \"Nhà thuốc An Khang: Đơn thuốc của bác đã soạn xong, mời bác ghé nhận trước 18h hôm nay. Cần hỏi thêm vui lòng gọi số in trên hóa đơn.\"",
            isScam = false,
            explanationEn = "This looks safe. It does not include clickable links, does not ask for payment or OTP codes, and tells you to use a number you already trust.",
            explanationVi = "Tin nhắn này có vẻ an toàn vì không chèn liên kết lạ, không đòi tiền hay mã OTP, và khuyên gọi số đã có sẵn trên hóa đơn."
        ),
        ScamPracticeCard(
            id = "new_number_emergency",
            scenarioEn = "WhatsApp from an unknown number: \"Hi Mum, I dropped my phone and this is my new number. Please pay this urgent \$450 bill right now before late fees hit!\"",
            scenarioVi = "Tin nhắn từ số lạ trên Zalo/WhatsApp: \"Mẹ ơi máy con bị rơi hỏng nên dùng tạm số mới. Mẹ chuyển gấp giúp con 3 triệu đóng tiền ngay bây giờ nhé, đừng gọi số cũ!\"",
            isScam = true,
            explanationEn = "Likely a 'Hi Mum / new number' impersonation scam. Always hang up and call your child's old saved number to verify before sending anything.",
            explanationVi = "Đây là chiêu giả mạo người thân đổi số mới. Hãy gọi ngay vào số điện thoại cũ đã lưu của con để kiểm chứng trước khi chuyển tiền."
        )
    )
}
