package com.pabi277.pagepulse.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pabi277.pagepulse.data.AppSettings
import com.pabi277.pagepulse.data.ThemeMode
import java.util.Locale

private const val BYTES_PER_MIB = 1_048_576.0
private const val HOURS_WEEK = 168L

/**
 * Full Settings & About screen: theme override, navigation back preference,
 * default viewport widths (incl. 480 & desktop 1280/1440/1920), load timeout,
 * desktop UA, base64 inline reports, re-audit interval, storage usage +
 * Clear all history, and About / Feel Score explainer / licences.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    storageBytes: Long,
    activeScheduleCount: Int,
    onSettingsChange: (AppSettings) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var confirmClear by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { AppearanceSection(settings, onSettingsChange) }
            item { AuditDefaultsSection(settings, onSettingsChange) }
            item { ReauditSection(settings, activeScheduleCount, onSettingsChange) }
            item { StorageSection(storageBytes, onClearClick = { confirmClear = true }) }
            item { AboutSection() }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            text = { Text("Removes every saved audit, screenshot, and report bundle from this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClearHistory()
                }) { Text("Clear all", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AppearanceSection(settings: AppSettings, onChange: (AppSettings) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Appearance & Navigation", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { onChange(settings.copy(themeMode = mode)) },
                        label = { Text(mode.label) },
                    )
                }
            }
            ToggleRow(
                title = "Double-back to exit on Home",
                subtitle = "Prevents closing the app with one accidental back press",
                checked = settings.doubleBackToExit,
                onCheckedChange = { onChange(settings.copy(doubleBackToExit = it)) },
            )
        }
    }
}

@Composable
private fun AuditDefaultsSection(settings: AppSettings, onChange: (AppSettings) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Audit & Desktop Defaults", style = MaterialTheme.typography.titleSmall)
            Text("Viewport widths (dp)", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppSettings.ALL_WIDTH_PRESETS.forEach { w ->
                    val selected = w in settings.selectedWidths
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val next = if (selected && settings.selectedWidths.size > 1) {
                                settings.selectedWidths - w
                            } else {
                                settings.selectedWidths + w
                            }
                            onChange(settings.copy(selectedWidths = next))
                        },
                        label = { Text("$w") },
                    )
                }
            }
            Text("Load timeout", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AppSettings.TIMEOUT_OPTIONS.forEach { sec ->
                    FilterChip(
                        selected = settings.loadTimeoutSeconds == sec,
                        onClick = { onChange(settings.copy(loadTimeoutSeconds = sec)) },
                        label = { Text("${sec}s") },
                    )
                }
            }
            ToggleRow(
                title = "Desktop User-Agent on PC widths",
                subtitle = "Send desktop Chrome UA at ≥1024 dp so desktop layouts trigger",
                checked = settings.desktopUserAgent,
                onCheckedChange = { onChange(settings.copy(desktopUserAgent = it)) },
            )
            ToggleRow(
                title = "Embed base64 screenshots in HTML",
                subtitle = "Keeps report.html self-contained when opened in Chrome",
                checked = settings.inlineBase64Shots,
                onCheckedChange = { onChange(settings.copy(inlineBase64Shots = it)) },
            )
            Text(
                "Note: Android blocks cleartext http:// by default to preserve transport integrity.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReauditSection(
    settings: AppSettings,
    activeScheduleCount: Int,
    onChange: (AppSettings) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Scheduled Re-audits", style = MaterialTheme.typography.titleSmall)
            Text("$activeScheduleCount active schedule(s)", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AppSettings.REAUDIT_OPTIONS_HOURS.forEach { h ->
                    val label = if (h == HOURS_WEEK) "Weekly" else "${h}h"
                    FilterChip(
                        selected = settings.reauditHours == h,
                        onClick = { onChange(settings.copy(reauditHours = h)) },
                        label = { Text(label) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageSection(storageBytes: Long, onClearClick: () -> Unit) {
    val mb = String.format(Locale.US, "%.2f", storageBytes / BYTES_PER_MIB)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Storage & Privacy", style = MaterialTheme.typography.titleSmall)
            Text("Local audit cache: $mb MiB (cloud backup disabled)", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(
                onClick = onClearClick,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Clear all history & artifacts") }
        }
    }
}

@Composable
private fun AboutSection() {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("About PagePulse", style = MaterialTheme.typography.titleSmall)
            Text("Version 0.1.0 · com.pabi277.pagepulse · MIT License", style = MaterialTheme.typography.bodySmall)
            Text(
                "How Feel Score works: 6 equal-weight dimensions (spacing, colour, typography, " +
                    "consistency, state, motion). Unresolved motion errors cap total ≤ 70; warnings ≤ 85.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Privacy: offline-first, no accounts, no analytics, AI posture A (report/command bridge only).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Open-source libraries: Jetpack Compose / Material 3, AndroidX WorkManager, kotlinx.serialization.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
