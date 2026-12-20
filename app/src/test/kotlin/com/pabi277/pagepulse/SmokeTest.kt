package com.pabi277.pagepulse

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Phase-0 smoke test: proves the JVM test pipeline in CI actually executes
 * a test (a vacuous testDebugUnitTest run would hide a broken runner).
 * Real tests ride with their feature from phase 2 on.
 */
class SmokeTest {
    @Test
    fun `test pipeline executes and passes`() {
        assertEquals(4, 2 + 2)
    }
}
