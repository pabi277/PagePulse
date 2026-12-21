package com.pabi277.pagepulse.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoreTrendTest {

    private val base = System.currentTimeMillis()

    @Test
    fun `delta compares against the previous audit of the same url`() {
        val older = AuditRecord("a", "https://x.com", base - 1000, 62, 5)
        val newer = AuditRecord("b", "https://x.com", base, 78, 9)
        val other = AuditRecord("c", "https://y.com", base - 500, 30, 1)
        assertEquals(16, ScoreTrend.delta(listOf(older, newer, other), newer))
        assertNull(ScoreTrend.delta(listOf(older, newer, other), older))
    }

    @Test
    fun `null when either side lacks a score`() {
        val older = AuditRecord("a", "https://x.com", base - 1000, null, 5)
        val newer = AuditRecord("b", "https://x.com", base, 78, 9)
        assertNull(ScoreTrend.delta(listOf(older, newer), newer))
        val noScore = AuditRecord("c", "https://x.com", base + 1, null, 0)
        assertNull(ScoreTrend.delta(listOf(older, newer, noScore), noScore))
    }

    @Test
    fun `null when there is no earlier audit of that url`() {
        val only = AuditRecord("a", "https://x.com", base, 70, 3)
        assertNull(ScoreTrend.delta(listOf(only), only))
    }

    @Test
    fun `negative delta when the score fell`() {
        val older = AuditRecord("a", "https://x.com", base - 1000, 90, 5)
        val newer = AuditRecord("b", "https://x.com", base, 71, 12)
        assertEquals(-19, ScoreTrend.delta(listOf(older, newer), newer))
    }
}
