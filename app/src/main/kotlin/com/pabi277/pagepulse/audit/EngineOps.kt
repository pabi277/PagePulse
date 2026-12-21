package com.pabi277.pagepulse.audit

import android.webkit.WebView
import com.pabi277.pagepulse.audit.capture.WebViewCapture
import com.pabi277.pagepulse.audit.checks.DeepAuditJs
import com.pabi277.pagepulse.audit.checks.DeepHealthReport
import com.pabi277.pagepulse.audit.checks.MotionCssInspector
import com.pabi277.pagepulse.audit.console.ShotMode
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Focused helpers for [AuditEngine] — screenshot capture orchestration,
 * readiness waits, and formatting — keeping AuditEngine lean and clean.
 */
internal object EngineOps {

    private val json = Json { ignoreUnknownKeys = true }
    private const val READY_POLL_MS = 100L
    private const val MAX_READY_POLLS = 10
    private const val ANNOTATE_SETTLE_MS = 120L
    private const val FALLBACK_PAGE_H = 1200
    private const val MAX_PREVIEW_LINKS = 20
    private const val MIN_QUOTED_LEN = 2

    suspend fun waitForFontsAndFrames(wv: WebView) {
        evalJs(wv, DeepAuditJs.JS_WAIT_READY)
        repeat(MAX_READY_POLLS) {
            delay(READY_POLL_MS)
            val ready = unquote(evalJs(wv, DeepAuditJs.JS_IS_READY))
            if (ready == "yes") return
        }
    }

    suspend fun captureShot(
        wv: WebView,
        mode: ShotMode,
        outFile: File,
        maxBands: Int = WebViewCapture.DEFAULT_AUDIT_MAX_SCROLLS,
    ): WebViewCapture.CaptureResult = when (mode) {
        ShotMode.Viewport -> WebViewCapture.captureViewport(wv, outFile)
        ShotMode.Full -> {
            val payload = unquote(evalJs(wv, PageWalker.JS_OVERFLOW)) ?: "{}"
            val pageH = Regex("\"pageH\":(\\d+)").find(payload)?.groupValues?.get(1)?.toIntOrNull()
                ?: FALLBACK_PAGE_H
            val viewH = wv.height.coerceAtLeast(1)
            val density = wv.resources.displayMetrics.density.coerceAtLeast(1f)
            WebViewCapture.captureFullPage(wv, outFile, pageH, (viewH / density).toInt(), maxBands)
        }
        ShotMode.Annotated -> {
            evalJs(wv, MotionCssInspector.JS_HIGHLIGHT_ISSUES)
            delay(ANNOTATE_SETTLE_MS)
            val res = WebViewCapture.captureViewport(wv, outFile)
            evalJs(wv, MotionCssInspector.JS_CLEAR_HIGHLIGHTS)
            res
        }
        is ShotMode.Element -> captureElementShot(wv, mode.selector, outFile)
        ShotMode.Widths -> WebViewCapture.captureViewport(wv, outFile)
    }

    private suspend fun captureElementShot(
        wv: WebView,
        selector: String,
        outFile: File,
    ): WebViewCapture.CaptureResult {
        val rectJson = unquote(evalJs(wv, DeepAuditJs.jsScrollAndRect(selector)))
        if (rectJson.isNullOrBlank()) {
            return WebViewCapture.CaptureResult(ok = false, error = "Element not found: $selector")
        }
        val obj = runCatching { json.parseToJsonElement(rectJson).jsonObject }.getOrNull()
        val x = obj?.get("x")?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
        val y = obj?.get("y")?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
        val w = obj?.get("w")?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
        val h = obj?.get("h")?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
        val iw = obj?.get("iw")?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
        val ih = obj?.get("ih")?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
        if (w <= 0.0 || h <= 0.0) {
            return WebViewCapture.CaptureResult(ok = false, error = "Element has zero size")
        }
        delay(ANNOTATE_SETTLE_MS)
        return WebViewCapture.captureCrop(wv, outFile, WebViewCapture.ElementRect(x, y, w, h, iw, ih))
    }

    fun formatLinks(deep: DeepHealthReport?, broken: List<String>, scope: String): String {
        if (deep == null) return "No link inventory yet — run `perf` or `check deep`."
        return when (scope) {
            "internal" -> listOrEmpty("Internal links (${deep.internalLinks.size})", deep.internalLinks)
            "external" -> listOrEmpty("External links (${deep.externalLinks.size})", deep.externalLinks)
            "broken" -> listOrEmpty("Broken links (${broken.size})", broken)
            else -> buildString {
                appendLine("Internal: ${deep.internalLinks.size} · External: ${deep.externalLinks.size}")
                append("Broken: ${broken.size}")
            }
        }
    }

    private fun listOrEmpty(header: String, items: List<String>): String =
        if (items.isEmpty()) {
            "$header: none."
        } else {
            "$header:\n" + items.take(MAX_PREVIEW_LINKS).joinToString("\n") { "  • $it" }
        }

    suspend fun evalJs(wv: WebView, js: String): String? =
        suspendCancellableCoroutine { cont ->
            wv.evaluateJavascript(js) { res -> if (cont.isActive) cont.resume(res) }
        }

    fun unquote(raw: String?): String? {
        val s = raw ?: return null
        if (s == "null") return null
        val stripped = if (s.length >= MIN_QUOTED_LEN && s.startsWith("\"") && s.endsWith("\"")) {
            s.substring(1, s.length - 1)
        } else {
            s
        }
        return stripped
            .replace("\\\"", "\"")
            .replace("\\n", "\n")
            .replace("\\t", "\t")
            .replace("\\\\", "\\")
    }
}
