package com.pabi277.pagepulse.ui

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pabi277.pagepulse.ui.home.HomeScreen
import com.pabi277.pagepulse.ui.home.HomeViewModel
import com.pabi277.pagepulse.ui.home.SharedSeed
import com.pabi277.pagepulse.ui.theme.PagePulseTheme

/**
 * Single-activity navigation as plain state (AppFlow §5: start with plain
 * state — no navigation library until it hurts). Screens grow one per phase.
 */
private sealed interface Screen {
    data object Home : Screen
    data class AuditPending(val url: String) : Screen
}

@Composable
fun AppRoot(
    sharedSeed: SharedSeed?,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(),
) {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var consumedSeedId by remember { mutableStateOf(-1L) }

    // Share-target payload arrives from the Activity as a monotonically
    // id'd seed; consume exactly once.
    LaunchedEffect(sharedSeed) {
        val seed = sharedSeed ?: return@LaunchedEffect
        if (seed.id != consumedSeedId) {
            consumedSeedId = seed.id
            viewModel.onSharedSeed(seed)
        }
    }

    // One-shot navigation events from the VM.
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeViewModel.Event.RunAudit -> screen = Screen.AuditPending(event.url)
            }
        }
    }

    val state by viewModel.state.collectAsState()

    when (val current = screen) {
        is Screen.Home -> {
            HomeScreen(
                state = state,
                onUrlChange = viewModel::onUrlChange,
                onAudit = viewModel::onAuditClick,
                onClipboardUse = viewModel::onClipboardUse,
                onClipboardDismiss = viewModel::onClipboardDismiss,
                onOpenRecord = { record -> screen = Screen.AuditPending(record.url) },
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
        is Screen.AuditPending -> AuditPendingScreen(
            url = current.url,
            onBack = { screen = Screen.Home },
            modifier = modifier,
        )
    }
}

/**
 * Placeholder run screen until the exploration engine (phase 3) and audit
 * engine (phase 4) land — keeps the navigation path real and testable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuditPendingScreen(url: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Audit") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Audit engine lands in phase 4.\n\n$url",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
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
