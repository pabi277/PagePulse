package com.pabi277.pagepulse.audit.checks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecksParseTest {

    @Test
    fun `parses a full payload`() {
        val json = """
            {"viewport":{"hasMeta":true,"content":"width=device-width, initial-scale=1"},
             "overflow":{"scrollW":500,"clientW":360,"over":true},
             "tap":{"count":40,"small":3,"sample":["A.menu","BUTTON.btn"]},
             "motion":{"transCount":5,"transitionAll":1,"keyframeBlocks":2,
                       "crossOriginSheets":1,"reducedMotionRule":false,
                       "transitions":[{"sel":".card","prop":"all","dur":"0.4s"}]},
             "a11y":{"imgs":10,"noAlt":2,"lang":"","h1":0,
                     "landmarks":{"main":false,"nav":true}},
             "contrast":{"checked":30,"low":4},
             "hygiene":{"title":"","metaDesc":false},
             "focusRule":false,"clippedText":3}
        """.trimIndent()
        val p = ChecksJs.parse(json)
        assertNotNull(p)
        assertEquals(true, p!!.overflow?.over)
        assertEquals(1, p.motion?.transitionAll)
        assertEquals(2, p.a11y?.noAlt)
        assertEquals(false, p.focusRule)
    }

    @Test
    fun `tolerates null and garbage`() {
        assertNull(ChecksJs.parse(null))
        assertNull(ChecksJs.parse(""))
        assertNull(ChecksJs.parse("null"))
        assertNull(ChecksJs.parse("not json at all"))
    }

    @Test
    fun `toFindings maps payload to stable ids at width`() {
        val p = ChecksJs.parse(
            """{"overflow":{"over":true,"scrollW":400,"clientW":360},
                "motion":{"transCount":1,"transitionAll":2,"reducedMotionRule":false},
                "a11y":{"imgs":1,"noAlt":1,"lang":"","h1":2,"landmarks":{"main":true}},
                "contrast":{"checked":10,"low":2},
                "hygiene":{"title":"","metaDesc":true},
                "focusRule":false,"clippedText":1}""",
        )!!
        val fs = ChecksJs.toFindings(p, 360)
        val ids = fs.map { it.id }
        assertTrue("overflow id is width-scoped", "overflow-360" in ids)
        assertTrue("motion id is width-independent", "motion-transition-all" in ids)
        assertTrue("a11y-lang present", "a11y-lang" in ids)
        assertTrue("h1=2 is info", fs.first { it.id == "a11y-h1" }.severity == Severity.INFO)
        assertEquals(360, fs.first { it.id == "overflow-360" }.widthDp)
        // id stability: same payload, other width → same width-free ids
        val fs2 = ChecksJs.toFindings(p, 430)
        assertTrue("overflow-430" in fs2.map { it.id })
        assertTrue("motion-transition-all" in fs2.map { it.id })
    }

    @Test
    fun `clean payload yields no findings`() {
        val p = ChecksJs.parse(
            """{"viewport":{"hasMeta":true,"content":"width=device-width"},
                "overflow":{"over":false},
                "tap":{"count":10,"small":0},
                "motion":{"transCount":0,"transitionAll":0,"reducedMotionRule":true},
                "a11y":{"imgs":1,"noAlt":0,"lang":"en","h1":1,"landmarks":{"main":true}},
                "contrast":{"checked":10,"low":0},
                "hygiene":{"title":"Hi","metaDesc":true},
                "focusRule":true,"clippedText":0}""",
        )!!
        assertEquals(emptyList<Finding>(), ChecksJs.toFindings(p, 360))
    }

    @Test
    fun `missing sections produce no findings but do not crash`() {
        val p = ChecksJs.parse("{}")!!
        assertEquals(emptyList<Finding>(), ChecksJs.toFindings(p, 360))
        assertFalse(ChecksJs.toFindings(p, 360).any { it.id == "state-focus-style" })
    }
}
