package com.pabi277.pagepulse.audit.crawl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteCrawlerTest {

    @Test
    fun `normalizes same origin urls and strips tracking params`() {
        assertEquals(
            "https://example.com/pricing?plan=pro",
            SiteCrawler.normalizeSameOrigin(
                "https://example.com/",
                "/pricing?plan=pro&utm_source=x&fbclid=1#top",
            ),
        )
        assertNull(SiteCrawler.normalizeSameOrigin("https://example.com/", "https://other.org/about"))
        assertNull(SiteCrawler.normalizeSameOrigin("https://example.com/", "mailto:a@b.com"))
        assertNull(SiteCrawler.normalizeSameOrigin("https://example.com/", "/logo.png"))
    }

    @Test
    fun `blocks destructive paths and parses robots and sitemap`() {
        assertFalse(SiteCrawler.isSafePath("https://example.com/account/logout"))
        assertFalse(SiteCrawler.isSafePath("https://example.com/admin/panel", listOf("/admin")))
        assertTrue(SiteCrawler.isSafePath("https://example.com/pricing", listOf("/admin")))

        val rules = SiteCrawler.parseRobotsTxt(
            """
            User-agent: *
            Disallow: /private/
            Sitemap: https://example.com/sitemap.xml
            """.trimIndent(),
        )
        assertEquals(listOf("https://example.com/sitemap.xml"), rules.sitemaps)
        assertEquals(listOf("/private/"), rules.disallowed)

        val urls = SiteCrawler.parseSitemapXml(
            "<urlset><url><loc>https://example.com/</loc></url>" +
                "<url><loc>https://example.com/docs?a=1&amp;b=2</loc></url></urlset>",
        )
        assertEquals(listOf("https://example.com/", "https://example.com/docs?a=1&b=2"), urls)
    }

    @Test
    fun `samples diverse templates before duplicate blog slugs`() {
        val discovered = listOf(
            "https://example.com/blog/first-cool-post",
            "https://example.com/blog/second-cool-post",
            "https://example.com/blog/third-cool-post",
            "https://example.com/pricing",
            "https://example.com/about",
        )
        val picked = SiteCrawler.selectTargets(
            startUrl = "https://example.com/",
            discovered = discovered,
            disallowedPrefixes = emptyList(),
            mode = CrawlMode.SMART,
        )
        assertEquals("https://example.com/", picked[0])
        assertEquals("https://example.com/blog/first-cool-post", picked[1])
        assertEquals("https://example.com/pricing", picked[2])
        assertEquals("https://example.com/about", picked[3])
    }

    @Test
    fun `caps site score when any critical page is weak and flags cross page defects`() {
        val pages = listOf(
            PageAuditSummary("https://example.com/", "/", title = "Home", h1Count = 1, score = 95),
            PageAuditSummary(
                url = "https://example.com/pricing",
                path = "/pricing",
                title = "Home",
                h1Count = 0,
                score = 35,
                statusCode = 500,
            ),
        )
        val score = SiteCrawler.siteScore(pages, null)!!
        assertEquals(65, score)
        val ids = SiteCrawler.crossPageFindings(
            pages,
            listOf(BrokenLink("/", "https://example.com/dead", "HTTP 404")),
        ).map { it.id }.toSet()
        assertTrue("seo-duplicate-titles" in ids)
        assertTrue("seo-missing-h1-pages" in ids)
        assertTrue("site-http-errors" in ids)
        assertTrue("site-broken-links" in ids)
    }

    @Test
    fun `supports subpath discovery and hash-router spa routes for github pages`() {
        val home = "https://pabi277.github.io/Jelet/"
        assertEquals(
            listOf(
                "https://pabi277.github.io/Jelet/robots.txt",
                "https://pabi277.github.io/robots.txt",
            ),
            SiteCrawler.discoveryCandidates(home, "robots.txt"),
        )
        assertEquals(
            "https://pabi277.github.io/Jelet/#/practice",
            SiteCrawler.normalizeSameOrigin(home, "#/practice"),
        )
        assertEquals(
            "https://pabi277.github.io/Jelet/#/learn?subject=MATH",
            SiteCrawler.normalizeSameOrigin(home, "#/learn?subject=MATH&utm_source=test"),
        )
        assertNull(SiteCrawler.normalizeSameOrigin(home, "#appMain"))
        assertEquals("/Jelet/#/practice", SiteCrawler.displayPath("https://pabi277.github.io/Jelet/#/practice"))
        assertTrue(
            SiteCrawler.isSameDocumentHashChange(
                home,
                "https://pabi277.github.io/Jelet/#/practice",
            ),
        )
        assertEquals(
            "/jelet/#/papers/:slug",
            SiteCrawler.templateKey("https://pabi277.github.io/Jelet/#/papers/jelet-2025"),
        )
        val picked = SiteCrawler.selectTargets(
            startUrl = home,
            discovered = listOf(
                "https://pabi277.github.io/Jelet/#/papers/jelet-2025",
                "https://pabi277.github.io/Jelet/#/papers/jelet-2024",
                "https://pabi277.github.io/Jelet/#/learn",
                "https://pabi277.github.io/Jelet/#/practice",
                "https://pabi277.github.io/Jelet/#/papers",
                "https://pabi277.github.io/Jelet/#/you",
                "https://pabi277.github.io/Jelet/#/formulas",
            ),
            disallowedPrefixes = emptyList(),
            mode = CrawlMode.SMART,
        )
        assertEquals(8, picked.size)
        assertEquals("https://pabi277.github.io/Jelet/#/learn", picked[2])
        assertEquals("https://pabi277.github.io/Jelet/#/formulas", picked[6])
    }

    @Test
    fun `builds stable shot filenames, cross-site labels, and visit dedupe keys`() {
        val home = "https://pabi277.github.io/Jelet/"
        val practice = "https://pabi277.github.io/Jelet/#/practice"
        val external = "https://developer.mozilla.org/en-US/docs/Web"
        assertEquals("page-03-jelet-practice.png", SiteCrawler.pageShotFileName(3, practice))
        assertEquals("/Jelet/#/practice", SiteCrawler.pageLabel(home, practice))
        assertEquals("developer.mozilla.org/en-US/docs/Web", SiteCrawler.pageLabel(home, external))
        assertEquals(
            SiteCrawler.pageVisitKey(home),
            SiteCrawler.pageVisitKey("https://pabi277.github.io/Jelet/?utm_source=x#top"),
        )
        assertTrue(SiteCrawler.pageVisitKey(home) != SiteCrawler.pageVisitKey(practice))
    }
}
