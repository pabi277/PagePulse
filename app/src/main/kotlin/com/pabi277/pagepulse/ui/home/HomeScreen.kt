package com.pabi277.pagepulse.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pabi277.pagepulse.data.AuditRecord
import com.pabi277.pagepulse.data.UrlValidator
import com.pabi277.pagepulse.ui.theme.PagePulseTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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
    onClipboardUse: () -> Unit,
    onClipboardDismiss: () -> Unit,
    onOpenRecord: (AuditRecord) -> Unit,
    onDeleteRecord: (AuditRecord) -> Unit,
    onRetryHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { TopAppBar(title = { Text("PagePulse") }) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            UrlSection(
                state = state,
                onUrlChange = onUrlChange,
                onAudit = onAudit,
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
                            onDeleteRecord = onDeleteRecord,
                        )
                    }
            }
        }
    }
}

@Composable
private fun UrlSection(
    state: HomeUiState,
    onUrlChange: (String) -> Unit,
    onAudit: () -> Unit,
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
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onAudit,
            enabled = valid,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Audit page")
        }
        state.clipboardSuggestion?.let { suggestion ->
            Spacer(Modifier.height(8.dp))
            ClipboardBanner(
                url = suggestion,
                onUse = onClipboardUse,
                onDismiss = onClipboardDismiss,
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

@Composable
private fun HistoryLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun HistoryError(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "Couldn’t read your audit history.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = onRetry) { Text("Try again") }
    }
}

@Composable
private fun HistoryEmpty() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("No audits yet", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "Paste a URL above, or share any page to PagePulse from your " +
                "browser. Everything stays on your phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryList(
    records: List<AuditRecord>,
    onOpenRecord: (AuditRecord) -> Unit,
    onDeleteRecord: (AuditRecord) -> Unit,
) {
    Column(Modifier.padding(top = 8.dp)) {
        Text(
            "Past audits",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(records, key = { it.id }) { record ->
                SwipeToDeleteItem(
                    onDelete = { onDeleteRecord(record) },
                ) {
                    HistoryRow(record = record, onClick = { onOpenRecord(record) })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteItem(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    "Delete",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        content = { content() },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryRow(record: AuditRecord, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    UrlValidator.hostOf(record.url),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildSubtitle(record),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            ScoreChip(record.feelScore)
            Icon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ScoreChip(score: Int?) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = score?.toString() ?: "—",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

private val subtitleFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM, HH:mm")

private fun buildSubtitle(record: AuditRecord): String {
    val stamp = Instant.ofEpochMilli(record.createdAtEpochMs)
        .atZone(ZoneId.systemDefault())
        .format(subtitleFormat)
    val findings = when (record.findingCount) {
        0 -> "no findings yet"
        1 -> "1 finding"
        else -> "${record.findingCount} findings"
    }
    return "$stamp · $findings"
}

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
            onUrlChange = {}, onAudit = {}, onClipboardUse = {}, onClipboardDismiss = {},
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
            onUrlChange = {}, onAudit = {}, onClipboardUse = {}, onClipboardDismiss = {},
            onOpenRecord = {}, onDeleteRecord = {}, onRetryHistory = {},
        )
    }
}
