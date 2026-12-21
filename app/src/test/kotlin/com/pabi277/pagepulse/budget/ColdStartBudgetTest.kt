package com.pabi277.pagepulse.budget

import com.pabi277.pagepulse.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Cold-start tripwire (phase 7): the ≤2 s target is an on-device A35
 * number (measured in phase 8 with `adb am start -W`); under Robolectric
 * we guard against pathological regressions — main-thread work that would
 * ANR on a real device. 15 s here ≈ "nothing heavy runs at startup".
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ColdStartBudgetTest {

    @Test
    fun `startup has no heavy main thread work`() {
        RuntimeEnvironment.getApplication() // warm the sandbox
        val started = System.nanoTime()
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java)
        controller.setup()
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        println("COLD_START_PROXY_MS=$elapsedMs")
        assertTrue("startup proxy took ${elapsedMs}ms", elapsedMs < 15_000)
        controller.get()
    }
}
