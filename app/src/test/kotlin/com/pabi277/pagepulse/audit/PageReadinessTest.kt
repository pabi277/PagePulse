package com.pabi277.pagepulse.audit

import com.pabi277.pagepulse.audit.PageReadiness.ReadinessSnapshot
import com.pabi277.pagepulse.audit.PageReadiness.ReadinessVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageReadinessTest {

    @Test
    fun `parses readiness json and rejects garbage`() {
        val snap = PageReadiness.parseSnapshot(
            """{"rs":"complete","textLen":120,"media":2,"pendingImgs":1,"fonts":"loaded","elCount":50,"scrollH":900}""",
        )
        assertNotNull(snap)
        assertEquals("complete", snap?.rs)
        assertEquals(1, snap?.pendingImgs)
        assertTrue(snap?.hasVisibleContent == true)
        assertNull(PageReadiness.parseSnapshot(""))
        assertNull(PageReadiness.parseSnapshot("{bad-json"))
    }

    @Test
    fun `waits for spa content media fonts and stable dom before ready`() {
        val loading = ReadinessSnapshot(rs = "loading", textLen = 0, elCount = 0)
        assertEquals(ReadinessVerdict.WAITING_DOCUMENT, PageReadiness.evaluate(loading, 20, 0, 500L))

        val emptyShell = ReadinessSnapshot(rs = "complete", textLen = 0, media = 0, elCount = 2, scrollH = 100)
        assertEquals(ReadinessVerdict.WAITING_CONTENT, PageReadiness.evaluate(emptyShell, 100, 3, 2_000L))

        val pendingImg = ReadinessSnapshot(rs = "complete", textLen = 100, pendingImgs = 2, elCount = 40)
        assertEquals(ReadinessVerdict.WAITING_MEDIA, PageReadiness.evaluate(pendingImg, 100, 2, 1_500L))

        val loadingFonts = ReadinessSnapshot(rs = "complete", textLen = 100, fonts = "loading", elCount = 40)
        assertEquals(ReadinessVerdict.WAITING_MEDIA, PageReadiness.evaluate(loadingFonts, 100, 2, 1_000L))

        val unstable = ReadinessSnapshot(rs = "complete", textLen = 100, fonts = "loaded", elCount = 40)
        assertEquals(ReadinessVerdict.WAITING_STABLE, PageReadiness.evaluate(unstable, 100, 1, 1_000L))

        val ready = ReadinessSnapshot(rs = "complete", textLen = 100, fonts = "loaded", elCount = 40)
        assertEquals(ReadinessVerdict.READY, PageReadiness.evaluate(ready, 100, 2, 1_000L))
    }

    @Test
    fun `handles slow trackers stuck in interactive and minimal valid pages`() {
        val interactive = ReadinessSnapshot(rs = "interactive", textLen = 200, fonts = "loaded", elCount = 45)
        assertEquals(ReadinessVerdict.WAITING_DOCUMENT, PageReadiness.evaluate(interactive, 70, 2, 1_000L))
        assertEquals(ReadinessVerdict.READY, PageReadiness.evaluate(interactive, 95, 3, 4_500L))

        val minimal = ReadinessSnapshot(rs = "complete", textLen = 4, media = 0, elCount = 2, scrollH = 40)
        assertEquals(ReadinessVerdict.READY, PageReadiness.evaluate(minimal, 100, 3, 9_000L))

        val prev = ReadinessSnapshot(rs = "complete", textLen = 100, media = 1, elCount = 30)
        val same = prev.copy()
        val changed = prev.copy(elCount = 32)
        assertTrue(PageReadiness.isStableStep(prev, same))
        assertFalse(PageReadiness.isStableStep(prev, changed))
    }

    @Test
    fun `detects uniform blank white frames while allowing tiny content`() {
        val allWhite = IntArray(768) { 0xFFFFFFFF.toInt() }
        assertTrue(PageReadiness.isUniformSamples(allWhite))

        val almostWhite = IntArray(768) { 0xFFFFFFFF.toInt() }
        almostWhite[100] = 0xFFFEFEFE.toInt()
        assertTrue(PageReadiness.isUniformSamples(almostWhite))

        val withContent = IntArray(768) { 0xFFFFFFFF.toInt() }
        for (i in 100..115) withContent[i] = 0xFF112233.toInt()
        assertFalse(PageReadiness.isUniformSamples(withContent))

        assertTrue(PageReadiness.isUniformSamples(IntArray(0)))
    }

    @Test
    fun `waits for spa loading placeholders and detects stale content sig or duplicate frames`() {
        val parsed = PageReadiness.parseSnapshot(
            """{"rs":"complete","textLen":68,"media":5,"elCount":30,"scrollH":800,""" +
                """"loading":true,"contentSig":"Learn|Loading 42-unit JELET syllabus..."}""",
        )
        assertNotNull(parsed)
        assertTrue(parsed!!.loading)
        assertEquals("Learn|Loading 42-unit JELET syllabus...", parsed.contentSig)
        assertEquals(ReadinessVerdict.WAITING_CONTENT, PageReadiness.evaluate(parsed, 100, 3, 2_000L))
        assertEquals(
            ReadinessVerdict.WAITING_CONTENT,
            PageReadiness.evaluate(parsed.copy(rs = "interactive"), 100, 4, 5_000L),
        )
        assertEquals(ReadinessVerdict.READY, PageReadiness.evaluate(parsed, 100, 3, 10_500L))

        val loaded = parsed.copy(loading = false, contentSig = "Practice|Select a quiz mode")
        assertFalse(PageReadiness.isStableStep(parsed, loaded))
        assertEquals(ReadinessVerdict.READY, PageReadiness.evaluate(loaded, 100, 2, 1_000L))

        val frameA = IntArray(384) { i -> if (i % 7 == 0) 0xFF102030.toInt() else 0xFFFFFFFF.toInt() }
        val frameADup = frameA.copyOf()
        val frameB = IntArray(384) { i -> if (i % 5 == 0) 0xFF00AA88.toInt() else 0xFFEEEEEE.toInt() }
        assertTrue(PageReadiness.isSameFrameSamples(frameA, frameADup))
        assertFalse(PageReadiness.isSameFrameSamples(frameA, frameB))
        assertFalse(PageReadiness.isSameFrameSamples(null, frameA))
    }
}
