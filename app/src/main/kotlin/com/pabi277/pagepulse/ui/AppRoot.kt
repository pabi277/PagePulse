package com.pabi277.pagepulse.ui

import android.webkit.WebView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.material3.Text
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pabi277.pagepulse.audit.Phase
import com.pabi277.pagepulse.audit.RunMode
import com.pabi277.pagepulse.ui.auditrun.AuditRunScreen
import com.pabi277.pagepulse.ui.auditrun.AuditRunViewModel
import com.pabi277.pagepulse.ui.home.HomeScreen
import com.pabi277.pagepulse.ui.home.HomeViewModel
import com.pabi277.pagepulse.ui.home.SharedSeed
import com.pabi277.pagepulse.ui.share.ShareUtils
import com.pabi277.pagepulse.ui.theme.Motion
import com.pabi277.pagepulse.ui.theme.PagePulseTheme

/**
 * Single-activity navigation as plain state (AppFlow §5: start with plain
 * state — no navigation library until it hurts). Screens grow one per phase.
 */
private sealed interface Screen {
    data object Home : Screen
    data class AuditRun(val url: String, val mode: RunMode) : Screen
}

/** Calm-but-alive screen crossfade (Motion: 200 ms, eased). */
private val ScreenTransition:
    AnimatedContentTransitionScope<Screen>.() -> ContentTransform = {
        fadeIn(animationSpec = tween(Motion.SCREEN_FADE_MS, easing = Motion.CalmEase))
            .togetherWith(
                fadeOut(animationSpec = tween(Motion.SCREEN_FADE_MS, easing = Motion.CalmEase)),
            )
    }

@Composable
fun AppRoot(
    sharedSeed: SharedSeed?,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(),
) {
    val context = LocalContext.current
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var consumedSeedId by remember { mutableStateOf(-1L) }
    // Fresh AuditRunViewModel per run: the key bumps AT navigation time so
    // the AuditRun branch composes with the new key on its first pass.
    var auditRunSeq by remember { mutableIntStateOf(0) }

    fun startRun(url: String, mode: RunMode) {
        auditRunSeq += 1
        screen = Screen.AuditRun(url, mode)
    }

    // Share-target payload arrives from the Activity as a monotonically
    // id'd seed; consume exactly once.
    LaunchedEffect(sharedSeed) {
        val seed = sharedSeed ?: return@LaunchedEffect
        if (seed.id != consumedSeedId) {
            consumedSeedId = seed.id
            viewModel.onSharedSeed(seed)
        }
    }

    // One-shot navigation events from the Home VM.
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeViewModel.Event.RunAudit -> startRun(event.url, RunMode.SCRIPTED)
                is HomeViewModel.Event.WatchManual -> startRun(event.url, RunMode.MANUAL)
            }
        }
    }

    val state by viewModel.state.collectAsState()

    AnimatedContent(
        targetState = screen,
        transitionSpec = ScreenTransition,
        label = "screen",
        modifier = Modifier.fillMaxSize(),
    ) { current ->
        when (current) {
        is Screen.Home -> {
            HomeScreen(
                state = state,
                onUrlChange = viewModel::onUrlChange,
                onAudit = viewModel::onAuditClick,
                onWatchManual = viewModel::onManualClick,
                onClipboardUse = viewModel::onClipboardUse,
                onClipboardDismiss = viewModel::onClipboardDismiss,
                onOpenRecord = { record -> startRun(record.url, RunMode.SCRIPTED) },
                onShareRecord = { record ->
                    ShareUtils.shareAuditZip(context, record.id)
                },
                onDeleteRecord = viewModel::onDeleteRecord,
                onRetryHistory = viewModel::refreshHistory,
                modifier = modifier,
            )
            // Refresh clipboard + history when we return to Home.
            LaunchedEffect(Unit) {
                viewModel.refreshClipboard()
                viewModel.refreshHistory()
            }
        }
        is Screen.AuditRun -> AuditRunHost(
            run = current,
            runSeq = auditRunSeq,
            onExit = { screen = Screen.Home },
            modifier = modifier,
        )
        }
    }
}

/** Audit-run screen + its per-run ViewModel + one-shot exit events. */
@Composable
private fun AuditRunHost(
    run: Screen.AuditRun,
    runSeq: Int,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val runVm: AuditRunViewModel = viewModel(key = "audit-run-$runSeq")
    LaunchedEffect(runVm) {
        runVm.events.collect { event ->
            when (event) {
                AuditRunViewModel.Event.Cancelled -> onExit()
            }
        }
    }
    val runState by runVm.state.collectAsState()
    AuditRunScreen(
        state = runState,
        onBack = {
            // Back on a finished/failed run just returns home; an active
            // run is cancelled first.
            if (runState.phase == Phase.DONE ||
                runState.phase == Phase.ERROR ||
                runState.phase == Phase.CANCELLED
            ) {
                onExit()
            } else {
                runVm.cancel()
                onExit()
            }
        },
        onCancel = runVm::cancel,
        onFinishManual = runVm::finishManual,
        onWebViewReady = { wv: WebView -> runVm.engine.attach(wv) },
        onOpenReport = { runVm.openReport() },
        onShareReport = { runVm.shareReport() },
        modifier = modifier,
    )
    // Kick off once composition has created the WebView (attach flushes
    // this as pending if it lands first).
    LaunchedEffect(runVm, run) {
        runVm.start(run.url, run.mode)
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AppRootPreview() {
    // The real VM needs an Application, so the preview shows the theme only;
    // HomeScreen has its own state-level previews.
    PagePulseTheme {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("PagePulse")
        }
    }
}
