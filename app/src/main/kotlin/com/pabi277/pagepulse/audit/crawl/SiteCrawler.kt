package com.pabi277.pagepulse.audit.crawl

import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.Score
import com.pabi277.pagepulse.audit.checks.Severity
import java.net.URI
import kotlinx.serialization.Serializable

/** Crawl strategy chosen on Home or via `crawl [n]` in Terminal. */
@Suppress("MagicNumber")
enum class CrawlMode(val label: String, val maxPages: Int, val maxDepth: Int) {
    SINGLE("Single", 1, 0),
    SMART("Smart 8", 8, 2),
    DEEP("Deep 20", 20, 3),
    CUSTOM("Custom", 25, 0),
}

@Serializable
data class PageAuditSummary(
    val url: String,
    val path: String,
    val depth: Int = 0,
    val statusCode: Int? = null,
    val title: String? = null,
    val h1Count: Int = 0,
    val score: Int? = null,
    val findingCount: Int = 0,
    val errorCount: Int = 0,
    val overflowWidths: List<Int> = emptyList(),
    val shotName: String? = null,
    val source: String = "auto",
    val host: String? = null,
)

@Serializable
data class BrokenLink(
    val sourcePage: String,
    val targetUrl: String,
    val status: String,
)

data class RobotsRules(
    val sitemaps: List<String> = emptyList(),
    val disallowed: List<String> = emptyList(),
)

/**
 * Pure Kotlin multi-page site discovery, URL normalization, safety blocklist,
 * template deduplication, and weighted Site Feel Score calculation.
 */
@Suppress("TooManyFunctions") // Focused URL, sitemap, template, and Site Score helpers
object SiteCrawler {

    private const val MAX_SITEMAP_URLS = 150
    private const val CRITICAL_PAGE_THRESHOLD = 40
    private const val CRITICAL_SITE_CAP = 65
    private const val WEAK_PAGE_THRESHOLD = 60
    private const val WEAK_SITE_CAP = 79
    private const val MAX_SLUG_PARTS = 2
    private const val NUMERIC_MIN_LEN = 2
    private const val HTTP_ERROR_MIN = 400
    private const val PORT_HTTP = 80
    private const val PORT_HTTPS = 443
    private const val MAX_SHOT_SLUG_LEN = 28
    private val NON_ALNUM = Regex("[^a-z0-9]+")

    private val BLOCKED_PATH_TOKENS = listOf(
        "logout", "log-out", "signout", "sign-out", "delete", "remove",
        "unsubscribe", "deactivate", "cancel-account", "checkout/confirm", "/pay/",
    )
    private val ASSET_EXT = Regex(
        "\\.(png|jpe?g|gif|webp|svg|ico|pdf|zip|tar|gz|mp4|webm|mp3|woff2?|css|js|json|xml|rss)$",
        RegexOption.IGNORE_CASE,
    )
    private val TRACKING_PARAMS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "fbclid", "gclid",
    )
    private val LOC_REGEX = Regex("<loc>\\s*([^<\\s]+)\\s*</loc>", RegexOption.IGNORE_CASE)
    private val NUMERIC_SEG = Regex("^\\d{$NUMERIC_MIN_LEN,}$")
    private val HEX_ID_SEG = Regex("^[a-f0-9-]{16,}$", RegexOption.IGNORE_CASE)
    private val YEAR_SLUG_SEG = Regex("^[a-z0-9]+-\\d{4}$", RegexOption.IGNORE_CASE)

    private val NON_HTTP_SCHEMES = listOf("mailto:", "tel:", "javascript:")

    /** True when [fragment] represents an SPA hash route (e.g. `/learn` or `!/docs`). */
    fun isHashRoute(fragment: String?): Boolean =
        fragment != null && (fragment.startsWith("/") || fragment.startsWith("!"))

    /** Resolve [rawHref] relative to [baseUrl], enforce same-origin, preserve `#/` SPA routes. */
    @Suppress("ReturnCount") // Guard-clause heavy URL normalization
    fun normalizeSameOrigin(baseUrl: String, rawHref: String): String? {
        val href = rawHref.trim()
        if (isIgnoredHref(href)) return null
        val base = runCatching { URI(baseUrl) }.getOrNull() ?: return null
        val resolved = runCatching { base.resolve(href) }.getOrNull() ?: return null
        val scheme = resolved.scheme?.lowercase() ?: return null
        if (!isSameHttpOrigin(scheme, base, resolved)) return null
        val fragment = normalizeHashRoute(resolved.rawFragment)
        val path = cleanNormalizedPath(resolved.rawPath, fragment)
        if (ASSET_EXT.containsMatchIn(path)) return null
        val query = stripTracking(resolved.rawQuery)
        return URI(scheme, null, resolved.host.lowercase(), resolved.port, path, query, fragment).toString()
    }

    private fun isIgnoredHref(href: String): Boolean {
        val isHashRouteHref = href.startsWith("#/") || href.startsWith("#!")
        return href.isEmpty() ||
            (href.startsWith("#") && !isHashRouteHref) ||
            NON_HTTP_SCHEMES.any { href.startsWith(it) }
    }

    private fun cleanNormalizedPath(raw: String?, fragment: String?): String {
        val p = raw?.takeIf { it.isNotEmpty() } ?: "/"
        return if (fragment != null && p.endsWith("/")) p else p.trimEnd('/').ifEmpty { "/" }
    }

    /** Human-readable path preserving SPA hash routes (`/Jelet/#/practice`). */
    fun displayPath(url: String): String = runCatching {
        val u = URI(url)
        val path = u.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        val frag = normalizeHashRoute(u.rawFragment)
        if (frag != null) "$path#$frag" else path
    }.getOrDefault(url)

    /** Label showing host when [pageUrl] belongs to a different site than [startUrl]. */
    fun pageLabel(startUrl: String, pageUrl: String): String {
        val startHost = runCatching { URI(startUrl).host?.lowercase()?.removePrefix("www.") }.getOrNull()
        val pageHost = runCatching { URI(pageUrl).host?.lowercase()?.removePrefix("www.") }.getOrNull()
        val path = displayPath(pageUrl)
        return if (!pageHost.isNullOrBlank() && pageHost != startHost) "$pageHost$path" else path
    }

    /** Stable, filesystem-safe screenshot filename for a crawled or manually visited screen. */
    fun pageShotFileName(index: Int, url: String): String {
        val slug = displayPath(url)
            .lowercase()
            .replace(NON_ALNUM, "-")
            .trim('-')
            .take(MAX_SHOT_SLUG_LEN)
            .ifEmpty { "home" }
        val num = index.coerceAtLeast(1).toString().padStart(2, '0')
        return "page-$num-$slug.png"
    }

    /** Canonical key for deduplicating visited pages/SPA routes (ignores plain anchors & tracking). */
    fun pageVisitKey(url: String): String {
        val u = runCatching { URI(url) }.getOrNull() ?: return url.trimEnd('/')
        val host = u.host?.lowercase()?.removePrefix("www.").orEmpty()
        val path = (u.rawPath?.takeIf { it.isNotEmpty() } ?: "/").trimEnd('/').ifEmpty { "/" }
        val frag = normalizeHashRoute(u.rawFragment).orEmpty()
        val query = stripTracking(u.rawQuery).orEmpty()
        return "$host$path?$query#$frag"
    }

    /** Candidate URLs for `robots.txt` / `sitemap.xml` (subpath first for GitHub Pages / sub-apps). */
    fun discoveryCandidates(startUrl: String, filename: String): List<String> {
        val uri = runCatching { URI(startUrl) }.getOrNull() ?: return emptyList()
        val scheme = uri.scheme?.lowercase() ?: return emptyList()
        if (scheme != "https" && scheme != "http") return emptyList()
        val host = uri.host ?: return emptyList()
        val port = if (uri.port > 0 && uri.port != PORT_HTTP && uri.port != PORT_HTTPS) ":${uri.port}" else ""
        val origin = "$scheme://$host$port"
        val rawPath = uri.rawPath.orEmpty()
        val dir = when {
            rawPath.isEmpty() || rawPath == "/" -> ""
            rawPath.endsWith("/") -> rawPath.trimEnd('/')
            else -> rawPath.substringBeforeLast('/').trimEnd('/')
        }
        return listOfNotNull(
            if (dir.isNotEmpty()) "$origin$dir/$filename" else null,
            "$origin/$filename",
        ).distinct()
    }

    /** True when navigating from [currentUrl] to [targetUrl] only changes the SPA `#/` fragment. */
    fun isSameDocumentHashChange(currentUrl: String, targetUrl: String): Boolean {
        val a = runCatching { URI(currentUrl) }.getOrNull() ?: return false
        val b = runCatching { URI(targetUrl) }.getOrNull() ?: return false
        val sameBase = a.scheme?.lowercase() == b.scheme?.lowercase() &&
            a.host?.lowercase() == b.host?.lowercase() &&
            a.port == b.port &&
            (a.rawPath ?: "/").trimEnd('/') == (b.rawPath ?: "/").trimEnd('/') &&
            a.rawQuery == b.rawQuery
        return sameBase && isHashRoute(b.rawFragment) && a.rawFragment != b.rawFragment
    }

    private fun isSameHttpOrigin(scheme: String, base: URI, resolved: URI): Boolean {
        if (scheme != "https" && scheme != "http") return false
        val baseHost = base.host?.lowercase()?.removePrefix("www.") ?: return false
        val resHost = resolved.host?.lowercase()?.removePrefix("www.") ?: return false
        return baseHost == resHost
    }

    /** True if URL path avoids destructive actions (logout, delete, pay, unsubscribe). */
    fun isSafePath(url: String, disallowedPrefixes: List<String> = emptyList()): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val path = (uri.rawPath ?: "/").lowercase()
        if (BLOCKED_PATH_TOKENS.any { path.contains(it) }) return false
        if (disallowedPrefixes.any { pref -> pref.isNotBlank() && path.startsWith(pref.lowercase()) }) return false
        return true
    }

    /** Extract `Sitemap:` hints and `Disallow:` prefixes for `User-agent: *`. */
    fun parseRobotsTxt(content: String): RobotsRules {
        val sitemaps = mutableListOf<String>()
        val disallowed = mutableListOf<String>()
        var appliesToAll = false
        for (raw in content.lineSequence()) {
            val line = raw.substringBefore('#').trim()
            if (line.isEmpty()) continue
            val lower = line.lowercase()
            when {
                lower.startsWith("sitemap:") -> sitemaps += line.substringAfter(':').trim()
                lower.startsWith("user-agent:") -> appliesToAll = line.substringAfter(':').trim() == "*"
                appliesToAll && lower.startsWith("disallow:") -> {
                    val p = line.substringAfter(':').trim()
                    if (p.isNotEmpty() && p != "/") disallowed += p
                }
            }
        }
        return RobotsRules(sitemaps = sitemaps.distinct(), disallowed = disallowed.distinct())
    }

    /** Extract `<loc>` URLs from XML `urlset` or `sitemapindex` (bounded, no XXE parser). */
    fun parseSitemapXml(xml: String): List<String> = LOC_REGEX
        .findAll(xml)
        .map { it.groupValues[1].replace("&amp;", "&").trim() }
        .filter { it.startsWith("http://") || it.startsWith("https://") }
        .distinct()
        .take(MAX_SITEMAP_URLS)
        .toList()

    /**
     * Collapse dynamic segments so Smart Crawl covers diverse templates first
     * (e.g. `/blog/hello-world` → `/blog/:slug`, `#/papers/jelet-2025` → `/#/papers/:slug`).
     */
    fun templateKey(url: String): String {
        val uri = runCatching { URI(url) }.getOrNull() ?: return "/"
        val baseSegs = normalizeTemplateSegments(uri.rawPath.orEmpty().trim('/'))
        val frag = normalizeHashRoute(uri.rawFragment)
        val fragPath = frag?.substringBefore('?')?.trim('/')
        if (fragPath.isNullOrEmpty()) {
            return if (baseSegs.isEmpty()) "/" else "/" + baseSegs.joinToString("/")
        }
        val fragSegs = normalizeTemplateSegments(fragPath)
        val prefix = if (baseSegs.isEmpty()) "" else "/" + baseSegs.joinToString("/")
        return "$prefix/#/" + fragSegs.joinToString("/")
    }

    private fun normalizeTemplateSegments(raw: String): List<String> {
        if (raw.isEmpty()) return emptyList()
        return raw.split('/').mapIndexed { idx, seg ->
            when {
                NUMERIC_SEG.matches(seg) || HEX_ID_SEG.matches(seg) -> ":id"
                idx >= 1 && (YEAR_SLUG_SEG.matches(seg) || seg.count { it == '-' } >= MAX_SLUG_PARTS) -> ":slug"
                else -> seg.lowercase()
            }
        }
    }

    private fun normalizeHashRoute(rawFragment: String?): String? {
        if (!isHashRoute(rawFragment)) return null
        val frag = rawFragment!!
        val route = frag.substringBefore('?').trimEnd('/').ifEmpty { "/" }
        val rawQ = if ('?' in frag) stripTracking(frag.substringAfter('?')) else null
        return if (rawQ != null) "$route?$rawQ" else route
    }

    /** Choose ordered crawl targets up to [mode.maxPages] covering distinct templates first. */
    fun selectTargets(
        startUrl: String,
        discovered: List<String>,
        disallowedPrefixes: List<String>,
        mode: CrawlMode,
        customUrls: List<String> = emptyList(),
    ): List<String> {
        val start = normalizeSameOrigin(startUrl, startUrl) ?: startUrl
        if (mode == CrawlMode.SINGLE) return listOf(start)
        if (mode == CrawlMode.CUSTOM) {
            return customUrls
                .mapNotNull { normalizeSameOrigin(startUrl, it) }
                .filter { isSafePath(it) }
                .distinct()
                .take(mode.maxPages)
                .ifEmpty { listOf(start) }
        }
        val pool = discovered
            .mapNotNull { normalizeSameOrigin(startUrl, it) }
            .filter { it != start && isSafePath(it, disallowedPrefixes) }
            .distinct()
        val picked = mutableListOf(start)
        val seenTemplates = mutableSetOf(templateKey(start))
        // Pass 1: one representative per unique template/section.
        for (url in pool) {
            if (picked.size >= mode.maxPages) break
            val key = templateKey(url)
            if (seenTemplates.add(key)) picked += url
        }
        // Pass 2: fill remaining budget with leftover safe pages.
        for (url in pool) {
            if (picked.size >= mode.maxPages) break
            if (url !in picked) picked += url
        }
        return picked
    }

    /**
     * Site Feel Score: average across audited pages, capped when any critical
     * page scores poorly so a broken `/pricing` can't hide behind the homepage.
     */
    fun siteScore(pages: List<PageAuditSummary>, fallback: Int?): Int? {
        val scored = pages.mapNotNull { it.score }
        if (scored.isEmpty()) return fallback
        val avg = scored.average().toInt()
        val min = scored.min()
        return when {
            min < CRITICAL_PAGE_THRESHOLD -> avg.coerceAtMost(CRITICAL_SITE_CAP)
            min < WEAK_PAGE_THRESHOLD -> avg.coerceAtMost(WEAK_SITE_CAP)
            else -> avg
        }
    }

    /** Detect cross-page defects: duplicate `<title>` tags, missing/duplicate `<h1>`, broken links. */
    fun crossPageFindings(pages: List<PageAuditSummary>, brokenLinks: List<BrokenLink>): List<Finding> = buildList {
        val byTitle = pages
            .filter { !it.title.isNullOrBlank() }
            .groupBy { it.title!!.trim().lowercase() }
            .filter { it.value.size > 1 }
        if (byTitle.isNotEmpty()) {
            add(
                Finding(
                    id = "seo-duplicate-titles",
                    dim = Score.DIM_CONSISTENCY,
                    severity = Severity.WARN,
                    message = "${byTitle.size} duplicate <title> tag(s) shared across crawled pages",
                ),
            )
        }
        val missingH1 = pages.count { it.h1Count == 0 }
        if (missingH1 > 0) {
            add(
                Finding(
                    id = "seo-missing-h1-pages",
                    dim = Score.DIM_TYPOGRAPHY,
                    severity = Severity.WARN,
                    message = "$missingH1 of ${pages.size} audited page(s) are missing an <h1> heading",
                ),
            )
        }
        val failingPages = pages.count { (it.statusCode ?: 0) >= HTTP_ERROR_MIN }
        if (failingPages > 0) {
            add(
                Finding(
                    id = "site-http-errors",
                    dim = Score.DIM_STATE,
                    severity = Severity.ERROR,
                    message = "$failingPages crawled page(s) returned HTTP 4xx/5xx error status",
                ),
            )
        }
        if (brokenLinks.isNotEmpty()) {
            add(
                Finding(
                    id = "site-broken-links",
                    dim = Score.DIM_STATE,
                    severity = Severity.WARN,
                    message = "${brokenLinks.size} broken link(s) detected across site",
                ),
            )
        }
    }

    private fun stripTracking(rawQuery: String?): String? {
        if (rawQuery.isNullOrBlank()) return null
        val kept = rawQuery.split('&')
            .filter { pair ->
                val k = pair.substringBefore('=').lowercase()
                k.isNotEmpty() && k !in TRACKING_PARAMS
            }
        return kept.takeIf { it.isNotEmpty() }?.joinToString("&")
    }
}
