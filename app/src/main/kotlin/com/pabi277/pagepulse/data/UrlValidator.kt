package com.pabi277.pagepulse.data

import java.net.URI
import java.net.URISyntaxException

/**
 * Normalisation + validation for pasted/shared URLs. Pure JVM so the rules
 * are unit-testable without a device (AppFlow: tests with the feature).
 */
object UrlValidator {

    /** Returns a canonical http(s) URL, or null when the input can't be one. */
    fun normalize(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.any { it.isWhitespace() }) return null
        val withScheme = when {
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.contains("://") -> return null
            else -> "https://$trimmed"
        }
        val uri = try {
            URI(withScheme)
        } catch (_: URISyntaxException) {
            return null
        }
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host ?: return null
        if (!isPlausibleHost(host)) return null
        // Canonical form: lowercase scheme+host, keep the rest as typed.
        val rest = withScheme.substringAfter("://")
        val authority = rest.substringBefore('/')
        val path = rest.substring(authority.length)
        val lowerAuthority = authority.lowercase()
        return "$scheme://$lowerAuthority$path"
    }

    fun isValid(raw: String): Boolean = normalize(raw) != null

    fun hostOf(raw: String): String =
        normalize(raw)?.let {
            try {
                URI(it).host ?: it
            } catch (_: URISyntaxException) {
                it
            }
        } ?: raw

    private fun isPlausibleHost(host: String): Boolean {
        if (host.equals("localhost", ignoreCase = true)) return true
        if (host.startsWith("[") && host.endsWith("]")) return true // IPv6 literal
        val labels = host.split('.')
        if (labels.size < 2) return false
        return labels.all { it.isNotEmpty() && it.none { c -> c.isWhitespace() } }
    }
}
