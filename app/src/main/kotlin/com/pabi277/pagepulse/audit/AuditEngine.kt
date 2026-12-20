package com.pabi277.pagepulse.audit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.math.round

/**
 * Drives one audit run against an attached WebView: load → (scripted walk
 * or manual exploration) → capture at four widths → transcript.
 * Main-thread only (viewModelScope).
 *
 * SAFETY: never types into inputs, never submits forms, never logs in —
 * taps only PageWalker's safe chrome candidates (see PageWalker).
 *
 * Sizing: Compose owns the WebView bounds via AuditRunState.widthDp/
 * heightDp (AndroidView modifier); the engine only updates state and waits
 * a beat for the relayout before drawing.
 */
class AuditEngine(
    private val scope: CoroutineScope,
    private val storageRoot: File,
    private val onUpdate: (AuditRunState) -> Unit,
) {

    companion object {
        private const val LOAD_TIMEOUT_MS = 30_000L
        private const val SETTLE_MS = 600L
        /** CSS-px cap for full-page capture (v1 limit, recorded in docs). */
        private const val MAX_PAGE_HEIGHT_CSS = 4_096
        private const val STEP_SETTLE_MS = 350L
        private const val PREVIEW_HEIGHT_DP = 640
        private const val SCROLL_THRESHOLD_PX = 48
        private const val PNG_QUALITY = 100
    }

    private var webView: WebView? = null
    private var job: Job? = null
    private var pendingStart: Pair<String, RunMode>? = null
    private var manualFinish: CompletableDeferred<Unit>? = null
    private var lastManualScrollY = 0
    private var runStartElapsed = 0L
    private var state = AuditRunState()

    fun attach(wv: WebView) {
        webView = wv
        wv.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            if (state.mode == RunMode.MANUAL && scrollY != oldScrollY) {
                onManualScroll(scrollY)
            }
        }
        pendingStart?.let { (url, mode) ->
            pendingStart = null
            start(url, mode)
        }
    }

    fun detach() {
        job?.cancel()
        webView?.setOnScrollChangeListener(null as View.OnScrollChangeListener?)
        webView?.destroy()
        webView = null
    }

    fun start(url: String, mode: RunMode) {
        if (webView == null) {
            pendingStart = url to mode
            return
        }
        job?.cancel()
        runStartElapsed = SystemClock.elapsedRealtime()
        state = AuditRunState(url = url, mode = mode, phase = Phase.LOADING)
        onUpdate(state)
        job = scope.launch { runScripted(url, mode) }
    }

    fun cancel() {
        job?.cancel()
        state = state.copy(phase = Phase.CANCELLED)
        onUpdate(state)
    }

    fun finishManual() {
        manualFinish?.complete(Unit)
    }

    private fun onManualScroll(scrollY: Int) {
        val wv = webView ?: return
        if (kotlin.math.abs(scrollY - lastManualScrollY) < SCROLL_THRESHOLD_PX) return
        lastManualScrollY = scrollY
        val maxScroll = round(wv.contentHeight * wv.scale).toInt() - wv.height
        push(PageWalker.manualScrollEntry(elapsed(), scrollY, maxScroll.coerceAtLeast(0)))
    }

    private fun elapsed(): Long = SystemClock.elapsedRealtime() - runStartElapsed

    private fun push(entry: TranscriptEntry) {
        state = state.copy(transcript = state.transcript + entry)
        onUpdate(state)
    }

    private fun setPhase(phase: Phase, note: String? = null) {
        state = state.copy(phase = phase, error = if (phase == Phase.ERROR) note else state.error)
        onUpdate(state)
    }

    // Engine boundary: broad catch is the point — surface any failure.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun runScripted(url: String, mode: RunMode) {
        val wv = webView ?: return
        val auditId = "a" + System.currentTimeMillis()
        val shotsDir = File(storageRoot, "$auditId/shots").apply { mkdirs() }
        state = state.copy(auditId = auditId)
        try {
            push(TranscriptEntry(elapsed(), "load", note = url))
            loadAndSettle(wv, url, Width.W360)
            push(observeOverflow())

            if (mode == RunMode.MANUAL) {
                setPhase(Phase.MANUAL)
                manualFinish = CompletableDeferred()
                manualFinish?.await()
                manualFinish = null
                push(TranscriptEntry(elapsed(), "manual-finish", note = "user ended exploration"))
            } else {
                setPhase(Phase.WALKING)
                runWalker(wv)
            }

            // Walker may have left the page scrolled — captures start at top.
            eval(wv, PageWalker.jsScrollTo(0.0))
            delay(STEP_SETTLE_MS)
            for (width in Width.entries) {
                if (width.dp != state.widthDp) loadAndSettle(wv, url, width)
                captureFullPage(wv, width, File(shotsDir, "w${width.dp}.png"))
                push(
                    TranscriptEntry(
                        elapsedMs = elapsed(),
                        action = "capture",
                        target = "${width.dp}dp",
                        note = "screenshot saved",
                    ),
                )
            }
            setPhase(Phase.DONE)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // Engine boundary: any failure becomes a visible ERROR state.
            setPhase(Phase.ERROR, e.message ?: e::class.java.simpleName)
        }
    }

    private suspend fun runWalker(wv: WebView) {
        for (step in PageWalker.plan()) {
            when (step.kind) {
                "observe" -> push(observeOverflow())
                "scroll" -> {
                    val fraction = step.arg?.toDoubleOrNull() ?: 0.0
                    eval(wv, PageWalker.jsScrollTo(fraction))
                    delay(STEP_SETTLE_MS)
                    push(
                        TranscriptEntry(
                            elapsedMs = elapsed(),
                            action = "scroll",
                            target = step.arg,
                            note = "scrolled to ${(fraction * 100).toInt()}%",
                        ),
                    )
                }
                "find-menu" -> {
                    val found = unquote(eval(wv, PageWalker.JS_FIND_MENU))
                    push(
                        TranscriptEntry(
                            elapsedMs = elapsed(),
                            action = "find-menu",
                            note = if (found == "-1") {
                                "no safe menu candidate"
                            } else {
                                "candidate #$found"
                            },
                            ok = found != "-1",
                        ),
                    )
                }
                "tap-menu" -> {
                    val before = wv.url
                    val result = unquote(eval(wv, PageWalker.JS_TAP_MENU))
                    delay(STEP_SETTLE_MS * 2)
                    val navigated = wv.url != null && wv.url != before
                    val (note, _) = PageWalker.tapMenuResult(result)
                    if (navigated) {
                        wv.goBack()
                        delay(STEP_SETTLE_MS)
                        push(
                            TranscriptEntry(
                                elapsedMs = elapsed(),
                                action = "tap-menu",
                                note = "left the page — went back (safety guard)",
                                ok = false,
                            ),
                        )
                    } else {
                        push(TranscriptEntry(elapsed(), "tap-menu", note = note))
                    }
                }
            }
        }
    }

    private suspend fun observeOverflow(): TranscriptEntry {
        val wv = webView ?: return TranscriptEntry(elapsed(), "observe", ok = false)
        val payload = unquote(eval(wv, PageWalker.JS_OVERFLOW))
        return TranscriptEntry(
            elapsedMs = elapsed(),
            action = "observe",
            note = PageWalker.overflowNote(payload),
        )
    }

    private suspend fun loadAndSettle(wv: WebView, url: String, width: Width) {
        setPhase(Phase.LOADING)
        state = state.copy(widthDp = width.dp, heightDp = PREVIEW_HEIGHT_DP)
        onUpdate(state)
        delay(SETTLE_MS) // Compose applies the new bounds
        withTimeout(LOAD_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val client = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                        view?.webViewClient = WebViewClient()
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
                wv.webViewClient = client
                wv.loadUrl(url)
            }
        }
        delay(SETTLE_MS)
    }

    private suspend fun captureFullPage(wv: WebView, width: Width, file: File) {
        val payload = unquote(eval(wv, PageWalker.JS_OVERFLOW)) ?: "{}"
        val cssH = Regex("\"pageH\":(\\d+)").find(payload)?.groupValues?.get(1)?.toIntOrNull()
            ?: (wv.height)
        val pageHCss = cssH.coerceIn(1, MAX_PAGE_HEIGHT_CSS)
        setPhase(Phase.CAPTURING)
        state = state.copy(widthDp = width.dp, heightDp = pageHCss)
        onUpdate(state)
        delay(SETTLE_MS) // relayout to full height before drawing
        val density = wv.resources.displayMetrics.density
        val bmpW = round(width.dp * density).toInt()
        val bmpH = round(pageHCss * density).toInt()
        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        wv.draw(canvas)
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out) }
        bmp.recycle()
    }

    private suspend fun eval(wv: WebView, js: String): String? =
        suspendCancellableCoroutine { cont ->
            wv.evaluateJavascript(js) { result ->
                if (cont.isActive) cont.resume(result)
            }
        }

    /** evaluateJavascript JSON-quotes plain strings; unwrap for compares. */
    private fun unquote(raw: String?): String? {
        val s = raw ?: return null
        if (s == "null") return null
        if (s.length >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length - 1).replace("\\\"", "\"").replace("\\\\", "\\")
        }
        return s
    }
}
