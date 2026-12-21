package com.pabi277.pagepulse.ui.auditrun

import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.pabi277.pagepulse.audit.AuditRunState
import com.pabi277.pagepulse.audit.Phase
import com.pabi277.pagepulse.audit.TranscriptEntry
import com.pabi277.pagepulse.audit.Width

private const val MS_PER_SECOND = 1000L
private const val TRANSCRIPT_TAIL = 40

/**
 * Audit run screen: progress checklist + live transcript + the WebView
 * (scripted) or an interactive WebView with Finish (manual watch mode).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditRunScreen(
    state: AuditRunState,
    onBack: () -> Unit,
    onCancel: () -> Unit,
    onFinishManual: () -> Unit,
    onWebViewReady: (WebView) -> Unit,
    onOpenReport: () -> Unit = {},
    onShareReport: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(if (state.phase == Phase.MANUAL) "Manual watch" else "Audit") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.phase != Phase.DONE && state.phase != Phase.ERROR) {
                        TextButton(onClick = onCancel) { Text("Cancel") }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (state.phase == Phase.MANUAL) {
                ManualBody(onFinishManual, onWebViewReady)
            } else {
                ScriptedBody(state, onWebViewReady, onOpenReport, onShareReport)
            }
        }
    }
}

@Composable
private fun ScriptedBody(
    state: AuditRunState,
    onWebViewReady: (WebView) -> Unit,
    onOpenReport: () -> Unit,
    onShareReport: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        PhaseHeader(state)
        if (state.phase == Phase.DONE && state.reportReady) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = onOpenReport) { Text("Open report") }
                Button(onClick = onShareReport) { Text("Share report") }
            }
            Spacer(Modifier.height(4.dp))
        }
        TranscriptList(state.transcript)
        HorizontalDivider()
        AndroidView(
            factory = { ctx -> createAuditWebView(ctx, onWebViewReady) },
            modifier = Modifier
                .width(state.widthDp.dp)
                .height(state.heightDp.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ManualBody(
    onFinishManual: () -> Unit,
    onWebViewReady: (WebView) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx -> createAuditWebView(ctx, onWebViewReady) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Explore freely — taps and scrolls are recorded. " +
                    "No forms are touched.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onFinishManual) { Text("Finish") }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun PhaseHeader(state: AuditRunState) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(state.url, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(phaseLabel(state), style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Width.entries.forEach { w ->
                WidthChip(
                    label = w.label,
                    active = state.widthDp == w.dp &&
                        (state.phase == Phase.CAPTURING || state.phase == Phase.LOADING),
                    done = state.phase == Phase.DONE,
                )
            }
        }
    }
}

@Composable
private fun WidthChip(label: String, active: Boolean, done: Boolean) {
    val bg = when {
        done -> MaterialTheme.colorScheme.primary
        active -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        done -> MaterialTheme.colorScheme.onPrimary
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = bg, contentColor = fg, shape = MaterialTheme.shapes.small) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun TranscriptList(entries: List<TranscriptEntry>) {
    if (entries.isEmpty()) return
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        entries.takeLast(TRANSCRIPT_TAIL).forEach { e ->
            Text(
                buildString {
                    append("+").append(e.elapsedMs / MS_PER_SECOND).append("s ")
                    append(e.action)
                    e.target?.let { append(" · ").append(it) }
                    e.note?.let { append(" — ").append(it) }
                    if (!e.ok) append(" !")
                },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = if (e.ok) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun phaseLabel(state: AuditRunState): String = when (state.phase) {
    Phase.LOADING -> "Loading page…"
    Phase.MANUAL -> "Manual exploration — take your time"
    Phase.WALKING -> "Walking the page (safe steps only)…"
    Phase.CAPTURING -> "Capturing at ${state.widthDp} dp…"
    Phase.DONE -> "Done — Feel Score ${state.score ?: "—"}"
    Phase.ERROR -> "Failed: ${state.error ?: "unknown error"}"
    Phase.CANCELLED -> "Cancelled"
}

private fun createAuditWebView(context: Context, onReady: (WebView) -> Unit): WebView =
    WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.mediaPlaybackRequiresUserGesture = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        webViewClient = WebViewClient()
        onReady(this)
    }
