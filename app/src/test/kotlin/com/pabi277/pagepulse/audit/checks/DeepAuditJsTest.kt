package com.pabi277.pagepulse.audit.checks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepAuditJsTest {

    @Test
    fun `parses deep health report and produces findings`() {
        val json = """
            {
              "title": "Pricing",
              "metaDescription": false,
              "lang": "",
              "h1Count": 1,
              "headingSkips": 2,
              "domNodes": 1800,
              "ttfbMs": 120,
              "lcpMs": 3100,
              "cls": 0.22,
              "brokenImages": 1,
              "missingAlt": 3,
              "oversizedImages": 2,
              "missingFormLabels": 1,
              "lowContrastCount": 4,
              "stickyHeaderPct": 22,
              "internalLinks": ["https://example.com/about"],
              "externalLinks": ["https://github.com"]
            }
        """.trimIndent()
        val parsed = DeepAuditJs.parse(json)!!
        assertEquals(1800, parsed.domNodes)
        val ids = DeepAuditJs.toFindings(parsed, 390).map { it.id }.toSet()
        assertTrue("img-broken" in ids)
        assertTrue("img-missing-alt" in ids)
        assertTrue("a11y-contrast" in ids)
        assertTrue("layout-sticky-heavy" in ids)
        assertTrue("perf-lcp-slow" in ids)
        assertTrue("perf-cls-shift" in ids)
        assertTrue("perf-dom-large" in ids)
        assertTrue("seo-meta-desc" in ids)
        assertTrue("a11y-missing-lang" in ids)
    }

    @Test
    fun `handles corrupt json cleanly`() {
        assertNull(DeepAuditJs.parse(null))
        assertNull(DeepAuditJs.parse("{nope"))
    }

    @Test
    fun `link collector keeps hash router routes while skipping plain anchors`() {
        assertTrue(DeepAuditJs.JS_DEEP_HEALTH.contains("href[1] !== '/'"))
        assertTrue(DeepAuditJs.JS_DEEP_HEALTH.contains("href[1] !== '!'"))
    }
}
