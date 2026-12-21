package com.pabi277.pagepulse.audit.report

import android.util.Base64
import com.pabi277.pagepulse.audit.CommandLine
import com.pabi277.pagepulse.audit.checks.DeepHealthReport
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.MotionReport
import com.pabi277.pagepulse.audit.crawl.BrokenLink
import com.pabi277.pagepulse.audit.crawl.PageAuditSummary
import com.pabi277.pagepulse.data.AuditIndex
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SavedReportMeta(
    val url: String,
    val pageTitle: String? = null,
    val createdAtEpochMs: Long,
    val score: com.pabi277.pagepulse.audit.checks.ScoreResult? = null,
    val findings: List<Finding> = emptyList(),
    val shotNames: List<String> = emptyList(),
    val motionReport: MotionReport? = null,
    val deepHealth: DeepHealthReport? = null,
    val pages: List<PageAuditSummary> = emptyList(),
    val brokenLinks: List<BrokenLink> = emptyList(),
    val pinnedNotes: List<String> = emptyList(),
    val terminalLines: List<CommandLine> = emptyList(),
    val previousAuditId: String? = null,
    val previousScore: Int? = null,
    val previousFindingIds: Set<String> = emptySet(),
    val runMode: String = "auto",
)

/**
 * Assembles the phase-5 artifact set for one audit and locates the
 * Fix-Diff baseline. Embeds base64 PNGs inside report.html when requested
 * so FileProvider content:// browser previews render every screenshot.
 */
object ReportSuite {

    private val findingsJson = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private const val CONSOLE_EXAMPLE_LEN = 80
    private const val MAX_INLINE_BYTES = 2_000_000L
    // Budget actual base64-encoded data-URI length (+33% over raw PNG) to keep report.html <= ~12 MB.
    private const val MAX_INLINE_TOTAL_BYTES = 12_000_000L
    private const val DATA_URI_PREFIX_LEN = 22L

    /** Transport + console signals as findings (state dim, stable ids). */
    fun transportFindings(
        httpError: String?,
        redirectedTo: String?,
        sslError: String?,
        consoleErrors: List<String>,
    ): List<Finding> = buildList {
        redirectedTo?.let { rt ->
            add(Finding("transport-redirect", "state", com.pabi277.pagepulse.audit.checks.Severity.INFO,
                "Page redirected during load (ended at $rt)"))
        }
        httpError?.let { he ->
            add(Finding("transport-http", "state", com.pabi277.pagepulse.audit.checks.Severity.ERROR,
                "HTTP error loading page: $he"))
        }
        sslError?.let { se ->
            add(Finding("transport-ssl", "state", com.pabi277.pagepulse.audit.checks.Severity.ERROR,
                "SSL error loading page (load aborted): $se"))
        }
        if (consoleErrors.isNotEmpty()) {
            add(Finding("hygiene-console", "state", com.pabi277.pagepulse.audit.checks.Severity.WARN,
                "${consoleErrors.size} console error(s), e.g. ${consoleErrors.first().take(CONSOLE_EXAMPLE_LEN)}"))
        }
    }

    /**
     * Writes findings.json, meta.json, report.html, score-card.png and
     * report.zip into the audit's folder. True when the whole set landed.
     */
    @Suppress("LongParameterList")
    fun assemble(
        shotsDir: File,
        input: ReportInput,
        embedBase64: Boolean = true,
        motionReport: MotionReport? = null,
        pinnedNotes: List<String> = emptyList(),
        deepHealth: DeepHealthReport? = null,
        pages: List<PageAuditSummary> = emptyList(),
        brokenLinks: List<BrokenLink> = emptyList(),
        runMode: String = "auto",
        terminalLines: List<CommandLine> = emptyList(),
    ): Boolean = runCatching {
        val auditDir = shotsDir.parentFile ?: error("shots dir has no parent")
        val storageRoot = auditDir.parentFile
        val prevId = if (storageRoot != null) {
            findPreviousId(storageRoot, auditDir.name, input.url)
        } else {
            null
        }
        val inlineImages = if (embedBase64) encodeInlineImages(shotsDir, input.shotNames) else emptyMap()
        File(shotsDir, "findings.json").writeText(findingsJson.encodeToString(input.findings))
        File(shotsDir, "meta.json").writeText(
            findingsJson.encodeToString(
                SavedReportMeta(
                    url = input.url,
                    pageTitle = input.pageTitle,
                    createdAtEpochMs = input.createdAtEpochMs,
                    score = input.score,
                    findings = input.findings,
                    shotNames = input.shotNames,
                    motionReport = motionReport,
                    deepHealth = deepHealth,
                    pages = pages,
                    brokenLinks = brokenLinks,
                    pinnedNotes = pinnedNotes,
                    terminalLines = terminalLines,
                    previousAuditId = prevId,
                    previousScore = input.previous?.feelScore,
                    previousFindingIds = input.previous?.findingIds.orEmpty(),
                    runMode = runMode,
                ),
            ),
        )
        File(shotsDir, "report.html").writeText(
            ReportBuilder.build(
                input = input,
                inlineImages = inlineImages,
                motionReport = motionReport,
                pinnedNotes = pinnedNotes,
                deepHealth = deepHealth,
                pages = pages,
                brokenLinks = brokenLinks,
                runMode = runMode,
                terminalLines = terminalLines,
            ),
        )
        ScoreCardRenderer.render(input, File(shotsDir, "score-card.png"))
        ReportPackager.packageAudit(auditDir) != null
    }.getOrDefault(false)

    fun loadMeta(storageRoot: File, auditId: String): SavedReportMeta? = runCatching {
        val file = File(File(storageRoot, auditId), "shots/meta.json")
        if (!file.exists()) return@runCatching null
        findingsJson.decodeFromString<SavedReportMeta>(file.readText())
    }.getOrNull()

    /** Previous audit of the same URL (Fix-Diff baseline); tolerant of junk. */
    fun previousAudit(storageRoot: File, currentId: String?, url: String): PreviousAudit? = runCatching {
        val prev = AuditIndex(storageRoot).read()
            .firstOrNull { it.id != currentId && sameTarget(it.url, url) }
            ?: return@runCatching null
        val prevFindings = File(File(storageRoot, prev.id), "shots/findings.json")
        val ids = if (prevFindings.exists()) {
            findingsJson.decodeFromString<List<Finding>>(prevFindings.readText()).map { it.id }.toSet()
        } else {
            emptySet()
        }
        PreviousAudit(feelScore = prev.feelScore, findingIds = ids)
    }.getOrNull()

    private fun findPreviousId(storageRoot: File, currentId: String, url: String): String? = runCatching {
        AuditIndex(storageRoot).read()
            .firstOrNull { it.id != currentId && sameTarget(it.url, url) }
            ?.id
    }.getOrNull()

    private fun encodeInlineImages(shotsDir: File, names: List<String>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        var total = 0L
        for (name in names) {
            val f = File(shotsDir, name)
            val len = f.length()
            if (f.exists() && len <= MAX_INLINE_BYTES) {
                val b64 = Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
                val encodedLen = b64.length.toLong() + DATA_URI_PREFIX_LEN
                if (total + encodedLen <= MAX_INLINE_TOTAL_BYTES) {
                    total += encodedLen
                    out[name] = "data:image/png;base64,$b64"
                }
            }
        }
        return out
    }

    private fun sameTarget(a: String, b: String): Boolean {
        val strip = { u: String -> u.substringAfter("://").removePrefix("www.").trimEnd('/') }
        return strip(a) == strip(b)
    }
}
