package com.pabi277.pagepulse.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pabi277.pagepulse.audit.crawl.CrawlMode
import com.pabi277.pagepulse.data.AuditRecord
import com.pabi277.pagepulse.data.UrlValidator
import com.pabi277.pagepulse.ui.theme.PagePulseTheme

/**
 * First screen: URL field + Audit button + past-audit list with the four
 * states from the UI reference (content / loading / empty / error).
 * Stateless + previewable; HomeViewModel feeds it from AppRoot.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onUrlChange: (String) -> Unit,
    onAudit: () -> Unit,
    onWatchManual: () -> Unit,
    onClipboardUse: () -> Unit,
    onClipboardDismiss: () -> Unit,
    onOpenRecord: (AuditRecord) -> Unit,
    onReauditRecord: (AuditRecord) -> Unit = onOpenRecord,
    onShareRecord: (AuditRecord) -> Unit = {},
    onDeleteRecord: (AuditRecord) -> Unit,
    onRetryHistory: () -> Unit,
    onOpenSettings: () -> Unit = {},
    reauditDelayHours: Long = 24L,
    crawlMode: CrawlMode = CrawlMode.SINGLE,
    onCrawlModeChange: (CrawlMode) -> Unit = {},
    customUrlsDraft: String = "",
    onCustomUrlsChange: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("PagePulse") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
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
            UrlSection(
                state = state,
                crawlMode = crawlMode,
                onCrawlModeChange = onCrawlModeChange,
                customUrlsDraft = customUrlsDraft,
                onCustomUrlsChange = onCustomUrlsChange,
                onUrlChange = onUrlChange,
                onAudit = onAudit,
                onWatchManual = onWatchManual,
                onClipboardUse = onClipboardUse,
                onClipboardDismiss = onClipboardDismiss,
            )
            when (state.historyStatus) {
                HistoryStatus.LOADING -> HistoryLoading()
                HistoryStatus.ERROR -> HistoryError(onRetryHistory)
                HistoryStatus.READY ->
                    if (state.history.isEmpty()) {
                        HistoryEmpty()
                    } else {
                        HistoryList(
                            records = state.history,
                            onOpenRecord = onOpenRecord,
                            onReauditRecord = onReauditRecord,
                            onShareRecord = onShareRecord,
                            onDeleteRecord = onDeleteRecord,
                            reauditDelayHours = reauditDelayHours,
                        )
                    }
            }
        }
    }
}

@Composable
private fun UrlSection(
    state: HomeUiState,
    crawlMode: CrawlMode,
    onCrawlModeChange: (CrawlMode) -> Unit,
    customUrlsDraft: String,
    onCustomUrlsChange: (String) -> Unit,
    onUrlChange: (String) -> Unit,
    onAudit: () -> Unit,
    onWatchManual: () -> Unit,
    onClipboardUse: () -> Unit,
    onClipboardDismiss: () -> Unit,
) {
    val valid = UrlValidator.isValid(state.urlInput)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        OutlinedTextField(
            value = state.urlInput,
            onValueChange = onUrlChange,
            label = { Text("Page URL") },
            placeholder = { Text("https://example.com") },
            singleLine = true,
            isError = state.urlInput.isNotBlank() && !valid,
            supportingText = {
                if (state.urlInput.isNotBlank() && !valid) {
                    Text("Enter a full address, e.g. example.com/page")
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        CrawlModeRow(selected = crawlMode, onSelect = onCrawlModeChange)
        if (crawlMode == CrawlMode.CUSTOM) {
            OutlinedTextField(
                value = customUrlsDraft,
                onValueChange = onCustomUrlsChange,
                label = { Text("Extra routes (one per line)") },
                placeholder = { Text("/pricing\n/about\n/contact") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onAudit, enabled = valid, modifier = Modifier.fillMaxWidth()) {
            Text(if (crawlMode == CrawlMode.SINGLE) "Audit page" else "Audit site (${crawlMode.label})")
        }
        TextButton(onClick = onWatchManual, enabled = valid, modifier = Modifier.fillMaxWidth()) {
            Text("Manual watch — explore it yourself")
        }
        state.clipboardSuggestion?.let { suggestion ->
            Spacer(Modifier.height(8.dp))
            ClipboardBanner(url = suggestion, onUse = onClipboardUse, onDismiss = onClipboardDismiss)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CrawlModeRow(selected: CrawlMode, onSelect: (CrawlMode) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CrawlMode.entries.forEach { mode ->
            FilterChip(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
            )
        }
    }
}

@Composable
private fun ClipboardBanner(url: String, onUse: () -> Unit, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("URL in clipboard", style = MaterialTheme.typography.labelMedium)
                Text(
                    url,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onUse) { Text("Use") }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss suggestion")
            }
        }
    }
}

// Fixture scores/dates are demo data, not arithmetic (detekt MagicNumber).
@Suppress("MagicNumber")
@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeContentPreview() {
    PagePulseTheme {
        HomeScreen(
            state = HomeUiState(
                urlInput = "https://news.ycombinator.com",
                clipboardSuggestion = "https://example.com/pricing",
                history = listOf(
                    AuditRecord("1", "https://news.ycombinator.com", System.currentTimeMillis(), 78, 12),
                    AuditRecord("2", "https://example.com/pricing", System.currentTimeMillis() - 3_600_000, 91, 3),
                ),
                historyStatus = HistoryStatus.READY,
            ),
            onUrlChange = {}, onAudit = {}, onWatchManual = {},
            onClipboardUse = {}, onClipboardDismiss = {},
            onOpenRecord = {}, onDeleteRecord = {}, onRetryHistory = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeEmptyPreview() {
    PagePulseTheme {
        HomeScreen(
            state = HomeUiState(historyStatus = HistoryStatus.READY),
            onUrlChange = {}, onAudit = {}, onWatchManual = {},
            onClipboardUse = {}, onClipboardDismiss = {},
            onOpenRecord = {}, onDeleteRecord = {}, onRetryHistory = {},
        )
    }
}
