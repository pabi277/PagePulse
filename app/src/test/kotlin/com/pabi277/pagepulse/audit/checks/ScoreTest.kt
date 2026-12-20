package com.pabi277.pagepulse.audit.checks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreTest {

    private fun f(id: String, dim: String, sev: Severity) =
        Finding(id = id, dim = dim, severity = sev, message = id)

    @Test
    fun `clean page scores 100 with all dims at 10`() {
        val r = Score.compute(emptyList())
        assertEquals(100, r.total)
        assertEquals(Score.ALL_DIMS.associateWith { 10.0 }, r.dims)
        assertEquals(false, r.motionGated)
    }

    @Test
    fun `every dim present even with unrelated findings only`() {
        val r = Score.compute(listOf(f("a", Score.DIM_COLOUR, Severity.WARN)))
        assertEquals(Score.ALL_DIMS.toSet(), r.dims.keys)
        assertEquals(9.0, r.dims.getValue(Score.DIM_COLOUR), 0.001)
        assertEquals(10.0, r.dims.getValue(Score.DIM_SPACING), 0.001)
    }

    @Test
    fun `error warns infos deduct by table`() {
        val r = Score.compute(
            listOf(
                f("e", Score.DIM_SPACING, Severity.ERROR),
                f("w", Score.DIM_SPACING, Severity.WARN),
                f("i", Score.DIM_SPACING, Severity.INFO),
            ),
        )
        // 10 - 2 - 1 - 0.5 = 6.5
        assertEquals(6.5, r.dims.getValue(Score.DIM_SPACING), 0.001)
    }

    @Test
    fun `dim floors at zero`() {
        val findings = (1..8).map { f("e$it", Score.DIM_TYPOGRAPHY, Severity.ERROR) }
        val r = Score.compute(findings)
        assertEquals(0.0, r.dims.getValue(Score.DIM_TYPOGRAPHY), 0.001)
    }

    @Test
    fun `motion error gates total to 70 and motion dim to 4`() {
        val r = Score.compute(
            listOf(
                f("m1", Score.DIM_MOTION, Severity.ERROR),
                f("s1", Score.DIM_SPACING, Severity.ERROR),
            ),
        )
        assertTrue(r.motionGated)
        assertTrue(r.dims.getValue(Score.DIM_MOTION) <= 4.0)
        assertTrue("total ${r.total} must be <= 70", r.total <= Score.TOTAL_CAP_MOTION_ERROR)
    }

    @Test
    fun `motion warn gates total to 85`() {
        val r = Score.compute(listOf(f("m1", Score.DIM_MOTION, Severity.WARN)))
        assertTrue(r.motionGated)
        assertTrue(r.dims.getValue(Score.DIM_MOTION) <= 7.0)
        assertTrue(r.total <= Score.TOTAL_CAP_MOTION_WARN)
    }

    @Test
    fun `good page with minor issues stays high but under 100`() {
        val r = Score.compute(
            listOf(
                f("h1", Score.DIM_CONSISTENCY, Severity.INFO),
                f("meta", Score.DIM_STATE, Severity.INFO),
            ),
        )
        assertTrue(r.total in 90..99)
        assertEquals(false, r.motionGated)
    }

    @Test
    fun `total is always within zero to one hundred`() {
        val worst = Score.ALL_DIMS.flatMap { dim ->
            (1..9).map { f("$dim$it", dim, Severity.ERROR) }
        }
        val r = Score.compute(worst)
        assertTrue(r.total in 0..100)
        assertTrue(r.dims.values.all { it >= 0.0 && it <= 10.0 })
    }
}
