package com.pabi277.pagepulse.ui.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.io.File
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pabi277.pagepulse.data.AuditRecord
import com.pabi277.pagepulse.data.ScoreTrend
import com.pabi277.pagepulse.data.UrlValidator
import com.pabi277.pagepulse.reaudit.ReauditScheduler
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * History half of the Home screen (split for file-size sanity and to stay
 * under detekt's per-file function threshold).
 */
@Composable
internal fun HistoryLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
internal fun HistoryError(onRetry: () -> Unit) {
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
internal fun HistoryEmpty() {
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
internal fun HistoryList(
    records: List<AuditRecord>,
    onOpenRecord: (AuditRecord) -> Unit,
    onDeleteRecord: (AuditRecord) -> Unit,
    onShareRecord: (AuditRecord) -> Unit = {},
) {
    val context = LocalContext.current
    // Bumped on every schedule/cancel so the rows re-read the store.
    var scheduleVersion by remember { mutableStateOf(0) }
    var scheduleTarget by remember { mutableStateOf<AuditRecord?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ -> /* schedule is already stored; permission only gates the notice */ }
    val scheduledIds = rememberScheduledIds(records, scheduleVersion)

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
                    modifier = Modifier.animateItem(),
                ) {
                    HistoryRow(
                        record = record,
                        onClick = { onOpenRecord(record) },
                        onShare = { onShareRecord(record) },
                        shareEnabled = hasReport(record),
                        scheduled = scheduledIds[record.id] == true,
                        delta = ScoreTrend.delta(records, record),
                        onScheduleClick = {
                            if (scheduledIds[record.id] == true) {
                                ReauditScheduler.cancel(context, record.id)
                            } else if (notificationsDenied(context)) {
                                scheduleTarget = record
                            } else {
                                ReauditScheduler.schedule(context, record)
                            }
                            scheduleVersion++
                        },
                    )
                }
            }
        }
        ScheduleTargetDialog(
            target = scheduleTarget,
            onSchedule = { target ->
                ReauditScheduler.schedule(context, target)
                if (notificationsDenied(context)) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                scheduleVersion++
            },
            onDismiss = { scheduleTarget = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteItem(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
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
        modifier = modifier,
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


@Composable
private fun RowActions(
    record: AuditRecord,
    shareEnabled: Boolean,
    scheduled: Boolean,
    delta: Int?,
    onShare: () -> Unit,
    onScheduleClick: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        delta?.let { d ->
            Text(
                if (d > 0) "+$d" else "$d",
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    d > 0 -> MaterialTheme.colorScheme.primary
                    d < 0 -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(Modifier.width(4.dp))
        }
        ScoreChip(record.feelScore)
        IconButton(onClick = onScheduleClick, modifier = Modifier.size(48.dp)) {
            Icon(
                Icons.Default.DateRange,
                contentDescription = if (scheduled) {
                    "Re-audit scheduled — tap to cancel"
                } else {
                    "Schedule re-audit"
                },
                tint = if (scheduled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        if (shareEnabled) {
            IconButton(onClick = onShare, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Default.Share,
                    contentDescription = "Share report",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            Icons.Default.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ScheduleTargetDialog(
    target: AuditRecord?,
    onSchedule: (AuditRecord) -> Unit,
    onDismiss: () -> Unit,
) {
    target ?: return
    ScheduleDialog(
        host = UrlValidator.hostOf(target.url),
        onConfirm = { onSchedule(target) },
        onDismiss = onDismiss,
    )
}

@Composable
private fun HistoryRow(
    record: AuditRecord,
    onClick: () -> Unit,
    onShare: () -> Unit,
    shareEnabled: Boolean,
    scheduled: Boolean,
    delta: Int?,
    onScheduleClick: () -> Unit,
) {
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
            RowActions(
                record = record,
                shareEnabled = shareEnabled,
                scheduled = scheduled,
                delta = delta,
                onShare = onShare,
                onScheduleClick = onScheduleClick,
            )
        }
    }
}

/** True when this audit has a packaged report.zip on disk. */
@Composable
private fun hasReport(record: AuditRecord): Boolean {
    val context = LocalContext.current
    return remember(record.id) {
        File(File(context.filesDir, "audits"), "${record.id}/report.zip").exists()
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
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp).semantics {
                        contentDescription = if (score == null) {
                            "No score yet"
                        } else {
                            "Feel score $score"
                        }
                    },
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

