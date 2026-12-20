package com.pabi277.pagepulse.audit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageWalkerTest {

    @Test
    fun `plan is deterministic and safety-shaped`() {
        val plan = PageWalker.plan()
        assertEquals(
            listOf(
                "observe", "scroll", "scroll", "scroll", "scroll",
                "find-menu", "tap-menu", "scroll", "observe",
            ),
            plan.map { it.kind },
        )
        // No step may ever be a form/typing action.
        assertTrue(plan.none { it.kind in setOf("type", "submit", "input", "login", "purchase") })
    }

    @Test
    fun `overflow note parses true payload`() {
        val note = PageWalker.overflowNote("""{"overflow":true,"scrollW":500,"clientW":360}""")
        assertEquals("horizontal overflow at current width", note)
    }

    @Test
    fun `overflow note parses false payload`() {
        val note = PageWalker.overflowNote("""{"overflow":false,"scrollW":360,"clientW":360}""")
        assertEquals("no horizontal overflow", note)
    }

    @Test
    fun `overflow note handles null and garbage`() {
        assertEquals("overflow check unavailable", PageWalker.overflowNote(null))
        assertEquals("overflow check unavailable", PageWalker.overflowNote(""))
        assertEquals("overflow check unparseable", PageWalker.overflowNote("whatever"))
    }

    @Test
    fun `tap menu results map to safe notes`() {
        assertEquals("safe menu candidate tapped", PageWalker.tapMenuResult("clicked").first)
        assertEquals("menu candidate vanished before tap", PageWalker.tapMenuResult("gone").first)
        assertEquals("no safe menu candidate found", PageWalker.tapMenuResult("-1").first)
        assertEquals("menu tap failed", PageWalker.tapMenuResult("boom").first)
    }

    @Test
    fun `scroll js targets fraction of page height`() {
        val js = PageWalker.jsScrollTo(0.25)
        assertTrue(js.contains("0.25"))
        assertTrue(js.startsWith("window.scrollTo"))
    }

    @Test
    fun `manual scroll entry carries position`() {
        val e = PageWalker.manualScrollEntry(12_000, 400, 2_000)
        assertEquals("manual-scroll", e.action)
        assertEquals("y=400/2000", e.note)
        assertTrue(e.ok)
        assertEquals(12_000L, e.elapsedMs)
    }

    @Test
    fun `menu js never touches forms`() {
        assertFalse(PageWalker.JS_FIND_MENU.contains("form.submit"))
        assertFalse(PageWalker.JS_TAP_MENU.contains("submit"))
        assertTrue(PageWalker.JS_FIND_MENU.contains("forms[f].contains(el)"))
    }
}
