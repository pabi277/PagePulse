package com.pabi277.pagepulse.audit

import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.MotionReport
import com.pabi277.pagepulse.audit.console.CommandRunner
import com.pabi277.pagepulse.audit.console.ParsedCommand
import com.pabi277.pagepulse.audit.report.ReportBuilder
import com.pabi277.pagepulse.audit.report.ReportSuite
import com.pabi277.pagepulse.data.UrlValidator
import java.io.File

/**
 * Pure formatting helpers + callback contract for [AuditEngine]'s `>_`
 * terminal so [AuditEngine] stays compact under detekt's thresholds.
 */
object TerminalFormatter {

    fun formatMotionReport(r: MotionReport): String = buildString {
        append("3D/CSS: ")
        append("${r.transforms3d} 3D transform(s), ")
        append("${r.preserve3d} preserve-3d, ")
        append("${r.perspectiveCount} perspective, ")
        append("${r.webglCanvases} WebGL canvas(es)")
        if (r.oversizedCanvases > 0) append(" (${r.oversizedCanvases} oversized)")
        appendLine()
        append("Anim: ${r.activeAnimations} active · ")
        append("${r.compositorProps} GPU-safe · ${r.layoutThrashProps} layout-thrash")
        appendLine()
        append("FX: ${r.backdropFilters} backdrop-filter · ${r.willChangeCount} will-change")
        r.fps?.let { append(" · $it fps (${r.droppedFrames ?: 0} dropped)") }
        if (r.modernCssFeatures.isNotEmpty()) {
            appendLine()
            append("Modern CSS: ${r.modernCssFeatures.joinToString(", ")}")
        }
        if (r.samples3d.isNotEmpty()) {
            appendLine()
            append("3D samples: ${r.samples3d.joinToString(", ")}")
        }
    }

    fun formatFindings(findings: List<Finding>, group: String): String {
        val filtered = when (group) {
            "overflow" -> findings.filter { it.id.startsWith("overflow") || it.id.startsWith("viewport") }
            "tap" -> findings.filter { it.id.startsWith("tap-") }
            "motion" -> findings.filter { it.dim == "motion" }
            "a11y" -> findings.filter { it.id.startsWith("a11y") || it.id.startsWith("state-focus") }
            "text" -> findings.filter { it.dim == "typography" || it.id.startsWith("textzoom") }
            else -> findings
        }
        if (filtered.isEmpty()) return "PASS — 0 findings for \"$group\"."
        return filtered.joinToString("\n") { "[${it.severity}] ${it.id}: ${it.message}" }
    }

    fun formatInfo(state: AuditRunState): String = buildString {
        appendLine("URL: ${state.url}")
        state.pageTitle?.takeIf { it.isNotBlank() }?.let { appendLine("Title: $it") }
        appendLine(
            "Viewport: ${state.widthDp}x${state.heightDp}dp · " +
                "desktop=${state.desktopMode} · landscape=${state.landscape} · " +
                "zoom=${state.textZoomPercent}%",
        )
        val errors = state.console.count { it.level == ConsoleLevel.ERROR }
        append("Console: ${state.console.size} msg ($errors err) · ")
        append("Findings: ${state.findings.size} · Score: ${state.score ?: "—"}")
    }

    fun formatDiff(storageRoot: File, auditId: String?, url: String, score: Int?, findings: List<Finding>): String {
        val prev = ReportSuite.previousAudit(storageRoot, auditId, url)
            ?: return "No previous audit found for ${UrlValidator.hostOf(url)}."
        val d = ReportBuilder.diff(findings, prev)?.copy(currentScore = score)
            ?: return "No diff available."
        val delta = d.scoreDelta?.let { if (it >= 0) " (+$it)" else " ($it)" }.orEmpty()
        return "Fix-Diff: ${d.previousScore ?: "?"} → ${d.currentScore ?: "?"}$delta · " +
            "+${d.added.size} new, −${d.fixed.size} fixed, ${d.kept} unchanged"
    }

    fun quickSummary(cmd: ParsedCommand): String = when (cmd) {
        ParsedCommand.Help -> CommandRunner.helpText()
        is ParsedCommand.Invalid -> cmd.reason
        else -> ""
    }
}
