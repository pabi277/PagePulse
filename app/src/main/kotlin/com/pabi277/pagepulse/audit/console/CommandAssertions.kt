package com.pabi277.pagepulse.audit.console

import com.pabi277.pagepulse.audit.checks.DeepHealthReport
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.MotionReport

/**
 * Pure evaluators for `assert <expr>` and built-in QA macros (AI Posture A:
 * offline, deterministic, zero raw JS eval).
 */
object CommandAssertions {

    val MACROS: Map<String, String> = mapOf(
        "mobile-sweep" to
            "resize 360 && waitload && check overflow && shot annotated m360 && " +
            "resize 480 && waitload && check overflow && shot annotated m480 && zoom 200 && check text",
        "desktop-sweep" to
            "resize 1280 && waitload && check all && shot full d1280 && " +
            "resize 1440 && waitload && check overflow && shot d1440",
        "site-crawl" to "sitemap && crawl 8",
        "a11y-deep" to "headings && images && forms && contrast && assert h1 == 1 && assert alt",
        "perf-3d" to "perf && check 3d && check fps && assert errors == 0",
    )

    data class Snapshot(
        val findings: List<Finding>,
        val consoleErrors: Int,
        val lastHttpStatus: Int?,
        val motion: MotionReport?,
        val deep: DeepHealthReport?,
    )

    /** Returns `(passed, humanMessage)`. */
    fun evaluate(rawExpr: String, snap: Snapshot): Pair<Boolean, String> {
        val expr = rawExpr.trim().lowercase().replace(Regex("\\s+"), " ")
        return when {
            expr == "no-overflow" || expr == "overflow == 0" -> checkNoOverflow(snap)
            expr == "errors == 0" || expr == "no-errors" -> checkErrors(snap)
            expr == "h1 == 1" -> checkH1(snap)
            expr == "alt" || expr == "images-alt" -> checkAlt(snap)
            expr == "contrast" -> checkContrast(snap)
            expr.startsWith("fps >=") || expr.startsWith("fps>") -> checkFps(expr, snap)
            expr.startsWith("status <") -> checkStatus(expr, snap)
            else -> false to "FAIL — unknown assert \"$rawExpr\". Try: no-overflow, errors == 0, " +
                "fps >= 45, status < 400, h1 == 1, alt, contrast"
        }
    }

    private fun checkNoOverflow(snap: Snapshot): Pair<Boolean, String> {
        val hits = snap.findings.filter { it.id.startsWith("overflow") || it.id.startsWith("textzoom-overflow") }
        return if (hits.isEmpty()) {
            true to "PASS — no horizontal overflow detected"
        } else {
            false to "FAIL — ${hits.size} overflow finding(s): ${hits.joinToString { it.id }}"
        }
    }

    private fun checkErrors(snap: Snapshot): Pair<Boolean, String> =
        if (snap.consoleErrors == 0) {
            true to "PASS — 0 console errors"
        } else {
            false to "FAIL — ${snap.consoleErrors} console error(s)"
        }

    private fun checkH1(snap: Snapshot): Pair<Boolean, String> {
        val d = snap.deep ?: return false to "FAIL — run `perf` or `check all` first"
        return if (d.h1Count == 1) {
            true to "PASS — exactly 1 <h1> found"
        } else {
            false to "FAIL — expected 1 <h1>, found ${d.h1Count}"
        }
    }

    private fun checkAlt(snap: Snapshot): Pair<Boolean, String> {
        val d = snap.deep ?: return false to "FAIL — run `perf` or `check all` first"
        return if (d.missingAlt == 0 && d.brokenImages == 0) {
            true to "PASS — all images loaded with alt text"
        } else {
            false to "FAIL — ${d.missingAlt} missing alt, ${d.brokenImages} broken image(s)"
        }
    }

    private fun checkContrast(snap: Snapshot): Pair<Boolean, String> {
        val d = snap.deep ?: return false to "FAIL — run `perf` or `check all` first"
        return if (d.lowContrastCount == 0) {
            true to "PASS — 0 low-contrast elements sampled"
        } else {
            false to "FAIL — ${d.lowContrastCount} element(s) below WCAG AA contrast"
        }
    }

    private fun checkFps(expr: String, snap: Snapshot): Pair<Boolean, String> {
        val min = Regex("(\\d+)").find(expr)?.groupValues?.get(1)?.toIntOrNull()
            ?: return false to "FAIL — invalid FPS target"
        val fps = snap.motion?.fps ?: return false to "FAIL — run `check fps` first"
        return if (fps >= min) {
            true to "PASS — measured $fps fps (>= $min)"
        } else {
            false to "FAIL — measured $fps fps (< $min)"
        }
    }

    private fun checkStatus(expr: String, snap: Snapshot): Pair<Boolean, String> {
        val max = Regex("(\\d+)").find(expr)?.groupValues?.get(1)?.toIntOrNull()
            ?: return false to "FAIL — invalid status limit"
        val code = snap.lastHttpStatus
            ?: return false to "FAIL — HTTP status unknown (no main-frame response recorded)"
        return if (code < max) {
            true to "PASS — HTTP status $code (< $max)"
        } else {
            false to "FAIL — HTTP status $code (>= $max)"
        }
    }
}
