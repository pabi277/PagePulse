package com.pabi277.pagepulse.audit

import android.os.SystemClock
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.pabi277.pagepulse.audit.checks.ChecksJs
import com.pabi277.pagepulse.audit.checks.DeepAuditJs
import com.pabi277.pagepulse.audit.checks.DeepHealthReport
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.MotionCssInspector
import com.pabi277.pagepulse.audit.checks.MotionReport
import com.pabi277.pagepulse.audit.checks.Score
import com.pabi277.pagepulse.audit.checks.Severity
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
        private const val HTTP_ERR_MIN = 400
        private const val HTTP_OK = 200
    }

    private var webView: WebView? = null
    private var defaultUserAgent: String = ""
    private var activeJob: Job? = null
    private var pollJob: Job? = null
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
    private var redirectedTo: String? = null
    private val widthFindings = LinkedHashMap<String, Finding>()
    private var motionReport: MotionReport? = null
    private var deepHealth: DeepHealthReport? = null
    private var sitemapUrls: List<String> = emptyList()
    private var robotsDisallowed: List<String> = emptyList()

    var onCopyText: ((String) -> Unit)? = null
    var onOpenConsoleTab: (() -> Unit)? = null
    var onOpenGallery: (() -> Unit)? = null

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
        }
        wv.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            if (state.phase == Phase.MANUAL) onManualScroll(scrollY)
        }
    }

    fun detach() {
        activeJob?.cancel()
        pollJob?.cancel()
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
        push(TranscriptEntry(elapsed(), "flag", note = clean))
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
        val chain = CommandRunner.parseChain(trimmed)
        scope.launch { chain.forEach { executeParsed(it) } }
    }

    fun runBatch(block: String) {
        val cmds = CommandRunner.parseBatch(block)
        if (cmds.isEmpty()) return
        appendTerminal("Running ${cmds.size} command(s)…", isCommand = true)
        scope.launch { cmds.forEach { executeParsed(it) } }
    }

    private fun persistentClient(): WebViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
            if (finishedUrl != null && requestedUrl != null && !sameTarget(requestedUrl!!, finishedUrl)) {
                redirectedTo = finishedUrl
            }
            view?.let {
                injectManualObserver(it)
                state = state.copy(pageTitle = it.title, canGoBackInPage = it.canGoBack())
                onUpdate(state)
            }
            loadWaiter?.let { if (it.isActive) it.complete(Unit) }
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
        lastManualScrollY = 0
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
        state = state.copy(auditId = auditId)
        try {
            push(TranscriptEntry(elapsed(), "load", note = url))
            val firstWidth = configuredWidths.firstOrNull() ?: Width.W360
            loadAndSettle(wv, url, firstWidth)
            push(observeOverflow())
            if (mode == RunMode.MANUAL) runManualLoop(wv) else runWalker(wv)
            EngineOps.evalJs(wv, PageWalker.jsScrollTo(MIN_SCROLL_FRAC))
            delay(STEP_SETTLE_MS)
            textZoomPass(wv)
            inspectDeepHealth(wv, firstWidth.dp)
            captureAllWidths(wv, url, shotsDir)
            val homeSummary = buildPageSummary(url, 0, wv.title)
            val crawled = mutableListOf(homeSummary)
            val broken = mutableListOf<BrokenLink>()
            if (crawlMode != CrawlMode.SINGLE && mode == RunMode.SCRIPTED) {
                runMultiPageCrawl(wv, url, crawlMode, customUrls, crawled, broken)
            }
            val finalSiteScore = SiteCrawler.siteScore(crawled, null)
            finalizeScore(shotsDir, wv.title, crawled, broken, finalSiteScore)
            setPhase(Phase.DONE)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            setPhase(Phase.ERROR, e.message ?: e::class.java.simpleName)
        }
    }

    @Suppress("LongParameterList")
    private suspend fun runMultiPageCrawl(
        wv: WebView,
        startUrl: String,
        crawlMode: CrawlMode,
        customUrls: List<String>,
        crawled: MutableList<PageAuditSummary>,
        broken: MutableList<BrokenLink>,
    ) {
        push(TranscriptEntry(elapsed(), "discover", note = "checking robots.txt / sitemap.xml"))
        val (rules, smUrls) = SiteFetcher.discover(startUrl)
        robotsDisallowed = rules.disallowed
        sitemapUrls = smUrls
        val combined = (smUrls + deepHealth?.internalLinks.orEmpty()).distinct()
        val targets = SiteCrawler.selectTargets(startUrl, combined, robotsDisallowed, crawlMode, customUrls)
        state = state.copy(discoveredRoutes = targets, crawlTotal = targets.size)
        onUpdate(state)
        // Quick HTTP probe on discovered internal links.
        deepHealth?.internalLinks?.let { links ->
            broken += SiteFetcher.checkLinks(pathOf(startUrl), links)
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
            val beforeIds = widthFindings.keys.toSet()
            loadAndSettle(wv, nextUrl, Width.W390)
            runChecks(wv, Width.W390)
            val pageDeep = inspectDeepHealth(wv, Width.W390.dp)
            val pageSpecific = widthFindings.filterKeys { it !in beforeIds }.values.toList()
            crawled += buildPageSummary(nextUrl, 1, wv.title, pageDeep, pageSpecific)
            state = state.copy(crawledPages = crawled.toList())
            onUpdate(state)
        }
        SiteCrawler.crossPageFindings(crawled, broken).forEach { addFinding(it) }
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
            if (width == configuredWidths.firstOrNull()) inspectMotion3d(wv, measureFps = true)
            val name = "w${width.dp}.png"
            val out = File(shotsDir, name)
            setPhase(Phase.CAPTURING)
            val res = EngineOps.captureShot(wv, ShotMode.Viewport, out)
            if (res.ok) recordShot(name, out, width.dp, res.method)
            state = state.copy(capturedWidths = state.capturedWidths + width.dp)
            push(TranscriptEntry(elapsed(), "capture", "${width.dp}dp", "saved (${res.method})"))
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

    @Suppress("CyclomaticComplexMethod")
    private suspend fun executeParsed(cmd: ParsedCommand) {
        val wv = webView
        when (cmd) {
            ParsedCommand.Help -> appendTerminal(CommandRunner.helpText())
            ParsedCommand.Clear -> clearTerminal()
            ParsedCommand.Info -> appendTerminal(TerminalFormatter.formatInfo(state))
            ParsedCommand.OpenConsole -> onOpenConsoleTab?.invoke()
            ParsedCommand.Export -> copyAiSummary()
            ParsedCommand.ListShots -> listShotsTerminal()
            ParsedCommand.ListMacros -> appendTerminal(
                "Macros:\n" + CommandAssertions.MACROS.entries.joinToString("\n") { "  ${it.key}: ${it.value}" },
            )
            ParsedCommand.Routes -> showRoutesTerminal()
            ParsedCommand.Net -> showNetTerminal()
            ParsedCommand.Diff -> appendTerminal(
                TerminalFormatter.formatDiff(storageRoot, state.auditId, state.url, state.score, state.findings),
            )
            ParsedCommand.Audit -> start(state.url, RunMode.SCRIPTED, state.crawlMode)
            is ParsedCommand.AssertExpr -> runAssertTerminal(cmd.expr)
            is ParsedCommand.Macro -> runBatch(CommandAssertions.MACROS[cmd.name].orEmpty())
            is ParsedCommand.WaitMs -> {
                delay(cmd.millis)
                appendTerminal("Waited ${cmd.millis}ms")
            }
            is ParsedCommand.Desktop -> toggleMode("desktop", cmd.enabled) { setDesktopMode(it) }
            is ParsedCommand.Landscape -> toggleMode("landscape", cmd.enabled) { setLandscape(it) }
            is ParsedCommand.Fit -> toggleMode("fit", cmd.enabled) { setFitToWidth(it) }
            is ParsedCommand.Flag -> {
                flagIssue(cmd.note)
                appendTerminal("Pinned note: ${cmd.note}")
            }
            is ParsedCommand.Invalid -> appendTerminal(cmd.reason, ok = false)
            else -> if (wv != null) executeWebCommand(wv, cmd) else appendTerminal("WebView not ready", ok = false)
        }
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    private suspend fun executeWebCommand(wv: WebView, cmd: ParsedCommand) {
        when (cmd) {
            is ParsedCommand.Open -> openFromTerminal(wv, cmd.url)
            ParsedCommand.Reload -> {
                reloadAndWait(wv)
                appendTerminal("Reloaded & settled")
            }
            ParsedCommand.WaitLoad -> {
                EngineOps.waitForFontsAndFrames(wv)
                appendTerminal("Page settled (fonts + frames ready)")
            }
            ParsedCommand.WaitIdle -> {
                delay(WAIT_IDLE_MS)
                EngineOps.waitForFontsAndFrames(wv)
                appendTerminal("Idle wait complete")
            }
            is ParsedCommand.Resize -> {
                switchWidth(cmd.widthDp)
                reloadAndWait(wv)
                appendTerminal("Resized & settled at ${cmd.widthDp}dp")
            }
            ParsedCommand.Back -> appendTerminal(if (goBackInPage()) "Went back" else "No page history")
            ParsedCommand.Forward -> {
                if (wv.canGoForward()) wv.goForward()
                appendTerminal(if (wv.canGoForward()) "Went forward" else "Forward triggered")
            }
            is ParsedCommand.Scroll -> {
                EngineOps.evalJs(wv, PageWalker.jsScrollTo(cmd.fraction))
                appendTerminal("Scrolled to ${(cmd.fraction * PERCENT_MULT).toInt()}%")
            }
            is ParsedCommand.Zoom -> {
                wv.settings.textZoom = cmd.percent
                state = state.copy(textZoomPercent = cmd.percent)
                onUpdate(state)
                appendTerminal("textZoom=${cmd.percent}%")
            }
            is ParsedCommand.Check -> runTerminalCheck(wv, cmd.group)
            ParsedCommand.Sitemap -> fetchSitemapTerminal()
            is ParsedCommand.Crawl -> startCrawlFromTerminal(wv, cmd.maxPages)
            is ParsedCommand.Links -> appendTerminal(
                EngineOps.formatLinks(deepHealth, state.brokenLinks.map { "${it.status} ${it.targetUrl}" }, cmd.scope),
            )
            ParsedCommand.Perf -> runPerfTerminal(wv)
            ParsedCommand.Contrast -> runContrastTerminal(wv)
            ParsedCommand.Headings ->
                appendTerminal(EngineOps.unquote(EngineOps.evalJs(wv, DeepAuditJs.JS_HEADINGS)).orEmpty())
            ParsedCommand.Images ->
                appendTerminal(EngineOps.unquote(EngineOps.evalJs(wv, DeepAuditJs.JS_IMAGES)).orEmpty())
            ParsedCommand.Forms ->
                appendTerminal(EngineOps.unquote(EngineOps.evalJs(wv, DeepAuditJs.JS_FORMS)).orEmpty())
            is ParsedCommand.CssInspect -> appendTerminal(
                EngineOps.unquote(EngineOps.evalJs(wv, DeepAuditJs.jsCssInspect(cmd.selector))).orEmpty(),
            )
            is ParsedCommand.TextOf ->
                appendTerminal(EngineOps.unquote(EngineOps.evalJs(wv, DeepAuditJs.jsTextOf(cmd.selector))).orEmpty())
            ParsedCommand.HighlightIssues -> highlightIssues(wv)
            ParsedCommand.ClearHighlights -> clearHighlights(wv)
            is ParsedCommand.HighlightSelector -> highlightSelector(wv, cmd.selector)
            ParsedCommand.TapMenu -> tapMenuStep(wv)
            is ParsedCommand.Shot -> runShotCommand(wv, cmd.mode, cmd.label)
            else -> Unit
        }
    }

    private suspend fun openFromTerminal(wv: WebView, rawUrl: String) {
        val target = if (rawUrl.startsWith("/")) {
            SiteCrawler.normalizeSameOrigin(state.url, rawUrl)
        } else {
            UrlValidator.normalize(rawUrl)
        }
        if (target == null) {
            appendTerminal("Invalid URL: $rawUrl", ok = false)
            return
        }
        state = state.copy(url = target)
        requestedUrl = target
        onUpdate(state)
        loadAndWaitUrl(wv, target)
        appendTerminal("Loaded $target")
    }

    private suspend fun runShotCommand(wv: WebView, mode: ShotMode, label: String?) {
        val prevPhase = state.phase
        val id = state.auditId ?: ("a" + System.currentTimeMillis()).also { state = state.copy(auditId = it) }
        val dir = File(storageRoot, "$id/shots").apply { mkdirs() }
        if (mode == ShotMode.Widths) {
            for (w in configuredWidths) {
                loadAndSettle(wv, state.url, w)
                val name = "${label ?: "w"}-${w.dp}.png"
                val out = File(dir, name)
                val res = EngineOps.captureShot(wv, ShotMode.Viewport, out)
                if (res.ok) recordShot(name, out, w.dp, res.method)
                appendTerminal(if (res.ok) "Saved $name (${res.method})" else "Failed $name: ${res.error}", ok = res.ok)
            }
            state = state.copy(phase = prevPhase)
            onUpdate(state)
            return
        }
        val suffix = System.currentTimeMillis() % SHOT_SUFFIX_MOD
        val name = if (label != null) "$label.png" else "s${state.widthDp}-$suffix.png"
        val out = File(dir, name)
        val res = EngineOps.captureShot(wv, mode, out)
        if (res.ok) {
            recordShot(name, out, state.widthDp, res.method)
            appendTerminal(
                "Saved $name · ${res.widthPx}×${res.heightPx}px (${res.method}). Run `shots` to preview/save.",
            )
        } else {
            appendTerminal("Shot failed: ${res.error}", ok = false)
        }
        state = state.copy(phase = prevPhase)
        onUpdate(state)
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
        if (group == "deep") {
            runPerfTerminal(wv)
            return
        }
        val width = Width.fromDp(state.widthDp) ?: Width.W360
        runChecks(wv, width)
        if (group == "all") {
            inspectMotion3d(wv, measureFps = false)
            inspectDeepHealth(wv, width.dp)
        }
        appendTerminal(TerminalFormatter.formatFindings(state.findings, group))
    }

    private suspend fun runPerfTerminal(wv: WebView) {
        val d = inspectDeepHealth(wv, state.widthDp)
        appendTerminal(d?.let { DeepAuditJs.formatPerf(it) } ?: "Perf unavailable", ok = d != null)
    }

    private suspend fun runContrastTerminal(wv: WebView) {
        val d = inspectDeepHealth(wv, state.widthDp)
        appendTerminal(
            d?.let { "WCAG AA contrast: ${it.lowContrastCount} low-contrast element(s) sampled" } ?: "Unavailable",
            ok = d != null && d.lowContrastCount == 0,
        )
    }

    private suspend fun fetchSitemapTerminal() {
        val (rules, urls) = SiteFetcher.discover(state.url)
        robotsDisallowed = rules.disallowed
        sitemapUrls = urls
        state = state.copy(discoveredRoutes = urls.take(MAX_SUBRESOURCE_ERRS))
        onUpdate(state)
        appendTerminal("Discovered ${urls.size} sitemap URL(s), ${rules.disallowed.size} Disallow rule(s).")
    }

    private suspend fun startCrawlFromTerminal(wv: WebView, maxPages: Int) {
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
            val beforeIds = widthFindings.keys.toSet()
            loadAndWaitUrl(wv, u)
            runChecks(wv, Width.fromDp(state.widthDp) ?: Width.W390)
            val pd = inspectDeepHealth(wv, state.widthDp)
            val pageSpecific = widthFindings.filterKeys { it !in beforeIds }.values.toList()
            pages += buildPageSummary(u, 1, wv.title, pd, pageSpecific)
            state = state.copy(crawlCurrent = i + SETTLE_DOUBLE, crawledPages = pages.toList())
            onUpdate(state)
            appendTerminal("  [${i + SETTLE_DOUBLE}/${targets.size}] ${pathOf(u)} — HTTP ${lastHttpStatus ?: HTTP_OK}")
        }
        val cross = SiteCrawler.crossPageFindings(pages, state.brokenLinks)
        cross.forEach { addFinding(it) }
        appendTerminal("Crawl done: ${pages.size} page(s), ${cross.size} cross-page finding(s).")
    }

    private fun runAssertTerminal(expr: String) {
        val snap = CommandAssertions.Snapshot(
            findings = state.findings,
            consoleErrors = consoleErrors.size,
            lastHttpStatus = lastHttpStatus,
            motion = motionReport,
            deep = deepHealth,
        )
        val (ok, msg) = CommandAssertions.evaluate(expr, snap)
        appendTerminal(msg, ok = ok)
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

    private suspend fun highlightSelector(wv: WebView, selector: String) {
        val c = EngineOps.unquote(EngineOps.evalJs(wv, MotionCssInspector.jsHighlightSelector(selector))) ?: "0"
        state = state.copy(highlightsActive = c != "bad-selector")
        onUpdate(state)
        appendTerminal(if (c == "bad-selector") "Invalid selector" else "Matched $c element(s)")
    }

    private fun toggleMode(name: String, on: Boolean, apply: (Boolean) -> Unit) {
        apply(on)
        appendTerminal("$name=$on")
    }

    private suspend fun loadAndSettle(wv: WebView, url: String, width: Width) {
        setPhase(Phase.LOADING)
        WebViewFactory.applyUserAgent(wv, width.isDesktop && desktopUaEnabled, defaultUserAgent)
        state = state.copy(widthDp = width.dp, heightDp = width.defaultHeightDp, desktopMode = width.isDesktop)
        onUpdate(state)
        delay(SETTLE_MS)
        loadAndWaitUrl(wv, url)
    }

    private suspend fun loadAndWaitUrl(wv: WebView, url: String) {
        val current = wv.url.orEmpty()
        if (current.isNotEmpty() && SiteCrawler.isSameDocumentHashChange(current, url)) {
            val frag = runCatching { URI(url).rawFragment }.getOrNull().orEmpty()
            val safe = frag.replace("\\", "\\\\").replace("'", "\\'")
            requestedUrl = url
            EngineOps.evalJs(wv, "window.location.hash='#$safe'; 'ok';")
            delay(STEP_SETTLE_MS)
            EngineOps.waitForFontsAndFrames(wv)
            return
        }
        val waiter = CompletableDeferred<Unit>()
        loadWaiter = waiter
        requestedUrl = url
        wv.loadUrl(url)
        withTimeoutOrNull(loadTimeoutMs) { waiter.await() }
        loadWaiter = null
        EngineOps.waitForFontsAndFrames(wv)
    }

    private suspend fun reloadAndWait(wv: WebView) {
        val waiter = CompletableDeferred<Unit>()
        loadWaiter = waiter
        wv.reload()
        withTimeoutOrNull(loadTimeoutMs) { waiter.await() }
        loadWaiter = null
        EngineOps.waitForFontsAndFrames(wv)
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

    private suspend fun runChecks(wv: WebView, width: Width) {
        val payload = EngineOps.unquote(EngineOps.evalJs(wv, ChecksJs.FULL))
        ChecksJs.parse(payload)?.let { p -> ChecksJs.toFindings(p, width.dp).forEach { addFinding(it) } }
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

    private fun buildPageSummary(
        url: String,
        depth: Int,
        title: String?,
        deep: DeepHealthReport? = deepHealth,
        pageFindings: List<Finding> = widthFindings.values.toList(),
    ): PageAuditSummary {
        val pageScore = Score.compute(pageFindings).total
        return PageAuditSummary(
            url = url,
            path = pathOf(url),
            depth = depth,
            statusCode = lastHttpStatus ?: HTTP_OK,
            title = title ?: deep?.title,
            h1Count = deep?.h1Count ?: 0,
            score = pageScore,
            findingCount = pageFindings.size,
            errorCount = pageFindings.count { it.severity == Severity.ERROR },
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

    private fun finalizeScore(
        shotsDir: File,
        pageTitle: String?,
        pages: List<PageAuditSummary>,
        brokenLinks: List<BrokenLink>,
        siteScoreOverride: Int?,
    ) {
        val all = LinkedHashMap<String, Finding>()
        widthFindings.values.forEach { all.putIfAbsent(it.id, it) }
        val errNote = httpError ?: loadError
        ReportSuite.transportFindings(errNote, redirectedTo, sslError, consoleErrors.toList())
            .forEach { all[it.id] = it }
        val findings = all.values.toList()
        val computed = Score.compute(findings)
        val result = if (siteScoreOverride != null && pages.size > 1) {
            computed.copy(total = siteScoreOverride)
        } else {
            computed
        }
        val shotNames = state.shots.map { it.name }.ifEmpty { configuredWidths.map { "w${it.dp}.png" } }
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
        val ok = ReportSuite.assemble(
            shotsDir = shotsDir,
            input = input,
            embedBase64 = inlineBase64,
            motionReport = motionReport,
            pinnedNotes = state.pinnedNotes,
            deepHealth = deepHealth,
            pages = pages,
            brokenLinks = brokenLinks,
        )
        state = state.copy(
            pageTitle = pageTitle,
            findings = findings,
            crawledPages = pages,
            brokenLinks = brokenLinks,
            score = result.total,
            scoreResult = result,
            reportReady = ok,
        )
        onUpdate(state)
    }

    private fun copyAiSummary() {
        val text = ReportBuilder.aiSummary(
            ReportInput(
                url = state.url,
                pageTitle = state.pageTitle,
                createdAtEpochMs = System.currentTimeMillis(),
                score = state.scoreResult,
                findings = state.findings,
                shotNames = state.shots.map { it.name },
                transport = ReportTransport(httpError ?: loadError, redirectedTo, sslError, consoleErrors),
                previous = ReportSuite.previousAudit(storageRoot, state.auditId, state.url),
            ),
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
        val strip = { u: String ->
            u.substringBefore('#').substringAfter("://").removePrefix("www.").trimEnd('/')
        }
        return strip(a) == strip(b)
    }
}
