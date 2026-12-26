package com.example.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.util.Locale

data class UrlResolutionResult(
    val originalUrl: String,
    val finalUrl: String,
    val hopCount: Int
)

/**
 * Safely traces HTTP 3xx redirects for shortened URLs (e.g., bit.ly, tinyurl)
 * WITHOUT downloading webpage HTML or running scripts.
 *
 * Security & Privacy Safeguards:
 * - Only inspects links whose host is in ScamRulesEngine.URL_SHORTENERS
 * - Manual redirect loop (`instanceFollowRedirects = false`, max 5 hops)
 * - Blocks localhost, private LAN IPs, link-local metadata IPs, and non-http(s) schemes
 * - Strict 2.5s connect/read timeouts and 4.5s total budget
 */
object UrlUnshortener {

    private const val TAG = "UrlUnshortener"
    private const val MAX_HOPS = 5
    private const val HOP_TIMEOUT_MS = 2_500
    private const val TOTAL_BUDGET_MS = 4_500L
    private const val SAFE_USER_AGENT = "ScamCheck-LinkPreview/1.0"

    suspend fun resolveShortenedLinks(links: List<LinkFinding>): Map<String, UrlResolutionResult> {
        val candidates = links
            .map { it.value.trim() }
            .filter { ScamRulesEngine.isShortenerUrl(it) }
            .distinct()
            .take(3)
        if (candidates.isEmpty()) return emptyMap()

        return withContext(Dispatchers.IO) {
            withTimeoutOrNull(TOTAL_BUDGET_MS) {
                val results = linkedMapOf<String, UrlResolutionResult>()
                candidates.forEach { rawUrl ->
                    val resolved = traceRedirectsSafely(rawUrl)
                    if (resolved != null) {
                        results[rawUrl] = resolved
                    }
                }
                results
            } ?: emptyMap()
        }
    }

    internal fun traceRedirectsSafely(rawUrl: String): UrlResolutionResult? {
        var current = normalizeHttpUrl(rawUrl) ?: return null
        if (!isPublicHttpUrl(current)) return null

        var hops = 0
        repeat(MAX_HOPS) {
            val nextUrl = fetchRedirectLocationOnly(current) ?: return@repeat
            val resolvedNext = resolveRelativeLocation(current, nextUrl) ?: return@repeat
            if (!isPublicHttpUrl(resolvedNext)) {
                Log.w(TAG, "Blocked unsafe/private redirect target")
                return if (hops > 0) UrlResolutionResult(rawUrl, current, hops) else null
            }
            if (resolvedNext == current) {
                return@repeat
            }
            current = resolvedNext
            hops++
        }

        val changed = !current.equals(normalizeHttpUrl(rawUrl), ignoreCase = true)
        return if (hops > 0 && changed) {
            UrlResolutionResult(
                originalUrl = rawUrl,
                finalUrl = current,
                hopCount = hops
            )
        } else {
            null
        }
    }

    private fun fetchRedirectLocationOnly(urlString: String): String? {
        val fromHead = probeSingleHop(urlString, method = "HEAD")
        if (fromHead.location != null) return fromHead.location
        if (fromHead.statusCode in listOf(403, 405, 501)) {
            return probeSingleHop(urlString, method = "GET").location
        }
        return null
    }

    private data class HopResponse(val statusCode: Int, val location: String?)

    private fun probeSingleHop(urlString: String, method: String): HopResponse {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as? HttpURLConnection) ?: return HopResponse(0, null)
            conn.instanceFollowRedirects = false
            conn.requestMethod = method
            conn.connectTimeout = HOP_TIMEOUT_MS
            conn.readTimeout = HOP_TIMEOUT_MS
            conn.setRequestProperty("User-Agent", SAFE_USER_AGENT)
            if (method == "GET") {
                conn.setRequestProperty("Range", "bytes=0-0")
            }
            conn.connect()
            val code = conn.responseCode
            val location = if (code in 300..399) {
                conn.getHeaderField("Location")?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }
            HopResponse(code, location)
        } catch (e: Exception) {
            Log.d(TAG, "Hop probe stopped for $urlString: ${e.message}")
            HopResponse(0, null)
        } finally {
            runCatching { conn?.inputStream?.close() }
            runCatching { conn?.errorStream?.close() }
            runCatching { conn?.disconnect() }
        }
    }

    internal fun normalizeHttpUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.contains("://") -> return null
            else -> "https://$trimmed"
        }
        return runCatching {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) {
                uri.toASCIIString()
            } else {
                null
            }
        }.getOrNull()
    }

    internal fun resolveRelativeLocation(baseUrl: String, location: String): String? =
        runCatching {
            val resolved = URI(baseUrl).resolve(location)
            val scheme = resolved.scheme?.lowercase(Locale.ROOT)
            if ((scheme == "http" || scheme == "https") && !resolved.host.isNullOrBlank()) {
                resolved.toASCIIString()
            } else {
                null
            }
        }.getOrNull()

    internal fun isPublicHttpUrl(urlString: String): Boolean {
        val uri = runCatching { URI(urlString) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("[")?.removeSuffix("]") ?: return false
        if (host.isBlank()) return false
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return false
        if (isPrivateOrLocalIpLiteral(host)) return false

        // Also check resolved DNS addresses when available to prevent DNS rebinding to LAN IPs
        val resolvedSafe = runCatching {
            InetAddress.getAllByName(host).none { addr ->
                addr.isAnyLocalAddress ||
                    addr.isLoopbackAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isSiteLocalAddress ||
                    addr.isMulticastAddress
            }
        }.getOrDefault(true)

        return resolvedSafe
    }

    internal fun isPrivateOrLocalIpLiteral(host: String): Boolean {
        if (host == "::1" || host == "0:0:0:0:0:0:0:1") return true
        if (host.startsWith("fe80:") || host.startsWith("fc") || host.startsWith("fd")) return true
        val parts = host.split('.')
        if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
            val a = parts[0].toInt()
            val b = parts[1].toInt()
            if (a == 0 || a == 10 || a == 127) return true
            if (a == 169 && b == 254) return true
            if (a == 172 && b in 16..31) return true
            if (a == 192 && b == 168) return true
            if (a == 100 && b in 64..127) return true
        }
        return false
    }
}
