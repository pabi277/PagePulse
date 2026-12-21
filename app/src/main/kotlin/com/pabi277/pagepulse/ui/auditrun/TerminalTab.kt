@file:Suppress("TooManyFunctions") // Cohesive terminal UI: output, thumbs, chips, input, batch, preview

package com.pabi277.pagepulse.ui.auditrun

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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

private const val OUTPUT_MIN_DP = 150
private const val OUTPUT_MAX_DP = 240
private const val THUMB_LABEL_CHARS = 8

/**
 * Upgraded `>_` Terminal tab: chained commands, inline screenshot gallery
 * with fullscreen preview / Save to Gallery / Share PNG, prefix autocomplete,
 * history ↑/↓ recall, quick chips, and multi-line batch paste.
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
) {
    var input by remember { mutableStateOf("") }
    var historyIdx by remember { mutableIntStateOf(-1) }
    var showBatch by remember { mutableStateOf(false) }
    var previewShot by remember { mutableStateOf<ShotRecord?>(null) }
    val suggestions = remember(input) { CommandRunner.suggest(input) }
    val submit: () -> Unit = {
        if (input.isNotBlank()) {
            onRunCommand(input)
            input = ""
            historyIdx = -1
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (shots.isNotEmpty()) {
            ShotThumbsStrip(shots = shots, onSelect = { previewShot = it })
        }
        TerminalOutputBox(lines)
        if (suggestions.isNotEmpty()) {
            AutocompleteRow(suggestions) { chosen ->
                input = if (chosen.contains(' ')) chosen else "$chosen "
            }
        } else {
            TerminalChipsRow(onRunCommand)
        }
        TerminalInputRow(
            input = input,
            hasHistory = history.isNotEmpty(),
            onInputChange = { input = it },
            onPrevHistory = {
                if (history.isNotEmpty()) {
                    historyIdx = (historyIdx + 1).coerceAtMost(history.lastIndex)
                    input = history[historyIdx]
                }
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
private fun ShotThumbsStrip(shots: List<ShotRecord>, onSelect: (ShotRecord) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        shots.reversed().forEach { shot ->
            val bmp = remember(shot.path) {
                val f = File(shot.path)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onSelect(shot) },
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = shot.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(46.dp).height(70.dp).clip(RoundedCornerShape(6.dp)),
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
    LazyColumn(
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
    onInputChange: (String) -> Unit,
    onPrevHistory: () -> Unit,
    onSubmit: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (hasHistory) {
            TextButton(onClick = onPrevHistory) { Text("↑") }
        }
        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            placeholder = { Text("shot full · crawl 8 · perf") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSubmit() }),
            modifier = Modifier.weight(1f),
        )
        Button(onClick = onSubmit) { Text("Run") }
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
    val bmp = remember(shot.path) { BitmapFactory.decodeFile(shot.path) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${shot.name} · ${shot.method}") },
        text = {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = shot.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                )
            } else {
                Text("Image file missing.")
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
