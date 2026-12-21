package com.pabi277.pagepulse.ui.auditrun

import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.pabi277.pagepulse.audit.AuditRunState
import com.pabi277.pagepulse.audit.Phase
import com.pabi277.pagepulse.audit.SheetTab
import com.pabi277.pagepulse.audit.ShotRecord
import com.pabi277.pagepulse.audit.WebViewFactory
import com.pabi277.pagepulse.audit.Width
import com.pabi277.pagepulse.audit.capture.WebViewCapture
import com.pabi277.pagepulse.data.UrlValidator
import com.pabi277.pagepulse.ui.theme.Motion
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.launch

private const val PEEK_HEIGHT_DONE_DP = 192
private const val PEEK_HEIGHT_DEFAULT_DP = 92
private const val PROGRESS_MAX_FLOAT = 100f
private const val PROGRESS_MAX_INT = 100

/**
 * Full-screen live website inspector with ONE persistent hoisted WebView
 * (fixes the Manual watch white-screen bug) and a draggable bottom-up sheet
 * floating over the page. The `>_` Terminal stays tucked behind its button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongMethod") // BottomSheetScaffold wires hoisted WebView + sheet + topBar callbacks
@Composable
fun AuditRunScreen(
    state: AuditRunState,
    onBack: () -> Unit,
    onCancel: () -> Unit,
    onFinishManual: () -> Unit,
    onWebViewReady: (WebView) -> Unit,
    onOpenReport: () -> Unit = {},
    onSaveReport: () -> Unit = {},
    onShareReport: () -> Unit = {},
    onSwitchWidth: (Int) -> Unit = {},
    onToggleDesktop: (Boolean) -> Unit = {},
    onToggleLandscape: (Boolean) -> Unit = {},
    onToggleFit: (Boolean) -> Unit = {},
    onRunCommand: (String) -> Unit = {},
    onRunBatch: (String) -> Unit = {},
    onStopTerminal: () -> Unit = {},
    onClearTerminal: () -> Unit = {},
    onClearConsole: () -> Unit = {},
    onCopyText: (String) -> Unit = {},
    onFlagIssue: (String) -> Unit = {},
    onToggleHighlights: () -> Unit = {},
    onGoBackInPage: () -> Boolean = { false },
    onSaveShot: (ShotRecord) -> Unit = {},
    onShareShot: (ShotRecord) -> Unit = {},
    openConsoleSignal: Int = 0,
    openGallerySignal: Int = 0,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(SheetTab.STEPS) }
    var showWidthPicker by remember { mutableStateOf(false) }
    val sheetState = rememberStandardBottomSheetState(initialValue = SheetValue.PartiallyExpanded)
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    val scope = rememberCoroutineScope()

    LaunchedEffect(openConsoleSignal) {
        if (openConsoleSignal > 0) {
            activeTab = SheetTab.CONSOLE
            sheetState.expand()
        }
    }
    LaunchedEffect(openGallerySignal) {
        if (openGallerySignal > 0) {
            activeTab = SheetTab.TERMINAL
            sheetState.expand()
        }
    }
    BackHandler {
        when {
            sheetState.currentValue == SheetValue.Expanded -> scope.launch { sheetState.partialExpand() }
            showWidthPicker -> showWidthPicker = false
            state.phase == Phase.MANUAL && state.canGoBackInPage && onGoBackInPage() -> Unit
            else -> onBack()
        }
    }
    val peekDp = if (state.phase == Phase.DONE && state.reportReady) PEEK_HEIGHT_DONE_DP else PEEK_HEIGHT_DEFAULT_DP
    BottomSheetScaffold(
        modifier = modifier.fillMaxSize(),
        scaffoldState = scaffoldState,
        sheetPeekHeight = peekDp.dp,
        sheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        topBar = {
            InspectorTopBar(
                state = state,
                onBack = onBack,
                onCancel = onCancel,
                onWidthClick = { showWidthPicker = !showWidthPicker },
                onToggleLandscape = { onToggleLandscape(!state.landscape) },
            )
        },
        sheetContent = {
            SheetContainer(
                state = state,
                activeTab = activeTab,
                onTabSelected = { activeTab = it },
                onOpenTerminal = {
                    activeTab = SheetTab.TERMINAL
                    scope.launch { sheetState.expand() }
                },
                onOpenReport = onOpenReport,
                onSaveReport = onSaveReport,
                onShareReport = onShareReport,
                onFinishManual = onFinishManual,
                onRunCommand = onRunCommand,
                onRunBatch = onRunBatch,
                onStopTerminal = onStopTerminal,
                onClearTerminal = onClearTerminal,
                onClearConsole = onClearConsole,
                onCopyText = onCopyText,
                onFlagIssue = onFlagIssue,
                onToggleHighlights = onToggleHighlights,
                onSaveShot = onSaveShot,
                onShareShot = onShareShot,
            )
        },
    ) { innerPadding ->
        StageOverlayContainer(
            state = state,
            showWidthPicker = showWidthPicker,
            onWebViewReady = onWebViewReady,
            onSelectWidth = { dp ->
                onSwitchWidth(dp)
                showWidthPicker = false
            },
            onToggleDesktop = { onToggleDesktop(!state.desktopMode) },
            onToggleFit = { onToggleFit(!state.fitToWidth) },
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Composable
private fun SheetContainer(
    state: AuditRunState,
    activeTab: SheetTab,
    onTabSelected: (SheetTab) -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenReport: () -> Unit,
    onSaveReport: () -> Unit,
    onShareReport: () -> Unit,
    onFinishManual: () -> Unit,
    onRunCommand: (String) -> Unit,
    onRunBatch: (String) -> Unit,
    onStopTerminal: () -> Unit,
    onClearTerminal: () -> Unit,
    onClearConsole: () -> Unit,
    onCopyText: (String) -> Unit,
    onFlagIssue: (String) -> Unit,
    onToggleHighlights: () -> Unit,
    onSaveShot: (ShotRecord) -> Unit,
    onShareShot: (ShotRecord) -> Unit,
) {
    PeekSummaryBar(
        state = state,
        onOpenTerminal = onOpenTerminal,
        onOpenReport = onOpenReport,
        onSaveReport = onSaveReport,
        onShareReport = onShareReport,
        onFinishManual = onFinishManual,
    )
    InspectorSheetBody(
        state = state,
        activeTab = activeTab,
        onTabSelected = onTabSelected,
        onRunCommand = onRunCommand,
        onRunBatch = onRunBatch,
        onClearTerminal = onClearTerminal,
        onClearConsole = onClearConsole,
        onCopyText = onCopyText,
        onFlagIssue = onFlagIssue,
        onToggleHighlights = onToggleHighlights,
        onFinishManual = onFinishManual,
        onStopTerminal = onStopTerminal,
        onSaveShot = onSaveShot,
        onShareShot = onShareShot,
    )
}

@Composable
private fun StageOverlayContainer(
    state: AuditRunState,
    showWidthPicker: Boolean,
    onWebViewReady: (WebView) -> Unit,
    onSelectWidth: (Int) -> Unit,
    onToggleDesktop: () -> Unit,
    onToggleFit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showProgress = state.loadStage != null ||
        (state.phase == Phase.LOADING && state.loadProgress < PROGRESS_MAX_INT)
    Column(modifier = modifier.fillMaxSize()) {
        if (showProgress) {
            if (state.loadProgress in 1 until PROGRESS_MAX_INT) {
                LinearProgressIndicator(
                    progress = { state.loadProgress / PROGRESS_MAX_FLOAT },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            PersistentWebViewStage(state = state, onWebViewReady = onWebViewReady)
            androidx.compose.animation.AnimatedVisibility(
                visible = showWidthPicker,
                enter = fadeIn(tween(Motion.SOFT_FADE_MS, easing = Motion.CalmEase)),
                exit = fadeOut(tween(Motion.SOFT_FADE_MS, easing = Motion.CalmEase)),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                ViewportControlStrip(
                    state = state,
                    onSelectWidth = onSelectWidth,
                    onToggleDesktop = onToggleDesktop,
                    onToggleFit = onToggleFit,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InspectorTopBar(
    state: AuditRunState,
    onBack: () -> Unit,
    onCancel: () -> Unit,
    onWidthClick: () -> Unit,
    onToggleLandscape: () -> Unit,
) {
    val host = UrlValidator.hostOf(state.url).ifBlank { "Inspector" }
    TopAppBar(
        title = {
            Column {
                Text(
                    if (state.phase == Phase.MANUAL) "Manual watch" else host,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (state.desktopMode) {
                    Text(
                        "Desktop · ${state.widthDp}dp",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        },
        actions = {
            WidthBadgeButton(widthDp = state.widthDp, desktop = state.desktopMode, onClick = onWidthClick)
            TextButton(onClick = onToggleLandscape) {
                Text(if (state.landscape) "Port" else "Land", style = MaterialTheme.typography.labelSmall)
            }
            if (state.phase != Phase.DONE && state.phase != Phase.ERROR) {
                TextButton(onClick = onCancel) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun WidthBadgeButton(widthDp: Int, desktop: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (desktop) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.padding(end = 4.dp).clickable(onClick = onClick),
    ) {
        Text(
            "$widthDp",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ViewportControlStrip(
    state: AuditRunState,
    onSelectWidth: (Int) -> Unit,
    onToggleDesktop: () -> Unit,
    onToggleFit: () -> Unit,
) {
    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Width.entries.forEach { w ->
                    FilterChip(
                        selected = state.widthDp == w.dp,
                        onClick = { onSelectWidth(w.dp) },
                        label = { Text(if (w.isDesktop) "${w.label} PC" else w.label) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.desktopMode,
                    onClick = onToggleDesktop,
                    label = { Text("Desktop UA") },
                )
                FilterChip(
                    selected = state.fitToWidth,
                    onClick = onToggleFit,
                    label = { Text(if (state.fitToWidth) "Fit screen" else "1:1 pan") },
                )
            }
        }
    }
}

@Composable
private fun PersistentWebViewStage(
    state: AuditRunState,
    onWebViewReady: (WebView) -> Unit,
) {
    DisposableEffect(Unit) {
        onDispose {
            WebViewCapture.stageWindowBounds = null
            WebViewCapture.webViewWindowBounds = null
        }
    }
    BoxWithConstraints(
        contentAlignment = Alignment.TopStart,
        modifier = Modifier.fillMaxSize().clipToBounds().onGloballyPositioned { coords ->
            val b = coords.boundsInWindow()
            // Round inward so PixelCopy never picks up a 1px fringe from the top bar or progress indicator.
            WebViewCapture.stageWindowBounds = android.graphics.Rect(
                ceil(b.left).toInt(),
                ceil(b.top).toInt(),
                floor(b.right).toInt(),
                floor(b.bottom).toInt(),
            )
        },
    ) {
        val availW = maxWidth
        val availH = maxHeight
        val isDesktopWider = state.widthDp > availW.value
        val scale = if (isDesktopWider && state.fitToWidth) (availW.value / state.widthDp) else 1f
        val widthSpec = Width.fromDp(state.widthDp)
        val targetW = if (isDesktopWider) state.widthDp.dp else availW
        val targetH = when {
            widthSpec?.isDesktop == true && state.fitToWidth -> widthSpec.defaultHeightDp.dp
            isDesktopWider && state.fitToWidth -> (availH.value / scale).dp
            else -> availH
        }
        val webMod = if (isDesktopWider && !state.fitToWidth) {
            Modifier
                .horizontalScroll(rememberScrollState())
                .verticalScroll(rememberScrollState())
                .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                .size(targetW, targetH)
        } else {
            // TopStart unbounded prevents requiredSize from centering wider layouts off-screen.
            Modifier
                .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                .size(targetW, targetH)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                }
        }.onGloballyPositioned { coords ->
            val b = coords.boundsInWindow()
            WebViewCapture.webViewWindowBounds = android.graphics.Rect(
                b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt(),
            )
        }
        AndroidView(factory = { ctx -> WebViewFactory.create(ctx, onWebViewReady) }, modifier = webMod)
    }
}

@Composable
private fun PeekSummaryBar(
    state: AuditRunState,
    onOpenTerminal: () -> Unit,
    onOpenReport: () -> Unit,
    onSaveReport: () -> Unit,
    onShareReport: () -> Unit,
    onFinishManual: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 8.dp)) {
        PeekHeaderRow(state = state, onOpenTerminal = onOpenTerminal, onFinishManual = onFinishManual)
        if (state.phase == Phase.DONE && state.reportReady) {
            Row(modifier = Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenReport,
                    modifier = Modifier.weight(1f),
                ) { Text("Open report", maxLines = 1) }
                Button(
                    onClick = onShareReport,
                    modifier = Modifier.weight(1f),
                ) { Text("Share report", maxLines = 1) }
            }
            OutlinedButton(
                onClick = onSaveReport,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            ) { Text("Save ZIP to Downloads", maxLines = 1) }
        } else {
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun PeekHeaderRow(
    state: AuditRunState,
    onOpenTerminal: () -> Unit,
    onFinishManual: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                phaseLabel(state),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                peekMetaLine(state),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (state.phase == Phase.MANUAL) {
            Button(onClick = onFinishManual) { Text("Finish") }
        }
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.clickable(onClick = onOpenTerminal),
        ) {
            Text(
                ">_",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

private fun peekMetaLine(state: AuditRunState): String {
    val errCount = state.console.count { it.level.name == "ERROR" }
    val consoleBit = if (errCount > 0) " · $errCount err" else ""
    val fCount = state.findings.size
    val fWord = if (fCount == 1) "finding" else "findings"
    val crawlBit = if (state.crawlTotal > 1) " · p${state.crawlCurrent}/${state.crawlTotal}" else ""
    return when (state.phase) {
        Phase.MANUAL -> {
            val sCount = state.crawledPages.size
            val sWord = if (sCount == 1) "screen" else "screens"
            val tWord = if (state.manualTapCount == 1) "tap" else "taps"
            "$sCount $sWord · ${state.manualTapCount} $tWord · swipe up for tools"
        }
        else -> "$fCount $fWord$crawlBit$consoleBit · swipe up for sheet"
    }
}

private fun phaseLabel(state: AuditRunState): String = when (state.phase) {
    Phase.LOADING -> state.loadStage ?: "Loading page…"
    Phase.MANUAL -> "Manual watch — take your time"
    Phase.WALKING -> "Walking the page (safe steps only)…"
    Phase.CAPTURING -> "Capturing at ${state.widthDp} dp…"
    Phase.DONE -> "Done — Feel Score ${state.score ?: "—"}"
    Phase.ERROR -> "Failed: ${state.error ?: "unknown error"}"
    Phase.CANCELLED -> "Cancelled"
}
