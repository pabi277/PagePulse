@file:Suppress("TooManyFunctions") // Cohesive report cards: ring/diff/vitals/pages/links/shots/notes/findings

package com.pabi277.pagepulse.ui.report

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pabi277.pagepulse.audit.CommandLine
import com.pabi277.pagepulse.audit.checks.DeepHealthReport
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.MotionReport
import com.pabi277.pagepulse.audit.checks.ScoreResult
import com.pabi277.pagepulse.audit.checks.Severity
import com.pabi277.pagepulse.audit.crawl.BrokenLink
import com.pabi277.pagepulse.audit.crawl.PageAuditSummary
import com.pabi277.pagepulse.audit.report.PreviousAudit
import com.pabi277.pagepulse.audit.report.ReportBuilder
import com.pabi277.pagepulse.audit.report.ReportInput
import com.pabi277.pagepulse.audit.report.ReportSuite
import com.pabi277.pagepulse.audit.report.ReportTransport
import com.pabi277.pagepulse.audit.report.SavedReportMeta
import com.pabi277.pagepulse.data.UrlValidator
import com.pabi277.pagepulse.ui.theme.SemanticColors
import java.io.File
import java.util.Locale

private const val GOOD_SCORE = 80
private const val MID_SCORE = 60
private const val SCORE_MAX = 100f
private const val FULL_SWEEP = 360f
private const val DIM_MAX = 10f
private const val INITIAL_SLIDER = 0.5f
private const val SHOT_ASPECT_RATIO = 0.75f

/**
 * In-app Report & Fix-Diff viewer: Feel Score ring, 6-dim bars, swipeable
 * Before/After screenshot comparison, screenshots strip, 3D/CSS summary,
 * grouped findings with 1-tap "Copy fix prompt", and external export actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportViewerScreen(
    storageRoot: File,
    auditId: String,
    onBack: () -> Unit,
    onReaudit: (String) -> Unit,
    onOpenHtml: () -> Unit,
    onShareZip: () -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSaveZip: (String?) -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val meta = remember(auditId) { ReportSuite.loadMeta(storageRoot, auditId) }
    val shotsDir = remember(auditId) { File(storageRoot, "$auditId/shots") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        meta?.let { UrlValidator.hostOf(it.url) } ?: "Report",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    meta?.let { m ->
                        TextButton(onClick = { onReaudit(m.url) }) { Text("Re-audit") }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (meta == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Saved report metadata unavailable for this older run.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenHtml) { Text("Open HTML") }
                        OutlinedButton(onClick = { onSaveZip(null) }) { Text("Save ZIP") }
                        Button(onClick = onShareZip) { Text("Share") }
                    }
                }
            }
        } else {
            ReportBody(
                meta = meta,
                storageRoot = storageRoot,
                shotsDir = shotsDir,
                onOpenHtml = onOpenHtml,
                onSaveZip = { onSaveZip(UrlValidator.hostOf(meta.url)) },
                onShareZip = onShareZip,
                onCopyText = onCopyText,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Suppress("LongMethod") // Cohesive report section list (score, diff, vitals, pages, links, findings)
@Composable
private fun ReportBody(
    meta: SavedReportMeta,
    storageRoot: File,
    shotsDir: File,
    onOpenHtml: () -> Unit,
    onSaveZip: () -> Unit,
    onShareZip: () -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val prev = meta.previousScore?.let { PreviousAudit(it, meta.previousFindingIds) }
    val diff = remember(meta) {
        ReportBuilder.diff(meta.findings, prev)?.copy(currentScore = meta.score?.total)
    }
    var previewShot by remember { mutableStateOf<String?>(null) }
    val showPages = shouldShowPages(meta)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        meta.score?.let { score -> item { ScoreOverviewCard(meta.url, score, meta.runMode, meta.pages.size) } }
        diff?.let { d ->
            item {
                val afterShot = File(shotsDir, meta.shotNames.firstOrNull() ?: "w360.png")
                val beforeShot = meta.previousAuditId?.let {
                    File(File(storageRoot, "$it/shots"), meta.shotNames.firstOrNull() ?: "w360.png")
                }
                FixDiffCard(d.previousScore, d.currentScore, d.added.size, d.fixed.size, d.kept, beforeShot, afterShot)
            }
        }
        meta.motionReport?.let { m -> item { MotionSummaryCard(m) } }
        meta.deepHealth?.let { d -> item { DeepHealthReportCard(d) } }
        if (showPages) {
            item { CrawledPagesCard(shotsDir, meta.pages, meta.runMode) { previewShot = it } }
        }
        if (meta.brokenLinks.isNotEmpty()) {
            item { BrokenLinksCard(meta.brokenLinks) }
        }
        item { ShotsStripCard(shotsDir, meta.shotNames) { previewShot = it } }
        if (meta.pinnedNotes.isNotEmpty()) {
            item { NotesCard(meta.pinnedNotes) }
        }
        if (meta.terminalLines.isNotEmpty()) {
            item { TerminalWorkbookCard(meta.terminalLines) }
        }
        item {
            ReportActionsBlock(
                onCopyAi = {
                    val summary = ReportBuilder.aiSummary(
                        input = ReportInput(
                            url = meta.url,
                            pageTitle = meta.pageTitle,
                            createdAtEpochMs = meta.createdAtEpochMs,
                            score = meta.score,
                            findings = meta.findings,
                            shotNames = meta.shotNames,
                            transport = ReportTransport(),
                            previous = prev,
                        ),
                        pages = meta.pages,
                        brokenLinks = meta.brokenLinks,
                        runMode = meta.runMode,
                        terminalLines = meta.terminalLines,
                    )
                    onCopyText(summary)
                },
                onOpenHtml = onOpenHtml,
                onSaveZip = onSaveZip,
                onShareZip = onShareZip,
            )
        }
        item {
            Text(
                "Findings · ${meta.findings.size}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(meta.findings, key = { it.id }) { finding ->
            ReportFindingCard(meta.url, finding, onCopyText)
        }
    }
    previewShot?.let { name ->
        ShotPreviewDialog(shotsDir = shotsDir, name = name, onDismiss = { previewShot = null })
    }
}

private fun shouldShowPages(meta: SavedReportMeta): Boolean =
    meta.pages.size > 1 || (meta.runMode == "manual" && meta.pages.isNotEmpty())

@Composable
private fun ScoreOverviewCard(url: String, score: ScoreResult, runMode: String, pageCount: Int) {
    val ringColor = scoreRingColor(score.total)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val modeBadge = when {
        runMode == "manual" && pageCount > 1 -> "Manual session · $pageCount screens"
        runMode == "manual" -> "Manual watch session"
        pageCount > 1 -> "Auto crawl · $pageCount pages"
        else -> null
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            modeBadge?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            ScoreRingHeader(url = url, score = score, ringColor = ringColor, trackColor = trackColor)
            score.dims.forEach { (dim, value) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(dim, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(94.dp))
                    LinearProgressIndicator(
                        progress = { (value.toFloat() / DIM_MAX).coerceIn(0f, 1f) },
                        modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(999.dp)),
                        color = ringColor,
                        trackColor = trackColor,
                    )
                    Text(String.format(Locale.US, "%.1f", value), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

private fun scoreRingColor(total: Int) = when {
    total >= GOOD_SCORE -> SemanticColors.Ok
    total >= MID_SCORE -> SemanticColors.Brand
    else -> SemanticColors.Error
}

@Composable
private fun ScoreRingHeader(
    url: String,
    score: ScoreResult,
    ringColor: androidx.compose.ui.graphics.Color,
    trackColor: androidx.compose.ui.graphics.Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(92.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                drawArc(trackColor, 0f, FULL_SWEEP, false, style = Stroke(width = 18f, cap = StrokeCap.Round))
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = (score.total / SCORE_MAX) * FULL_SWEEP,
                    useCenter = false,
                    style = Stroke(width = 18f, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${score.total}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Feel", style = MaterialTheme.typography.labelSmall)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(url, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (score.motionGated) {
                Spacer(Modifier.height(4.dp))
                Text("Motion gate active", style = MaterialTheme.typography.labelSmall, color = SemanticColors.Warn)
            }
        }
    }
}

@Composable
private fun FixDiffCard(
    prevScore: Int?,
    currScore: Int?,
    added: Int,
    fixed: Int,
    kept: Int,
    beforeFile: File?,
    afterFile: File,
) {
    val beforeBmp = remember(beforeFile?.absolutePath) {
        if (beforeFile?.exists() == true) BitmapFactory.decodeFile(beforeFile.absolutePath) else null
    }
    val afterBmp = remember(afterFile.absolutePath) {
        if (afterFile.exists()) BitmapFactory.decodeFile(afterFile.absolutePath) else null
    }
    var split by remember { mutableFloatStateOf(INITIAL_SLIDER) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Fix-Diff", style = MaterialTheme.typography.titleSmall)
            val delta = if (prevScore != null && currScore != null) currScore - prevScore else null
            val deltaTxt = delta?.let { if (it >= 0) " (+$it)" else " ($it)" }.orEmpty()
            Text("${prevScore ?: "?"} → ${currScore ?: "?"}$deltaTxt", style = MaterialTheme.typography.headlineSmall)
            Text("+$added new · −$fixed fixed · $kept unchanged", style = MaterialTheme.typography.bodySmall)
            if (beforeBmp != null && afterBmp != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(SHOT_ASPECT_RATIO)
                        .clip(RoundedCornerShape(10.dp)),
                ) {
                    Image(
                        bitmap = afterBmp.asImageBitmap(),
                        contentDescription = "After screenshot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Image(
                        bitmap = beforeBmp.asImageBitmap(),
                        contentDescription = "Before screenshot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                clipRect(right = size.width * split) { this@drawWithContent.drawContent() }
                            },
                    )
                }
                Slider(value = split, onValueChange = { split = it })
                Text("Slide to compare before (left) vs after (right).", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun DeepHealthReportCard(d: DeepHealthReport) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Web Vitals, SEO & Contrast", style = MaterialTheme.typography.titleSmall)
            Text(
                "TTFB ${d.ttfbMs}ms · LCP ${d.lcpMs}ms · CLS ${d.cls} · DOM ${d.domNodes}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Broken img: ${d.brokenImages} · No alt: ${d.missingAlt} · " +
                    "Low contrast: ${d.lowContrastCount} · Sticky: ${d.stickyHeaderPct}%",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun CrawledPagesCard(
    shotsDir: File,
    pages: List<PageAuditSummary>,
    runMode: String,
    onPreview: (String) -> Unit,
) {
    val heading = if (runMode == "manual") "Visited screens (${pages.size})" else "Crawled pages (${pages.size})"
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(heading, style = MaterialTheme.typography.titleSmall)
            pages.forEach { p ->
                val http = p.statusCode?.let { " · HTTP $it" }.orEmpty()
                val shot = p.shotName
                val bmp = remember(shotsDir.absolutePath, shot) {
                    val f = shot?.let { File(shotsDir, it) }
                    if (f?.exists() == true) BitmapFactory.decodeFile(f.absolutePath) else null
                }
                Row(
                    modifier = Modifier.fillMaxWidth().let { m ->
                        if (shot != null) m.clickable { onPreview(shot) } else m
                    },
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = p.path,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(42.dp).height(64.dp).clip(RoundedCornerShape(6.dp)),
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            p.path,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Score ${p.score ?: "—"} · ${p.findingCount} finding(s)$http",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrokenLinksCard(links: List<BrokenLink>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Broken links (${links.size})", style = MaterialTheme.typography.titleSmall)
            links.forEach { l ->
                Text(
                    "[${l.status}] ${l.targetUrl} (on ${l.sourcePage})",
                    style = MaterialTheme.typography.bodySmall,
                    color = SemanticColors.Error,
                )
            }
        }
    }
}

@Composable
private fun MotionSummaryCard(m: MotionReport) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("3D & CSS Performance", style = MaterialTheme.typography.titleSmall)
            Text(
                "${m.transforms3d} 3D transform(s) · ${m.preserve3d} preserve-3d · ${m.webglCanvases} WebGL canvas(es)",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "${m.activeAnimations} active anim · ${m.compositorProps} GPU-safe · " +
                    "${m.layoutThrashProps} layout-thrash",
                style = MaterialTheme.typography.bodySmall,
            )
            m.fps?.let {
                Text("Device FPS: $it (${m.droppedFrames ?: 0} dropped)", style = MaterialTheme.typography.bodySmall)
            }
            if (m.modernCssFeatures.isNotEmpty()) {
                Text(
                    "Modern CSS: ${m.modernCssFeatures.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun ShotsStripCard(shotsDir: File, names: List<String>, onPreview: (String) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Screenshots (${names.size})", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                names.forEach { name ->
                    val bmp = remember(shotsDir.absolutePath, name) {
                        val f = File(shotsDir, name)
                        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { onPreview(name) },
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.width(84.dp).height(140.dp).clip(RoundedCornerShape(8.dp)),
                            )
                        }
                        Text(name.removeSuffix(".png"), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShotPreviewDialog(shotsDir: File, name: String, onDismiss: () -> Unit) {
    val bmp = remember(shotsDir.absolutePath, name) {
        val f = File(shotsDir, name)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
    }
    Dialog(onDismissRequest = onDismiss) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                if (bmp != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = name,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Close") }
            }
        }
    }
}

@Composable
private fun ReportActionsBlock(
    onCopyAi: () -> Unit,
    onOpenHtml: () -> Unit,
    onSaveZip: () -> Unit,
    onShareZip: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCopyAi, modifier = Modifier.weight(1f)) { Text("Copy AI") }
            OutlinedButton(onClick = onOpenHtml, modifier = Modifier.weight(1f)) { Text("Open HTML") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onSaveZip, modifier = Modifier.weight(1f)) { Text("Save ZIP") }
            Button(onClick = onShareZip, modifier = Modifier.weight(1f)) { Text("Share ZIP") }
        }
    }
}

@Composable
private fun NotesCard(notes: List<String>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Manual watch notes", style = MaterialTheme.typography.titleSmall)
            notes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun TerminalWorkbookCard(lines: List<CommandLine>) {
    val cmds = lines.count { it.isCommand }
    val passed = lines.count { !it.isCommand && it.ok && it.text.startsWith("PASS") }
    val failed = lines.count { !it.isCommand && !it.ok }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Terminal workbook", style = MaterialTheme.typography.titleSmall)
            Text(
                "$cmds command(s) · $passed pass · $failed fail",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                lines.forEach { line ->
                    val color = when {
                        !line.ok -> SemanticColors.Error
                        !line.isCommand && line.text.startsWith("PASS") -> SemanticColors.Ok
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
    }
}

@Composable
private fun ReportFindingCard(url: String, f: Finding, onCopyText: (String) -> Unit) {
    val badge = when (f.severity) {
        Severity.ERROR -> SemanticColors.Error
        Severity.WARN -> SemanticColors.Warn
        Severity.INFO -> SemanticColors.Info
    }
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(color = badge, shape = RoundedCornerShape(6.dp)) {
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
            TextButton(onClick = { onCopyText(ReportBuilder.findingFixPrompt(url, f)) }) { Text("Copy fix") }
        }
    }
}
