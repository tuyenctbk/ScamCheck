package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

sealed interface MessagingResult {
    data object Opened : MessagingResult
    data object AppNotFound : MessagingResult
    data object Failed : MessagingResult
}

object ShareHelper {

    fun buildFamilyMessage(
        report: ScanReport,
        familyName: String,
        language: VerdictLanguage = VerdictLanguage.AUTO
    ): String {
        val isVi = language.resolveEffective() == VerdictLanguage.VI
        if (isVi) {
            val greeting = if (familyName.isNotBlank()) {
                "Chào ${familyName.trim()}, nhờ xem giúp tin nhắn này có phải lừa đảo không nhé?"
            } else {
                "Chào người thân, nhờ xem giúp tin nhắn này có phải lừa đảo không nhé?"
            }
            val verdictLabel = when (report.verdict) {
                VerdictLevel.RED -> "ĐỎ (NGUY HIỂM)"
                VerdictLevel.YELLOW -> "VÀNG (CẨN THẬN)"
                VerdictLevel.GREEN -> "XANH (VẪN CẨN TRỌNG)"
            }
            val flags = report.redFlags.take(4).joinToString("\n") { "• $it" }
            val links = if (report.links.isNotEmpty()) {
                "\n\nLiên kết / mã QR tìm thấy:\n" + report.links.take(3).joinToString("\n") { "• ${it.value}" }
            } else {
                ""
            }
            return buildString {
                appendLine(greeting)
                appendLine()
                appendLine("Kết quả ScamCheck: $verdictLabel — ${report.headline}")
                appendLine("Nguồn kiểm tra: ${report.source.localizedLabel(isVi = true)}")
                appendLine()
                appendLine("Dấu hiệu phát hiện:")
                appendLine(flags)
                if (links.isNotBlank()) appendLine(links)
                if (report.redactedText.isNotBlank()) {
                    appendLine()
                    appendLine("Nội dung tin nhắn (đã che số nhạy cảm):")
                    appendLine(report.redactedText.take(420))
                }
            }.trim()
        }

        val greeting = if (familyName.isNotBlank()) {
            "Hi ${familyName.trim()}, could you double-check this message for me?"
        } else {
            "Hi, could you double-check this message for me?"
        }

        val flags = report.redFlags.take(4).joinToString("\n") { "• $it" }
        val links = if (report.links.isNotEmpty()) {
            "\n\nLinks/QR spotted:\n" + report.links.take(3).joinToString("\n") { "• ${it.value}" }
        } else {
            ""
        }
        return buildString {
            appendLine(greeting)
            appendLine()
            appendLine("ScamCheck Verdict: ${report.verdict.storageValue} — ${report.headline}")
            appendLine("Engine: ${report.source.label}")
            appendLine()
            appendLine("Warning signs found:")
            appendLine(flags)
            if (links.isNotBlank()) appendLine(links)
            if (report.redactedText.isNotBlank()) {
                appendLine()
                appendLine("Message preview:")
                appendLine(report.redactedText.take(420))
            }
        }.trim()
    }

    /**
     * Opens WhatsApp directly with the family member's chat (when phone digits are saved)
     * or directly inside WhatsApp with the screenshot + warning summary attached.
     */
    fun sendViaWhatsApp(
        context: Context,
        report: ScanReport,
        familyName: String,
        familyPhone: String,
        language: VerdictLanguage = VerdictLanguage.AUTO
    ): MessagingResult {
        val message = buildFamilyMessage(report, familyName, language)
        val pm = context.packageManager
        val whatsAppPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        } ?: return MessagingResult.AppNotFound

        val digitsOnlyPhone = familyPhone.filter { it.isDigit() }
        val screenshotFile = report.screenshotCachePath?.let { File(it) }?.takeIf { it.exists() }

        return try {
            val intent = if (screenshotFile != null) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    screenshotFile
                )
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    setPackage(whatsAppPackage)
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, message)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (digitsOnlyPhone.length >= 8) {
                        putExtra("jid", "$digitsOnlyPhone@s.whatsapp.net")
                    }
                }
            } else if (digitsOnlyPhone.length >= 8) {
                val encoded = Uri.encode(message)
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://api.whatsapp.com/send?phone=$digitsOnlyPhone&text=$encoded")
                ).apply {
                    setPackage(whatsAppPackage)
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage(whatsAppPackage)
                    putExtra(Intent.EXTRA_TEXT, message)
                }
            }

            if (intent.resolveActivity(pm) != null) {
                context.startActivity(intent)
                MessagingResult.Opened
            } else {
                // Fallback inside WhatsApp without specific jid/deep-link
                val fallback = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage(whatsAppPackage)
                    putExtra(Intent.EXTRA_TEXT, message)
                }
                if (fallback.resolveActivity(pm) != null) {
                    context.startActivity(fallback)
                    MessagingResult.Opened
                } else {
                    MessagingResult.AppNotFound
                }
            }
        } catch (e: Exception) {
            Log.e("ShareHelper", "Could not open WhatsApp", e)
            MessagingResult.Failed
        }
    }

    /**
     * Opens the device SMS app pre-addressed to the trusted family contact with verdict text.
     */
    fun sendViaSms(
        context: Context,
        report: ScanReport,
        familyName: String,
        familyPhone: String,
        language: VerdictLanguage = VerdictLanguage.AUTO
    ): MessagingResult {
        val message = buildFamilyMessage(report, familyName, language)
        val sanitized = familyPhone.filter { it.isDigit() || it == '+' }
        val smsUri = Uri.parse("smsto:${Uri.encode(sanitized)}")
        return try {
            val smsIntent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
                putExtra("sms_body", message)
            }
            if (smsIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(smsIntent)
                MessagingResult.Opened
            } else {
                MessagingResult.AppNotFound
            }
        } catch (e: Exception) {
            Log.e("ShareHelper", "Could not open SMS app", e)
            MessagingResult.Failed
        }
    }

    fun shareToFamily(
        context: Context,
        report: ScanReport,
        familyName: String,
        familyPhone: String,
        language: VerdictLanguage = VerdictLanguage.AUTO
    ) {
        val isVi = language.resolveEffective() == VerdictLanguage.VI
        val body = buildFamilyMessage(report, familyName, language)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            val file = report.screenshotCachePath?.let { File(it) }?.takeIf { it.exists() }
            if (file != null) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
            }
            putExtra(Intent.EXTRA_TEXT, body)
            putExtra(
                Intent.EXTRA_SUBJECT,
                if (isVi) "ScamCheck nhờ kiểm tra: ${report.headline}" else "ScamCheck Double-Check: ${report.headline}"
            )
            if (familyPhone.isNotBlank()) {
                putExtra("address", familyPhone)
            }
        }

        val chooserTitle = when {
            isVi && familyName.isNotBlank() -> "Gửi cho $familyName"
            isVi -> "Gửi cho người thân"
            familyName.isNotBlank() -> "Send to $familyName"
            else -> "Send to Family"
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle)
        runCatching { context.startActivity(chooser) }
            .onFailure { Log.e("ShareHelper", "Could not open share chooser", it) }
    }

    fun dialFamily(context: Context, familyPhone: String) {
        dialNumber(context, familyPhone)
    }

    /**
     * Opens the system phone dialer pre-filled with a verified number.
     * Uses ACTION_DIAL so zero dangerous CALL_PHONE permission is ever needed.
     */
    fun dialNumber(context: Context, rawPhone: String) {
        val sanitized = rawPhone.filter { it.isDigit() || it == '+' }
        val dialIntent = if (sanitized.isNotBlank()) {
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitized"))
        } else {
            Intent(Intent.ACTION_DIAL)
        }
        runCatching { context.startActivity(dialIntent) }
            .onFailure { Log.e("ShareHelper", "Could not open phone dialer", it) }
    }

    /**
     * Opens only verified HTTPS official reporting portals in the user's browser.
     */
    fun openSafeUrl(context: Context, rawUrl: String) {
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return
        if (!uri.scheme.equals("https", ignoreCase = true)) return
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { Log.e("ShareHelper", "Could not open official portal", it) }
    }

    fun hasClipboardText(context: Context): Boolean {
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val desc = clipboard.primaryClipDescription ?: return false
            desc.hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_PLAIN) ||
                desc.hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_HTML)
        }.getOrDefault(false)
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun readClipboardText(context: Context): String {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val item = clipboard.primaryClip?.getItemAt(0) ?: return ""
        return item.coerceToText(context)?.toString().orEmpty()
    }

    fun shareWeeklyCheckIn(
        context: Context,
        summaryText: String,
        familyName: String,
        language: VerdictLanguage = VerdictLanguage.AUTO
    ) {
        val locale = language.toUiLocale()
        val cfg = android.content.res.Configuration(context.resources.configuration).apply {
            setLocale(locale)
        }
        val res = context.createConfigurationContext(cfg).resources
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, summaryText)
            putExtra(Intent.EXTRA_SUBJECT, res.getString(com.example.R.string.weekly_share_subject))
        }
        val chooserTitle = if (familyName.isNotBlank()) {
            res.getString(com.example.R.string.weekly_share_chooser_named, familyName.trim())
        } else {
            res.getString(com.example.R.string.weekly_share_chooser_default)
        }
        val chooser = Intent.createChooser(intent, chooserTitle)
        runCatching { context.startActivity(chooser) }
            .onFailure { Log.e("ShareHelper", "Could not share weekly summary", it) }
    }
}

data class WeeklySafetyStats(
    val total: Int,
    val redCount: Int,
    val yellowCount: Int,
    val greenCount: Int
)

/**
 * Builds an anonymized 7-day check-in summary sharing only verdict counts —
 * never private screenshots, links, or message text.
 */
object WeeklySummaryBuilder {
    private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

    fun computeLast7Days(
        items: List<ScanReport>,
        nowMs: Long = System.currentTimeMillis()
    ): WeeklySafetyStats {
        val cutoff = nowMs - SEVEN_DAYS_MS
        val recent = items.filter { it.timestampMs >= cutoff }
        return WeeklySafetyStats(
            total = recent.size,
            redCount = recent.count { it.verdict == VerdictLevel.RED },
            yellowCount = recent.count { it.verdict == VerdictLevel.YELLOW },
            greenCount = recent.count { it.verdict == VerdictLevel.GREEN }
        )
    }

    fun buildPrivacySafeMessage(
        stats: WeeklySafetyStats,
        familyName: String,
        language: VerdictLanguage
    ): String {
        val isVi = language.resolveEffective() == VerdictLanguage.VI
        return if (isVi) {
            val greeting = if (familyName.isNotBlank()) "Chào ${familyName.trim()}," else "Chào gia đình,"
            buildString {
                appendLine(greeting)
                appendLine("Báo cáo an toàn ScamCheck (7 ngày qua):")
                appendLine("• Tổng số lần kiểm tra: ${stats.total}")
                appendLine("• Cảnh báo Đỏ (nguy hiểm): ${stats.redCount}")
                appendLine("• Cảnh báo Vàng (cẩn thận): ${stats.yellowCount}")
                appendLine("• Xanh (không thấy dấu hiệu rõ): ${stats.greenCount}")
                appendLine("Lưu ý: Chỉ chia sẻ số lượng kiểm tra, hoàn toàn không gửi nội dung tin nhắn riêng tư.")
            }.trim()
        } else {
            val greeting = if (familyName.isNotBlank()) "Hi ${familyName.trim()}," else "Hi there,"
            buildString {
                appendLine(greeting)
                appendLine("ScamCheck Weekly Safety Check-In (last 7 days):")
                appendLine("• Total checks: ${stats.total}")
                appendLine("• Red warnings stopped: ${stats.redCount}")
                appendLine("• Yellow cautions: ${stats.yellowCount}")
                appendLine("• Green (no obvious signs): ${stats.greenCount}")
                appendLine("Privacy note: Counts only — zero private message text or screenshots included.")
            }.trim()
        }
    }
}

class VerdictSpeaker(context: Context) : TextToSpeech.OnInitListener {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private var pendingSpeak: Triple<String, Float, String>? = null
    var onSpeakingChanged: ((Boolean) -> Unit)? = null

    private fun notifySpeaking(speaking: Boolean) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            onSpeakingChanged?.invoke(speaking)
        } else {
            mainHandler.post { onSpeakingChanged?.invoke(speaking) }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.getDefault()
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    notifySpeaking(true)
                }

                override fun onDone(utteranceId: String?) {
                    notifySpeaking(false)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    notifySpeaking(false)
                }
            })
            ready = true
            pendingSpeak?.let { (text, rate, tag) ->
                pendingSpeak = null
                speak(text, rate, tag)
            }
        } else {
            Log.w("VerdictSpeaker", "TextToSpeech init failed: $status")
        }
    }

    fun speak(
        text: String,
        rate: Float = 0.88f,
        languageTag: String = Locale.getDefault().toLanguageTag()
    ) {
        val engine = tts ?: return
        if (!ready) {
            pendingSpeak = Triple(text, rate, languageTag)
            return
        }
        val desiredLocale = Locale.forLanguageTag(languageTag)
        val availability = engine.isLanguageAvailable(desiredLocale)
        if (availability >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = desiredLocale
        } else {
            Log.w("VerdictSpeaker", "Voice pack unavailable for $languageTag (status=$availability); using device default")
            engine.language = Locale.getDefault()
        }
        engine.setSpeechRate(rate)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "scamcheck_verdict")
    }

    fun stop() {
        tts?.stop()
        notifySpeaking(false)
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
