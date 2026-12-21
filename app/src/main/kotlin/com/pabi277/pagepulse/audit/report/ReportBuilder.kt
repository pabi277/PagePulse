package com.pabi277.pagepulse.audit.report

import com.pabi277.pagepulse.audit.CommandLine
import com.pabi277.pagepulse.audit.checks.DeepHealthReport
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.MotionReport
import com.pabi277.pagepulse.audit.checks.ScoreResult
import com.pabi277.pagepulse.audit.checks.Severity
import com.pabi277.pagepulse.audit.crawl.BrokenLink
import com.pabi277.pagepulse.audit.crawl.PageAuditSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Transport/console signals folded into the report. */
data class ReportTransport(
    val httpError: String? = null,
    val redirectedTo: String? = null,
    val sslError: String? = null,
    val consoleErrors: List<String> = emptyList(),
)

/** The previous audit of the same URL, for Fix-Diff. */
data class PreviousAudit(
    val feelScore: Int?,
    val findingIds: Set<String>,
)

/** Everything the report needs — pure data, no Android types. */
data class ReportInput(
    val url: String,
    val pageTitle: String?,
    val createdAtEpochMs: Long,
    val score: ScoreResult?,
    val findings: List<Finding>,
    val shotNames: List<String>,
    val transport: ReportTransport,
    val previous: PreviousAudit?,
)

/** Fix-Diff: which findings appeared vs the previous audit of this URL. */
data class FindingDiff(
    val added: List<Finding>,
    val fixed: List<String>,
    val kept: Int,
    val previousScore: Int?,
    val currentScore: Int?,
) {
    val scoreDelta: Int?
        get() {
            val p = previousScore ?: return null
            val c = currentScore ?: return null
            return c - p
        }
}

/**
 * Self-contained `report.html` generator (inline CSS + optional base64
 * screenshots + copy-for-AI buttons — zero network). Pure Kotlin:
 * unit-testable off-device.
 */
@Suppress("TooManyFunctions") // One function per self-contained report section
object ReportBuilder {

    private const val GOOD_TOTAL = 80
    private const val MID_TOTAL = 60
    private const val DIM_PCT_SCALE = 10
    private const val PCT_MAX = 100
    private const val CONSOLE_LINES = 5
    private const val MAX_SUMMARY_TERM_LINES = 20

    /** Findings that are new / gone vs the previous audit (null → no diff). */
    fun diff(current: List<Finding>, previous: PreviousAudit?): FindingDiff? {
        previous ?: return null
        val currentIds = current.map { it.id }.toSet()
        val added = current.filter { it.id !in previous.findingIds }
        val fixed = (previous.findingIds - currentIds).sorted()
        val kept = currentIds.intersect(previous.findingIds).size
        return FindingDiff(added, fixed, kept, previous.feelScore, null)
    }

    /** Plain-text prompt snippet for a single finding (AI Posture A). */
    fun findingFixPrompt(url: String, f: Finding): String = buildString {
        append("Fix this UI issue on ").append(url)
        f.widthDp?.let { append(" (at ").append(it).append("dp width)") }
        append(":\n[").append(f.severity.name).append("] ")
        append(f.id).append(" (").append(f.dim).append("): ").append(f.message)
    }

    /** Plain-text summary for the clipboard (and the report's <pre>). */
    fun aiSummary(
        input: ReportInput,
        pages: List<PageAuditSummary> = emptyList(),
        brokenLinks: List<BrokenLink> = emptyList(),
        runMode: String = "auto",
        terminalLines: List<CommandLine> = emptyList(),
    ): String = buildString {
        append("PagePulse audit summary\n")
        append("Mode: ").append(modeLabel(runMode, pages.size)).append('\n')
        append("URL: ").append(input.url).append('\n')
        input.pageTitle?.takeIf { it.isNotBlank() }?.let { append("Title: ").append(it).append('\n') }
        append("Date: ").append(formatDate(input.createdAtEpochMs)).append('\n')
        append(scoreLines(input))
        if (pages.isNotEmpty()) append(pagesSummaryLines(pages))
        if (brokenLinks.isNotEmpty()) append(brokenSummaryLines(brokenLinks))
        append(findingLines(input.findings))
        diffFor(input)?.let { d -> append(diffLines(d, input)) }
        append(transportLines(input))
        if (terminalLines.isNotEmpty()) append(terminalSummaryLines(terminalLines))
        append("Screenshots: ").append(input.shotNames.joinToString(", ")).append('\n')
    }

    /** The full self-contained HTML document (inlineImages embeds base64 when provided). */
    @Suppress("LongParameterList")
    fun build(
        input: ReportInput,
        inlineImages: Map<String, String> = emptyMap(),
        motionReport: MotionReport? = null,
        pinnedNotes: List<String> = emptyList(),
        deepHealth: DeepHealthReport? = null,
        pages: List<PageAuditSummary> = emptyList(),
        brokenLinks: List<BrokenLink> = emptyList(),
        runMode: String = "auto",
        terminalLines: List<CommandLine> = emptyList(),
    ): String {
        val diff = diffFor(input)
        val shotLabels = pages.mapNotNull { p -> p.shotName?.let { it to p.path } }.toMap()
        val showPages = pages.size > 1 || (runMode == "manual" && pages.isNotEmpty())
        val renderedPageShots = if (showPages) pages.mapNotNull { it.shotName }.toSet() else emptySet()
        return buildString {
            append("<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\">")
            append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
            append("<title>PagePulse report — ").append(esc(hostOf(input.url))).append("</title>")
            append("<style>").append(CSS).append("</style></head><body>")
            append(header(input, modeLabel(runMode, pages.size)))
            append(scoreCard(input))
            diff?.let { append(diffCard(it)) }
            if (showPages) {
                append(pagesSection(pages, inlineImages, runMode))
            }
            if (brokenLinks.isNotEmpty()) append(brokenLinksSection(brokenLinks))
            deepHealth?.let { append(deepHealthSection(it)) }
            motionReport?.let { append(motionSection(it)) }
            if (pinnedNotes.isNotEmpty()) append(notesSection(pinnedNotes))
            append(findingsSection(input.findings))
            append(shotsSection(input, inlineImages, shotLabels, renderedPageShots))
            if (terminalLines.isNotEmpty()) append(terminalSection(terminalLines))
            append(transportSection(input.transport))
            append(summaryCard(aiSummary(input, pages, brokenLinks, runMode, terminalLines)))
            append(footer())
            append("</body></html>")
        }
    }

    private fun modeLabel(runMode: String, pageCount: Int): String = when {
        runMode == "manual" && pageCount > 1 -> "Manual multi-screen session ($pageCount screens)"
        runMode == "manual" -> "Manual watch session"
        pageCount > 1 -> "Auto multi-page crawl ($pageCount pages)"
        else -> "Single-page auto audit"
    }

    private fun pagesSummaryLines(pages: List<PageAuditSummary>): String = buildString {
        append("\nVisited pages & screens (").append(pages.size).append("):\n")
        for (p in pages) {
            append("- ").append(p.path)
            p.statusCode?.let { append(" [HTTP ").append(it).append(']') }
            append(" · Score ").append(p.score?.toString() ?: "—")
            append(" · ").append(p.findingCount).append(" finding(s)")
            p.shotName?.let { append(" · shot: ").append(it) }
            append('\n')
        }
    }

    private fun brokenSummaryLines(links: List<BrokenLink>): String = buildString {
        append("\nBroken links (").append(links.size).append("):\n")
        for (l in links) {
            append("- [").append(l.status).append("] ").append(l.targetUrl)
                .append(" (on ").append(l.sourcePage).append(")\n")
        }
    }

    private fun scoreLines(input: ReportInput): String {
        val score = input.score ?: return ""
        return buildString {
            append("Feel Score: ").append(score.total).append("/100")
            append(" (").append(dimsInline(score)).append(")\n")
            if (score.motionGated) append("Motion gate: active (motion issues cap the score)\n")
        }
    }

    private fun findingLines(findings: List<Finding>): String = buildString {
        val errors = findings.count { it.severity == Severity.ERROR }
        val warns = findings.count { it.severity == Severity.WARN }
        val infos = findings.count { it.severity == Severity.INFO }
        append("Findings: ").append(errors).append(" error, ")
            .append(warns).append(" warn, ").append(infos).append(" info\n")
        for (severity in Severity.entries) {
            val group = findings.filter { it.severity == severity }
            if (group.isEmpty()) continue
            append('\n').append(severity.name).append(":\n")
            for (f in group) {
                append("- [").append(f.id).append("] ").append(f.dim).append(": ")
                    .append(f.message).append('\n')
            }
        }
    }

    private fun diffLines(d: FindingDiff, input: ReportInput): String = buildString {
        append("\nFix-Diff vs previous audit: ")
        append(d.previousScore ?: "?").append(" → ").append(d.currentScore ?: input.score?.total ?: "?")
        d.scoreDelta?.let { delta -> append(" (").append(if (delta >= 0) "+" else "").append(delta).append(')') }
        append('\n').append("New findings: ").append(d.added.size).append(", fixed: ").append(d.fixed.size).append('\n')
    }

    private fun transportLines(input: ReportInput): String {
        val t = input.transport
        val summary = listOfNotNull(
            t.httpError?.let { "HTTP $it" },
            t.redirectedTo?.let { "redirected to $it" },
            t.sslError?.let { "SSL error: $it" },
        ).joinToString("; ").ifBlank { "ok" }
        return buildString {
            append("\nTransport: ").append(summary)
            if (t.consoleErrors.isNotEmpty()) {
                append(" · console: ").append(t.consoleErrors.size).append(" error(s)")
            }
            append('\n')
        }
    }

    private fun diffFor(input: ReportInput): FindingDiff? =
        diff(input.findings, input.previous)?.copy(currentScore = input.score?.total)

    private fun header(input: ReportInput, modeText: String): String = buildString {
        append("<header><div class=\"brand\">PagePulse · ").append(esc(modeText))
            .append("</div><h1>Audit report</h1>")
        append("<div class=\"url\">").append(esc(input.url)).append("</div>")
        input.pageTitle?.takeIf { it.isNotBlank() }?.let {
            append("<div class=\"muted\">").append(esc(it)).append("</div>")
        }
        append("<div class=\"muted\">").append(formatDate(input.createdAtEpochMs)).append("</div></header>")
    }

    private fun scoreCard(input: ReportInput): String {
        val score = input.score ?: return "<section class=\"card\"><h2>Feel Score</h2>" +
            "<p class=\"muted\">Score unavailable for this run.</p></section>"
        val totalClass = when {
            score.total >= GOOD_TOTAL -> "total good"
            score.total >= MID_TOTAL -> "total mid"
            else -> "total low"
        }
        return buildString {
            append("<section class=\"card\"><h2>Feel Score</h2><div class=\"").append(totalClass)
            append("\">").append(score.total).append("<span>/100</span></div>")
            if (score.motionGated) {
                append("<div class=\"gate\">Motion gate active — motion issues cap the score</div>")
            }
            append("<div class=\"dims\">")
            for ((dim, value) in score.dims) {
                val pct = (value * DIM_PCT_SCALE).toInt().coerceIn(0, PCT_MAX)
                append("<div class=\"dim\"><span>").append(esc(dim)).append("</span>")
                append("<div class=\"bar\"><i style=\"width:").append(pct).append("%\"></i></div>")
                append("<b>").append(format1(value)).append("</b></div>")
            }
            append("</div></section>")
        }
    }

    private fun diffCard(diff: FindingDiff): String = buildString {
        append("<section class=\"card\"><h2>Fix-Diff</h2>")
        val delta = diff.scoreDelta
        val deltaClass = when {
            delta == null -> "muted"
            delta > 0 -> "up"
            delta < 0 -> "down"
            else -> "muted"
        }
        append("<div class=\"diff-score\">").append(diff.previousScore ?: "?")
            .append(" → ").append(diff.currentScore ?: "?")
        delta?.let {
            append(" <span class=\"").append(deltaClass).append("\">(")
            append(if (it >= 0) "+" else "").append(it).append(")</span>")
        }
        append("</div><div class=\"diff-counts\"><span class=\"up\">+").append(diff.added.size)
            .append(" new</span> <span class=\"down\">−").append(diff.fixed.size)
            .append(" fixed</span> <span class=\"muted\">").append(diff.kept).append(" unchanged</span></div>")
        if (diff.added.isNotEmpty()) {
            append("<ul class=\"diff-list\">")
            for (f in diff.added) {
                append("<li class=\"added\">+ ").append(esc(f.id)).append(" — ").append(esc(f.message)).append("</li>")
            }
            append("</ul>")
        }
        if (diff.fixed.isNotEmpty()) {
            append("<ul class=\"diff-list\">")
            for (id in diff.fixed) append("<li class=\"fixed\">− ").append(esc(id)).append("</li>")
            append("</ul>")
        }
        append("</section>")
    }

    private fun motionSection(m: MotionReport): String = buildString {
        append("<section class=\"card\"><h2>3D &amp; CSS Performance</h2><ul class=\"findings\">")
        append("<li>3D transforms: <b>").append(m.transforms3d).append("</b> · preserve-3d: <b>")
            .append(m.preserve3d).append("</b> · perspective: <b>").append(m.perspectiveCount)
            .append("</b> · WebGL canvases: <b>").append(m.webglCanvases).append("</b></li>")
        append("<li>Animations: <b>").append(m.activeAnimations).append("</b> active · GPU-safe props: <b>")
            .append(m.compositorProps).append("</b> · layout-thrash props: <b>")
            .append(m.layoutThrashProps).append("</b></li>")
        m.fps?.let {
            append("<li>Measured on device: <b>").append(it).append(" fps</b> (")
                .append(m.droppedFrames ?: 0).append(" dropped frame(s))</li>")
        }
        if (m.modernCssFeatures.isNotEmpty()) {
            append("<li>Modern CSS: ").append(esc(m.modernCssFeatures.joinToString(", "))).append("</li>")
        }
        append("</ul></section>")
    }

    private fun terminalSummaryLines(lines: List<CommandLine>): String = buildString {
        val cmds = lines.count { it.isCommand }
        val passed = lines.count { !it.isCommand && it.ok && it.text.startsWith("PASS") }
        val failed = lines.count { !it.isCommand && !it.ok }
        append("\nTerminal workbook ($cmds cmd, $passed pass, $failed fail):\n")
        for (line in lines.takeLast(MAX_SUMMARY_TERM_LINES)) {
            append(if (line.isCommand) "> " else "  ").append(line.text).append('\n')
        }
    }

    private fun terminalSection(lines: List<CommandLine>): String = buildString {
        val cmds = lines.count { it.isCommand }
        val passed = lines.count { !it.isCommand && it.ok && it.text.startsWith("PASS") }
        val failed = lines.count { !it.isCommand && !it.ok }
        append("<section class=\"card\"><h2>Terminal workbook</h2>")
        append("<p class=\"muted\">").append(cmds).append(" command(s) · ")
        append("<span class=\"up\">").append(passed).append(" pass</span> · ")
        append("<span class=\"down\">").append(failed).append(" fail</span></p>")
        append("<div class=\"term\">")
        for (line in lines) {
            val cls = when {
                !line.ok -> "term-fail"
                !line.isCommand && line.text.startsWith("PASS") -> "term-pass"
                line.isCommand -> "term-cmd"
                else -> "term-out"
            }
            val body = if (line.isCommand) "> ${line.text}" else line.text
            append("<div class=\"").append(cls).append("\">").append(esc(body)).append("</div>")
        }
        append("</div></section>")
    }

    private fun notesSection(notes: List<String>): String = buildString {
        append("<section class=\"card\"><h2>Manual watch notes</h2><ul class=\"findings\">")
        for (n in notes) append("<li>").append(esc(n)).append("</li>")
        append("</ul></section>")
    }

    private fun findingsSection(findings: List<Finding>): String = buildString {
        append("<section class=\"card\"><h2>Findings</h2>")
        if (findings.isEmpty()) {
            append("<p class=\"muted\">No findings — the page is clean.</p></section>")
            return@buildString
        }
        for (severity in Severity.entries) {
            val group = findings.filter { it.severity == severity }
            if (group.isEmpty()) continue
            append("<h3 class=\"sev-").append(severity.name.lowercase(Locale.US))
                .append("\">").append(severity.name).append(" · ").append(group.size).append("</h3>")
            append("<ul class=\"findings\">")
            for (f in group) {
                append("<li><code>").append(esc(f.id)).append("</code>")
                append("<span class=\"pill\">").append(esc(f.dim)).append("</span>")
                append(esc(f.message))
                f.widthDp?.let { append(" <span class=\"muted\">@").append(it).append("dp</span>") }
                append("</li>")
            }
            append("</ul>")
        }
        append("</section>")
    }

    private fun pagesSection(
        pages: List<PageAuditSummary>,
        inlineImages: Map<String, String>,
        runMode: String,
    ): String = buildString {
        val heading = if (runMode == "manual") "Visited screens" else "Crawled pages"
        val seenShots = mutableSetOf<String>()
        append("<section class=\"card\"><h2>").append(heading).append(" (").append(pages.size)
            .append(")</h2><div class=\"shots\">")
        for (p in pages) {
            append("<figure>")
            p.shotName?.let { shot ->
                if (seenShots.add(shot)) {
                    val src = inlineImages[shot] ?: shot
                    append("<img src=\"").append(esc(src))
                        .append("\" alt=\"").append(esc(p.path)).append("\" loading=\"lazy\">")
                }
            }
            append("<figcaption><strong>").append(esc(p.path)).append("</strong><br>")
                .append("Score ").append(p.score?.toString() ?: "—")
                .append(" · ").append(p.findingCount).append(" finding(s)")
            p.statusCode?.let { append(" · HTTP ").append(it) }
            append("</figcaption></figure>")
        }
        append("</div></section>")
    }

    private fun brokenLinksSection(links: List<BrokenLink>): String = buildString {
        append("<section class=\"card\"><h2>Broken links (").append(links.size).append(")</h2><ul class=\"findings\">")
        for (l in links) {
            append("<li><span class=\"pill error\">").append(esc(l.status)).append("</span> ")
                .append(esc(l.targetUrl)).append(" <span class=\"muted\">on ").append(esc(l.sourcePage))
                .append("</span></li>")
        }
        append("</ul></section>")
    }

    private fun deepHealthSection(d: DeepHealthReport): String = buildString {
        append("<section class=\"card\"><h2>Web Vitals, SEO &amp; Contrast</h2>")
        append("<p>TTFB <strong>").append(d.ttfbMs).append(" ms</strong> · LCP ")
        append(d.lcpMs).append(" ms · CLS ").append(d.cls).append(" · DOM ").append(d.domNodes).append("</p>")
        append("<p>Broken images: ").append(d.brokenImages).append(" · Missing alt: ").append(d.missingAlt)
        append(" · Low contrast: ").append(d.lowContrastCount)
        append(" · Sticky header: ").append(d.stickyHeaderPct).append("%</p></section>")
    }

    private fun shotsSection(
        input: ReportInput,
        inlineImages: Map<String, String>,
        shotLabels: Map<String, String>,
        alreadyShownShots: Set<String> = emptySet(),
    ): String = buildString {
        val remaining = input.shotNames.filterNot { it in alreadyShownShots }
        if (alreadyShownShots.isNotEmpty() && remaining.isEmpty()) {
            append("<section class=\"card\"><h2>Screenshots (").append(input.shotNames.size).append(")</h2>")
            append("<p class=\"muted\">All ").append(input.shotNames.size)
                .append(" screenshot(s) are embedded in the section above: ")
                .append(esc(input.shotNames.joinToString(", "))).append(".</p></section>")
            return@buildString
        }
        val heading = if (alreadyShownShots.isNotEmpty()) {
            "Additional screenshots (${remaining.size})"
        } else {
            "Screenshots (${remaining.size})"
        }
        append("<section class=\"card\"><h2>").append(heading).append("</h2><div class=\"shots\">")
        for (name in remaining) {
            val src = inlineImages[name] ?: name
            val route = shotLabels[name]
            val caption = if (route != null) "$route ($name)" else name
            append("<figure><img src=\"").append(esc(src))
                .append("\" alt=\"Screenshot ").append(esc(caption))
                .append("\" loading=\"lazy\"><figcaption>").append(esc(caption)).append("</figcaption></figure>")
        }
        append("</div></section>")
    }

    private fun transportSection(t: ReportTransport): String = buildString {
        val lines = listOfNotNull(
            t.httpError?.let { "HTTP error: $it" },
            t.redirectedTo?.let { "Redirected to: $it" },
            t.sslError?.let { "SSL error: $it" },
        ) + t.consoleErrors.take(CONSOLE_LINES).map { "Console: $it" }
        append("<section class=\"card\"><h2>Transport &amp; console</h2>")
        if (lines.isEmpty()) {
            append("<p class=\"muted\">Loads were clean — no HTTP, redirect, SSL, or console errors.</p>")
        } else {
            append("<ul class=\"findings\">")
            for (line in lines) append("<li>").append(esc(line)).append("</li>")
            append("</ul>")
        }
        append("</section>")
    }

    private fun summaryCard(summary: String): String = buildString {
        append("<section class=\"card\"><h2>Copy summary for AI</h2>")
        append("<p class=\"muted\">Paste this into your AI chat — it carries the score, ")
        append("every finding, and the Fix-Diff.</p>")
        append("<pre id=\"pp-ai\">").append(esc(summary)).append("</pre>")
        append("<button id=\"pp-copy\" type=\"button\">Copy summary for AI</button> ")
        append("<span id=\"pp-copy-status\" class=\"muted\"></span>")
        append("<script>(function(){var b=document.getElementById('pp-copy');")
        append("var s=document.getElementById('pp-copy-status');")
        append("function ok(){s.textContent='Copied ✓';setTimeout(function(){s.textContent=''},1600);}")
        append("function fallback(t){var ta=document.createElement('textarea');ta.value=t;")
        append("document.body.appendChild(ta);ta.select();try{document.execCommand('copy');ok();}")
        append("finally{ta.remove();}}")
        append("b.addEventListener('click',function(){var t=document.getElementById('pp-ai').textContent;")
        append("if(navigator.clipboard&&navigator.clipboard.writeText){")
        append("navigator.clipboard.writeText(t).then(ok,function(){fallback(t);});}")
        append("else{fallback(t);}});})();</script></section>")
    }

    private fun footer(): String =
        "<footer>Generated by PagePulse · <code>findings.json</code> and " +
            "<code>score-card.png</code> sit next to this report</footer>"

    private val CSS = """
        :root{--bg:#0B1220;--card:#111A2A;--ink:#E2E8F0;--muted:#94A3B8;
        --brand:#00A99D;--error:#E5484D;--warn:#F5A524;--info:#3B82F6;--ok:#22C55E;}
        *{box-sizing:border-box}
        body{margin:0;padding:24px 16px 48px;background:var(--bg);color:var(--ink);
        font-family:Roboto,system-ui,-apple-system,"Segoe UI",sans-serif;line-height:1.5}
        header,section,footer{max-width:840px;margin:0 auto 16px}
        .brand{color:var(--brand);font-weight:700;letter-spacing:.04em}
        h1{font-size:26px;margin:4px 0 8px}
        h2{font-size:18px;margin:0 0 12px}
        h3{font-size:13px;letter-spacing:.08em;text-transform:uppercase;margin:16px 0 8px}
        .url{font-weight:600;word-break:break-all}
        .muted{color:var(--muted);font-size:13px}
        .card{background:var(--card);border:1px solid #1E2A3F;border-radius:14px;padding:18px}
        .total{font-size:64px;font-weight:800;line-height:1}
        .total span{font-size:22px;color:var(--muted);font-weight:600}
        .total.good{color:var(--ok)}.total.mid{color:var(--brand)}.total.low{color:var(--error)}
        .gate{margin-top:8px;color:var(--warn);font-size:13px}
        .dims{margin-top:16px;display:grid;gap:10px}
        .dim{display:grid;grid-template-columns:120px 1fr 44px;gap:10px;align-items:center;font-size:14px}
        .bar{background:#0B1220;border-radius:999px;height:10px;overflow:hidden}
        .bar i{display:block;height:100%;background:var(--brand);border-radius:999px}
        .dim b{text-align:right}
        .diff-score{font-size:30px;font-weight:800}
        .diff-counts{margin-top:6px;font-size:14px}
        .up{color:var(--ok)}.down{color:var(--error)}
        .diff-list{list-style:none;padding:0;margin:10px 0 0;font-size:13px}
        .diff-list li{padding:4px 0;border-bottom:1px solid #1E2A3F}
        .diff-list .added{color:var(--error)}.diff-list .fixed{color:var(--ok)}
        .findings{list-style:none;padding:0;margin:0;font-size:14px}
        .findings li{padding:8px 0;border-bottom:1px solid #1E2A3F}
        .findings code{color:var(--brand);font-size:12px;margin-right:8px}
        .pill{display:inline-block;background:#0B1220;border:1px solid #1E2A3F;
        border-radius:999px;padding:1px 8px;font-size:11px;color:var(--muted);margin-right:6px}
        .sev-error{color:var(--error)}.sev-warn{color:var(--warn)}.sev-info{color:var(--info)}
        .shots{display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:12px}
        .shots figure{margin:0}
        .shots img{width:100%;border-radius:10px;border:1px solid #1E2A3F;display:block}
        .shots figcaption{font-size:11px;color:var(--muted);margin-top:4px;text-align:center}
        .term{background:#0B1220;border:1px solid #1E2A3F;border-radius:10px;padding:12px;
        font-family:ui-monospace,Menlo,Consolas,monospace;font-size:12px;white-space:pre-wrap;
        word-break:break-word;display:grid;gap:4px;max-height:360px;overflow:auto}
        .term-cmd{color:var(--brand);font-weight:700}
        .term-pass{color:var(--ok)}.term-fail{color:var(--error)}.term-out{color:var(--ink)}
        pre{background:#0B1220;border:1px solid #1E2A3F;border-radius:10px;padding:12px;
        overflow:auto;font-size:12px;white-space:pre-wrap;word-break:break-word}
        button{background:var(--brand);color:#04211F;border:0;border-radius:12px;
        padding:10px 16px;font-weight:700;font-size:14px;cursor:pointer;
        transition:transform 150ms ease, filter 150ms ease}
        button:hover{filter:brightness(1.08)}
        button:active{transform:scale(0.98)}
        footer{color:var(--muted);font-size:12px;text-align:center}
        code{font-family:ui-monospace,Menlo,Consolas,monospace}
    """.trimIndent()

    private fun dimsInline(score: ScoreResult): String =
        score.dims.entries.joinToString(", ") { "${it.key} ${format1(it.value)}" }

    private fun format1(v: Double): String = String.format(Locale.US, "%.1f", v)

    private fun formatDate(epochMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(epochMs))

    private fun hostOf(url: String): String =
        url.substringAfter("://").substringBefore("/").ifBlank { url }

    /** HTML-escape dynamic text (report is local but content is hostile). */
    fun esc(s: String): String = buildString(s.length) {
        for (c in s) when (c) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&#39;")
            else -> append(c)
        }
    }
}
