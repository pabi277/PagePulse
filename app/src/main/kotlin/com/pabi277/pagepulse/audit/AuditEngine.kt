package com.pabi277.pagepulse.audit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.pabi277.pagepulse.audit.checks.ChecksJs
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.MotionCssInspector
import com.pabi277.pagepulse.audit.checks.MotionReport
import com.pabi277.pagepulse.audit.checks.Score
import com.pabi277.pagepulse.audit.checks.Severity
import com.pabi277.pagepulse.audit.console.CommandRunner
import com.pabi277.pagepulse.audit.console.ParsedCommand
import com.pabi277.pagepulse.audit.report.ReportInput
import com.pabi277.pagepulse.audit.report.ReportSuite
import com.pabi277.pagepulse.audit.report.ReportTransport
import com.pabi277.pagepulse.data.UrlValidator
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.round
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Drives one audit or live inspection session against ONE persistent
 * [WebView] (never destroyed across phase changes — fixes the Manual watch
 * white-screen bug). Main-thread only (viewModelScope).
 *
 * SAFETY: never types into inputs, never submits forms, never logs in —
 * taps only PageWalker's safe chrome candidates.
 */
@Suppress("TooManyFunctions", "LargeClass") // Single cohesive orchestrator over persistent WebView
class AuditEngine(
    private val scope: CoroutineScope,
    private val storageRoot: File,
    private val onUpdate: (AuditRunState) -> Unit,
) {

    companion object {
        private const val DEFAULT_TIMEOUT_MS = 30_000L
        private const val SETTLE_MS = 600L
        private const val MAX_PAGE_HEIGHT_CSS = 4_096
        private const val STEP_SETTLE_MS = 350L
        private const val PREVIEW_HEIGHT_DP = 640
        private const val SCROLL_THRESHOLD_PX = 48
        private const val PNG_QUALITY = 100
        private const val TEXT_ZOOM_PERCENT = 200
        private const val TEXT_ZOOM_NORMAL = 100
        private const val MAX_CONSOLE_ENTRIES = 200
        private const val MAX_TERMINAL_LINES = 150
        private const val MANUAL_POLL_MS = 700L
        private const val FPS_WAIT_MS = 720L
        private const val MIN_SCROLL_FRAC = 0.0
        private const val MAX_SCROLL_FRAC = 1.0
        private const val MS_PER_SECOND = 1000L
        private const val SETTLE_DOUBLE = 2
        private const val MIN_QUOTED_LEN = 2
        private const val PERCENT_MULT = 100
        private const val SHOT_SUFFIX_MOD = 10_000L
    }

    private var webView: WebView? = null
    private var defaultUserAgent: String = ""
    private var job: Job? = null
    private var pollJob: Job? = null
    private var pendingStart: Pair<String, RunMode>? = null
    private var manualFinish: CompletableDeferred<Unit>? = null
    private var loadWaiter: CompletableDeferred<Unit>? = null
    private var lastManualScrollY = 0
    private var runStartElapsed = 0L
    private var cmdSeq = 0L
    private var configuredWidths: List<Width> = Width.DEFAULT_AUDIT_WIDTHS
    private var loadTimeoutMs: Long = DEFAULT_TIMEOUT_MS
    private var desktopUaEnabled: Boolean = true
    private var inlineBase64: Boolean = true
    private var state = AuditRunState()

    private val consoleErrors = mutableListOf<String>()
    private var httpError: String? = null
    private var sslError: String? = null
    private var loadError: String? = null
    private var requestedUrl: String? = null
    private var redirectedTo: String? = null
    private val widthFindings = LinkedHashMap<String, Finding>()
    private var motionReport: MotionReport? = null
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    var onCopyText: ((String) -> Unit)? = null
    var onOpenConsoleTab: (() -> Unit)? = null

    fun configure(
        widths: Set<Int>,
        timeoutSeconds: Int,
        desktopUa: Boolean,
        inlineBase64Shots: Boolean,
    ) {
        val resolved = widths.sorted().mapNotNull { Width.fromDp(it) }
        configuredWidths = resolved.ifEmpty { Width.DEFAULT_AUDIT_WIDTHS }
        loadTimeoutMs = timeoutSeconds.coerceAtLeast(1) * MS_PER_SECOND
        desktopUaEnabled = desktopUa
        inlineBase64 = inlineBase64Shots
    }

    fun attach(wv: WebView) {
        if (webView === wv) return
        webView = wv
        if (defaultUserAgent.isEmpty()) defaultUserAgent = wv.settings.userAgentString
        wv.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            if (state.mode == RunMode.MANUAL && scrollY != oldScrollY) onManualScroll(scrollY)
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                msg ?: return true
                addConsole(mapConsoleLevel(msg.messageLevel()), msg.message(), msg.sourceId(), msg.lineNumber())
                return true
            }
        }
        wv.webViewClient = persistentClient()
        pendingStart?.let { (url, mode) ->
            pendingStart = null
            start(url, mode)
        }
    }

    fun detach() {
        pollJob?.cancel()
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
        pollJob?.cancel()
        job?.cancel()
        resetRunBuffers(url, mode)
        job = scope.launch { runSession(url, mode) }
    }

    fun cancel() {
        pollJob?.cancel()
        job?.cancel()
        manualFinish?.cancel()
        state = state.copy(phase = Phase.CANCELLED)
        onUpdate(state)
    }

    fun finishManual() {
        manualFinish?.complete(Unit)
    }

    fun goBackInPage(): Boolean {
        val wv = webView ?: return false
        return if (wv.canGoBack()) {
            wv.goBack()
            true
        } else {
            false
        }
    }

    fun clearConsole() {
        state = state.copy(console = emptyList())
        onUpdate(state)
    }

    fun clearTerminal() {
        state = state.copy(terminal = emptyList())
        onUpdate(state)
    }

    fun setDesktopMode(enabled: Boolean) {
        val targetWidth = if (enabled) Width.W1280.dp else Width.W360.dp
        val targetHeight = if (enabled) Width.W1280.defaultHeightDp else PREVIEW_HEIGHT_DP
        webView?.let { WebViewFactory.applyUserAgent(it, enabled && desktopUaEnabled, defaultUserAgent) }
        state = state.copy(desktopMode = enabled, widthDp = targetWidth, heightDp = targetHeight)
        onUpdate(state)
    }

    fun setLandscape(enabled: Boolean) {
        state = state.copy(landscape = enabled)
        onUpdate(state)
    }

    fun setFitToWidth(enabled: Boolean) {
        state = state.copy(fitToWidth = enabled)
        onUpdate(state)
    }

    fun switchWidth(dp: Int) {
        val desktop = Width.isDesktopWidth(dp)
        val height = Width.fromDp(dp)?.defaultHeightDp ?: PREVIEW_HEIGHT_DP
        webView?.let { WebViewFactory.applyUserAgent(it, desktop && desktopUaEnabled, defaultUserAgent) }
        state = state.copy(widthDp = dp, heightDp = height, desktopMode = desktop)
        onUpdate(state)
        scope.launch {
            webView?.let { wv ->
                delay(STEP_SETTLE_MS)
                if (desktop != state.desktopMode) return@launch
                wv.reload()
            }
        }
    }

    fun flagIssue(note: String) {
        val clean = note.trim()
        if (clean.isEmpty()) return
        state = state.copy(pinnedNotes = state.pinnedNotes + clean)
        push(TranscriptEntry(elapsed(), "flag", note = clean))
    }

    fun toggleIssueHighlights() {
        val wv = webView ?: return
        scope.launch {
            if (state.highlightsActive) {
                eval(wv, MotionCssInspector.JS_CLEAR_HIGHLIGHTS)
                state = state.copy(highlightsActive = false)
                onUpdate(state)
            } else {
                val count = unquote(eval(wv, MotionCssInspector.JS_HIGHLIGHT_ISSUES)) ?: "0"
                state = state.copy(highlightsActive = true)
                push(TranscriptEntry(elapsed(), "highlight", note = "$count box(es) drawn"))
            }
        }
    }

    fun runCommand(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        appendTerminal(trimmed, isCommand = true)
        val parsed = CommandRunner.parse(trimmed)
        scope.launch { executeParsed(parsed) }
    }

    fun runBatch(block: String) {
        val cmds = CommandRunner.parseBatch(block)
        if (cmds.isEmpty()) return
        appendTerminal("Running ${cmds.size} command(s)…", isCommand = true)
        scope.launch { cmds.forEach { executeParsed(it) } }
    }

    // --- internals --------------------------------------------------------

    private fun persistentClient(): WebViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
            if (finishedUrl != null && requestedUrl != null && !sameTarget(requestedUrl!!, finishedUrl)) {
                redirectedTo = finishedUrl
            }
            view?.let {
                injectManualObserver(it)
                state = state.copy(
                    pageTitle = it.title,
                    canGoBackInPage = it.canGoBack(),
                )
                onUpdate(state)
            }
            loadWaiter?.let { if (it.isActive) it.complete(Unit) }
        }

        override fun onReceivedHttpError(
            view: WebView?,
            request: WebResourceRequest?,
            errorResponse: WebResourceResponse?,
        ) {
            if (request?.isForMainFrame == true) {
                val msg = "${errorResponse?.statusCode} ${errorResponse?.reasonPhrase.orEmpty()}".trim()
                httpError = msg
                addConsole(ConsoleLevel.ERROR, "HTTP $msg", request.url?.toString(), null)
            }
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
        ) {
            if (request?.isForMainFrame != true) return
            val desc = error?.description?.toString() ?: "Load failed"
            if (error?.errorCode == ERROR_FAILED_SSL_HANDSHAKE) {
                sslError = desc
            } else {
                loadError = desc
            }
            addConsole(ConsoleLevel.ERROR, "Load error: $desc", request.url?.toString(), null)
            loadWaiter?.let { if (it.isActive) it.complete(Unit) }
        }
    }

    private fun resetRunBuffers(url: String, mode: RunMode) {
        runStartElapsed = SystemClock.elapsedRealtime()
        consoleErrors.clear()
        httpError = null
        sslError = null
        loadError = null
        requestedUrl = null
        redirectedTo = null
        widthFindings.clear()
        motionReport = null
        lastManualScrollY = 0
        val startWidth = configuredWidths.firstOrNull()?.dp ?: Width.W360.dp
        val startDesktop = Width.isDesktopWidth(startWidth)
        webView?.let { WebViewFactory.applyUserAgent(it, startDesktop && desktopUaEnabled, defaultUserAgent) }
        state = AuditRunState(
            url = url,
            mode = mode,
            phase = Phase.LOADING,
            widthDp = startWidth,
            heightDp = PREVIEW_HEIGHT_DP,
            activeWidths = configuredWidths.map { it.dp },
            desktopMode = startDesktop,
            fitToWidth = true,
        )
        onUpdate(state)
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun runSession(url: String, mode: RunMode) {
        val wv = webView ?: return
        val auditId = "a" + System.currentTimeMillis()
        val shotsDir = File(storageRoot, "$auditId/shots").apply { mkdirs() }
        state = state.copy(auditId = auditId)
        try {
            push(TranscriptEntry(elapsed(), "load", note = url))
            val firstWidth = configuredWidths.firstOrNull() ?: Width.W360
            loadAndSettle(wv, url, firstWidth)
            push(observeOverflow())
            if (mode == RunMode.MANUAL) {
                runManualLoop(wv)
            } else {
                setPhase(Phase.WALKING)
                runWalker(wv)
            }
            eval(wv, PageWalker.jsScrollTo(MIN_SCROLL_FRAC))
            delay(STEP_SETTLE_MS)
            textZoomPass(wv)
            captureAllWidths(wv, url, shotsDir)
            finalizeScore(shotsDir, wv.title)
            setPhase(Phase.DONE)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            setPhase(Phase.ERROR, e.message ?: e::class.java.simpleName)
        }
    }

    private suspend fun runManualLoop(wv: WebView) {
        injectManualObserver(wv)
        setPhase(Phase.MANUAL)
        pollJob = scope.launch {
            while (isActive && state.phase == Phase.MANUAL) {
                delay(MANUAL_POLL_MS)
                drainManualQueue(wv)
            }
        }
        manualFinish = CompletableDeferred()
        manualFinish?.await()
        manualFinish = null
        pollJob?.cancel()
        push(TranscriptEntry(elapsed(), "manual-finish", note = "user ended exploration"))
    }

    private suspend fun captureAllWidths(wv: WebView, url: String, shotsDir: File) {
        for (width in configuredWidths) {
            if (width.dp != state.widthDp) loadAndSettle(wv, url, width)
            runChecks(wv, width)
            captureFullPage(wv, width, File(shotsDir, "w${width.dp}.png"))
            state = state.copy(capturedWidths = state.capturedWidths + width.dp)
            push(TranscriptEntry(elapsed(), "capture", "${width.dp}dp", "screenshot saved"))
        }
        inspectMotion3d(wv, measureFps = true)
    }

    private suspend fun runWalker(wv: WebView) {
        for (step in PageWalker.plan()) {
            when (step.kind) {
                "observe" -> push(observeOverflow())
                "scroll" -> {
                    val f = step.arg?.toDoubleOrNull()?.coerceIn(MIN_SCROLL_FRAC, MAX_SCROLL_FRAC) ?: 0.0
                    eval(wv, PageWalker.jsScrollTo(f))
                    delay(STEP_SETTLE_MS)
                    push(TranscriptEntry(elapsed(), "scroll", step.arg, "scrolled to ${(f * PERCENT_MULT).toInt()}%"))
                }
                "find-menu" -> {
                    val found = unquote(eval(wv, PageWalker.JS_FIND_MENU))
                    push(
                        TranscriptEntry(
                            elapsed(), "find-menu",
                            note = if (found == "-1") "no safe menu candidate" else "candidate #$found",
                            ok = found != "-1",
                        ),
                    )
                }
                "tap-menu" -> tapMenuStep(wv)
            }
        }
    }

    private suspend fun tapMenuStep(wv: WebView) {
        val before = wv.url
        val result = unquote(eval(wv, PageWalker.JS_TAP_MENU))
        delay(STEP_SETTLE_MS * SETTLE_DOUBLE)
        if (wv.url != null && wv.url != before) {
            wv.goBack()
            delay(STEP_SETTLE_MS)
            push(TranscriptEntry(elapsed(), "tap-menu", note = "left page — went back (safety)", ok = false))
        } else {
            val (note, _) = PageWalker.tapMenuResult(result)
            push(TranscriptEntry(elapsed(), "tap-menu", note = note))
        }
    }

    @Suppress("CyclomaticComplexMethod") // Command dispatcher table over sealed DSL
    private suspend fun executeParsed(cmd: ParsedCommand) {
        val wv = webView
        when (cmd) {
            ParsedCommand.Help -> appendTerminal(CommandRunner.helpText())
            ParsedCommand.Clear -> clearTerminal()
            ParsedCommand.Info -> appendTerminal(TerminalFormatter.formatInfo(state))
            ParsedCommand.OpenConsole -> onOpenConsoleTab?.invoke()
            ParsedCommand.Export -> copyAiSummary()
            ParsedCommand.Diff -> appendTerminal(
                TerminalFormatter.formatDiff(storageRoot, state.auditId, state.url, state.score, state.findings),
            )
            ParsedCommand.Audit -> start(state.url, RunMode.SCRIPTED)
            is ParsedCommand.Desktop -> {
                setDesktopMode(cmd.enabled)
                appendTerminal("desktop=${cmd.enabled} (width=${state.widthDp}dp)")
            }
            is ParsedCommand.Landscape -> {
                setLandscape(cmd.enabled)
                appendTerminal("landscape=${cmd.enabled}")
            }
            is ParsedCommand.Fit -> {
                setFitToWidth(cmd.enabled)
                appendTerminal("fitToWidth=${cmd.enabled}")
            }
            is ParsedCommand.Resize -> {
                switchWidth(cmd.widthDp)
                appendTerminal("Resized viewport to ${cmd.widthDp}dp")
            }
            is ParsedCommand.Flag -> {
                flagIssue(cmd.note)
                appendTerminal("Pinned note: ${cmd.note}")
            }
            is ParsedCommand.Invalid -> appendTerminal(cmd.reason, ok = false)
            else -> if (wv != null) executeWebCommand(wv, cmd) else appendTerminal("WebView not ready", ok = false)
        }
    }

    @Suppress("CyclomaticComplexMethod") // WebView action table over sealed DSL
    private suspend fun executeWebCommand(wv: WebView, cmd: ParsedCommand) {
        when (cmd) {
            is ParsedCommand.Open -> openFromTerminal(wv, cmd.url)
            ParsedCommand.Reload -> {
                wv.reload()
                appendTerminal("Reloaded page")
            }
            ParsedCommand.Back -> appendTerminal(if (goBackInPage()) "Went back" else "No page history")
            ParsedCommand.Forward -> {
                if (wv.canGoForward()) {
                    wv.goForward()
                    appendTerminal("Went forward")
                } else {
                    appendTerminal("No forward history")
                }
            }
            is ParsedCommand.Scroll -> {
                eval(wv, PageWalker.jsScrollTo(cmd.fraction))
                appendTerminal("Scrolled to ${(cmd.fraction * PERCENT_MULT).toInt()}%")
            }
            is ParsedCommand.Zoom -> {
                wv.settings.textZoom = cmd.percent
                state = state.copy(textZoomPercent = cmd.percent)
                onUpdate(state)
                appendTerminal("textZoom=${cmd.percent}%")
            }
            is ParsedCommand.Check -> runTerminalCheck(wv, cmd.group)
            ParsedCommand.HighlightIssues -> {
                val c = unquote(eval(wv, MotionCssInspector.JS_HIGHLIGHT_ISSUES)) ?: "0"
                state = state.copy(highlightsActive = true)
                onUpdate(state)
                appendTerminal("Highlighted $c issue box(es)")
            }
            ParsedCommand.ClearHighlights -> {
                eval(wv, MotionCssInspector.JS_CLEAR_HIGHLIGHTS)
                state = state.copy(highlightsActive = false)
                onUpdate(state)
                appendTerminal("Cleared highlights")
            }
            is ParsedCommand.HighlightSelector -> {
                val c = unquote(eval(wv, MotionCssInspector.jsHighlightSelector(cmd.selector))) ?: "0"
                state = state.copy(highlightsActive = c != "bad-selector")
                onUpdate(state)
                appendTerminal(if (c == "bad-selector") "Invalid selector" else "Matched $c element(s)")
            }
            ParsedCommand.TapMenu -> tapMenuStep(wv)
            is ParsedCommand.Shot -> saveQuickShot(wv, cmd.label)
            else -> Unit
        }
    }

    private suspend fun openFromTerminal(wv: WebView, rawUrl: String) {
        val norm = UrlValidator.normalize(rawUrl)
        if (norm == null) {
            appendTerminal("Invalid URL: $rawUrl", ok = false)
            return
        }
        state = state.copy(url = norm)
        requestedUrl = norm
        onUpdate(state)
        wv.loadUrl(norm)
        appendTerminal("Loading $norm")
    }

    private suspend fun runTerminalCheck(wv: WebView, group: String) {
        if (group == "3d" || group == "css" || group == "fps") {
            val report = inspectMotion3d(wv, measureFps = group == "fps" || group == "3d")
            appendTerminal(
                report?.let { TerminalFormatter.formatMotionReport(it) } ?: "Inspection unavailable",
                ok = report != null,
            )
            return
        }
        val width = Width.fromDp(state.widthDp) ?: Width.W360
        runChecks(wv, width)
        if (group == "all") inspectMotion3d(wv, measureFps = false)
        appendTerminal(TerminalFormatter.formatFindings(state.findings, group))
    }

    private suspend fun saveQuickShot(wv: WebView, label: String?) {
        val prevPhase = state.phase
        val id = state.auditId ?: ("a" + System.currentTimeMillis()).also { state = state.copy(auditId = it) }
        val suffix = System.currentTimeMillis() % SHOT_SUFFIX_MOD
        val name = if (label != null) "$label.png" else "w${state.widthDp}-$suffix.png"
        val dir = File(storageRoot, "$id/shots").apply { mkdirs() }
        captureFullPage(wv, Width.fromDp(state.widthDp) ?: Width.W360, File(dir, name))
        state = state.copy(phase = prevPhase)
        onUpdate(state)
        appendTerminal("Saved $name (${state.widthDp}dp)")
    }

    private suspend fun loadAndSettle(wv: WebView, url: String, width: Width) {
        setPhase(Phase.LOADING)
        WebViewFactory.applyUserAgent(wv, width.isDesktop && desktopUaEnabled, defaultUserAgent)
        state = state.copy(widthDp = width.dp, heightDp = width.defaultHeightDp, desktopMode = width.isDesktop)
        onUpdate(state)
        delay(SETTLE_MS)
        val waiter = CompletableDeferred<Unit>()
        loadWaiter = waiter
        requestedUrl = url
        wv.loadUrl(url)
        withTimeout(loadTimeoutMs) { waiter.await() }
        loadWaiter = null
        delay(SETTLE_MS)
    }

    private suspend fun captureFullPage(wv: WebView, width: Width, file: File) {
        val payload = unquote(eval(wv, PageWalker.JS_OVERFLOW)) ?: "{}"
        val cssH = Regex("\"pageH\":(\\d+)").find(payload)?.groupValues?.get(1)?.toIntOrNull()
            ?: wv.height.coerceAtLeast(PREVIEW_HEIGHT_DP)
        val pageHCss = cssH.coerceIn(1, MAX_PAGE_HEIGHT_CSS)
        val prevH = state.heightDp
        setPhase(Phase.CAPTURING)
        state = state.copy(widthDp = width.dp, heightDp = pageHCss)
        onUpdate(state)
        delay(SETTLE_MS)
        val density = wv.resources.displayMetrics.density
        val bmpW = round(width.dp * density).toInt().coerceAtLeast(1)
        val bmpH = round(pageHCss * density).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        wv.draw(Canvas(bmp))
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out) }
        bmp.recycle()
        state = state.copy(heightDp = prevH)
        onUpdate(state)
    }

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

    private suspend fun inspectMotion3d(wv: WebView, measureFps: Boolean): MotionReport? {
        val raw = unquote(eval(wv, MotionCssInspector.JS_INSPECT))
        var parsed = MotionCssInspector.parseReport(raw) ?: return null
        if (measureFps) {
            eval(wv, MotionCssInspector.JS_FPS_START)
            delay(FPS_WAIT_MS)
            val fpsRaw = unquote(eval(wv, MotionCssInspector.JS_FPS_READ))
            MotionCssInspector.parseFps(fpsRaw)?.let { f ->
                parsed = parsed.copy(fps = f.fps, droppedFrames = f.dropped)
            }
        }
        motionReport = parsed
        MotionCssInspector.toFindings(parsed).forEach { addFinding(it) }
        state = state.copy(motionReport = parsed)
        onUpdate(state)
        return parsed
    }

    private suspend fun observeOverflow(): TranscriptEntry {
        val wv = webView ?: return TranscriptEntry(elapsed(), "observe", ok = false)
        val payload = unquote(eval(wv, PageWalker.JS_OVERFLOW))
        return TranscriptEntry(elapsed(), "observe", note = PageWalker.overflowNote(payload))
    }

    private fun injectManualObserver(wv: WebView) {
        wv.evaluateJavascript(MotionCssInspector.JS_MANUAL_OBSERVER, null)
    }

    private suspend fun drainManualQueue(wv: WebView) {
        val raw = unquote(eval(wv, MotionCssInspector.JS_DRAIN_QUEUE)) ?: return
        runCatching {
            val arr = jsonParser.parseToJsonElement(raw).jsonArray
            for (item in arr) {
                val obj = item.jsonObject
                val kind = obj["k"]?.jsonPrimitive?.content.orEmpty()
                val msg = obj["m"]?.jsonPrimitive?.content.orEmpty()
                val src = obj["s"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                val line = obj["l"]?.jsonPrimitive?.content?.toIntOrNull()?.takeIf { it > 0 }
                handleManualEvent(kind, msg, src, line)
            }
        }
    }

    private fun handleManualEvent(kind: String, msg: String, src: String?, line: Int?) {
        when (kind) {
            "tap" -> {
                state = state.copy(manualTapCount = state.manualTapCount + 1)
                push(TranscriptEntry(elapsed(), "tap", note = msg))
            }
            "js-err", "res-err" -> {
                addConsole(ConsoleLevel.ERROR, msg, src, line)
                push(TranscriptEntry(elapsed(), kind, note = msg, ok = false))
            }
        }
    }

    private fun onManualScroll(scrollY: Int) {
        val wv = webView ?: return
        if (kotlin.math.abs(scrollY - lastManualScrollY) < SCROLL_THRESHOLD_PX) return
        lastManualScrollY = scrollY
        val maxScroll = round(wv.contentHeight * wv.scale).toInt() - wv.height
        push(PageWalker.manualScrollEntry(elapsed(), scrollY, maxScroll.coerceAtLeast(0)))
    }

    private fun addFinding(f: Finding) {
        if (!widthFindings.containsKey(f.id)) {
            widthFindings[f.id] = f
            state = state.copy(findings = widthFindings.values.toList())
            onUpdate(state)
        }
    }

    private fun addConsole(level: ConsoleLevel, message: String, source: String?, line: Int?) {
        if (level == ConsoleLevel.ERROR && consoleErrors.size < MAX_CONSOLE_ENTRIES) {
            consoleErrors.add(message)
        }
        val entry = ConsoleEntry(elapsed(), level, message, source, line)
        state = state.copy(console = (state.console + entry).takeLast(MAX_CONSOLE_ENTRIES))
        onUpdate(state)
    }

    private fun finalizeScore(shotsDir: File, pageTitle: String?) {
        val all = LinkedHashMap<String, Finding>()
        widthFindings.values.forEach { all.putIfAbsent(it.id, it) }
        val errNote = httpError ?: loadError
        ReportSuite.transportFindings(errNote, redirectedTo, sslError, consoleErrors.toList())
            .forEach { all[it.id] = it }
        val findings = all.values.toList()
        val result = Score.compute(findings)
        val shotNames = configuredWidths.map { "w${it.dp}.png" }
        val input = ReportInput(
            url = state.url,
            pageTitle = pageTitle,
            createdAtEpochMs = System.currentTimeMillis(),
            score = result,
            findings = findings,
            shotNames = shotNames,
            transport = ReportTransport(errNote, redirectedTo, sslError, consoleErrors.toList()),
            previous = ReportSuite.previousAudit(storageRoot, state.auditId, state.url),
        )
        val artifactsOk = ReportSuite.assemble(
            shotsDir = shotsDir,
            input = input,
            embedBase64 = inlineBase64,
            motionReport = motionReport,
            pinnedNotes = state.pinnedNotes,
        )
        state = state.copy(
            pageTitle = pageTitle,
            findings = findings,
            score = result.total,
            scoreResult = result,
            reportReady = artifactsOk,
        )
        onUpdate(state)
    }

    private fun copyAiSummary() {
        val text = com.pabi277.pagepulse.audit.report.ReportBuilder.aiSummary(
            ReportInput(
                url = state.url,
                pageTitle = state.pageTitle,
                createdAtEpochMs = System.currentTimeMillis(),
                score = state.scoreResult,
                findings = state.findings,
                shotNames = state.capturedWidths.sorted().map { "w$it.png" },
                transport = ReportTransport(httpError ?: loadError, redirectedTo, sslError, consoleErrors),
                previous = ReportSuite.previousAudit(storageRoot, state.auditId, state.url),
            ),
        )
        onCopyText?.invoke(text)
        appendTerminal("Copied AI summary to clipboard.")
    }

    private fun elapsed(): Long = SystemClock.elapsedRealtime() - runStartElapsed

    private fun push(entry: TranscriptEntry) {
        state = state.copy(transcript = state.transcript + entry)
        onUpdate(state)
    }

    private fun appendTerminal(text: String, isCommand: Boolean = false, ok: Boolean = true) {
        cmdSeq += 1L
        val next = (state.terminal + CommandLine(cmdSeq, text, isCommand, ok)).takeLast(MAX_TERMINAL_LINES)
        state = state.copy(terminal = next)
        onUpdate(state)
    }

    private fun setPhase(phase: Phase, note: String? = null) {
        state = state.copy(phase = phase, error = if (phase == Phase.ERROR) note else state.error)
        onUpdate(state)
    }

    private fun mapConsoleLevel(level: ConsoleMessage.MessageLevel?): ConsoleLevel = when (level) {
        ConsoleMessage.MessageLevel.ERROR -> ConsoleLevel.ERROR
        ConsoleMessage.MessageLevel.WARNING -> ConsoleLevel.WARN
        ConsoleMessage.MessageLevel.DEBUG, ConsoleMessage.MessageLevel.LOG -> ConsoleLevel.LOG
        else -> ConsoleLevel.INFO
    }

    private fun sameTarget(a: String, b: String): Boolean {
        val strip = { u: String -> u.substringAfter("://").removePrefix("www.").trimEnd('/') }
        return strip(a) == strip(b)
    }

    private suspend fun eval(wv: WebView, js: String): String? =
        suspendCancellableCoroutine { cont ->
            wv.evaluateJavascript(js) { result -> if (cont.isActive) cont.resume(result) }
        }

    private fun unquote(raw: String?): String? {
        val s = raw ?: return null
        if (s == "null") return null
        return if (s.length >= MIN_QUOTED_LEN && s.startsWith("\"") && s.endsWith("\"")) {
            s.substring(1, s.length - 1).replace("\\\"", "\"").replace("\\\\", "\\")
        } else {
            s
        }
    }
}
