package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ScamAiAnalyzer"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("""\b(?:429|503|504)\b""")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("""\b(?:400|401|403)\b""")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiOutcome {
    data class Success(val report: ScanReport) : AiOutcome
    data class Unavailable(val reason: String, val isTransient: Boolean) : AiOutcome
}

/**
 * Firebase AI Logic analyzer with split-timeout failover from
 * gemini-4-hydrogen (LOW) to gemini-3.5-flash-lite (MINIMAL).
 */
class ScamAiAnalyzer {

    private val systemPrompt = content {
        text(
            """
You are a calm, protective scam & phishing expert helping everyday people and older adults stay safe.
Analyze the provided message or screenshot for:
1. Urgency cues, fear tactics, secrecy demands, or authority impersonation.
2. Fake/spoofed links, URL shorteners, typosquatted domains, and suspicious QR payloads.
3. Payment tricks (gift cards, crypto, OTP/PIN requests, fake courier/delivery fees, fake marketplace buyer/PayID/Zelle screenshots, remote access apps).
4. Visual red flags if an image is supplied (spoofed logos, mismatched sender names, edited bank receipt fonts).

STRICT SAFETY RULES:
- For verdict "GREEN", NEVER say "100% safe", "guaranteed safe", or "completely safe". Always write cautiously like "No Obvious Scam Signs Found" and remind users never to share passwords, PINs, or one-time codes.
- Write in plain, calm, reassuring English (short sentences easy to read aloud).
- Respond ONLY with the JSON matching the schema.
            """.trimIndent()
        )
    }

    private val verdictSchema = Schema.obj(
        properties = mapOf(
            "verdict" to Schema.enumeration(
                values = listOf("RED", "YELLOW", "GREEN"),
                description = "RED = likely scam, YELLOW = suspicious / caution, GREEN = no obvious scam signs found"
            ),
            "headline" to Schema.string(description = "Short 4-6 word headline for seniors"),
            "summary" to Schema.string(description = "Calm 1-2 sentence explanation suitable for reading aloud"),
            "scamType" to Schema.string(description = "Short label like 'Fake Parcel SMS' or 'Account Takeover OTP'"),
            "redFlags" to Schema.array(
                items = Schema.string(),
                description = "2 to 5 concrete clues observed in the message or screenshot"
            ),
            "nextSteps" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 clear, safe actions the user should take right now"
            ),
            "extractedText" to Schema.string(
                description = "Key visible text from the message/screenshot (omit raw sensitive card/OTP digits if already redacted)",
                nullable = true
            )
        )
    )

    private fun createConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = verdictSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val followUpPrimaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = content {
                text(
                    "You are a calm, protective scam-safety helper for parents and older adults. " +
                        "Answer the follow-up question in 2 to 3 short, plain, reassuring sentences. " +
                        "Never claim any message is 100% safe."
                )
            }
        )
    }

    private val followUpBackupModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = content {
                text(
                    "You are a calm, protective scam-safety helper for parents and older adults. " +
                        "Answer the follow-up question in 2 to 3 short, plain, reassuring sentences."
                )
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    suspend fun analyze(
        bitmaps: List<Bitmap>,
        baseline: ScanReport,
        region: RegionPreset,
        language: VerdictLanguage,
        textOnlyPrivacyMode: Boolean,
        redactPii: Boolean,
        onSwitchingToBackup: () -> Unit
    ): AiOutcome {
        val effectiveLang = language.resolveEffective()
        val limitedBitmaps = bitmaps.take(MAX_SCREENSHOTS_PER_CHECK)
        val textToSend = if (redactPii) {
            baseline.redactedText
        } else {
            baseline.extractedText
        }

        val linksSummary = if (baseline.links.isNotEmpty()) {
            baseline.links.joinToString("\n") {
                val resolvedNote = it.resolvedUrl?.let { dest ->
                    " | revealed_destination=$dest (${it.resolvedRiskLevel?.storageValue}: ${it.resolvedReason})"
                }.orEmpty()
                "- ${if (it.isQrCode) "[QR] " else ""}${it.value} | local_check=${it.riskLevel.storageValue}: ${it.reason}$resolvedNote"
            }
        } else {
            "None detected by local scanner."
        }

        val promptText = buildString {
            appendLine("OUTPUT LANGUAGE: Write headline, summary, scamType, redFlags, and nextSteps strictly in ${effectiveLang.displayName} (BCP-47 tag: ${effectiveLang.languageTag}). Keep verdict strictly as RED, YELLOW, or GREEN.")
            appendLine("Region / local scam context: ${region.displayName} — ${region.contextHint}")
            appendLine("Local on-device preliminary risk: ${baseline.verdict.storageValue} (${baseline.scamType})")
            if (limitedBitmaps.size > 1) {
                appendLine("Screenshots attached: ${limitedBitmaps.size} images from the same conversation in order. Evaluate the full context across all screenshots.")
            }
            appendLine("Extracted links & QR codes:\n$linksSummary")
            if (textToSend.isNotBlank()) {
                appendLine("Extracted text:\n\"\"\"\n$textToSend\n\"\"\"")
            } else if (limitedBitmaps.isEmpty()) {
                appendLine("No text was extracted.")
            } else {
                appendLine("OCR found little text; please inspect the screenshot image(s) closely.")
            }
            appendLine("Evaluate both the text and any visual clues carefully. Remember: never label GREEN as 100% safe.")
        }

        val useVision = limitedBitmaps.isNotEmpty() && !textOnlyPrivacyMode
        val promptContent = content {
            if (useVision) {
                limitedBitmaps.forEach { bmp -> image(bmp) }
            }
            text(promptText)
        }

        var usedBackup = false
        try {
            val rawJson = try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    streamCollect(primaryModel, promptContent)
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                usedBackup = true
                onSwitchingToBackup()
                Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to backup", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    streamCollect(fallbackModel, promptContent)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                usedBackup = true
                onSwitchingToBackup()
                Log.w(TAG, "Primary model hit transient error; switching to backup", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    streamCollect(fallbackModel, promptContent)
                }
            }

            if (rawJson.isBlank()) {
                return AiOutcome.Unavailable(
                    reason = "AI returned an empty reply.",
                    isTransient = true
                )
            }

            val parsed = parseReport(
                rawJson = rawJson,
                baseline = baseline,
                source = when {
                    useVision && !usedBackup -> AnalysisSource.CLOUD_VISION_PRIMARY
                    useVision && usedBackup -> AnalysisSource.CLOUD_VISION_BACKUP
                    !useVision && !usedBackup -> AnalysisSource.CLOUD_TEXT_REDACTED
                    else -> AnalysisSource.CLOUD_TEXT_BACKUP
                }
            )
            return AiOutcome.Success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI analysis timed out on both primary and backup models", e)
            return AiOutcome.Unavailable(
                reason = "Cloud AI took too long to respond on this connection.",
                isTransient = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cloud AI analysis failed", e)
            val cleanReason = humanizeError(e)
            return AiOutcome.Unavailable(
                reason = cleanReason,
                isTransient = isTransientAiFailure(e)
            )
        }
    }

    suspend fun answerFollowUp(
        report: ScanReport,
        question: String,
        region: RegionPreset,
        language: VerdictLanguage,
        redactPii: Boolean
    ): String? {
        val effectiveLang = language.resolveEffective()
        val messageSnippet = (if (redactPii) report.redactedText else report.extractedText).take(600)
        val prompt = content {
            text(
                buildString {
                    appendLine("OUTPUT LANGUAGE: Reply strictly in ${effectiveLang.displayName} (${effectiveLang.languageTag}).")
                    appendLine("Region context: ${region.displayName}")
                    appendLine("Verdict already shown: ${report.verdict.storageValue} — ${report.headline} (${report.scamType})")
                    if (report.redFlags.isNotEmpty()) {
                        appendLine("Key warning signs: ${report.redFlags.take(3).joinToString("; ")}")
                    }
                    if (messageSnippet.isNotBlank()) {
                        appendLine("Message preview:\n\"\"\"\n$messageSnippet\n\"\"\"")
                    }
                    appendLine("Parent's follow-up question: \"${question.trim()}\"")
                    appendLine("Give a calm, practical, 2-3 sentence answer.")
                }
            )
        }
        return try {
            val reply = try {
                withTimeout(18_000L) {
                    streamCollect(followUpPrimaryModel, prompt)
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                withTimeout(22_000L) {
                    streamCollect(followUpBackupModel, prompt)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                withTimeout(22_000L) {
                    streamCollect(followUpBackupModel, prompt)
                }
            }
            reply.trim().takeIf { it.isNotEmpty() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Follow-up AI unavailable, falling back to offline advisor", e)
            null
        }
    }

    private suspend fun streamCollect(
        model: GenerativeModel,
        prompt: com.google.firebase.ai.type.Content
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString()
    }

    private fun parseReport(
        rawJson: String,
        baseline: ScanReport,
        source: AnalysisSource
    ): ScanReport {
        val cleanedJson = rawJson
            .trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val json = JSONObject(cleanedJson)
        val verdict = VerdictLevel.fromStorage(json.optString("verdict"))
        val rawHeadline = json.optString("headline").trim()
        // Enforce cautious Green wording even if model deviates
        val headline = when {
            verdict == VerdictLevel.GREEN && (rawHeadline.isBlank() || rawHeadline.contains("100%", true) || rawHeadline.contains("guaranteed", true)) ->
                "No Obvious Scam Signs Found"
            rawHeadline.isNotBlank() -> rawHeadline
            verdict == VerdictLevel.RED -> "Likely a Scam — Stop"
            verdict == VerdictLevel.YELLOW -> "Be Very Careful"
            else -> "No Obvious Scam Signs Found"
        }

        val summary = json.optString("summary").trim().ifBlank { baseline.summary }
        val scamType = json.optString("scamType").trim().ifBlank { baseline.scamType }

        val redFlagsArr = json.optJSONArray("redFlags")
        val redFlags = if (redFlagsArr != null && redFlagsArr.length() > 0) {
            (0 until redFlagsArr.length()).mapNotNull { redFlagsArr.optString(it).trim().takeIf(String::isNotEmpty) }
        } else {
            baseline.redFlags
        }

        val nextStepsArr = json.optJSONArray("nextSteps")
        val nextSteps = if (nextStepsArr != null && nextStepsArr.length() > 0) {
            (0 until nextStepsArr.length()).mapNotNull { nextStepsArr.optString(it).trim().takeIf(String::isNotEmpty) }
        } else {
            baseline.nextSteps
        }

        val aiText = json.optString("extractedText").trim()
        val finalExtractedText = baseline.extractedText.ifBlank { aiText }
        val redaction = PiiRedactor.redact(finalExtractedText)

        // Never downgrade a deterministic RED phishing URL (original or unshortened destination)
        val hasRedResolved = baseline.links.any { it.resolvedRiskLevel == VerdictLevel.RED }
        val hasRedLink = baseline.links.any { it.riskLevel == VerdictLevel.RED }
        val safeVerdict = when {
            hasRedResolved -> VerdictLevel.RED
            hasRedLink && verdict == VerdictLevel.GREEN -> VerdictLevel.YELLOW
            else -> verdict
        }

        return baseline.copy(
            verdict = safeVerdict,
            headline = when {
                safeVerdict != verdict && hasRedResolved -> "Likely a Scam — Hidden Link"
                safeVerdict != verdict -> "Be Very Careful — Risky Link"
                else -> headline
            },
            summary = summary,
            scamType = scamType,
            redFlags = if (safeVerdict != verdict) {
                (listOf("A suspicious or lookalike link was detected by on-device link inspection.") + redFlags).distinct()
            } else {
                redFlags
            },
            nextSteps = nextSteps,
            extractedText = finalExtractedText,
            redactedText = redaction.redactedText,
            piiMaskedCount = maxOf(baseline.piiMaskedCount, redaction.maskedCount),
            source = source,
            fallbackNotice = if (source == AnalysisSource.CLOUD_VISION_BACKUP || source == AnalysisSource.CLOUD_TEXT_BACKUP) {
                "Primary AI was busy, so our fast backup AI completed this check."
            } else {
                null
            },
            aiErrorDetail = null
        )
    }

    private fun humanizeError(e: Exception): String {
        val msg = e.message.orEmpty()
        val lower = msg.lowercase()
        return when {
            "firebaseapp" in lower || "not initialized" in lower ->
                "Cloud AI is not configured on this device — showing your instant on-device scan instead."
            "app check" in lower || "403" in lower ->
                "AI verification (App Check) was rejected (403). Your instant on-device scan is ready below."
            "429" in lower || "quota" in lower || "resource_exhausted" in lower ->
                "AI service is busy or out of quota right now (429). Your instant on-device scan is ready below."
            "unable to resolve host" in lower || "failed to connect" in lower || "network" in lower ->
                "No internet connection detected. Showing your instant on-device scan instead."
            else ->
                msg.take(140).ifBlank { "Cloud AI could not be reached right now." }
        }
    }
}
