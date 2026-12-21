package com.pabi277.pagepulse.budget

import android.graphics.BitmapFactory
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.ScoreResult
import com.pabi277.pagepulse.audit.checks.Severity
import com.pabi277.pagepulse.audit.report.PreviousAudit
import com.pabi277.pagepulse.audit.report.ReportBuilder
import com.pabi277.pagepulse.audit.report.ReportInput
import com.pabi277.pagepulse.audit.report.ReportPackager
import com.pabi277.pagepulse.audit.report.ReportTransport
import com.pabi277.pagepulse.audit.report.ScoreCardRenderer
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Budget gate (phase 7): report ≤5 s — build + score card + ZIP on a
 * realistic payload (60 findings, 4 screenshots). The exact ms prints to
 * the CI log; the assertion is the enforced budget.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ReportBudgetTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun realisticInput(): ReportInput {
        val dims = listOf("spacing", "colour", "typography", "consistency", "state", "motion")
        val sevs = Severity.entries
        val findings = (0 until 60).map { i ->
            Finding(
                id = "finding-$i",
                dim = dims[i % dims.size],
                severity = sevs[i % sevs.size],
                message = "Finding number $i with a message long enough to be realistic " +
                    "for a page that has plenty to say about itself.",
                widthDp = listOf(360, 390, 430, 1280)[i % 4],
            )
        }
        return ReportInput(
            url = "https://news.ycombinator.com/item?id=12345",
            pageTitle = "Hacker News",
            createdAtEpochMs = 1_766_000_000_000,
            score = ScoreResult(
                dims = dims.associateWith { 6.5 },
                total = 74,
                motionGated = false,
            ),
            findings = findings,
            shotNames = listOf("w360.png", "w390.png", "w430.png", "w1280.png"),
            transport = ReportTransport(
                httpError = null,
                redirectedTo = "https://news.ycombinator.com/",
                sslError = null,
                consoleErrors = listOf("Uncaught TypeError: x is not defined"),
            ),
            previous = PreviousAudit(feelScore = 62, findingIds = findings.take(55).map { it.id }.toSet()),
        )
    }

    @Test
    fun `report suite stays under the five second budget`() {
        val audit = tmp.newFolder("a-budget")
        val shots = File(audit, "shots").apply { mkdirs() }
        // Dummy screenshot bytes (the budget is generation, not decode).
        val png = ByteArray(200_000) { 1 }
        for (name in listOf("w360.png", "w390.png", "w430.png", "w1280.png")) {
            File(shots, name).writeBytes(png)
        }
        val input = realisticInput()

        val started = System.nanoTime()
        File(shots, "report.html").writeText(ReportBuilder.build(input))
        ScoreCardRenderer.render(input, File(shots, "score-card.png"))
        val zip = ReportPackager.packageAudit(audit)
        val elapsedMs = (System.nanoTime() - started) / 1_000_000

        println("REPORT_BUDGET_MS=$elapsedMs")
        assertTrue("report suite took ${elapsedMs}ms (budget 5000ms)", elapsedMs < 5_000)
        assertTrue(zip != null && zip.length() > 0)
        // Sanity: the card really rendered (not a blank frame).
        val card = BitmapFactory.decodeFile(File(shots, "score-card.png").absolutePath)
        assertTrue(card != null && card.width == 1080)
    }
}
