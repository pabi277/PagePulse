package com.pabi277.pagepulse.audit.crawl

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight background fetcher for `robots.txt`, `sitemap.xml`, and HTTP
 * status probes (strict 5 s timeouts, bounded body size, HTTPS preferred).
 */
object SiteFetcher {

    private const val TIMEOUT_MS = 5_000
    private const val MAX_BODY_CHARS = 200_000
    private const val MAX_PROBE_LINKS = 20
    private const val USER_AGENT = "PagePulse-Inspector/0.1"
    private const val HTTP_ERROR_MIN = 400
    private const val HTTP_METHOD_NOT_ALLOWED = 405
    private const val HTTP_OK_MIN = 200
    private const val HTTP_OK_MAX = 299
    private const val MAX_SITEMAP_CANDIDATES = 3
    private const val MAX_NESTED_SITEMAPS = 2
    private const val PORT_HTTP = 80
    private const val PORT_HTTPS = 443

    suspend fun discover(startUrl: String): Pair<RobotsRules, List<String>> = withContext(Dispatchers.IO) {
        val origin = originOf(startUrl) ?: return@withContext RobotsRules() to emptyList()
        val robotsText = fetchText("$origin/robots.txt").orEmpty()
        val rules = SiteCrawler.parseRobotsTxt(robotsText)
        val sitemapCandidates = (rules.sitemaps + "$origin/sitemap.xml").distinct()
        val urls = mutableListOf<String>()
        for (sm in sitemapCandidates.take(MAX_SITEMAP_CANDIDATES)) {
            if (urls.isNotEmpty()) break
            val xml = fetchText(sm)
            if (xml != null) {
                val entries = SiteCrawler.parseSitemapXml(xml)
                val nested = entries.filter { it.endsWith(".xml", ignoreCase = true) }.take(MAX_NESTED_SITEMAPS)
                if (nested.isNotEmpty()) {
                    nested.forEach { child ->
                        fetchText(child)?.let { urls += SiteCrawler.parseSitemapXml(it) }
                    }
                } else {
                    urls += entries
                }
            }
        }
        rules to urls.distinct()
    }

    /** Check HTTP status of a bounded list of links and return broken ones. */
    suspend fun checkLinks(sourcePage: String, links: List<String>): List<BrokenLink> = withContext(Dispatchers.IO) {
        links.distinct().take(MAX_PROBE_LINKS).mapNotNull { url ->
            val code = headOrGetStatus(url)
            when {
                code == null -> BrokenLink(sourcePage, url, "unreachable")
                code >= HTTP_ERROR_MIN -> BrokenLink(sourcePage, url, "HTTP $code")
                else -> null
            }
        }
    }

    private fun originOf(url: String): String? = runCatching {
        val u = URI(url)
        val scheme = u.scheme?.lowercase() ?: return@runCatching null
        if (scheme != "https" && scheme != "http") return@runCatching null
        val host = u.host ?: return@runCatching null
        val port = if (u.port > 0 && u.port != PORT_HTTP && u.port != PORT_HTTPS) ":${u.port}" else ""
        "$scheme://$host$port"
    }.getOrNull()

    private fun fetchText(url: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            if (conn.responseCode !in HTTP_OK_MIN..HTTP_OK_MAX) return@runCatching null
            conn.inputStream.bufferedReader().use { reader ->
                val buf = CharArray(MAX_BODY_CHARS)
                val n = reader.read(buf)
                if (n > 0) String(buf, 0, n) else ""
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun headOrGetStatus(url: String): Int? = runCatching {
        val head = probeStatus(url, "HEAD")
        if (head == HTTP_METHOD_NOT_ALLOWED) probeStatus(url, "GET") else head
    }.getOrNull()

    private fun probeStatus(url: String, method: String): Int {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
        }
        return try {
            conn.responseCode
        } finally {
            conn.disconnect()
        }
    }
}
