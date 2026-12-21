@file:Suppress("TooManyFunctions") // Cohesive inspector sheet tabs: Steps/Checks/Console/Terminal

package com.pabi277.pagepulse.ui.auditrun

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pabi277.pagepulse.audit.AuditRunState
import com.pabi277.pagepulse.audit.ConsoleEntry
import com.pabi277.pagepulse.audit.ConsoleLevel
import com.pabi277.pagepulse.audit.Phase
import com.pabi277.pagepulse.audit.SheetTab
import com.pabi277.pagepulse.audit.ShotRecord
import com.pabi277.pagepulse.audit.TranscriptEntry
import com.pabi277.pagepulse.audit.checks.DeepHealthReport
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.MotionReport
import com.pabi277.pagepulse.audit.checks.Severity
import com.pabi277.pagepulse.ui.theme.SemanticColors

private const val MS_PER_SECOND = 1000L
private const val SHEET_CONTENT_MIN_DP = 180
private const val SHEET_CONTENT_MAX_DP = 440

/**
 * Draggable sheet contents: 4 tabs (Steps / Checks / Console / Terminal >_).
 * Kept collapsed by default so the live website owns the screen.
 */
@Composable
internal fun InspectorSheetBody(
    state: AuditRunState,
    activeTab: SheetTab,
    onTabSelected: (SheetTab) -> Unit,
    onRunCommand: (String) -> Unit,
    onRunBatch: (String) -> Unit,
    onClearTerminal: () -> Unit,
    onClearConsole: () -> Unit,
    onCopyText: (String) -> Unit,
    onFlagIssue: (String) -> Unit,
    onToggleHighlights: () -> Unit,
    onFinishManual: () -> Unit,
    onStopTerminal: () -> Unit = {},
    onSaveShot: (ShotRecord) -> Unit = {},
    onShareShot: (ShotRecord) -> Unit = {},
) {
    val sendToTerminal: (String) -> Unit = { cmd ->
        onTabSelected(SheetTab.TERMINAL)
        onRunCommand(cmd)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
    ) {
        TabStrip(activeTab = activeTab, state = state, onTabSelected = onTabSelected)
        Spacer(Modifier.height(8.dp))
        when (activeTab) {
            SheetTab.STEPS -> StepsTabContent(
                state = state,
                onFlagIssue = onFlagIssue,
                onToggleHighlights = onToggleHighlights,
                onFinishManual = onFinishManual,
            )
            SheetTab.CHECKS -> ChecksTabContent(
                state = state,
                onCopyText = onCopyText,
                onSendToTerminal = sendToTerminal,
            )
            SheetTab.CONSOLE -> ConsoleTabContent(
                entries = state.console,
                onCopyText = onCopyText,
                onClear = onClearConsole,
            )
            SheetTab.TERMINAL -> TerminalTabContent(
                lines = state.terminal,
                shots = state.shots,
                history = state.commandHistory,
                onRunCommand = onRunCommand,
                onRunBatch = onRunBatch,
                onClear = onClearTerminal,
                onCopyText = onCopyText,
                onSaveShot = onSaveShot,
                onShareShot = onShareShot,
                busy = state.terminalBusy,
                queuedCount = state.queuedCommands,
                reportSyncing = state.reportSyncing,
                onStop = onStopTerminal,
            )
        }
    }
}

@Composable
private fun TabStrip(
    activeTab: SheetTab,
    state: AuditRunState,
    onTabSelected: (SheetTab) -> Unit,
) {
    val errCount = state.console.count { it.level == ConsoleLevel.ERROR }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SheetTab.entries.forEach { tab ->
            val label = when (tab) {
                SheetTab.CHECKS -> "${tab.label} (${state.findings.size})"
                SheetTab.CONSOLE -> if (errCount > 0) "Console ($errCount!)" else "Console (${state.console.size})"
                SheetTab.TERMINAL -> if (state.terminalBusy) ">_ Terminal •" else ">_ Terminal"
                SheetTab.STEPS -> tab.label
            }
            FilterChip(
                selected = activeTab == tab,
                onClick = { onTabSelected(tab) },
                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
            )
        }
    }
}

@Composable
private fun StepsTabContent(
    state: AuditRunState,
    onFlagIssue: (String) -> Unit,
    onToggleHighlights: () -> Unit,
    onFinishManual: () -> Unit,
) {
    var flagDraft by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WidthProgressRow(state)
        if (state.phase == Phase.MANUAL) {
            ManualControlsRow(
                highlightsActive = state.highlightsActive,
                flagDraft = flagDraft,
                onFlagChange = { flagDraft = it },
                onFlagSubmit = {
                    if (flagDraft.isNotBlank()) {
                        onFlagIssue(flagDraft)
                        flagDraft = ""
                    }
                },
                onToggleHighlights = onToggleHighlights,
                onFinishManual = onFinishManual,
            )
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SHEET_CONTENT_MIN_DP.dp, max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            items(state.transcript.reversed()) { entry -> TranscriptCard(entry) }
        }
    }
}

@Composable
private fun WidthProgressRow(state: AuditRunState) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        state.activeWidths.forEach { w ->
            val done = w in state.capturedWidths || state.phase == Phase.DONE
            val active = state.widthDp == w && (state.phase == Phase.CAPTURING || state.phase == Phase.LOADING)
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
                    "${w}dp",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun ManualControlsRow(
    highlightsActive: Boolean,
    flagDraft: String,
    onFlagChange: (String) -> Unit,
    onFlagSubmit: () -> Unit,
    onToggleHighlights: () -> Unit,
    onFinishManual: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = flagDraft,
                onValueChange = onFlagChange,
                placeholder = { Text("Flag issue note…") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = onFlagSubmit) { Text("Pin") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onToggleHighlights, modifier = Modifier.weight(1f)) {
                Text(if (highlightsActive) "Hide boxes" else "Highlight issues")
            }
            Button(onClick = onFinishManual, modifier = Modifier.weight(1f)) { Text("Finish & score") }
        }
    }
}

@Composable
private fun TranscriptCard(e: TranscriptEntry) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                buildString {
                    append(e.action)
                    e.target?.let { append(" · ").append(it) }
                    e.note?.let { append(" — ").append(it) }
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (e.ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            Text(
                "+${e.elapsedMs / MS_PER_SECOND}s",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChecksTabContent(
    state: AuditRunState,
    onCopyText: (String) -> Unit,
    onSendToTerminal: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SHEET_CONTENT_MIN_DP.dp, max = SHEET_CONTENT_MAX_DP.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        state.deepHealth?.let { deep ->
            item { DeepHealthSummaryCard(deep, onSendToTerminal) }
        }
        state.motionReport?.let { motion ->
            item { Motion3dSummaryCard(motion, onSendToTerminal) }
        }
        if (state.findings.isEmpty()) {
            item {
                Text(
                    "No findings yet — run an audit or use Terminal `check all`.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(state.findings, key = { it.id }) { finding ->
                FindingRowCard(state.url, finding, onCopyText, onSendToTerminal)
            }
        }
    }
}

@Composable
private fun DeepHealthSummaryCard(d: DeepHealthReport, onSendToTerminal: (String) -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                "Web Vitals, SEO & Contrast",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "TTFB ${d.ttfbMs}ms · LCP ${d.lcpMs}ms · CLS ${d.cls} · DOM ${d.domNodes}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Broken img: ${d.brokenImages} · No alt: ${d.missingAlt} · " +
                    "Low contrast: ${d.lowContrastCount} · Sticky: ${d.stickyHeaderPct}%",
                style = MaterialTheme.typography.bodySmall,
            )
            QuickCommandRow(listOf("perf", "contrast", "headings", "images"), onSendToTerminal)
        }
    }
}

@Composable
private fun Motion3dSummaryCard(m: MotionReport, onSendToTerminal: (String) -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("3D & CSS Level", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(
                "3D transforms: ${m.transforms3d} · preserve-3d: ${m.preserve3d} · " +
                    "WebGL canvases: ${m.webglCanvases}" +
                    if (m.oversizedCanvases > 0) " (${m.oversizedCanvases} oversized)" else "",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Animations: ${m.activeAnimations} active · GPU-safe: ${m.compositorProps} · " +
                    "layout-thrash: ${m.layoutThrashProps}",
                style = MaterialTheme.typography.bodySmall,
            )
            val fpsText = m.fps?.let { "$it fps (${m.droppedFrames ?: 0} dropped)" } ?: "not sampled"
            Text(
                "Device FPS: $fpsText · backdrop-filter: ${m.backdropFilters} · will-change: ${m.willChangeCount}",
                style = MaterialTheme.typography.bodySmall,
            )
            if (m.modernCssFeatures.isNotEmpty()) {
                Text(
                    "Modern CSS: ${m.modernCssFeatures.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            QuickCommandRow(listOf("check 3d", "check fps", "highlight issues"), onSendToTerminal)
        }
    }
}

@Composable
private fun QuickCommandRow(commands: List<String>, onSendToTerminal: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        commands.forEach { cmd ->
            FilterChip(
                selected = false,
                onClick = { onSendToTerminal(cmd) },
                label = { Text(cmd, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall) },
            )
        }
    }
}

@Composable
private fun FindingRowCard(
    url: String,
    f: Finding,
    onCopyText: (String) -> Unit,
    onSendToTerminal: (String) -> Unit,
) {
    val badgeColor = when (f.severity) {
        Severity.ERROR -> SemanticColors.Error
        Severity.WARN -> SemanticColors.Warn
        Severity.INFO -> SemanticColors.Info
    }
    val actions = remember(f.id, f.message) { findingTerminalActions(f) }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Surface(color = badgeColor, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        f.severity.name,
                        color = MaterialTheme.colorScheme.surface,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(f.message, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${f.id} · ${f.dim}" + (f.widthDp?.let { " · @${it}dp" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(
                    onClick = { onCopyText("Fix on $url: [${f.severity}] ${f.id} — ${f.message}") },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) { Text("Copy", style = MaterialTheme.typography.labelSmall) }
                actions.forEach { (label, cmd) ->
                    TextButton(
                        onClick = { onSendToTerminal(cmd) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) { Text(label, style = MaterialTheme.typography.labelSmall) }
                }
            }
        }
    }
}

private const val MAX_SHOT_TAG_LEN = 24
private const val MAX_FLAG_MSG_LEN = 80

private fun findingTerminalActions(f: Finding): List<Pair<String, String>> {
    val safeTag = f.id.lowercase().replace(Regex("[^a-z0-9_-]"), "-").take(MAX_SHOT_TAG_LEN)
    val cleanMsg = f.message.replace("&&", "and").replace(';', ',').take(MAX_FLAG_MSG_LEN)
    val inspect = when {
        f.id.startsWith("img-") -> "Images" to "images"
        f.id.startsWith("a11y-heading") -> "Headings" to "headings"
        f.id.startsWith("a11y-form") -> "Forms" to "forms"
        f.id.startsWith("motion") || f.dim == "motion" -> "3D/CSS" to "check 3d"
        f.id.startsWith("perf-") || f.id.startsWith("layout-sticky") -> "Perf" to "perf"
        else -> "Highlight" to "highlight issues"
    }
    return listOf(
        inspect,
        "Shot" to "shot annotated $safeTag",
        "Flag" to "flag [${f.severity}] ${f.id}: $cleanMsg",
    )
}

@Composable
private fun ConsoleTabContent(
    entries: List<ConsoleEntry>,
    onCopyText: (String) -> Unit,
    onClear: () -> Unit,
) {
    var filter by remember { mutableStateOf<ConsoleLevel?>(null) }
    val visible = if (filter == null) entries else entries.filter { it.level == filter }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ConsoleFilterRow(
            filter = filter,
            onFilterChange = { filter = it },
            onCopy = { onCopyText(visible.joinToString("\n") { "[${it.level}] ${it.message}" }) },
            onClear = onClear,
        )
        ConsoleEntriesList(visible)
    }
}

@Composable
private fun ConsoleFilterRow(
    filter: ConsoleLevel?,
    onFilterChange: (ConsoleLevel?) -> Unit,
    onCopy: () -> Unit,
    onClear: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(selected = filter == null, onClick = { onFilterChange(null) }, label = { Text("All") })
        ConsoleLevel.entries.forEach { lvl ->
            FilterChip(
                selected = filter == lvl,
                onClick = { onFilterChange(lvl) },
                label = { Text(lvl.name) },
            )
        }
        TextButton(onClick = onCopy) { Text("Copy") }
        TextButton(onClick = onClear) { Text("Clear") }
    }
}

@Composable
private fun ConsoleEntriesList(visible: List<ConsoleEntry>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SHEET_CONTENT_MIN_DP.dp, max = 340.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (visible.isEmpty()) {
            item {
                Text(
                    "Console is clean.",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(visible) { item ->
            val color = when (item.level) {
                ConsoleLevel.ERROR -> SemanticColors.Error
                ConsoleLevel.WARN -> SemanticColors.Warn
                ConsoleLevel.INFO -> SemanticColors.Info
                ConsoleLevel.LOG -> MaterialTheme.colorScheme.onSurface
            }
            val lineBit = item.line?.let { " (line $it)" }.orEmpty()
            Text(
                "[${item.level}] ${item.message}$lineBit",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = color,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        }
    }
}
