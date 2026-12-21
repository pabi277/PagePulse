package com.pabi277.pagepulse.audit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import com.pabi277.pagepulse.audit.checks.ChecksJs
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.Score
import com.pabi277.pagepulse.data.AuditIndex
import com.pabi277.pagepulse.audit.report.ScoreCardRenderer
import com.pabi277.pagepulse.audit.report.ReportTransport
import com.pabi277.pagepulse.audit.report.ReportPackager
import com.pabi277.pagepulse.audit.report.ReportInput
import com.pabi277.pagepulse.audit.report.ReportBuilder
import com.pabi277.pagepulse.audit.report.PreviousAudit
import com.pabi277.pagepulse.audit.checks.Severity
import java.io.File
import java.io.FileOutputStream
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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
        private const val TEXT_ZOOM_PERCENT = 200
        private const val TEXT_ZOOM_NORMAL = 100
        private const val MAX_CONSOLE_ERRORS = 20
        private const val CONSOLE_EXAMPLE_LEN = 80
        private val findingsJson = Json { prettyPrint = true; ignoreUnknownKeys = true }
    }

    private var webView: WebView? = null
    private var job: Job? = null
    private var pendingStart: Pair<String, RunMode>? = null
    private var manualFinish: CompletableDeferred<Unit>? = null
    private var lastManualScrollY = 0
    private var runStartElapsed = 0L
    private var state = AuditRunState()

    // Phase-4 audit signals collected across loads.
    private val consoleErrors = mutableListOf<String>()
    private var httpError: String? = null
    private var sslError: String? = null
    private var requestedUrl: String? = null
    private var redirectedTo: String? = null
    private val widthFindings = LinkedHashMap<String, Finding>()

    fun attach(wv: WebView) {
        webView = wv
        wv.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            if (state.mode == RunMode.MANUAL && scrollY != oldScrollY) {
                onManualScroll(scrollY)
            }
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR &&
                    consoleErrors.size < MAX_CONSOLE_ERRORS
                ) {
                    consoleErrors.add(consoleMessage.message())
                }
                return true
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
        consoleErrors.clear()
        httpError = null
        sslError = null
        requestedUrl = null
        redirectedTo = null
        widthFindings.clear()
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

            textZoomPass(wv)

            for (width in Width.entries) {
                if (width.dp != state.widthDp) loadAndSettle(wv, url, width)
                runChecks(wv, width)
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
            finalizeScore(shotsDir, wv.title)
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
                        if (finishedUrl != null && requestedUrl != null &&
                            !sameTarget(requestedUrl!!, finishedUrl)
                        ) {
                            redirectedTo = finishedUrl
                        }
                        if (cont.isActive) cont.resume(Unit)
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: android.webkit.WebResourceRequest?,
                        errorResponse: android.webkit.WebResourceResponse?,
                    ) {
                        if (request?.isForMainFrame == true) {
                            httpError = "${errorResponse?.statusCode} ${errorResponse?.reasonPhrase ?: ""}"
                        }
                    }

                    // SDK 37 removed android.webkit.SslError; SSL failures
                    // surface here instead. Default WebView behaviour already
                    // CANCELS the load on SSL errors (never proceed).
                    override fun onReceivedError(
                        view: WebView?,
                        request: android.webkit.WebResourceRequest?,
                        error: android.webkit.WebResourceError?,
                    ) {
                        if (request?.isForMainFrame == true &&
                            error?.errorCode == ERROR_FAILED_SSL_HANDSHAKE
                        ) {
                            sslError = error.description?.toString() ?: "SSL handshake failed"
                        }
                    }
                }
                wv.webViewClient = client
                requestedUrl = url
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

    /** Tier-1: 200% text pass at the current width, then restore. */
    private suspend fun textZoomPass(wv: WebView) {
        wv.settings.textZoom = TEXT_ZOOM_PERCENT
        delay(STEP_SETTLE_MS)
        val zoomPayload = unquote(eval(wv, ChecksJs.TEXT_ZOOM_OVERFLOW))
        if (zoomPayload?.contains("\"over\":true") == true) {
            addFinding(
                Finding(
                    id = "textzoom-overflow",
                    dim = Score.DIM_SPACING,
                    severity = Severity.WARN,
                    message = "Horizontal overflow at 200% text size",
                ),
            )
        }
        wv.settings.textZoom = TEXT_ZOOM_NORMAL
        delay(STEP_SETTLE_MS)
    }

    private suspend fun runChecks(wv: WebView, width: Width) {
        val payload = unquote(eval(wv, ChecksJs.FULL))
        ChecksJs.parse(payload)?.let { p ->
            ChecksJs.toFindings(p, width.dp).forEach { addFinding(it) }
        }
    }

    private fun addFinding(f: Finding) {
        // First observation wins: width-independent ids dedupe across widths.
        if (!widthFindings.containsKey(f.id)) {
            widthFindings[f.id] = f
            state = state.copy(findings = widthFindings.values.toList())
            onUpdate(state)
        }
    }

    /** Merge width findings + transport/console signals → score + report suite. */
    private fun finalizeScore(shotsDir: File, pageTitle: String?) {
        val all = LinkedHashMap<String, Finding>()
        widthFindings.values.forEach { all.putIfAbsent(it.id, it) }
        redirectedTo?.let { rt ->
            all["transport-redirect"] = Finding(
                id = "transport-redirect",
                dim = Score.DIM_STATE,
                severity = Severity.INFO,
                message = "Page redirected during load (ended at $rt)",
            )
        }
        httpError?.let { he ->
            all["transport-http"] = Finding(
                id = "transport-http",
                dim = Score.DIM_STATE,
                severity = Severity.ERROR,
                message = "HTTP error loading page: $he",
            )
        }
        sslError?.let { se ->
            all["transport-ssl"] = Finding(
                id = "transport-ssl",
                dim = Score.DIM_STATE,
                severity = Severity.ERROR,
                message = "SSL error loading page (load aborted): $se",
            )
        }
        if (consoleErrors.isNotEmpty()) {
            all["hygiene-console"] = Finding(
                id = "hygiene-console",
                dim = Score.DIM_STATE,
                severity = Severity.WARN,
                message = "${consoleErrors.size} console error(s), e.g. " +
                    consoleErrors.first().take(CONSOLE_EXAMPLE_LEN),
            )
        }
        val findings = all.values.toList()
        val result = Score.compute(findings)
        // Phase 5 report suite: findings.json + report.html + score-card.png
        // + report.zip. Any failure leaves reportReady false (no share
        // buttons) but never kills an otherwise-finished audit.
        val artifactsOk = runCatching {
            File(shotsDir, "findings.json").writeText(findingsJson.encodeToString(findings))
            val auditDir = shotsDir.parentFile ?: error("shots dir has no parent")
            val input = ReportInput(
                url = state.url,
                pageTitle = pageTitle,
                createdAtEpochMs = System.currentTimeMillis(),
                score = result,
                findings = findings,
                shotNames = Width.entries.map { "w${it.dp}.png" },
                transport = ReportTransport(
                    httpError = httpError,
                    redirectedTo = redirectedTo,
                    sslError = sslError,
                    consoleErrors = consoleErrors.toList(),
                ),
                previous = findPrevious(),
            )
            File(shotsDir, "report.html").writeText(ReportBuilder.build(input))
            ScoreCardRenderer.render(input, File(shotsDir, "score-card.png"))
            ReportPackager.packageAudit(auditDir)
        }.isSuccess
        state = state.copy(
            findings = findings,
            score = result.total,
            reportReady = artifactsOk,
        )
        onUpdate(state)
    }

    /** Previous audit of the same URL (Fix-Diff baseline); tolerant of junk. */
    private fun findPrevious(): PreviousAudit? = runCatching {
        val prev = AuditIndex(storageRoot).read()
            .firstOrNull { it.id != state.auditId && sameTarget(it.url, state.url) }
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
