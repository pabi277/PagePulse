package com.pabi277.pagepulse.audit.report

import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.Score
import com.pabi277.pagepulse.audit.checks.Severity
import com.pabi277.pagepulse.data.AuditIndex
import java.io.File
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Assembles the phase-5 artifact set for one audit and locates the
 * Fix-Diff baseline. Everything is tolerant: a failure returns false and
 * the caller keeps the score without share buttons.
 */
object ReportSuite {

    private val findingsJson = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private const val CONSOLE_EXAMPLE_LEN = 80

    /** Transport + console signals as findings (state dim, stable ids). */
    fun transportFindings(
        httpError: String?,
        redirectedTo: String?,
        sslError: String?,
        consoleErrors: List<String>,
    ): List<Finding> = buildList {
        redirectedTo?.let { rt ->
            add(
                Finding(
                    id = "transport-redirect",
                    dim = Score.DIM_STATE,
                    severity = Severity.INFO,
                    message = "Page redirected during load (ended at $rt)",
                ),
            )
        }
        httpError?.let { he ->
            add(
                Finding(
                    id = "transport-http",
                    dim = Score.DIM_STATE,
                    severity = Severity.ERROR,
                    message = "HTTP error loading page: $he",
                ),
            )
        }
        sslError?.let { se ->
            add(
                Finding(
                    id = "transport-ssl",
                    dim = Score.DIM_STATE,
                    severity = Severity.ERROR,
                    message = "SSL error loading page (load aborted): $se",
                ),
            )
        }
        if (consoleErrors.isNotEmpty()) {
            add(
                Finding(
                    id = "hygiene-console",
                    dim = Score.DIM_STATE,
                    severity = Severity.WARN,
                    message = "${consoleErrors.size} console error(s), e.g. " +
                        consoleErrors.first().take(CONSOLE_EXAMPLE_LEN),
                ),
            )
        }
    }

    /**
     * Writes findings.json, report.html, score-card.png and report.zip
     * into the audit's folder. True when the whole set landed.
     */
    fun assemble(storageRoot: File, shotsDir: File, input: ReportInput): Boolean =
        runCatching {
            File(shotsDir, "findings.json")
                .writeText(findingsJson.encodeToString(input.findings))
            File(shotsDir, "report.html").writeText(ReportBuilder.build(input))
            ScoreCardRenderer.render(input, File(shotsDir, "score-card.png"))
            val auditDir = shotsDir.parentFile ?: error("shots dir has no parent")
            ReportPackager.packageAudit(auditDir) != null
        }.getOrDefault(false)

    /** Previous audit of the same URL (Fix-Diff baseline); tolerant of junk. */
    fun previousAudit(storageRoot: File, currentId: String?, url: String): PreviousAudit? =
        runCatching {
            val prev = AuditIndex(storageRoot).read()
                .firstOrNull { it.id != currentId && sameTarget(it.url, url) }
                ?: return@runCatching null
            val prevFindings = File(File(storageRoot, prev.id), "shots/findings.json")
            val ids = if (prevFindings.exists()) {
                findingsJson.decodeFromString<List<Finding>>(prevFindings.readText())
                    .map { it.id }
                    .toSet()
            } else {
                emptySet()
            }
            PreviousAudit(feelScore = prev.feelScore, findingIds = ids)
        }.getOrNull()

    private fun sameTarget(a: String, b: String): Boolean {
        val strip = { u: String -> u.substringAfter("://").removePrefix("www.").trimEnd('/') }
        return strip(a) == strip(b)
    }
}
