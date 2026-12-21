package com.pabi277.pagepulse.audit.report

import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.ScoreResult
import com.pabi277.pagepulse.audit.checks.Severity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportBuilderTest {

    private fun score(total: Int = 74, gated: Boolean = false) = ScoreResult(
        dims = linkedMapOf(
            "spacing" to 6.0, "colour" to 8.0, "typography" to 8.0,
            "consistency" to 9.0, "state" to 9.0, "motion" to 4.0,
        ),
        total = total,
        motionGated = gated,
    )

    private fun input(
        findings: List<Finding> = defaultFindings,
        previous: PreviousAudit? = null,
        pageTitle: String? = "Example",
    ) = ReportInput(
        url = "https://example.com/path",
        pageTitle = pageTitle,
        createdAtEpochMs = 1_766_000_000_000,
        score = score(),
        findings = findings,
        shotNames = listOf("w360.png", "w390.png", "w430.png", "w1280.png"),
        transport = ReportTransport(httpError = "404 Not Found"),
        previous = previous,
    )

    private val defaultFindings = listOf(
        Finding("overflow-360", "spacing", Severity.ERROR, "Horizontal overflow at 360dp", 360),
        Finding("motion-no-reduced", "motion", Severity.WARN, "No prefers-reduced-motion rule"),
        Finding("hygiene-meta-desc", "state", Severity.INFO, "No meta description"),
    )

    @Test
    fun `report carries score dims findings shots and copy block`() {
        val html = ReportBuilder.build(input())
        assertTrue(html.contains("Feel Score"))
        assertTrue(html.contains("74"))
        assertTrue(html.contains("width:60%")) // spacing 6.0 → 60%
        assertTrue(html.contains("overflow-360"))
        assertTrue(html.contains("motion-no-reduced"))
        assertTrue(html.contains("hygiene-meta-desc"))
        assertTrue(html.contains("<img src=\"w360.png\""))
        assertTrue(html.contains("<img src=\"w1280.png\""))
        assertTrue(html.contains("Copy summary for AI"))
        assertTrue(html.contains("id=\"pp-ai\""))
        assertTrue(html.contains("navigator.clipboard"))
        assertTrue(html.contains("HTTP 404 Not Found"))
        // Self-contained: no external references.
        assertFalse(html.contains("http://"))
        assertFalse(html.contains("https://cdn"))
    }

    @Test
    fun `hostile text is html-escaped`() {
        val evil = input(
            findings = listOf(
                Finding(
                    "x", "state", Severity.WARN,
                    "<script>alert('xss')</script> & \"quotes\"",
                ),
            ),
            pageTitle = "<img src=x onerror=alert(1)>",
        )
        val html = ReportBuilder.build(evil)
        assertFalse(html.contains("<script>alert('xss')"))
        assertTrue(html.contains("&lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt;"))
        assertTrue(html.contains("&lt;img src=x onerror=alert(1)&gt;"))
        // The report's OWN copy script still exists.
        assertTrue(html.contains("navigator.clipboard"))
    }

    @Test
    fun `diff lists added and fixed findings with marks`() {
        val previous = PreviousAudit(
            feelScore = 62,
            findingIds = setOf("overflow-360", "stale-finding", "motion-no-reduced"),
        )
        val html = ReportBuilder.build(input(previous = previous))
        assertTrue(html.contains("Fix-Diff"))
        assertTrue(html.contains("62 → 74"))
        assertTrue(html.contains("(+12)"))
        assertTrue(html.contains("+ hygiene-meta-desc")) // new since last run
        assertTrue(html.contains("− stale-finding")) // fixed
        assertTrue(html.contains("2 unchanged")) // overflow-360 + motion-no-reduced
    }

    @Test
    fun `no previous audit means no diff section`() {
        val html = ReportBuilder.build(input(previous = null))
        assertFalse(html.contains("Fix-Diff vs previous audit"))
        assertFalse(html.contains("class=\"diff-score\""))
        val diff = ReportBuilder.diff(defaultFindings, null)
        assertTrue(diff == null)
    }

    @Test
    fun `ai summary carries url score findings and diff`() {
        val previous = PreviousAudit(feelScore = 62, findingIds = setOf("stale"))
        val summary = ReportBuilder.aiSummary(input(previous = previous))
        assertTrue(summary.contains("URL: https://example.com/path"))
        assertTrue(summary.contains("Feel Score: 74/100"))
        assertTrue(summary.contains("[overflow-360]"))
        assertTrue(summary.contains("1 error, 1 warn, 1 info"))
        assertTrue(summary.contains("62 → 74 (+12)"))
        assertTrue(summary.contains("Screenshots: w360.png"))
        assertTrue(summary.contains("HTTP 404"))
    }

    @Test
    fun `clean page still builds`() {
        val html = ReportBuilder.build(
            input(findings = emptyList(), pageTitle = null),
        )
        assertTrue(html.contains("No findings"))
        assertTrue(html.contains("Feel Score"))
        assertNotNull(ReportBuilder.aiSummary(input(findings = emptyList())))
    }

    @Test
    fun `inline base64 shots motion metrics and notes render safely`() {
        val html = ReportBuilder.build(
            input = input(),
            inlineImages = mapOf("w360.png" to "data:image/png;base64,AAAA"),
            motionReport = com.pabi277.pagepulse.audit.checks.MotionReport(
                transforms3d = 3,
                webglCanvases = 1,
                modernCssFeatures = listOf("grid"),
                fps = 55,
                droppedFrames = 1,
            ),
            pinnedNotes = listOf("Hero <jumps> on scroll"),
        )
        assertTrue(html.contains("data:image/png;base64,AAAA"))
        assertTrue(html.contains("3D &amp; CSS Performance"))
        assertTrue(html.contains("55 fps"))
        assertTrue(html.contains("Hero &lt;jumps&gt; on scroll"))
        val fixPrompt = ReportBuilder.findingFixPrompt(
            "https://example.com",
            Finding("overflow-360", "spacing", Severity.ERROR, "Overflow", 360),
        )
        assertTrue(fixPrompt.contains("360dp width"))
        assertTrue(fixPrompt.contains("overflow-360"))
    }

    @Test
    fun `multi page summaries broken links and deep vitals render safely`() {
        val html = ReportBuilder.build(
            input = input(),
            deepHealth = com.pabi277.pagepulse.audit.checks.DeepHealthReport(
                ttfbMs = 95,
                lcpMs = 1400,
                cls = 0.02,
                domNodes = 420,
                brokenImages = 1,
                missingAlt = 2,
                lowContrastCount = 1,
                stickyHeaderPct = 10,
            ),
            pages = listOf(
                com.pabi277.pagepulse.audit.crawl.PageAuditSummary("https://example.com/", "/", score = 90),
                com.pabi277.pagepulse.audit.crawl.PageAuditSummary(
                    url = "https://example.com/pricing",
                    path = "/pricing",
                    score = 62,
                    statusCode = 200,
                ),
            ),
            brokenLinks = listOf(
                com.pabi277.pagepulse.audit.crawl.BrokenLink("/", "https://example.com/404", "HTTP 404"),
            ),
        )
        assertTrue(html.contains("Crawled pages (2)"))
        assertTrue(html.contains("/pricing"))
        assertTrue(html.contains("Broken links (1)"))
        assertTrue(html.contains("HTTP 404"))
        assertTrue(html.contains("Web Vitals, SEO &amp; Contrast"))
    }

    @Test
    fun `manual multi-screen multi-site session emits unified single report and summary`() {
        val pages = listOf(
            com.pabi277.pagepulse.audit.crawl.PageAuditSummary(
                url = "https://pabi277.github.io/Jelet/",
                path = "/Jelet/",
                score = 88,
                statusCode = 200,
                shotName = "page-01-jelet.png",
                source = "manual",
            ),
            com.pabi277.pagepulse.audit.crawl.PageAuditSummary(
                url = "https://example.org/settings",
                path = "example.org/settings",
                score = 74,
                statusCode = 200,
                shotName = "page-02-settings.png",
                source = "manual",
            ),
        )
        val input = ReportInput(
            url = "https://pabi277.github.io/Jelet/",
            pageTitle = "JELET Study Hub",
            createdAtEpochMs = 1_700_000_000_000L,
            score = null,
            findings = emptyList(),
            shotNames = listOf("page-01-jelet.png", "page-02-settings.png"),
            transport = ReportTransport(),
            previous = null,
        )
        val html = ReportBuilder.build(
            input = input,
            inlineImages = mapOf("page-02-settings.png" to "data:image/png;base64,AAA"),
            pages = pages,
            runMode = "manual",
        )
        val summary = ReportBuilder.aiSummary(input = input, pages = pages, runMode = "manual")
        assertTrue(html.contains("Manual multi-screen session (2 screens)"))
        assertTrue(html.contains("Visited screens (2)"))
        assertTrue(html.contains("example.org/settings"))
        assertTrue(html.contains("data:image/png;base64,AAA"))
        val occ = html.split("data:image/png;base64,AAA").size - 1
        org.junit.Assert.assertEquals("inline image must not be duplicated", 1, occ)
        assertTrue(html.contains("embedded in the section above"))
        assertTrue(summary.contains("Visited pages & screens (2)"))
        assertTrue(summary.contains("page-02-settings.png"))
    }

    @Test
    fun `extra shots outside pagesSection still render once without duplicating page shots`() {
        val pages = listOf(
            com.pabi277.pagepulse.audit.crawl.PageAuditSummary(
                url = "https://example.com/",
                path = "/",
                score = 80,
                shotName = "w360.png",
            ),
            com.pabi277.pagepulse.audit.crawl.PageAuditSummary(
                url = "https://example.com/about",
                path = "/about",
                score = 78,
                shotName = "page-02-about.png",
            ),
        )
        val html = ReportBuilder.build(
            input = input().copy(shotNames = listOf("w360.png", "page-02-about.png", "w1280.png")),
            inlineImages = mapOf(
                "w360.png" to "data:image/png;base64,ONE",
                "page-02-about.png" to "data:image/png;base64,TWO",
                "w1280.png" to "data:image/png;base64,THREE",
            ),
            pages = pages,
        )
        org.junit.Assert.assertEquals(1, html.split("data:image/png;base64,ONE").size - 1)
        org.junit.Assert.assertEquals(1, html.split("data:image/png;base64,TWO").size - 1)
        org.junit.Assert.assertEquals(1, html.split("data:image/png;base64,THREE").size - 1)
        assertTrue(html.contains("Additional screenshots (1)"))
    }

    @Test
    fun `terminal workbook section renders assertions and escapes hostile text`() {
        val lines = listOf(
            com.pabi277.pagepulse.audit.CommandLine(1L, "resize 480 && assert errors == 0", isCommand = true),
            com.pabi277.pagepulse.audit.CommandLine(2L, "PASS — 0 console errors", isCommand = false, ok = true),
            com.pabi277.pagepulse.audit.CommandLine(3L, "FAIL — <script>xss</script>", isCommand = false, ok = false),
        )
        val html = ReportBuilder.build(input = input(), terminalLines = lines)
        val summary = ReportBuilder.aiSummary(input = input(), terminalLines = lines)
        assertTrue(html.contains("Terminal workbook"))
        assertTrue(html.contains("1 command(s)"))
        assertTrue(html.contains("term-cmd"))
        assertTrue(html.contains("term-pass"))
        assertTrue(html.contains("term-fail"))
        assertFalse(html.contains("<script>xss</script>"))
        assertTrue(html.contains("&lt;script&gt;xss&lt;/script&gt;"))
        assertTrue(summary.contains("Terminal workbook (1 cmd, 1 pass, 1 fail):"))
    }
}
