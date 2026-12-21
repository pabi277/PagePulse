package com.pabi277.pagepulse.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pabi277.pagepulse.audit.Phase
import com.pabi277.pagepulse.audit.RunMode
import com.pabi277.pagepulse.audit.crawl.CrawlMode
import com.pabi277.pagepulse.data.AppSettings
import com.pabi277.pagepulse.data.AuditIndex
import com.pabi277.pagepulse.data.UrlValidator
import com.pabi277.pagepulse.data.SettingsStore
import com.pabi277.pagepulse.reaudit.ScheduleStore
import com.pabi277.pagepulse.ui.auditrun.AuditRunScreen
import com.pabi277.pagepulse.ui.auditrun.AuditRunViewModel
import com.pabi277.pagepulse.ui.home.HomeScreen
import com.pabi277.pagepulse.ui.home.HomeUiState
import com.pabi277.pagepulse.ui.home.HomeViewModel
import com.pabi277.pagepulse.ui.home.SharedSeed
import com.pabi277.pagepulse.ui.report.ReportViewerScreen
import com.pabi277.pagepulse.ui.settings.SettingsScreen
import com.pabi277.pagepulse.ui.share.ShareUtils
import com.pabi277.pagepulse.ui.theme.Motion
import com.pabi277.pagepulse.ui.theme.PagePulseTheme
import java.io.File

private const val DOUBLE_BACK_WINDOW_MS = 2_000L

private sealed interface Screen {
    data object Home : Screen
    data class AuditRun(
        val url: String,
        val mode: RunMode,
        val crawlMode: CrawlMode = CrawlMode.SINGLE,
        val customUrls: List<String> = emptyList(),
    ) : Screen
    data class Report(val auditId: String) : Screen
    data object Settings : Screen
}

private val ScreenTransition:
    AnimatedContentTransitionScope<Screen>.() -> ContentTransform = {
        fadeIn(animationSpec = tween(Motion.SCREEN_FADE_MS, easing = Motion.CalmEase))
            .togetherWith(fadeOut(animationSpec = tween(Motion.SCREEN_FADE_MS, easing = Motion.CalmEase)))
    }

@Composable
fun AppRoot(
    sharedSeed: SharedSeed?,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(),
    settings: AppSettings = rememberDefaultSettings(),
    onSettingsChange: (AppSettings) -> Unit = {},
) {
    val context = LocalContext.current
    val auditsRoot = remember(context) { File(context.filesDir, "audits") }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var consumedSeedId by remember { mutableStateOf(-1L) }
    var auditRunSeq by remember { mutableIntStateOf(0) }
    var crawlMode by remember { mutableStateOf(CrawlMode.SINGLE) }
    var customUrlsDraft by remember { mutableStateOf("") }

    fun startRun(url: String, mode: RunMode) {
        auditRunSeq += 1
        val extras = customUrlsDraft.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val chosenCrawl = if (mode == RunMode.MANUAL) CrawlMode.SINGLE else crawlMode
        screen = Screen.AuditRun(url, mode, chosenCrawl, extras)
    }

    LaunchedEffect(sharedSeed) {
        val seed = sharedSeed ?: return@LaunchedEffect
        if (seed.id != consumedSeedId) {
            consumedSeedId = seed.id
            viewModel.onSharedSeed(seed)
            screen = Screen.Home
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeViewModel.Event.RunAudit -> startRun(event.url, RunMode.SCRIPTED)
                is HomeViewModel.Event.WatchManual -> startRun(event.url, RunMode.MANUAL)
            }
        }
    }
    DoubleBackExitGuard(enabled = screen is Screen.Home && settings.doubleBackToExit, context = context)
    val state by viewModel.state.collectAsState()
    ScreenRouter(
        screen = screen,
        state = state,
        auditsRoot = auditsRoot,
        settings = settings,
        auditRunSeq = auditRunSeq,
        crawlMode = crawlMode,
        customUrlsDraft = customUrlsDraft,
        onCrawlModeChange = { crawlMode = it },
        onCustomUrlsChange = { customUrlsDraft = it },
        viewModel = viewModel,
        onNavigate = { screen = it },
        onStartRun = ::startRun,
        onSettingsChange = onSettingsChange,
        modifier = modifier,
    )
}

@Composable
private fun DoubleBackExitGuard(enabled: Boolean, context: Context) {
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    BackHandler(enabled = enabled) {
        val now = System.currentTimeMillis()
        if (now - lastBackPressMs < DOUBLE_BACK_WINDOW_MS) {
            (context as? Activity)?.finish()
        } else {
            lastBackPressMs = now
            Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun rememberSaveZipAction(context: Context, auditsRoot: File): (String, String?) -> Unit {
    var pendingSaveAuditId by remember { mutableStateOf<String?>(null) }
    val saveZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val id = pendingSaveAuditId
        pendingSaveAuditId = null
        if (uri != null && id != null) {
            val ok = ShareUtils.copyZipToUri(context, id, uri)
            val msg = if (ok) "Report ZIP saved" else "Could not save report ZIP"
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }
    return { id, host ->
        val savedName = ShareUtils.saveAuditZipToDownloads(context, id, host)
        if (savedName != null) {
            Toast.makeText(context, "Saved to Downloads: $savedName", Toast.LENGTH_LONG).show()
        } else if (File(auditsRoot, "$id/report.zip").exists()) {
            pendingSaveAuditId = id
            saveZipLauncher.launch(ShareUtils.downloadFileName(host, id))
        } else {
            Toast.makeText(context, "Report ZIP not ready yet", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun ScreenRouter(
    screen: Screen,
    state: HomeUiState,
    auditsRoot: File,
    settings: AppSettings,
    auditRunSeq: Int,
    crawlMode: CrawlMode,
    customUrlsDraft: String,
    onCrawlModeChange: (CrawlMode) -> Unit,
    onCustomUrlsChange: (String) -> Unit,
    viewModel: HomeViewModel,
    onNavigate: (Screen) -> Unit,
    onStartRun: (String, RunMode) -> Unit,
    onSettingsChange: (AppSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val onSaveZip = rememberSaveZipAction(context, auditsRoot)
    AnimatedContent(
        targetState = screen,
        transitionSpec = ScreenTransition,
        label = "screen",
        modifier = Modifier.fillMaxSize(),
    ) { current ->
        when (current) {
            is Screen.Home -> HomeDestination(
                state = state,
                auditsRoot = auditsRoot,
                settings = settings,
                crawlMode = crawlMode,
                customUrlsDraft = customUrlsDraft,
                onCrawlModeChange = onCrawlModeChange,
                onCustomUrlsChange = onCustomUrlsChange,
                viewModel = viewModel,
                onNavigate = onNavigate,
                onStartRun = onStartRun,
                modifier = modifier,
            )
            is Screen.AuditRun -> AuditRunHost(
                run = current,
                runSeq = auditRunSeq,
                onExit = { onNavigate(Screen.Home) },
                onOpenInAppReport = { id -> onNavigate(Screen.Report(id)) },
                onSaveZip = onSaveZip,
                modifier = modifier,
            )
            is Screen.Report -> ReportViewerScreen(
                storageRoot = auditsRoot,
                auditId = current.auditId,
                onBack = { onNavigate(Screen.Home) },
                onReaudit = { url -> onStartRun(url, RunMode.SCRIPTED) },
                onOpenHtml = { ShareUtils.openAuditReport(context, current.auditId) },
                onSaveZip = { host -> onSaveZip(current.auditId, host) },
                onShareZip = { ShareUtils.shareAuditZip(context, current.auditId) },
                onCopyText = { text -> copyText(context, text) },
                modifier = modifier,
            )
            is Screen.Settings -> SettingsScreen(
                settings = settings,
                storageBytes = SettingsStore.directoryBytes(auditsRoot),
                activeScheduleCount = ScheduleStore(context).allScheduled().size,
                onSettingsChange = onSettingsChange,
                onClearHistory = {
                    AuditIndex(auditsRoot).clearAll()
                    viewModel.refreshHistory()
                    Toast.makeText(context, "History cleared", Toast.LENGTH_SHORT).show()
                },
                onBack = { onNavigate(Screen.Home) },
                modifier = modifier,
            )
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun HomeDestination(
    state: HomeUiState,
    auditsRoot: File,
    settings: AppSettings,
    crawlMode: CrawlMode,
    customUrlsDraft: String,
    onCrawlModeChange: (CrawlMode) -> Unit,
    onCustomUrlsChange: (String) -> Unit,
    viewModel: HomeViewModel,
    onNavigate: (Screen) -> Unit,
    onStartRun: (String, RunMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    HomeScreen(
        state = state,
        onUrlChange = viewModel::onUrlChange,
        onAudit = viewModel::onAuditClick,
        onWatchManual = viewModel::onManualClick,
        onClipboardUse = viewModel::onClipboardUse,
        onClipboardDismiss = viewModel::onClipboardDismiss,
        onOpenRecord = { record ->
            val hasMeta = File(auditsRoot, "${record.id}/shots/meta.json").exists()
            val hasZip = File(auditsRoot, "${record.id}/report.zip").exists()
            if (hasMeta || hasZip) {
                onNavigate(Screen.Report(record.id))
            } else {
                onStartRun(record.url, RunMode.SCRIPTED)
            }
        },
        onReauditRecord = { record -> onStartRun(record.url, RunMode.SCRIPTED) },
        onShareRecord = { record -> ShareUtils.shareAuditZip(context, record.id) },
        onDeleteRecord = viewModel::onDeleteRecord,
        onRetryHistory = viewModel::refreshHistory,
        onOpenSettings = { onNavigate(Screen.Settings) },
        reauditDelayHours = settings.reauditHours,
        crawlMode = crawlMode,
        onCrawlModeChange = onCrawlModeChange,
        customUrlsDraft = customUrlsDraft,
        onCustomUrlsChange = onCustomUrlsChange,
        modifier = modifier,
    )
    LaunchedEffect(Unit) {
        viewModel.refreshClipboard()
        viewModel.refreshHistory()
    }
}

@Composable
private fun rememberDefaultSettings(): AppSettings {
    val context = LocalContext.current
    return remember(context) { SettingsStore(context).load() }
}

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("PagePulse", text))
    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
}

@Composable
private fun OrientationEffect(context: Context, landscape: Boolean) {
    DisposableEffect(landscape) {
        val activity = context as? Activity
        activity?.requestedOrientation = if (landscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

@Composable
private fun AuditRunHost(
    run: Screen.AuditRun,
    runSeq: Int,
    onExit: () -> Unit,
    onOpenInAppReport: (String) -> Unit,
    onSaveZip: (String, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val runVm: AuditRunViewModel = viewModel(key = "audit-run-$runSeq")
    LaunchedEffect(runVm) {
        runVm.events.collect { event ->
            if (event is AuditRunViewModel.Event.Cancelled) onExit()
        }
    }
    val runState by runVm.state.collectAsState()
    val consoleSignal by runVm.consoleOpenSeq.collectAsState()
    val gallerySignal by runVm.galleryOpenSeq.collectAsState()
    OrientationEffect(context = context, landscape = runState.landscape)
    AuditRunScreen(
        state = runState,
        onBack = {
            if (runState.phase !in setOf(Phase.DONE, Phase.ERROR, Phase.CANCELLED)) runVm.cancel()
            onExit()
        },
        onCancel = runVm::cancel,
        onFinishManual = runVm::finishManual,
        onWebViewReady = { wv: WebView -> runVm.engine.attach(wv) },
        onOpenReport = {
            val id = runState.auditId
            if (id != null && File(File(context.filesDir, "audits"), "$id/shots/meta.json").exists()) {
                onOpenInAppReport(id)
            } else {
                runVm.openReport()
            }
        },
        onSaveReport = {
            runState.auditId?.let { id -> onSaveZip(id, UrlValidator.hostOf(runState.url)) }
        },
        onShareReport = { runVm.shareReport() },
        onSwitchWidth = runVm.engine::switchWidth,
        onToggleDesktop = runVm.engine::setDesktopMode,
        onToggleLandscape = runVm.engine::setLandscape,
        onToggleFit = runVm.engine::setFitToWidth,
        onRunCommand = runVm.engine::runCommand,
        onRunBatch = runVm.engine::runBatch,
        onStopTerminal = runVm.engine::stopTerminal,
        onClearTerminal = runVm.engine::clearTerminal,
        onClearConsole = runVm.engine::clearConsole,
        onCopyText = runVm::copyToClipboard,
        onFlagIssue = runVm.engine::flagIssue,
        onToggleHighlights = runVm.engine::toggleIssueHighlights,
        onGoBackInPage = runVm.engine::goBackInPage,
        onSaveShot = runVm::saveShotToGallery,
        onShareShot = runVm::shareShot,
        openConsoleSignal = consoleSignal,
        openGallerySignal = gallerySignal,
        modifier = modifier,
    )
    LaunchedEffect(runVm, run) { runVm.start(run.url, run.mode, run.crawlMode, run.customUrls) }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AppRootPreview() {
    PagePulseTheme {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("PagePulse")
        }
    }
}
