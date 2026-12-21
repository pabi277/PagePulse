package com.pabi277.pagepulse.reaudit

import org.junit.Assert.assertEquals
import org.junit.Test

class ScoreDeltaTest {

    @Test
    fun `improved score reads as the north-star line`() {
        assertEquals(
            "Feel score improved 62 → 78 (+16) for news.ycombinator.com",
            ScoreDelta.message(62, 78, "https://news.ycombinator.com"),
        )
    }

    @Test
    fun `dropped score is reported honestly`() {
        assertEquals(
            "Feel score dropped 78 → 62 (-16) for example.com",
            ScoreDelta.message(78, 62, "https://example.com/path"),
        )
    }

    @Test
    fun `unchanged score says so`() {
        assertEquals(
            "Feel score unchanged at 70 for example.com",
            ScoreDelta.message(70, 70, "https://example.com"),
        )
    }

    @Test
    fun `missing previous score reports the new one`() {
        assertEquals(
            "Feel Score 81 for news.ycombinator.com",
            ScoreDelta.message(null, 81, "https://news.ycombinator.com/"),
        )
    }
}
