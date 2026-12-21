package com.pabi277.pagepulse.audit.report

import android.graphics.BitmapFactory
import com.pabi277.pagepulse.audit.checks.ScoreResult
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ScoreCardRendererTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun input() = ReportInput(
        url = "https://news.ycombinator.com",
        pageTitle = "Hacker News",
        createdAtEpochMs = 1_766_000_000_000,
        score = ScoreResult(
            dims = linkedMapOf(
                "spacing" to 6.0, "colour" to 8.0, "typography" to 8.0,
                "consistency" to 9.0, "state" to 9.0, "motion" to 4.0,
            ),
            total = 74,
            motionGated = false,
        ),
        findings = emptyList(),
        shotNames = listOf("w360.png"),
        transport = ReportTransport(),
        previous = null,
    )

    @Test
    fun `renders a non-blank card png`() {
        val out = File(tmp.root, "score-card.png")
        ScoreCardRenderer.render(input(), out)
        assertTrue(out.exists())
        assertTrue(out.length() > 1_000)
        val bitmap = BitmapFactory.decodeFile(out.absolutePath)
        assertEquals(1080, bitmap.width)
        assertEquals(780, bitmap.height)
        // The card is not a flat frame: count pixels that differ from the
        // page background (0xFF0B1220).
        var nonBg = 0
        for (y in 0 until bitmap.height step 8) {
            for (x in 0 until bitmap.width step 8) {
                if (bitmap.getPixel(x, y) != 0xFF0B1220.toInt()) nonBg++
            }
        }
        assertTrue("card content pixels: $nonBg", nonBg > 500)
        bitmap.recycle()
    }

    @Test
    fun `missing score still renders`() {
        val out = File(tmp.root, "no-score.png")
        val noScore = input().copy(score = null)
        ScoreCardRenderer.render(noScore, out)
        assertTrue(out.exists())
        assertTrue(out.length() > 1_000)
    }
}
