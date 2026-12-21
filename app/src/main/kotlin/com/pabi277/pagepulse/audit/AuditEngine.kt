package com.pabi277.pagepulse.audit

import android.os.SystemClock
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.pabi277.pagepulse.audit.capture.WebViewCapture
import com.pabi277.pagepulse.audit.checks.ChecksJs
import com.pabi277.pagepulse.audit.checks.DeepAuditJs
import com.pabi277.pagepulse.audit.checks.DeepHealthReport
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.MotionCssInspector
import com.pabi277.pagepulse.audit.checks.MotionReport
import com.pabi277.pagepulse.audit.checks.Score
import com.pabi277.pagepulse.audit.checks.Severity
import com.pabi277.pagepulse.audit.console.ChainStep
import com.pabi277.pagepulse.audit.console.CommandAssertions
import com.pabi277.pagepulse.audit.console.CommandRunner
import com.pabi277.pagepulse.audit.console.ParsedCommand
import com.pabi277.pagepulse.audit.console.ShotMode
import com.pabi277.pagepulse.audit.crawl.BrokenLink
import com.pabi277.pagepulse.audit.crawl.CrawlMode
import com.pabi277.pagepulse.audit.crawl.PageAuditSummary
import com.pabi277.pagepulse.audit.crawl.SiteCrawler
import com.pabi277.pagepulse.audit.crawl.SiteFetcher
import com.pabi277.pagepulse.audit.report.ReportBuilder
import com.pabi277.pagepulse.audit.report.ReportInput
import com.pabi277.pagepulse.audit.report.ReportSuite
import com.pabi277.pagepulse.audit.report.ReportTransport
import com.pabi277.pagepulse.data.UrlValidator
import java.io.File
import java.net.URI
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Drives single-page or multi-page audits and live inspection against ONE
 * persistent [WebView] (never destroyed across phases — fixes Manual watch
 * white-screen bug). Uses hardware [PixelCopy] captures via [EngineOps],
 * readiness waits, subresource error tracking, deep health/CWV/SEO checks,
 * same-origin crawling, and the chained offline `>_` Terminal DSL.
 */
@Suppress("TooManyFunctions", "LargeClass")
class AuditEngine(
    private val scope: CoroutineScope,
    private val storageRoot: File,
    private val onUpdate: (AuditRunState) -> Unit,
) {

    companion object {
        private const val DEFAULT_TIMEOUT_MS = 30_000L
        private const val SETTLE_MS = 500L
        private const val STEP_SETTLE_MS = 300L
        private const val HASH_SETTLE_MS = 550L
        private const val HASH_ROUTE_CHANGE_WAIT_MS = 3_000L
        private const val MANUAL_NAV_SETTLE_MS = 650L
        private const val WIDTH_SETTLE_MS = 450L
        private const val MAX_SESSION_PAGES = 25
        private const val PREVIEW_HEIGHT_DP = 640
        private const val SCROLL_THRESHOLD_PX = 48
        private const val TEXT_ZOOM_PERCENT = 200
        private const val TEXT_ZOOM_NORMAL = 100
        private const val MAX_CONSOLE_ENTRIES = 200
        private const val MAX_TERMINAL_LINES = 200
        private const val MAX_CMD_HISTORY = 40
        private const val MAX_SUBRESOURCE_ERRS = 60
        private const val MANUAL_POLL_MS = 700L
        private const val FPS_WAIT_MS = 720L
        private const val MIN_SCROLL_FRAC = 0.0
        private const val MAX_SCROLL_FRAC = 1.0
        private const val MS_PER_SECOND = 1000L
        private const val SETTLE_DOUBLE = 2
        private const val PERCENT_MULT = 100
        private const val SHOT_SUFFIX_MOD = 10_000L
        private const val WAIT_IDLE_MS = 900L
        private const val MANUAL_READY_WAIT_MS = 10_000L
        private const val READY_MIN_BUDGET_MS = 12_000L
        private const val READY_MAX_BUDGET_MS = 20_000L
        private const val HTTP_ERR_MIN = 400
    }

    private var webView: WebView? = null
    private var defaultUserAgent: String = ""
    private var activeJob: Job? = null
    private var pollJob: Job? = null
    private var terminalJob: Job? = null
    private val terminalQueue = ArrayDeque<List<ChainStep>>()
    private var reportDirty: Boolean = false
    private var loadWaiter: CompletableDeferred<Unit>? = null
    private var manualFinish: CompletableDeferred<Unit>? = null
    private var runStartElapsed: Long = 0L
    private var state: AuditRunState = AuditRunState()
    private var lastManualScrollY: Int = 0
    private var cmdSeq: Long = 0L
    private var configuredWidths: List<Width> = Width.DEFAULT_AUDIT_WIDTHS
    private var loadTimeoutMs: Long = DEFAULT_TIMEOUT_MS
    private var desktopUaEnabled: Boolean = true
    private var inlineBase64: Boolean = true
    private val jsonParser = Json { ignoreUnknownKeys = true }

    private val consoleErrors = mutableListOf<String>()
    private val subresourceErrs = mutableListOf<String>()
    private var lastHttpStatus: Int? = null
    private var httpError: String? = null
    private var sslError: String? = null
    private var loadError: String? = null
    private var requestedUrl: String? = null
    private var waitingForUrl: String? = null
    private var redirectedTo: String? = null
    @Volatile private var pageProgress: Int = 0
    @Volatile private var hasSeenPageStart: Boolean = false
    @Volatile private var lastLoadFinished: Boolean = false
    private val widthFindings = LinkedHashMap<String, Finding>()
    private var motionReport: MotionReport? = null
    private var deepHealth: DeepHealthReport? = null
    private var sitemapUrls: List<String> = emptyList()
    private var robotsDisallowed: List<String> = emptyList()
    private var currentShotsDir: File? = null
    private val sessionPages = mutableListOf<PageAuditSummary>()
    private val capturedPageKeys = LinkedHashSet<String>()
    private var pendingManualNavUrl: String? = null
    private var manualCaptureActive: Boolean = false

    var onCopyText: ((String) -> Unit)? = null
    var onOpenConsoleTab: (() -> Unit)? = null
    var onOpenGallery: (() -> Unit)? = null
    var onReportUpdated: ((AuditRunState) -> Unit)? = null

    fun configure(
        widths: Set<Int>,
        timeoutSeconds: Int,
        desktopUa: Boolean,
        inlineBase64Shots: Boolean,
    ) {
        val resolved = Width.entries.filter { it.dp in widths }
        configuredWidths = resolved.ifEmpty { Width.DEFAULT_AUDIT_WIDTHS }
        loadTimeoutMs = timeoutSeconds.coerceAtLeast(1) * MS_PER_SECOND
        desktopUaEnabled = desktopUa
        inlineBase64 = inlineBase64Shots
    }

    fun attach(wv: WebView) {
        if (webView === wv) return
        webView = wv
        defaultUserAgent = wv.settings.userAgentString.orEmpty()
        wv.webViewClient = persistentClient()
        wv.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                addConsole(mapConsoleLevel(msg.messageLevel()), msg.message(), msg.sourceId(), msg.lineNumber())
                return true
            }

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                pageProgress = newProgress.coerceIn(0, PERCENT_MULT)
                if (loadWaiter != null || (state.phase == Phase.LOADING && state.loadStage != null)) {
                    val stage = if (pageProgress < PERCENT_MULT) {
                        "Loading page ($pageProgress%)…"
                    } else {
                        "Checking page readiness…"
                    }
                    if (state.loadProgress != pageProgress || state.loadStage != stage) {
                        state = state.copy(loadProgress = pageProgress, loadStage = stage)
                        onUpdate(state)
                    }
                }
            }
        }
        wv.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            if (state.phase == Phase.MANUAL) onManualScroll(scrollY)
        }
    }

    fun detach() {
        activeJob?.cancel()
        pollJob?.cancel()
        terminalQueue.clear()
        terminalJob?.cancel()
        terminalJob = null
        loadWaiter?.cancel()
        manualFinish?.cancel()
        webView?.setOnScrollChangeListener(null)
        webView?.stopLoading()
        webView?.destroy()
        webView = null
    }

    fun start(
        url: String,
        mode: RunMode,
        crawlMode: CrawlMode = CrawlMode.SINGLE,
        customUrls: List<String> = emptyList(),
    ) {
        if (activeJob?.isActive == true) return
        resetRunBuffers(url, mode, crawlMode)
        activeJob = scope.launch { runSession(url, mode, crawlMode, customUrls) }
    }

    fun cancel() {
        activeJob?.cancel()
        pollJob?.cancel()
        loadWaiter?.cancel()
        manualFinish?.cancel()
        webView?.stopLoading()
        setPhase(Phase.CANCELLED)
    }

    fun finishManual() {
        manualFinish?.complete(Unit)
    }

    fun goBackInPage(): Boolean {
        val wv = webView ?: return false
        if (!wv.canGoBack()) return false
        wv.goBack()
        return true
    }

    fun clearConsole() {
        consoleErrors.clear()
        subresourceErrs.clear()
        state = state.copy(console = emptyList(), subresourceErrors = emptyList())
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
    }

    fun flagIssue(note: String) {
        val clean = note.trim()
        if (clean.isEmpty()) return
        state = state.copy(pinnedNotes = state.pinnedNotes + clean)
        reportDirty = true
        push(TranscriptEntry(elapsed(), "flag", note = clean))
        if (terminalJob?.isActive != true && canSyncReportNow()) {
            scope.launch { syncReport() }
        }
    }

    fun toggleIssueHighlights() {
        val wv = webView ?: return
        scope.launch {
            if (state.highlightsActive) {
                EngineOps.evalJs(wv, MotionCssInspector.JS_CLEAR_HIGHLIGHTS)
                state = state.copy(highlightsActive = false)
                onUpdate(state)
            } else {
                val c = EngineOps.unquote(EngineOps.evalJs(wv, MotionCssInspector.JS_HIGHLIGHT_ISSUES)) ?: "0"
                state = state.copy(highlightsActive = true)
                push(TranscriptEntry(elapsed(), "highlight", note = "$c box(es) drawn"))
            }
        }
    }

    fun runCommand(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val history = (listOf(trimmed) + state.commandHistory.filterNot { it == trimmed }).take(MAX_CMD_HISTORY)
        state = state.copy(commandHistory = history)
        appendTerminal(trimmed, isCommand = true)
        val steps = CommandRunner.parseChainSteps(trimmed)
        enqueueTerminalSteps(steps)
    }

    fun runBatch(block: String) {
        val total = CommandRunner.countBatchSteps(block)
        val steps = CommandRunner.parseBatchSteps(block)
        if (steps.isEmpty()) return
        val trimmed = block.trim()
        val history = (listOf(trimmed) + state.commandHistory.filterNot { it == trimmed }).take(MAX_CMD_HISTORY)
        state = state.copy(commandHistory = history)
        val note = if (total > CommandRunner.MAX_BATCH_LINES) {
            "Running first ${steps.size} of $total command(s) (limit ${CommandRunner.MAX_BATCH_LINES})…"
        } else {
            "Running ${steps.size} command(s)…"
        }
        appendTerminal(note, isCommand = true)
        enqueueTerminalSteps(steps)
    }

    fun stopTerminal() {
        val wasActive = terminalJob?.isActive == true || terminalQueue.isNotEmpty()
        terminalQueue.clear()
        terminalJob?.cancel()
        terminalJob = null
        state = state.copy(terminalBusy = false, queuedCommands = 0)
        onUpdate(state)
        if (wasActive) appendTerminal("Stopped queued commands.", ok = false)
    }

    private fun enqueueTerminalSteps(steps: List<ChainStep>) {
        if (steps.isEmpty()) return
        terminalQueue.addLast(steps)
        if (terminalJob?.isActive == true) {
            state = state.copy(queuedCommands = terminalQueue.size)
            onUpdate(state)
            appendTerminal("Queued (${terminalQueue.size} batch(es) pending)…")
            return
        }
        terminalJob = scope.launch { drainTerminalQueue() }
    }

    private suspend fun drainTerminalQueue() {
        val myJob = currentCoroutineContext()[Job]
        state = state.copy(terminalBusy = true, queuedCommands = (terminalQueue.size - 1).coerceAtLeast(0))
        onUpdate(state)
        try {
            while (terminalQueue.isNotEmpty() && currentCoroutineContext().isActive) {
                val next = terminalQueue.removeFirst()
                state = state.copy(queuedCommands = terminalQueue.size)
                onUpdate(state)
                runSteps(next)
                if (reportDirty && canSyncReportNow()) syncReport()
            }
        } finally {
            if (terminalJob === myJob) {
                terminalJob = null
                state = state.copy(terminalBusy = false, queuedCommands = 0)
                onUpdate(state)
            }
        }
    }

    private suspend fun runSteps(steps: List<ChainStep>): Boolean {
        var prevOk = true
        var allOk = true
        for (step in steps) {
            if (step.requiresPrevOk && !prevOk) {
                appendTerminal("Skipped (previous step failed): ${step.raw}", ok = false)
                allOk = false
            } else {
                val ok = executeParsed(step.command)
                prevOk = ok
                if (!ok) allOk = false
            }
        }
        return allOk
    }

    private fun persistentClient(): WebViewClient = object : WebViewClient() {
        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
            if (url != "about:blank" || requestedUrl == "about:blank") {
                hasSeenPageStart = true
                pageProgress = 0
            }
        }

        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
            val isManual = state.phase == Phase.MANUAL
            if (!isManual && finishedUrl != null && isRedirected(finishedUrl)) {
                redirectedTo = finishedUrl
            }
            view?.let {
                injectManualObserver(it)
                state = state.copy(pageTitle = it.title, canGoBackInPage = it.canGoBack())
                onUpdate(state)
            }
            if (isManual && !finishedUrl.isNullOrBlank()) {
                queueManualPageCapture(finishedUrl)
            }
            val expected = waitingForUrl
            val spuriousBlank = finishedUrl == "about:blank" && expected != "about:blank"
            val staleFinish = !hasSeenPageStart && finishedUrl != null &&
                expected != null && !sameTarget(expected, finishedUrl)
            if (!spuriousBlank && !staleFinish) {
                lastLoadFinished = true
                loadWaiter?.let { if (it.isActive) it.complete(Unit) }
            }
        }

        private fun isRedirected(finishedUrl: String): Boolean {
            val req = requestedUrl ?: return false
            return !sameTarget(req, finishedUrl)
        }

        override fun onReceivedHttpError(
            view: WebView?,
            request: WebResourceRequest?,
            errorResponse: WebResourceResponse?,
        ) {
            val code = errorResponse?.statusCode ?: return
            val label = "HTTP $code ${errorResponse.reasonPhrase.orEmpty()} — ${request?.url}".trim()
            if (request?.isForMainFrame == true) {
                lastHttpStatus = code
                if (code >= HTTP_ERR_MIN) httpError = "$code ${errorResponse.reasonPhrase.orEmpty()}".trim()
                addConsole(ConsoleLevel.ERROR, label, request.url?.toString(), null)
            } else if (code >= HTTP_ERR_MIN) {
                recordSubresourceError(label)
            }
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
        ) {
            val desc = error?.description?.toString() ?: "Load failed"
            if (request?.isForMainFrame != true) {
                recordSubresourceError("Resource error: $desc — ${request?.url}")
                return
            }
            if (error?.errorCode == ERROR_FAILED_SSL_HANDSHAKE) sslError = desc else loadError = desc
            addConsole(ConsoleLevel.ERROR, "Load error: $desc", request.url?.toString(), null)
            loadWaiter?.let { if (it.isActive) it.complete(Unit) }
        }
    }

    private fun resetRunBuffers(url: String, mode: RunMode, crawlMode: CrawlMode) {
        runStartElapsed = SystemClock.elapsedRealtime()
        consoleErrors.clear()
        subresourceErrs.clear()
        lastHttpStatus = null
        httpError = null
        sslError = null
        loadError = null
        requestedUrl = null
        redirectedTo = null
        widthFindings.clear()
        motionReport = null
        deepHealth = null
        sitemapUrls = emptyList()
        robotsDisallowed = emptyList()
        currentShotsDir = null
        sessionPages.clear()
        capturedPageKeys.clear()
        pendingManualNavUrl = null
        manualCaptureActive = false
        lastManualScrollY = 0
        reportDirty = false
        val startWidth = configuredWidths.firstOrNull()?.dp ?: Width.W360.dp
        val startDesktop = Width.isDesktopWidth(startWidth)
        webView?.let { WebViewFactory.applyUserAgent(it, startDesktop && desktopUaEnabled, defaultUserAgent) }
        state = AuditRunState(
            url = url,
            mode = mode,
            crawlMode = crawlMode,
            crawlCurrent = 1,
            crawlTotal = if (crawlMode == CrawlMode.SINGLE) 1 else crawlMode.maxPages,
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
    private suspend fun runSession(
        url: String,
        mode: RunMode,
        crawlMode: CrawlMode,
        customUrls: List<String>,
    ) {
        val wv = webView ?: return
        val auditId = "a" + System.currentTimeMillis()
        val shotsDir = File(storageRoot, "$auditId/shots").apply { mkdirs() }
        currentShotsDir = shotsDir
        state = state.copy(auditId = auditId)
        try {
            push(TranscriptEntry(elapsed(), "load", note = url))
            val firstWidth = configuredWidths.firstOrNull() ?: Width.W360
            val initialLoad = loadAndSettle(wv, url, firstWidth)
            if (initialLoad.outcome == PageReadiness.LoadOutcome.TIMED_OUT && initialLoad.blankFrame) {
                val secs = loadTimeoutMs / MS_PER_SECOND
                val msg = "Timed out after ${secs}s before page rendered — retry or raise Load timeout in Settings."
                push(TranscriptEntry(elapsed(), "load-timeout", note = msg, ok = false))
                setPhase(Phase.ERROR, msg)
                return
            }
            if (initialLoad.outcome == PageReadiness.LoadOutcome.SLOW_LOADED) {
                addFinding(
                    Finding(
                        id = "load-slow",
                        dim = Score.DIM_STATE,
                        severity = Severity.WARN,
                        message = initialLoad.detail ?: "Page loaded slowly; background requests were still active",
                    ),
                )
            }
            push(observeOverflow())
            val broken = mutableListOf<BrokenLink>()
            if (mode == RunMode.MANUAL) {
                runManualSession(wv, url, shotsDir, firstWidth.dp)
            } else {
                runAutoSession(wv, url, crawlMode, customUrls, shotsDir, firstWidth.dp, broken)
            }
            val finalPages = sessionPages.toList()
            val finalSiteScore = SiteCrawler.siteScore(finalPages, null)
            finalizeScore(
                shotsDir = shotsDir,
                pageTitle = wv.title,
                pages = finalPages,
                brokenLinks = broken,
                siteScoreOverride = finalSiteScore,
                runMode = if (mode == RunMode.MANUAL) "manual" else "auto",
            )
            setPhase(Phase.DONE)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            setPhase(Phase.ERROR, e.message ?: e::class.java.simpleName)
        }
    }

    @Suppress("LongParameterList")
    private suspend fun runAutoSession(
        wv: WebView,
        url: String,
        crawlMode: CrawlMode,
        customUrls: List<String>,
        shotsDir: File,
        firstWidthDp: Int,
        broken: MutableList<BrokenLink>,
    ) {
        // Capture & inspect on the pristine page BEFORE PageWalker taps menus/drawers.
        inspectDeepHealth(wv, firstWidthDp)
        captureAllWidths(wv, url, shotsDir)
        val homeShot = "w${firstWidthDp}.png"
        val savedHomeShot = state.shots.firstOrNull { it.name == homeShot }?.name
        capturedPageKeys.add(SiteCrawler.pageVisitKey(url))
        sessionPages += buildPageSummary(url, 0, wv.title, shotName = savedHomeShot, source = "auto")
        state = state.copy(crawledPages = sessionPages.toList())
        onUpdate(state)
        runWalker(wv)
        EngineOps.evalJs(
            wv,
            "document.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',bubbles:true}));",
        )
        EngineOps.evalJs(wv, PageWalker.jsScrollTo(MIN_SCROLL_FRAC))
        delay(STEP_SETTLE_MS)
        textZoomPass(wv)
        if (crawlMode != CrawlMode.SINGLE) {
            runMultiPageCrawl(wv, url, crawlMode, customUrls, shotsDir, broken)
        }
    }

    private suspend fun runManualSession(wv: WebView, startUrl: String, shotsDir: File, widthDp: Int) {
        inspectMotion3d(wv, measureFps = false)
        captureManualScreenIfNew(wv, startUrl, shotsDir, widthDp)
        runManualLoop(wv, shotsDir)
        val finalUrl = wv.url?.takeIf { it.isNotBlank() } ?: startUrl
        captureManualScreenIfNew(wv, finalUrl, shotsDir, state.widthDp)
        SiteCrawler.crossPageFindings(sessionPages, emptyList()).forEach { addFinding(it) }
    }

    @Suppress("LongParameterList")
    private suspend fun runMultiPageCrawl(
        wv: WebView,
        startUrl: String,
        crawlMode: CrawlMode,
        customUrls: List<String>,
        shotsDir: File,
        broken: MutableList<BrokenLink>,
    ) {
        push(TranscriptEntry(elapsed(), "discover", note = "checking robots.txt / sitemap.xml"))
        val (rules, smUrls) = SiteFetcher.discover(startUrl)
        robotsDisallowed = rules.disallowed
        sitemapUrls = smUrls
        val combined = (smUrls + deepHealth?.internalLinks.orEmpty()).distinct()
        val targets = SiteCrawler.selectTargets(startUrl, combined, robotsDisallowed, crawlMode, customUrls)
            .take(MAX_SESSION_PAGES)
        state = state.copy(discoveredRoutes = targets, crawlTotal = targets.size)
        onUpdate(state)
        deepHealth?.internalLinks?.let { links ->
            broken += SiteFetcher.checkLinks(SiteCrawler.pageLabel(startUrl, startUrl), links)
            state = state.copy(brokenLinks = broken.toList())
            onUpdate(state)
        }
        val secondary = targets.drop(1)
        for ((idx, nextUrl) in secondary.withIndex()) {
            val pageNum = idx + SETTLE_DOUBLE
            state = state.copy(crawlCurrent = pageNum)
            push(TranscriptEntry(elapsed(), "crawl", note = "[$pageNum/${targets.size}] ${pathOf(nextUrl)}"))
            lastHttpStatus = null
            httpError = null
            sslError = null
            loadError = null
            redirectedTo = null
            val loadRes = loadAndSettle(wv, nextUrl, Width.W390)
            if (!loadRes.isUsable && loadRes.blankFrame) {
                val note = "${pathOf(nextUrl)} — timed out / blank (screenshot skipped)"
                push(TranscriptEntry(elapsed(), "crawl-skip", note = note, ok = false))
                sessionPages += buildPageSummary(nextUrl, 1, wv.title, shotName = null, source = "auto")
                state = state.copy(crawledPages = sessionPages.toList())
                onUpdate(state)
            } else {
                captureAndRecordPage(wv, nextUrl, shotsDir, Width.W390, pageNum, "auto", 1)
            }
        }
        SiteCrawler.crossPageFindings(sessionPages, broken).forEach { addFinding(it) }
    }

    private suspend fun runManualLoop(wv: WebView, shotsDir: File) {
        injectManualObserver(wv)
        setPhase(Phase.MANUAL)
        pollJob = scope.launch {
            while (isActive && state.phase == Phase.MANUAL) {
                delay(MANUAL_POLL_MS)
                drainManualQueue(wv)
                val pending = pendingManualNavUrl
                if (pending != null && !manualCaptureActive) {
                    pendingManualNavUrl = null
                    manualCaptureActive = true
                    try {
                        delay(MANUAL_NAV_SETTLE_MS)
                        captureManualScreenIfNew(wv, pending, shotsDir, state.widthDp)
                    } finally {
                        manualCaptureActive = false
                    }
                }
            }
        }
        manualFinish = CompletableDeferred()
        manualFinish?.await()
        manualFinish = null
        pollJob?.cancel()
        push(TranscriptEntry(elapsed(), "manual-finish", note = "${sessionPages.size} screen(s) recorded"))
    }

    private fun queueManualPageCapture(url: String) {
        if (sessionPages.size >= MAX_SESSION_PAGES) return
        val key = SiteCrawler.pageVisitKey(url)
        if (key in capturedPageKeys) return
        pendingManualNavUrl = url
    }

    private suspend fun captureManualScreenIfNew(wv: WebView, url: String, shotsDir: File, widthDp: Int) {
        if (sessionPages.size >= MAX_SESSION_PAGES) return
        val key = SiteCrawler.pageVisitKey(url)
        if (!capturedPageKeys.add(key)) return
        val width = Width.fromDp(widthDp) ?: Width.W390
        val pageNum = sessionPages.size + 1
        val (_, blank) = waitReadyWithStage(wv, MANUAL_READY_WAIT_MS)
        if (blank) {
            capturedPageKeys.remove(key)
            val label = SiteCrawler.pageLabel(state.url, url)
            push(TranscriptEntry(elapsed(), "screen-skip", note = "$label still blank (will retry)", ok = false))
            return
        }
        captureAndRecordPage(wv, url, shotsDir, width, pageNum, "manual", 0)
    }

    @Suppress("LongParameterList")
    private suspend fun captureAndRecordPage(
        wv: WebView,
        pageUrl: String,
        shotsDir: File,
        width: Width,
        pageNum: Int,
        source: String,
        depth: Int,
    ) {
        if (state.phase == Phase.LOADING) setPhase(Phase.CAPTURING)
        val checkFindings = runChecks(wv, width)
        val pageDeep = inspectDeepHealth(wv, width.dp)
        val shotName = SiteCrawler.pageShotFileName(pageNum, pageUrl)
        val out = File(shotsDir, shotName)
        val res = EngineOps.captureShot(
            wv,
            ShotMode.Full,
            out,
            maxBands = WebViewCapture.DEFAULT_AUDIT_MAX_SCROLLS,
        )
        val savedName = if (res.ok) {
            recordShot(shotName, out, width.dp, res.method)
            shotName
        } else {
            if (res.isBlank && source == "manual") capturedPageKeys.remove(SiteCrawler.pageVisitKey(pageUrl))
            null
        }
        val deepFindings = pageDeep?.let { DeepAuditJs.toFindings(it, width.dp) }.orEmpty()
        val pageOwnFindings = (checkFindings + deepFindings).distinctBy { it.id }
        sessionPages += buildPageSummary(pageUrl, depth, wv.title, pageDeep, pageOwnFindings, savedName, source)
        state = state.copy(crawledPages = sessionPages.toList())
        val label = SiteCrawler.pageLabel(state.url, pageUrl)
        val kind = if (source == "manual") "screen" else "shot"
        val note = if (res.ok) "$label (${res.method})" else "$label — skipped (${res.error ?: "capture failed"})"
        push(TranscriptEntry(elapsed(), kind, note = note, ok = res.ok))
        onUpdate(state)
    }

    private suspend fun captureAllWidths(wv: WebView, url: String, shotsDir: File) {
        for (width in configuredWidths) {
            var loadOk = true
            if (width.dp != state.widthDp) {
                val loadRes = loadAndSettle(wv, url, width)
                loadOk = loadRes.isUsable || !loadRes.blankFrame
                if (width.dp > Width.W390.dp && loadOk) delay(WIDTH_SETTLE_MS)
            }
            if (!loadOk) {
                push(TranscriptEntry(elapsed(), "capture", "${width.dp}dp", "skipped (timed out / blank)", ok = false))
            } else {
                runChecks(wv, width)
                if (width == configuredWidths.firstOrNull()) inspectMotion3d(wv, measureFps = true)
                val name = "w${width.dp}.png"
                val out = File(shotsDir, name)
                setPhase(Phase.CAPTURING)
                val maxBands = if (width.isDesktop) {
                    WebViewCapture.DESKTOP_MAX_SCROLLS
                } else {
                    WebViewCapture.DEFAULT_AUDIT_MAX_SCROLLS
                }
                val res = EngineOps.captureShot(wv, ShotMode.Full, out, maxBands = maxBands)
                if (res.ok) recordShot(name, out, width.dp, res.method)
                state = state.copy(capturedWidths = state.capturedWidths + width.dp)
                val note = if (res.ok) "saved (${res.method})" else "skipped (${res.error ?: "blank/failed"})"
                push(TranscriptEntry(elapsed(), "capture", "${width.dp}dp", note, ok = res.ok))
            }
        }
    }

    private suspend fun runWalker(wv: WebView) {
        setPhase(Phase.WALKING)
        for (step in PageWalker.plan()) {
            when (step.kind) {
                "observe" -> push(observeOverflow())
                "scroll" -> {
                    val f = step.arg?.toDoubleOrNull()?.coerceIn(MIN_SCROLL_FRAC, MAX_SCROLL_FRAC) ?: 0.0
                    EngineOps.evalJs(wv, PageWalker.jsScrollTo(f))
                    delay(STEP_SETTLE_MS)
                    push(TranscriptEntry(elapsed(), "scroll", step.arg, "${(f * PERCENT_MULT).toInt()}%"))
                }
                "find-menu" -> {
                    val idx = EngineOps.unquote(EngineOps.evalJs(wv, PageWalker.JS_FIND_MENU))
                    push(TranscriptEntry(elapsed(), "find-menu", note = "candidate=$idx"))
                }
                "tap-menu" -> tapMenuStep(wv)
            }
        }
    }

    private suspend fun tapMenuStep(wv: WebView) {
        val before = wv.url
        val result = EngineOps.unquote(EngineOps.evalJs(wv, PageWalker.JS_TAP_MENU))
        delay(STEP_SETTLE_MS * SETTLE_DOUBLE)
        val after = wv.url
        if (before != null && after != null && before != after) {
            wv.goBack()
            delay(STEP_SETTLE_MS)
            push(TranscriptEntry(elapsed(), "tap-menu", note = "left page — went back (safety)", ok = false))
        } else {
            val (note, _) = PageWalker.tapMenuResult(result)
            push(TranscriptEntry(elapsed(), "tap-menu", note = note))
        }
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    private suspend fun executeParsed(cmd: ParsedCommand): Boolean {
        val wv = webView
        return when (cmd) {
            ParsedCommand.Help -> okOutput(CommandRunner.helpText())
            ParsedCommand.Clear -> {
                clearTerminal()
                true
            }
            ParsedCommand.Info -> okOutput(TerminalFormatter.formatInfo(state))
            ParsedCommand.OpenConsole -> {
                onOpenConsoleTab?.invoke()
                true
            }
            ParsedCommand.Export -> {
                copyAiSummary()
                true
            }
            ParsedCommand.ListShots -> {
                listShotsTerminal()
                true
            }
            ParsedCommand.ListMacros -> okOutput(
                "Macros:\n" + CommandAssertions.MACROS.entries.joinToString("\n") { "  ${it.key}: ${it.value}" },
            )
            ParsedCommand.Routes -> {
                showRoutesTerminal()
                true
            }
            ParsedCommand.Net -> {
                showNetTerminal()
                true
            }
            ParsedCommand.Diff -> okOutput(
                TerminalFormatter.formatDiff(storageRoot, state.auditId, state.url, state.score, state.findings),
            )
            ParsedCommand.Audit -> {
                start(state.url, RunMode.SCRIPTED, state.crawlMode)
                true
            }
            is ParsedCommand.AssertExpr -> runAssertTerminal(cmd.expr)
            is ParsedCommand.Macro -> runSteps(
                CommandRunner.parseBatchSteps(CommandAssertions.MACROS[cmd.name].orEmpty()),
            )
            is ParsedCommand.WaitMs -> {
                delay(cmd.millis)
                okOutput("Waited ${cmd.millis}ms")
            }
            is ParsedCommand.Desktop -> toggleMode("desktop", cmd.enabled) { setDesktopMode(it) }
            is ParsedCommand.Landscape -> toggleMode("landscape", cmd.enabled) { setLandscape(it) }
            is ParsedCommand.Fit -> toggleMode("fit", cmd.enabled) { setFitToWidth(it) }
            is ParsedCommand.Flag -> {
                flagIssue(cmd.note)
                okOutput("Pinned note: ${cmd.note}")
            }
            is ParsedCommand.Invalid -> {
                appendTerminal(cmd.reason, ok = false)
                false
            }
            else -> if (wv != null) {
                executeWebCommand(wv, cmd)
            } else {
                appendTerminal("WebView not ready", ok = false)
                false
            }
        }
    }

    private fun okOutput(msg: String): Boolean {
        appendTerminal(msg)
        return true
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    private suspend fun executeWebCommand(wv: WebView, cmd: ParsedCommand): Boolean = when (cmd) {
        is ParsedCommand.Open -> openFromTerminal(wv, cmd.url)
        ParsedCommand.Reload -> {
            val res = reloadAndWait(wv)
            val msg = if (res.isUsable) {
                "Reloaded & ready"
            } else {
                "Reload incomplete: ${res.detail ?: res.verdict.stageLabel}"
            }
            appendTerminal(msg, ok = res.isUsable)
            res.isUsable
        }
        ParsedCommand.WaitLoad -> {
            val (verdict, blank) = waitReadyWithStage(wv, loadTimeoutMs.coerceAtMost(READY_MAX_BUDGET_MS))
            val ready = !blank && verdict == PageReadiness.ReadinessVerdict.READY
            val msg = if (ready) {
                "Page loaded & painted (DOM, media & frames ready)"
            } else {
                "Page not fully ready (${verdict.stageLabel}, blank=$blank)"
            }
            appendTerminal(msg, ok = ready)
            ready
        }
        ParsedCommand.WaitIdle -> {
            delay(WAIT_IDLE_MS)
            val (_, blank) = waitReadyWithStage(wv, MANUAL_READY_WAIT_MS)
            appendTerminal(if (!blank) "Idle wait complete" else "Page still blank after idle wait", ok = !blank)
            !blank
        }
        is ParsedCommand.Resize -> {
            switchWidth(cmd.widthDp)
            val res = reloadAndWait(wv)
            val msg = if (res.isUsable) {
                "Resized & settled at ${cmd.widthDp}dp"
            } else {
                "Resized to ${cmd.widthDp}dp, but load incomplete: ${res.detail ?: res.verdict.stageLabel}"
            }
            appendTerminal(msg, ok = res.isUsable)
            res.isUsable
        }
        ParsedCommand.Back -> okOutput(if (goBackInPage()) "Went back" else "No page history")
        ParsedCommand.Forward -> {
            if (wv.canGoForward()) wv.goForward()
            okOutput(if (wv.canGoForward()) "Went forward" else "Forward triggered")
        }
        is ParsedCommand.Scroll -> {
            EngineOps.evalJs(wv, PageWalker.jsScrollTo(cmd.fraction))
            okOutput("Scrolled to ${(cmd.fraction * PERCENT_MULT).toInt()}%")
        }
        is ParsedCommand.Zoom -> {
            wv.settings.textZoom = cmd.percent
            state = state.copy(textZoomPercent = cmd.percent)
            onUpdate(state)
            okOutput("textZoom=${cmd.percent}%")
        }
        is ParsedCommand.Check -> runTerminalCheck(wv, cmd.group)
        ParsedCommand.Sitemap -> {
            fetchSitemapTerminal()
            true
        }
        is ParsedCommand.Crawl -> startCrawlFromTerminal(wv, cmd.maxPages)
        is ParsedCommand.Links -> okOutput(
            EngineOps.formatLinks(deepHealth, state.brokenLinks.map { "${it.status} ${it.targetUrl}" }, cmd.scope),
        )
        ParsedCommand.Perf -> runPerfTerminal(wv)
        ParsedCommand.Contrast -> runContrastTerminal(wv)
        ParsedCommand.Headings -> okOutput(
            EngineOps.unquote(EngineOps.evalJs(wv, DeepAuditJs.JS_HEADINGS)).orEmpty(),
        )
        ParsedCommand.Images -> okOutput(
            EngineOps.unquote(EngineOps.evalJs(wv, DeepAuditJs.JS_IMAGES)).orEmpty(),
        )
        ParsedCommand.Forms -> okOutput(
            EngineOps.unquote(EngineOps.evalJs(wv, DeepAuditJs.JS_FORMS)).orEmpty(),
        )
        is ParsedCommand.CssInspect -> okOutput(
            EngineOps.unquote(EngineOps.evalJs(wv, DeepAuditJs.jsCssInspect(cmd.selector))).orEmpty(),
        )
        is ParsedCommand.TextOf -> okOutput(
            EngineOps.unquote(EngineOps.evalJs(wv, DeepAuditJs.jsTextOf(cmd.selector))).orEmpty(),
        )
        ParsedCommand.HighlightIssues -> {
            highlightIssues(wv)
            true
        }
        ParsedCommand.ClearHighlights -> {
            clearHighlights(wv)
            true
        }
        is ParsedCommand.HighlightSelector -> highlightSelector(wv, cmd.selector)
        ParsedCommand.TapMenu -> {
            tapMenuStep(wv)
            true
        }
        is ParsedCommand.Shot -> runShotCommand(wv, cmd.mode, cmd.label)
        else -> true
    }

    private suspend fun openFromTerminal(wv: WebView, rawUrl: String): Boolean {
        val target = if (rawUrl.startsWith("/")) {
            SiteCrawler.normalizeSameOrigin(state.url, rawUrl)
        } else {
            UrlValidator.normalize(rawUrl)
        }
        if (target == null) {
            appendTerminal("Invalid URL: $rawUrl", ok = false)
            return false
        }
        val isHashOnly = wv.url.orEmpty().isNotEmpty() && SiteCrawler.isSameDocumentHashChange(wv.url.orEmpty(), target)
        resetPerPageState(clearFindings = !isHashOnly, clearTransport = !isHashOnly)
        state = state.copy(url = target)
        requestedUrl = target
        onUpdate(state)
        loadAndWaitUrl(wv, target).let { loadRes ->
            reportDirty = true
            val ok = loadRes.isUsable && httpError == null && sslError == null && loadError == null
            val detail = httpError ?: sslError ?: loadError ?: loadRes.detail
            val msg = when {
                ok -> "Loaded $target"
                detail != null -> "Load issue for $target ($detail)"
                else -> "Page did not finish rendering: $target"
            }
            appendTerminal(msg, ok = ok)
            return ok
        }
    }

    private fun resetPerPageState(clearFindings: Boolean, clearTransport: Boolean) {
        if (clearTransport) {
            lastHttpStatus = null
            httpError = null
            sslError = null
            loadError = null
            redirectedTo = null
            consoleErrors.clear()
            subresourceErrs.clear()
        }
        deepHealth = null
        motionReport = null
        if (clearFindings) widthFindings.clear()
        state = state.copy(
            console = if (clearTransport) emptyList() else state.console,
            subresourceErrors = if (clearTransport) emptyList() else state.subresourceErrors,
            findings = if (clearFindings) emptyList() else state.findings,
            deepHealth = null,
            motionReport = null,
            highlightsActive = false,
        )
        onUpdate(state)
    }

    private suspend fun runShotCommand(wv: WebView, mode: ShotMode, label: String?): Boolean {
        val prevPhase = state.phase
        val id = state.auditId ?: ("a" + System.currentTimeMillis()).also { state = state.copy(auditId = it) }
        val dir = File(storageRoot, "$id/shots").apply { mkdirs() }
        if (currentShotsDir == null) currentShotsDir = dir
        if (mode == ShotMode.Widths) return runWidthsShotCommand(wv, dir, label, prevPhase)
        if (mode !is ShotMode.Element && pageProgress < PERCENT_MULT) {
            appendTerminal("Waiting for page to finish loading ($pageProgress%)…")
            waitReadyWithStage(wv, MANUAL_READY_WAIT_MS)
        }
        val suffix = System.currentTimeMillis() % SHOT_SUFFIX_MOD
        val name = if (label != null) "$label.png" else "s${state.widthDp}-$suffix.png"
        val out = File(dir, name)
        val maxBands = if (mode == ShotMode.Full) {
            WebViewCapture.MAX_TERMINAL_BANDS
        } else {
            WebViewCapture.DEFAULT_AUDIT_MAX_SCROLLS
        }
        val res = EngineOps.captureShot(wv, mode, out, maxBands = maxBands)
        recordShotOutcome(name, out, res)
        state = state.copy(phase = prevPhase)
        onUpdate(state)
        return res.ok
    }

    private suspend fun runWidthsShotCommand(wv: WebView, dir: File, label: String?, prevPhase: Phase): Boolean {
        var anyFailed = false
        for (w in configuredWidths) {
            val loadRes = loadAndSettle(wv, state.url, w)
            val name = "${label ?: "w"}-${w.dp}.png"
            val out = File(dir, name)
            val res = if (!loadRes.isUsable && loadRes.blankFrame) {
                WebViewCapture.CaptureResult(ok = false, isBlank = true, error = loadRes.detail ?: "timed out")
            } else {
                EngineOps.captureShot(wv, ShotMode.Viewport, out)
            }
            if (res.ok) recordShot(name, out, w.dp, res.method) else anyFailed = true
            val msg = if (res.ok) "Saved $name (${res.method})" else "Skipped $name: ${res.error}"
            appendTerminal(msg, ok = res.ok)
        }
        reportDirty = true
        state = state.copy(phase = prevPhase)
        onUpdate(state)
        return !anyFailed
    }

    private fun recordShotOutcome(name: String, out: File, res: WebViewCapture.CaptureResult) {
        if (res.ok) {
            recordShot(name, out, state.widthDp, res.method)
            reportDirty = true
            appendTerminal(
                "Saved $name · ${res.widthPx}×${res.heightPx}px (${res.method}). Run `shots` to preview/save.",
            )
        } else if (res.isBlank) {
            appendTerminal(
                "Shot skipped: page is still blank/white (not finished rendering). " +
                    "Try `waitload` or raise Load timeout in Settings.",
                ok = false,
            )
        } else {
            appendTerminal("Shot failed: ${res.error}", ok = false)
        }
    }

    private suspend fun runTerminalCheck(wv: WebView, group: String): Boolean {
        if (group == "3d" || group == "css" || group == "fps") {
            val report = inspectMotion3d(wv, measureFps = group == "fps" || group == "3d")
            if (report != null) reportDirty = true
            appendTerminal(
                report?.let { TerminalFormatter.formatMotionReport(it) } ?: "Inspection unavailable",
                ok = report != null,
            )
            return report != null
        }
        if (group == "deep") return runPerfTerminal(wv)
        val width = Width.fromDp(state.widthDp) ?: Width.W360
        runChecks(wv, width)
        if (group == "all") {
            inspectMotion3d(wv, measureFps = false)
            inspectDeepHealth(wv, width.dp)
        }
        reportDirty = true
        appendTerminal(TerminalFormatter.formatFindings(state.findings, group))
        return true
    }

    private suspend fun runPerfTerminal(wv: WebView): Boolean {
        val d = inspectDeepHealth(wv, state.widthDp)
        if (d != null) reportDirty = true
        appendTerminal(d?.let { DeepAuditJs.formatPerf(it) } ?: "Perf unavailable", ok = d != null)
        return d != null
    }

    private suspend fun runContrastTerminal(wv: WebView): Boolean {
        val d = inspectDeepHealth(wv, state.widthDp)
        if (d != null) reportDirty = true
        appendTerminal(
            d?.let { "WCAG AA contrast: ${it.lowContrastCount} low-contrast element(s) sampled" } ?: "Unavailable",
            ok = d != null && d.lowContrastCount == 0,
        )
        return d != null
    }

    private suspend fun fetchSitemapTerminal() {
        val (rules, urls) = SiteFetcher.discover(state.url)
        robotsDisallowed = rules.disallowed
        sitemapUrls = urls
        state = state.copy(discoveredRoutes = urls.take(MAX_SUBRESOURCE_ERRS))
        onUpdate(state)
        appendTerminal("Discovered ${urls.size} sitemap URL(s), ${rules.disallowed.size} Disallow rule(s).")
    }

    private suspend fun startCrawlFromTerminal(wv: WebView, maxPages: Int): Boolean {
        val d = inspectDeepHealth(wv, state.widthDp)
        val (rules, smUrls) = SiteFetcher.discover(state.url)
        robotsDisallowed = rules.disallowed
        sitemapUrls = smUrls
        val combined = (smUrls + d?.internalLinks.orEmpty()).distinct()
        val mode = if (maxPages <= CrawlMode.SMART.maxPages) CrawlMode.SMART else CrawlMode.DEEP
        val targets = SiteCrawler.selectTargets(state.url, combined, robotsDisallowed, mode).take(maxPages)
        state = state.copy(discoveredRoutes = targets, crawlTotal = targets.size)
        onUpdate(state)
        appendTerminal("Crawling ${targets.size} page(s):\n" + targets.joinToString("\n") { "  • ${pathOf(it)}" })
        val pages = mutableListOf(buildPageSummary(state.url, 0, wv.title, d))
        for ((i, u) in targets.drop(1).withIndex()) {
            lastHttpStatus = null
            httpError = null
            sslError = null
            loadError = null
            redirectedTo = null
            val loadRes = loadAndWaitUrl(wv, u)
            if (!loadRes.isUsable && loadRes.blankFrame) {
                pages += buildPageSummary(u, 1, wv.title)
                state = state.copy(crawlCurrent = i + SETTLE_DOUBLE, crawledPages = pages.toList())
                onUpdate(state)
                appendTerminal(
                    "  [${i + SETTLE_DOUBLE}/${targets.size}] ${pathOf(u)} — skipped (timed out / blank)",
                    ok = false,
                )
            } else {
                val width = Width.fromDp(state.widthDp) ?: Width.W390
                val checkFindings = runChecks(wv, width)
                val pd = inspectDeepHealth(wv, state.widthDp)
                val deepFindings = pd?.let { DeepAuditJs.toFindings(it, state.widthDp) }.orEmpty()
                val pageOwnFindings = (checkFindings + deepFindings).distinctBy { it.id }
                pages += buildPageSummary(u, 1, wv.title, pd, pageOwnFindings)
                state = state.copy(crawlCurrent = i + SETTLE_DOUBLE, crawledPages = pages.toList())
                onUpdate(state)
                val statusTxt = lastHttpStatus?.toString() ?: "—"
                appendTerminal("  [${i + SETTLE_DOUBLE}/${targets.size}] ${pathOf(u)} — HTTP $statusTxt")
            }
        }
        sessionPages.clear()
        sessionPages.addAll(pages)
        val cross = SiteCrawler.crossPageFindings(pages, state.brokenLinks)
        cross.forEach { addFinding(it) }
        reportDirty = true
        appendTerminal("Crawl done: ${pages.size} page(s), ${cross.size} cross-page finding(s).")
        return true
    }

    private fun runAssertTerminal(expr: String): Boolean {
        val snap = CommandAssertions.Snapshot(
            findings = state.findings,
            consoleErrors = consoleErrors.size,
            lastHttpStatus = lastHttpStatus,
            motion = motionReport,
            deep = deepHealth,
        )
        val (ok, msg) = CommandAssertions.evaluate(expr, snap)
        reportDirty = true
        appendTerminal(msg, ok = ok)
        return ok
    }

    private fun listShotsTerminal() {
        if (state.shots.isEmpty()) {
            appendTerminal("No screenshots yet. Try: shot | shot full | shot annotated")
            return
        }
        appendTerminal("Saved shots (${state.shots.size}): " + state.shots.joinToString { "${it.name} (${it.method})" })
        onOpenGallery?.invoke()
    }

    private fun showRoutesTerminal() {
        if (state.discoveredRoutes.isEmpty()) {
            appendTerminal("No routes discovered yet — run `sitemap` or `crawl`.")
        } else {
            appendTerminal(
                "Routes (${state.discoveredRoutes.size}):\n" +
                    state.discoveredRoutes.take(MAX_SUBRESOURCE_ERRS).joinToString("\n") { "  • ${pathOf(it)}" },
            )
        }
    }

    private fun showNetTerminal() {
        val lines = buildList {
            httpError?.let { add("MAIN HTTP: $it") }
            sslError?.let { add("SSL: $it") }
            addAll(subresourceErrs)
            addAll(consoleErrors.map { "JS: $it" })
        }
        val empty = lines.isEmpty()
        appendTerminal(if (empty) "Network & console clean." else lines.joinToString("\n"), ok = empty)
    }

    private suspend fun highlightIssues(wv: WebView) {
        val c = EngineOps.unquote(EngineOps.evalJs(wv, MotionCssInspector.JS_HIGHLIGHT_ISSUES)) ?: "0"
        state = state.copy(highlightsActive = true)
        onUpdate(state)
        appendTerminal("Highlighted $c issue box(es)")
    }

    private suspend fun clearHighlights(wv: WebView) {
        EngineOps.evalJs(wv, MotionCssInspector.JS_CLEAR_HIGHLIGHTS)
        state = state.copy(highlightsActive = false)
        onUpdate(state)
        appendTerminal("Cleared highlights")
    }

    private suspend fun highlightSelector(wv: WebView, selector: String): Boolean {
        val c = EngineOps.unquote(EngineOps.evalJs(wv, MotionCssInspector.jsHighlightSelector(selector))) ?: "0"
        val valid = c != "bad-selector"
        state = state.copy(highlightsActive = valid)
        onUpdate(state)
        appendTerminal(if (!valid) "Invalid selector" else "Matched $c element(s)", ok = valid)
        return valid
    }

    private fun toggleMode(name: String, on: Boolean, apply: (Boolean) -> Unit): Boolean {
        apply(on)
        appendTerminal("$name=$on")
        return true
    }

    private suspend fun loadAndSettle(wv: WebView, url: String, width: Width): PageReadiness.LoadResult {
        setPhase(Phase.LOADING)
        WebViewFactory.applyUserAgent(wv, width.isDesktop && desktopUaEnabled, defaultUserAgent)
        state = state.copy(
            widthDp = width.dp,
            heightDp = width.defaultHeightDp,
            desktopMode = width.isDesktop,
            loadProgress = 0,
            loadStage = "Loading page — connecting…",
        )
        onUpdate(state)
        delay(SETTLE_MS)
        return loadAndWaitUrl(wv, url)
    }

    private suspend fun loadAndWaitUrl(wv: WebView, url: String): PageReadiness.LoadResult {
        val current = wv.url.orEmpty()
        if (current.isNotEmpty() && SiteCrawler.isSameDocumentHashChange(current, url)) {
            val frag = runCatching { URI(url).rawFragment }.getOrNull().orEmpty()
            val safe = frag.replace("\\", "\\\\").replace("'", "\\'")
            val beforeSig = EngineOps.probeReadiness(wv)?.contentSig.orEmpty()
            requestedUrl = url
            EngineOps.evalJs(wv, "window.location.hash='#$safe'; 'ok';")
            delay(HASH_SETTLE_MS)
            EngineOps.waitForRouteContentChange(wv, beforeSig, HASH_ROUTE_CHANGE_WAIT_MS)
            val budget = loadTimeoutMs.coerceIn(READY_MIN_BUDGET_MS, READY_MAX_BUDGET_MS)
            val (verdict, blank) = waitReadyWithStage(wv, budget)
            val outcome = when {
                blank -> PageReadiness.LoadOutcome.TIMED_OUT
                verdict == PageReadiness.ReadinessVerdict.READY -> PageReadiness.LoadOutcome.LOADED
                else -> PageReadiness.LoadOutcome.SLOW_LOADED
            }
            return PageReadiness.LoadResult(outcome = outcome, verdict = verdict, blankFrame = blank)
        }
        return awaitNavigationAndReady(wv, url) { wv.loadUrl(url) }
    }

    private suspend fun reloadAndWait(wv: WebView): PageReadiness.LoadResult =
        awaitNavigationAndReady(wv, wv.url ?: state.url) { wv.reload() }

    private suspend fun awaitNavigationAndReady(
        wv: WebView,
        targetUrl: String,
        trigger: () -> Unit,
    ): PageReadiness.LoadResult {
        val startMs = SystemClock.elapsedRealtime()
        val waiter = CompletableDeferred<Unit>()
        loadWaiter = waiter
        requestedUrl = targetUrl
        waitingForUrl = targetUrl
        hasSeenPageStart = false
        lastLoadFinished = false
        pageProgress = 0
        updateLoadStage("Loading page — connecting…")
        trigger()
        val finishedInTime = try {
            withTimeoutOrNull(loadTimeoutMs) { waiter.await() } != null
        } finally {
            loadWaiter = null
            waitingForUrl = null
        }
        val err = sslError ?: loadError
        val elapsedSoFar = SystemClock.elapsedRealtime() - startMs
        if (err != null) {
            updateLoadStage(null)
            val blank = WebViewCapture.isCurrentFrameBlank(wv)
            return PageReadiness.LoadResult(
                outcome = PageReadiness.LoadOutcome.ERROR,
                verdict = PageReadiness.ReadinessVerdict.WAITING_DOCUMENT,
                blankFrame = blank,
                elapsedMs = elapsedSoFar,
                detail = err,
            )
        }
        val remaining = (loadTimeoutMs - elapsedSoFar).coerceIn(READY_MIN_BUDGET_MS, READY_MAX_BUDGET_MS)
        val (verdict, blank) = waitReadyWithStage(wv, remaining)
        val totalElapsed = SystemClock.elapsedRealtime() - startMs
        val hasContent = EngineOps.probeReadiness(wv)?.hasVisibleContent == true
        return classifyLoadResult(finishedInTime, lastLoadFinished, verdict, blank, hasContent, totalElapsed)
    }

    @Suppress("LongParameterList")
    private fun classifyLoadResult(
        finishedInTime: Boolean,
        loadFinished: Boolean,
        verdict: PageReadiness.ReadinessVerdict,
        blank: Boolean,
        hasContent: Boolean,
        elapsedMs: Long,
    ): PageReadiness.LoadResult = when {
        !blank && finishedInTime && loadFinished && verdict == PageReadiness.ReadinessVerdict.READY ->
            PageReadiness.LoadResult(PageReadiness.LoadOutcome.LOADED, verdict, false, elapsedMs)
        !blank && hasContent ->
            PageReadiness.LoadResult(
                PageReadiness.LoadOutcome.SLOW_LOADED,
                verdict,
                false,
                elapsedMs,
                detail = "Page rendered slowly (${elapsedMs / MS_PER_SECOND}s); background requests may still run",
            )
        else ->
            PageReadiness.LoadResult(
                PageReadiness.LoadOutcome.TIMED_OUT,
                verdict,
                blank,
                elapsedMs,
                detail = "Timed out after ${elapsedMs / MS_PER_SECOND}s (${verdict.stageLabel})",
            )
    }

    private suspend fun waitReadyWithStage(
        wv: WebView,
        maxWaitMs: Long,
    ): Pair<PageReadiness.ReadinessVerdict, Boolean> = try {
        EngineOps.waitForPageReady(wv, maxWaitMs, { pageProgress }) { updateLoadStage(it) }
    } finally {
        updateLoadStage(null)
    }

    private fun updateLoadStage(stage: String?) {
        state = state.copy(loadStage = stage, loadProgress = if (stage == null) PERCENT_MULT else pageProgress)
        onUpdate(state)
    }

    private suspend fun textZoomPass(wv: WebView) {
        wv.settings.textZoom = TEXT_ZOOM_PERCENT
        delay(STEP_SETTLE_MS)
        val zoomPayload = EngineOps.unquote(EngineOps.evalJs(wv, ChecksJs.TEXT_ZOOM_OVERFLOW))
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

    private suspend fun runChecks(wv: WebView, width: Width): List<Finding> {
        val payload = EngineOps.unquote(EngineOps.evalJs(wv, ChecksJs.FULL))
        val parsed = ChecksJs.parse(payload) ?: return emptyList()
        val found = ChecksJs.toFindings(parsed, width.dp)
        found.forEach { addFinding(it) }
        return found
    }

    private suspend fun inspectDeepHealth(wv: WebView, widthDp: Int): DeepHealthReport? {
        val raw = EngineOps.unquote(EngineOps.evalJs(wv, DeepAuditJs.JS_DEEP_HEALTH))
        val parsed = DeepAuditJs.parse(raw) ?: return null
        deepHealth = parsed
        DeepAuditJs.toFindings(parsed, widthDp).forEach { addFinding(it) }
        state = state.copy(deepHealth = parsed)
        onUpdate(state)
        return parsed
    }

    private suspend fun inspectMotion3d(wv: WebView, measureFps: Boolean): MotionReport? {
        val raw = EngineOps.unquote(EngineOps.evalJs(wv, MotionCssInspector.JS_INSPECT))
        var parsed = MotionCssInspector.parseReport(raw) ?: return null
        if (measureFps) {
            EngineOps.evalJs(wv, MotionCssInspector.JS_FPS_START)
            delay(FPS_WAIT_MS)
            val fpsRaw = EngineOps.unquote(EngineOps.evalJs(wv, MotionCssInspector.JS_FPS_READ))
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
        val payload = EngineOps.unquote(EngineOps.evalJs(wv, PageWalker.JS_OVERFLOW))
        return TranscriptEntry(elapsed(), "observe", note = PageWalker.overflowNote(payload))
    }

    private fun injectManualObserver(wv: WebView) {
        wv.evaluateJavascript(MotionCssInspector.JS_MANUAL_OBSERVER, null)
    }

    private suspend fun drainManualQueue(wv: WebView) {
        val raw = EngineOps.unquote(EngineOps.evalJs(wv, MotionCssInspector.JS_DRAIN_QUEUE)) ?: return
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
            "nav" -> {
                if (msg.isNotBlank()) queueManualPageCapture(msg)
                push(TranscriptEntry(elapsed(), "nav", note = SiteCrawler.pageLabel(state.url, msg)))
            }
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
        val maxScroll = (wv.contentHeight * wv.resources.displayMetrics.density).toInt() - wv.height
        push(PageWalker.manualScrollEntry(elapsed(), scrollY, maxScroll.coerceAtLeast(0)))
    }

    @Suppress("LongParameterList")
    private fun buildPageSummary(
        url: String,
        depth: Int,
        title: String?,
        deep: DeepHealthReport? = deepHealth,
        pageFindings: List<Finding> = widthFindings.values.toList(),
        shotName: String? = null,
        source: String = "auto",
    ): PageAuditSummary {
        val pageScore = Score.compute(pageFindings).total
        return PageAuditSummary(
            url = url,
            path = SiteCrawler.pageLabel(state.url, url),
            depth = depth,
            statusCode = lastHttpStatus,
            title = title ?: deep?.title,
            h1Count = deep?.h1Count ?: 0,
            score = pageScore,
            findingCount = pageFindings.size,
            errorCount = pageFindings.count { it.severity == Severity.ERROR },
            shotName = shotName,
            source = source,
            host = UrlValidator.hostOf(url).takeIf { it.isNotBlank() },
        )
    }

    private fun recordShot(name: String, file: File, widthDp: Int, method: String) {
        val rec = ShotRecord(name = name, path = file.absolutePath, widthDp = widthDp, method = method)
        state = state.copy(shots = (state.shots.filterNot { it.name == name } + rec))
        onUpdate(state)
    }

    private fun recordSubresourceError(msg: String) {
        if (subresourceErrs.size < MAX_SUBRESOURCE_ERRS) {
            subresourceErrs.add(msg)
            state = state.copy(subresourceErrors = subresourceErrs.toList())
            onUpdate(state)
        }
        addConsole(ConsoleLevel.WARN, msg, null, null)
    }

    private fun addFinding(f: Finding) {
        if (!widthFindings.containsKey(f.id)) {
            widthFindings[f.id] = f
            state = state.copy(findings = widthFindings.values.toList())
            onUpdate(state)
        }
    }

    private fun addConsole(level: ConsoleLevel, message: String, source: String?, line: Int?) {
        if (level == ConsoleLevel.ERROR && consoleErrors.size < MAX_CONSOLE_ENTRIES) consoleErrors.add(message)
        val entry = ConsoleEntry(elapsed(), level, message, source, line)
        state = state.copy(console = (state.console + entry).takeLast(MAX_CONSOLE_ENTRIES))
        onUpdate(state)
    }

    private fun canSyncReportNow(): Boolean =
        state.phase == Phase.DONE && state.auditId != null && activeJob?.isActive != true

    private suspend fun syncReport() {
        val id = state.auditId ?: return
        val shotsDir = currentShotsDir ?: File(storageRoot, "$id/shots").apply { mkdirs() }
        currentShotsDir = shotsDir
        val pages = sessionPages.toList().ifEmpty { state.crawledPages }
        val siteScoreOverride = SiteCrawler.siteScore(pages, null)
        val runMode = if (state.mode == RunMode.MANUAL) "manual" else "auto"
        state = state.copy(reportSyncing = true)
        onUpdate(state)
        try {
            finalizeScore(
                shotsDir = shotsDir,
                pageTitle = state.pageTitle,
                pages = pages,
                brokenLinks = state.brokenLinks,
                siteScoreOverride = siteScoreOverride,
                runMode = runMode,
            )
            onReportUpdated?.invoke(state)
        } finally {
            state = state.copy(reportSyncing = false)
            onUpdate(state)
        }
    }

    private data class ReportSnapshot(
        val shotsDir: File,
        val url: String,
        val pageTitle: String?,
        val auditId: String?,
        val score: com.pabi277.pagepulse.audit.checks.ScoreResult,
        val findings: List<Finding>,
        val shotNames: List<String>,
        val transport: ReportTransport,
        val motion: MotionReport?,
        val notes: List<String>,
        val deep: DeepHealthReport?,
        val pages: List<PageAuditSummary>,
        val broken: List<BrokenLink>,
        val terminal: List<CommandLine>,
        val runMode: String,
    )

    private suspend fun writeReportSnapshot(snap: ReportSnapshot): Boolean = withContext(Dispatchers.IO) {
        val input = ReportInput(
            url = snap.url,
            pageTitle = snap.pageTitle,
            createdAtEpochMs = System.currentTimeMillis(),
            score = snap.score,
            findings = snap.findings,
            shotNames = snap.shotNames,
            transport = snap.transport,
            previous = ReportSuite.previousAudit(storageRoot, snap.auditId, snap.url),
        )
        ReportSuite.assemble(
            shotsDir = snap.shotsDir,
            input = input,
            embedBase64 = inlineBase64,
            motionReport = snap.motion,
            pinnedNotes = snap.notes,
            deepHealth = snap.deep,
            pages = snap.pages,
            brokenLinks = snap.broken,
            runMode = snap.runMode,
            terminalLines = snap.terminal,
        )
    }

    @Suppress("LongParameterList")
    private suspend fun finalizeScore(
        shotsDir: File,
        pageTitle: String?,
        pages: List<PageAuditSummary>,
        brokenLinks: List<BrokenLink>,
        siteScoreOverride: Int?,
        runMode: String = "auto",
    ) {
        val all = LinkedHashMap<String, Finding>()
        widthFindings.values.forEach { all.putIfAbsent(it.id, it) }
        val errNote = httpError ?: loadError
        val consoleErrSnap = consoleErrors.toList()
        ReportSuite.transportFindings(errNote, redirectedTo, sslError, consoleErrSnap).forEach { all[it.id] = it }
        val findings = all.values.toList()
        val computed = Score.compute(findings)
        val result = if (siteScoreOverride != null && pages.size > 1) {
            computed.copy(total = minOf(siteScoreOverride, computed.total))
        } else {
            computed
        }
        val shotNames = state.shots.map { it.name }.ifEmpty { configuredWidths.map { "w${it.dp}.png" } }
        val snap = ReportSnapshot(
            shotsDir = shotsDir,
            url = state.url,
            pageTitle = pageTitle,
            auditId = state.auditId,
            score = result,
            findings = findings,
            shotNames = shotNames,
            transport = ReportTransport(errNote, redirectedTo, sslError, consoleErrSnap),
            motion = motionReport,
            notes = state.pinnedNotes.toList(),
            deep = deepHealth,
            pages = pages.toList(),
            broken = brokenLinks.toList(),
            terminal = state.terminal.toList(),
            runMode = runMode,
        )
        val ok = writeReportSnapshot(snap)
        reportDirty = false
        state = state.copy(
            pageTitle = pageTitle,
            findings = findings,
            crawledPages = snap.pages,
            brokenLinks = snap.broken,
            score = result.total,
            scoreResult = result,
            reportReady = ok,
        )
        onUpdate(state)
    }

    private fun copyAiSummary() {
        val text = ReportBuilder.aiSummary(
            input = ReportInput(
                url = state.url,
                pageTitle = state.pageTitle,
                createdAtEpochMs = System.currentTimeMillis(),
                score = state.scoreResult,
                findings = state.findings,
                shotNames = state.shots.map { it.name },
                transport = ReportTransport(httpError ?: loadError, redirectedTo, sslError, consoleErrors),
                previous = ReportSuite.previousAudit(storageRoot, state.auditId, state.url),
            ),
            pages = state.crawledPages,
            brokenLinks = state.brokenLinks,
            runMode = if (state.mode == RunMode.MANUAL) "manual" else "auto",
            terminalLines = state.terminal,
        )
        onCopyText?.invoke(text)
        appendTerminal("Copied AI summary to clipboard.")
    }

    private fun pathOf(url: String): String = SiteCrawler.displayPath(url)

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
        val clearStage = phase != Phase.LOADING
        state = state.copy(
            phase = phase,
            error = if (phase == Phase.ERROR) note else state.error,
            loadStage = if (clearStage) null else state.loadStage,
            loadProgress = if (clearStage) PERCENT_MULT else state.loadProgress,
        )
        onUpdate(state)
    }

    private fun mapConsoleLevel(level: ConsoleMessage.MessageLevel?): ConsoleLevel = when (level) {
        ConsoleMessage.MessageLevel.ERROR -> ConsoleLevel.ERROR
        ConsoleMessage.MessageLevel.WARNING -> ConsoleLevel.WARN
        ConsoleMessage.MessageLevel.DEBUG, ConsoleMessage.MessageLevel.LOG -> ConsoleLevel.LOG
        else -> ConsoleLevel.INFO
    }

    private fun sameTarget(a: String, b: String): Boolean {
        val strip = { u: String ->
            u.substringBefore('#').substringAfter("://").removePrefix("www.").trimEnd('/')
        }
        return strip(a) == strip(b)
    }
}
