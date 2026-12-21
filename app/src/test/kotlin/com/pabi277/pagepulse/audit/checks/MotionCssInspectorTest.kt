package com.pabi277.pagepulse.audit.checks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionCssInspectorTest {

    @Test
    fun `parses valid 3d and css metrics and flags risks`() {
        val json = """
            {
              "transforms3d": 4,
              "preserve3d": 2,
              "perspectiveCount": 1,
              "webglCanvases": 1,
              "oversizedCanvases": 1,
              "activeAnimations": 3,
              "compositorProps": 5,
              "layoutThrashProps": 2,
              "backdropFilters": 5,
              "willChangeCount": 9,
              "modernCssFeatures": ["grid", ":has()"],
              "samples3d": ["DIV.card"]
            }
        """.trimIndent()
        val parsed = MotionCssInspector.parseReport(json)!!
        assertEquals(4, parsed.transforms3d)
        assertEquals(1, parsed.webglCanvases)
        val findings = MotionCssInspector.toFindings(parsed.copy(fps = 32, droppedFrames = 6))
        val ids = findings.map { it.id }.toSet()
        assertTrue("css-layout-animation" in ids)
        assertTrue("motion-webgl-oversized" in ids)
        assertTrue("css-backdrop-heavy" in ids)
        assertTrue("css-will-change-excess" in ids)
        assertTrue("motion-3d-detected" in ids)
        assertTrue("motion-fps-drop" in ids)
    }

    @Test
    fun `parses fps result and handles junk safely`() {
        val fps = MotionCssInspector.parseFps("""{"fps":58,"dropped":0,"frames":35}""")!!
        assertEquals(58, fps.fps)
        assertEquals(0, fps.dropped)
        assertNull(MotionCssInspector.parseReport(null))
        assertNull(MotionCssInspector.parseReport("{bad"))
        assertNull(MotionCssInspector.parseFps("null"))
    }
}
