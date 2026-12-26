package com.example.data

import java.util.Locale

data class ScamArtifacts(
    val hostsOrShortLinks: Set<String>,
    val phones: Set<String>,
    val emails: Set<String>,
    /** Maps canonical normalized token -> user-friendly display token */
    val displayLabels: Map<String, String>
) {
    val allKeys: Set<String>
        get() = hostsOrShortLinks + phones + emails
}

data class RepeatScammerMatch(
    val matchedVerdict: VerdictLevel,
    val matchCount: Int,
    val matchedArtifacts: List<String>,
    val lastSeenTimestampMs: Long,
    val previousScamType: String
)

data class HistoryInsights(
    val totalChecks: Int,
    val threatsStopped: Int,
    val topScamType: String?,
    val repeatScammerEntities: Int
)

/**
 * Pure-Kotlin repeat-scammer detector & History insights builder.
 * Matches normalized website hosts/short links, phone numbers, and sender emails
 * across local ScanHistory without sending any personal data off-device.
 */
object RepeatScammerDetector {

    private val EMAIL_REGEX = Regex("""\b[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}\b""")
    private val PHONE_CANDIDATE_REGEX = Regex("""(?:\+?\d[\d\s\-().]{7,18}\d)""")
    private val SHORTENER_HOSTS = setOf(
        "bit.ly", "tinyurl.com", "t.co", "goo.gl", "rb.gy", "is.gd", "ow.ly", "cutt.ly", "shorturl.at"
    )
    private val SAFE_IGNORED_HOSTS = setOf(
        "google.com", "facebook.com", "youtube.com", "apple.com", "android.com"
    )

    fun extractArtifacts(text: String, links: List<LinkFinding>): ScamArtifacts {
        val hosts = linkedSetOf<String>()
        val phones = linkedSetOf<String>()
        val emails = linkedSetOf<String>()
        val display = linkedMapOf<String, String>()

        // 1. Links & QR destinations (both original and revealed unshortened destinations)
        links.forEach { link ->
            listOfNotNull(link.value, link.resolvedUrl).forEach { candidateUrl ->
                val raw = candidateUrl.trim()
                val normalizedHost = extractHostOrShortLink(raw)
                if (normalizedHost != null && normalizedHost !in SAFE_IGNORED_HOSTS) {
                    val key = "link:$normalizedHost"
                    hosts.add(key)
                    display.putIfAbsent(key, normalizedHost)
                }
            }
        }

        // Also scan inline email addresses
        EMAIL_REGEX.findAll(text).forEach { match ->
            val email = match.value.trim().lowercase(Locale.ROOT)
            if (email.contains("@")) {
                val key = "email:$email"
                emails.add(key)
                display.putIfAbsent(key, email)
            }
        }

        // 2. Phone numbers (9+ digits, or 8+ digits if formatted with +, -, spaces, parens)
        PHONE_CANDIDATE_REGEX.findAll(text).forEach { match ->
            val raw = match.value.trim()
            // Skip plain dates like 2026-12-26 or 12/26/2026 if accidentally formatted
            if (raw.count { it == '-' } == 2 && raw.length == 10 && raw.startsWith("20")) return@forEach
            val digits = raw.filter { it.isDigit() }
            val hasPhoneFormatting = raw.startsWith("+") || raw.contains("-") || raw.contains("(") || raw.contains(" ")
            val isValidPhoneLength = digits.length in 9..15 || (hasPhoneFormatting && digits.length >= 8)
            if (isValidPhoneLength) {
                // Canonical tail of last 9 digits bridges "+84 912 345 678" and "0912345678"
                val canonical = if (digits.length >= 9) digits.takeLast(9) else digits
                val key = "phone:$canonical"
                phones.add(key)
                display.putIfAbsent(key, raw)
            }
        }

        return ScamArtifacts(
            hostsOrShortLinks = hosts,
            phones = phones,
            emails = emails,
            displayLabels = display
        )
    }

    fun findRepeatMatch(
        extractedText: String,
        links: List<LinkFinding>,
        history: List<ScanReport>,
        excludeReportId: Long = 0L
    ): RepeatScammerMatch? {
        val current = extractArtifacts(extractedText, links)
        val currentKeys = current.allKeys
        if (currentKeys.isEmpty() || history.isEmpty()) return null

        val matchingReports = mutableListOf<Pair<ScanReport, List<String>>>()
        history.forEach { past ->
            if (excludeReportId > 0L && past.id == excludeReportId) return@forEach
            if (past.verdict != VerdictLevel.RED && past.verdict != VerdictLevel.YELLOW) return@forEach

            val pastArtifacts = extractArtifacts(past.extractedText, past.links)
            val overlapKeys = currentKeys.intersect(pastArtifacts.allKeys)
            if (overlapKeys.isNotEmpty()) {
                val labels = overlapKeys.mapNotNull { key ->
                    current.displayLabels[key] ?: pastArtifacts.displayLabels[key]
                }
                matchingReports.add(past to labels)
            }
        }

        if (matchingReports.isEmpty()) return null

        val hasPriorRed = matchingReports.any { it.first.verdict == VerdictLevel.RED }
        val matchedVerdict = if (hasPriorRed) VerdictLevel.RED else VerdictLevel.YELLOW
        val latest = matchingReports.maxBy { it.first.timestampMs }
        val distinctLabels = matchingReports.flatMap { it.second }.distinct().take(4)

        return RepeatScammerMatch(
            matchedVerdict = matchedVerdict,
            matchCount = matchingReports.size,
            matchedArtifacts = distinctLabels,
            lastSeenTimestampMs = latest.first.timestampMs,
            previousScamType = latest.first.scamType
        )
    }

    fun applyRepeatEscalation(
        report: ScanReport,
        match: RepeatScammerMatch?,
        isVi: Boolean
    ): ScanReport {
        if (match == null) return report
        val matchedSummary = match.matchedArtifacts.joinToString(", ")
        val alertFlag = if (isVi) {
            val prevLabel = if (match.matchedVerdict == VerdictLevel.RED) "ĐỎ" else "VÀNG"
            "Đã gặp lại mục tiêu từng bị cảnh báo $prevLabel trước đây ($matchedSummary)."
        } else {
            "Seen before: matched ${match.matchedVerdict.storageValue}-flagged details from an earlier check ($matchedSummary)."
        }

        val escalatedVerdict = when {
            match.matchedVerdict == VerdictLevel.RED -> VerdictLevel.RED
            report.verdict == VerdictLevel.GREEN && match.matchedVerdict == VerdictLevel.YELLOW -> VerdictLevel.YELLOW
            else -> report.verdict
        }

        val updatedHeadline = when {
            escalatedVerdict == VerdictLevel.RED && report.verdict != VerdictLevel.RED -> {
                if (isVi) "Cảnh báo lặp lại — Dừng lại" else "Repeat Scam Match — Stop"
            }
            escalatedVerdict == VerdictLevel.YELLOW && report.verdict == VerdictLevel.GREEN -> {
                if (isVi) "Cẩn thận — Từng gặp trước đây" else "Be Very Careful — Seen Before"
            }
            else -> report.headline
        }

        return report.copy(
            verdict = escalatedVerdict,
            headline = updatedHeadline,
            redFlags = (listOf(alertFlag) + report.redFlags).distinct()
        )
    }

    fun computeHistoryInsights(items: List<ScanReport>): HistoryInsights {
        val suspicious = items.filter { it.verdict == VerdictLevel.RED || it.verdict == VerdictLevel.YELLOW }
        val topType = suspicious
            .groupingBy { it.scamType.trim() }
            .eachCount()
            .filterKeys { it.isNotBlank() }
            .maxByOrNull { it.value }
            ?.key

        val entityCounts = mutableMapOf<String, Int>()
        suspicious.forEach { report ->
            val artifacts = extractArtifacts(report.extractedText, report.links)
            artifacts.allKeys.forEach { key ->
                entityCounts[key] = (entityCounts[key] ?: 0) + 1
            }
        }
        val repeatEntities = entityCounts.count { it.value >= 2 }

        return HistoryInsights(
            totalChecks = items.size,
            threatsStopped = suspicious.size,
            topScamType = topType,
            repeatScammerEntities = repeatEntities
        )
    }

    fun buildRepeatEntityKeysForHistory(items: List<ScanReport>): Set<Long> {
        val suspicious = items.filter { it.verdict == VerdictLevel.RED || it.verdict == VerdictLevel.YELLOW }
        val entityToIds = mutableMapOf<String, MutableSet<Long>>()
        suspicious.forEach { report ->
            val artifacts = extractArtifacts(report.extractedText, report.links)
            artifacts.allKeys.forEach { key ->
                entityToIds.getOrPut(key) { mutableSetOf() }.add(report.id)
            }
        }
        return entityToIds.values
            .filter { it.size >= 2 }
            .flatten()
            .toSet()
    }

    private fun extractHostOrShortLink(rawUrl: String): String? {
        val cleaned = rawUrl.trim().lowercase(Locale.ROOT)
        if (cleaned.isBlank()) return null
        val noScheme = cleaned
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
        val host = noScheme.substringBefore('/').substringBefore('?').substringBefore(':')
        if (host.isBlank() || !host.contains('.')) return null
        if (host in SHORTENER_HOSTS) {
            val pathPart = noScheme.substringAfter('/', "").substringBefore('?').trim('/')
            return if (pathPart.isNotBlank()) "$host/$pathPart" else host
        }
        return host
    }
}
