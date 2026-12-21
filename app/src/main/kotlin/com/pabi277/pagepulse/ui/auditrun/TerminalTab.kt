@file:Suppress("TooManyFunctions") // Cohesive terminal UI: output, thumbs, chips, input, batch, preview

package com.pabi277.pagepulse.ui.auditrun

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.pabi277.pagepulse.audit.CommandLine
import com.pabi277.pagepulse.audit.ShotRecord
import com.pabi277.pagepulse.audit.console.CommandRunner
import com.pabi277.pagepulse.ui.theme.SemanticColors
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val OUTPUT_MIN_DP = 150
private const val OUTPUT_MAX_DP = 240
private const val THUMB_LABEL_CHARS = 8
private const val INPUT_MAX_LINES = 4
private const val THUMB_DECODE_W = 180
private const val THUMB_DECODE_H = 280
private const val PREVIEW_DECODE_W = 1080
private const val PREVIEW_DECODE_H = 1920

/**
 * Upgraded `>_` Terminal tab: queued `&&` short-circuiting commands, Stop
 * control, multi-line paste support, async screenshot thumbnails with preview,
 * token-level autocomplete, ↑/↓ history recall, quick chips, and batch modal.
 */
@Suppress("LongMethod") // Orchestrates thumbnails + output + chips + input + preview/batch dialogs
@Composable
internal fun TerminalTabContent(
    lines: List<CommandLine>,
    shots: List<ShotRecord>,
    history: List<String>,
    onRunCommand: (String) -> Unit,
    onRunBatch: (String) -> Unit,
    onClear: () -> Unit,
    onCopyText: (String) -> Unit,
    onSaveShot: (ShotRecord) -> Unit,
    onShareShot: (ShotRecord) -> Unit,
    busy: Boolean = false,
    queuedCount: Int = 0,
    reportSyncing: Boolean = false,
    onStop: () -> Unit = {},
) {
    var input by remember { mutableStateOf("") }
    var historyIdx by remember { mutableIntStateOf(-1) }
    var historyDraft by remember { mutableStateOf("") }
    var showBatch by remember { mutableStateOf(false) }
    var previewShot by remember { mutableStateOf<ShotRecord?>(null) }
    val suggestions = remember(input) { CommandRunner.suggestToken(input) }
    val pendingStepCount = remember(input) {
        if (input.contains('\n')) CommandRunner.countBatchSteps(input) else 0
    }
    val submit: () -> Unit = {
        if (input.isNotBlank()) {
            if (input.contains('\n')) onRunBatch(input) else onRunCommand(input)
            input = ""
            historyIdx = -1
            historyDraft = ""
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (shots.isNotEmpty()) ShotThumbsStrip(shots = shots, onSelect = { previewShot = it })
        TerminalOutputBox(lines)
        if (busy || reportSyncing) {
            TerminalStatusStrip(busy = busy, queuedCount = queuedCount, reportSyncing = reportSyncing, onStop = onStop)
        }
        SuggestionsOrChipsRow(
            suggestions = suggestions,
            onPickSuggestion = { chosen -> input = CommandRunner.applySuggestion(input, chosen) },
            onRunChip = onRunCommand,
        )
        TerminalInputRow(
            input = input,
            hasHistory = history.isNotEmpty(),
            canGoNext = historyIdx >= 0,
            runLabel = if (pendingStepCount > 1) "Run ($pendingStepCount)" else "Run",
            onInputChange = {
                input = it
                if (historyIdx != -1) historyIdx = -1
            },
            onPrevHistory = {
                val (nextIdx, nextDraft, nextInput) = stepHistoryPrev(history, historyIdx, historyDraft, input)
                historyIdx = nextIdx
                historyDraft = nextDraft
                input = nextInput
            },
            onNextHistory = {
                val (nextIdx, nextInput) = stepHistoryNext(history, historyIdx, historyDraft)
                historyIdx = nextIdx
                input = nextInput
            },
            onSubmit = submit,
        )
        TerminalFooterRow(
            onPasteBatch = { showBatch = true },
            onCopy = { onCopyText(lines.joinToString("\n") { if (it.isCommand) "> ${it.text}" else it.text }) },
            onClear = onClear,
        )
    }
    if (showBatch) {
        BatchCommandDialog(
            onRun = { block ->
                onRunBatch(block)
                showBatch = false
            },
            onDismiss = { showBatch = false },
        )
    }
    previewShot?.let { shot ->
        ShotPreviewDialog(
            shot = shot,
            onSave = { onSaveShot(shot) },
            onShare = { onShareShot(shot) },
            onDismiss = { previewShot = null },
        )
    }
}

@Composable
private fun TerminalStatusStrip(
    busy: Boolean,
    queuedCount: Int,
    reportSyncing: Boolean,
    onStop: () -> Unit,
) {
    val label = buildString {
        if (busy) append("Running…")
        if (queuedCount > 0) append(if (isNotEmpty()) " · $queuedCount queued" else "$queuedCount queued")
        if (reportSyncing) append(if (isNotEmpty()) " · Syncing report…" else "Syncing report…")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        if (busy) {
            TextButton(
                onClick = onStop,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text("Stop", color = SemanticColors.Error, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun ShotThumbsStrip(shots: List<ShotRecord>, onSelect: (ShotRecord) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        shots.reversed().forEach { shot ->
            val modified = remember(shot.path) { File(shot.path).lastModified() }
            val bmp by produceState<Bitmap?>(initialValue = null, shot.path, modified) {
                value = withContext(Dispatchers.IO) {
                    decodeSampledBitmap(shot.path, THUMB_DECODE_W, THUMB_DECODE_H)
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onSelect(shot) },
            ) {
                val loaded = bmp
                if (loaded != null) {
                    Image(
                        bitmap = loaded.asImageBitmap(),
                        contentDescription = shot.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(46.dp).height(70.dp).clip(RoundedCornerShape(6.dp)),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(70.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
                Text(
                    shot.name.removeSuffix(".png").take(THUMB_LABEL_CHARS),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun TerminalOutputBox(lines: List<CommandLine>) {
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size, lines.lastOrNull()?.id) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = OUTPUT_MIN_DP.dp, max = OUTPUT_MAX_DP.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (lines.isEmpty()) {
            item {
                Text(
                    "Try: `shot full`, `crawl 8`, `perf`, `assert errors == 0` or chain with `&&`.",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(lines, key = { it.id }) { line ->
            val color = when {
                !line.ok -> SemanticColors.Error
                line.text.startsWith("PASS") -> SemanticColors.Ok
                line.isCommand -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            }
            Text(
                if (line.isCommand) "> ${line.text}" else line.text,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = color,
            )
        }
    }
}

@Composable
private fun SuggestionsOrChipsRow(
    suggestions: List<String>,
    onPickSuggestion: (String) -> Unit,
    onRunChip: (String) -> Unit,
) {
    if (suggestions.isNotEmpty()) {
        AutocompleteRow(suggestions, onPickSuggestion)
    } else {
        TerminalChipsRow(onRunChip)
    }
}

private fun stepHistoryPrev(
    history: List<String>,
    currentIdx: Int,
    currentDraft: String,
    currentInput: String,
): Triple<Int, String, String> {
    if (history.isEmpty()) return Triple(currentIdx, currentDraft, currentInput)
    val draft = if (currentIdx == -1) currentInput else currentDraft
    val idx = (currentIdx + 1).coerceAtMost(history.lastIndex)
    return Triple(idx, draft, history[idx])
}

private fun stepHistoryNext(
    history: List<String>,
    currentIdx: Int,
    currentDraft: String,
): Pair<Int, String> = when {
    currentIdx > 0 -> (currentIdx - 1) to history[currentIdx - 1]
    currentIdx == 0 -> -1 to currentDraft
    else -> currentIdx to currentDraft
}

@Composable
private fun AutocompleteRow(items: List<String>, onPick: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEach { suggestion ->
            FilterChip(
                selected = true,
                onClick = { onPick(suggestion) },
                label = {
                    Text(suggestion, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                },
            )
        }
    }
}

@Composable
private fun TerminalChipsRow(onRunCommand: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CommandRunner.QUICK_CHIPS.forEach { chip ->
            FilterChip(
                selected = false,
                onClick = { onRunCommand(chip) },
                label = {
                    Text(chip, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                },
            )
        }
    }
}

@Composable
private fun TerminalInputRow(
    input: String,
    hasHistory: Boolean,
    canGoNext: Boolean,
    runLabel: String,
    onInputChange: (String) -> Unit,
    onPrevHistory: () -> Unit,
    onNextHistory: () -> Unit,
    onSubmit: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (hasHistory) {
            Column {
                TextButton(
                    onClick = onPrevHistory,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 28.dp),
                ) { Text("↑", style = MaterialTheme.typography.labelMedium) }
                TextButton(
                    onClick = onNextHistory,
                    enabled = canGoNext,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 28.dp),
                ) { Text("↓", style = MaterialTheme.typography.labelMedium) }
            }
        }
        // Keep singleLine=false so multi-line scripts paste completely instead of truncating to line 1.
        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            placeholder = { Text("shot full · paste script") },
            singleLine = false,
            maxLines = INPUT_MAX_LINES,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSubmit() }),
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = onSubmit,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        ) { Text(runLabel, maxLines = 1) }
    }
}

@Composable
private fun TerminalFooterRow(
    onPasteBatch: () -> Unit,
    onCopy: () -> Unit,
    onClear: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = onPasteBatch) { Text("Paste batch") }
        TextButton(onClick = onCopy) { Text("Copy result") }
        TextButton(onClick = onClear) { Text("Clear") }
    }
}

@Composable
private fun ShotPreviewDialog(
    shot: ShotRecord,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    val modified = remember(shot.path) { File(shot.path).lastModified() }
    val bmp by produceState<Bitmap?>(initialValue = null, shot.path, modified) {
        value = withContext(Dispatchers.IO) {
            decodeSampledBitmap(shot.path, PREVIEW_DECODE_W, PREVIEW_DECODE_H)
        }
    }
    val exists = remember(shot.path, modified) { File(shot.path).exists() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${shot.name} · ${shot.method}") },
        text = {
            val loaded = bmp
            when {
                loaded != null -> Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = shot.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                )
                exists -> Text("Loading preview…", style = MaterialTheme.typography.bodySmall)
                else -> Text("Image file missing.")
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onSave) { Text("Save") }
                TextButton(onClick = onShare) { Text("Share") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun BatchCommandDialog(onRun: (String) -> Unit, onDismiss: () -> Unit) {
    var block by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste command script") },
        text = {
            OutlinedTextField(
                value = block,
                onValueChange = { block = it },
                placeholder = { Text("crawl 8\nresize 480 && waitload && shot annotated p480\nassert errors == 0") },
                minLines = 5,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onRun(block) }) { Text("Run script") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun decodeSampledBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
    val file = File(path)
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outHeight / sample > reqHeight || bounds.outWidth / sample > reqWidth) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(file.absolutePath, opts)
}
