package com.pabi277.pagepulse.audit

import com.pabi277.pagepulse.audit.checks.DeepHealthReport
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.MotionReport
import com.pabi277.pagepulse.audit.checks.ScoreResult
import com.pabi277.pagepulse.audit.crawl.BrokenLink
import com.pabi277.pagepulse.audit.crawl.CrawlMode
import com.pabi277.pagepulse.audit.crawl.PageAuditSummary
import kotlinx.serialization.Serializable

/**
 * Audit viewport widths in dp. Mobile (360..480), tablet (768), and
 * desktop research presets (1280/1440/1920).
 */
@Suppress("MagicNumber")
enum class Width(
    val dp: Int,
    val label: String,
    val isDesktop: Boolean = false,
    val defaultHeightDp: Int = 720,
) {
    W360(360, "360"),
    W390(390, "390"),
    W430(430, "430"),
    W480(480, "480"),
    W768(768, "768", isDesktop = false, defaultHeightDp = 1024),
    W1280(1280, "1280", isDesktop = true, defaultHeightDp = 720),
    W1440(1440, "1440", isDesktop = true, defaultHeightDp = 900),
    W1920(1920, "1920", isDesktop = true, defaultHeightDp = 1080),
    ;

    companion object {
        val DEFAULT_AUDIT_WIDTHS: List<Width> = listOf(W360, W390, W430, W480, W1280)
        fun fromDp(dp: Int): Width? = entries.firstOrNull { it.dp == dp }
        fun isDesktopWidth(dp: Int): Boolean = dp >= DESKTOP_MIN_DP
        const val DESKTOP_MIN_DP = 1024
    }
}

enum class RunMode { SCRIPTED, MANUAL }

enum class SheetTab(val label: String) {
    STEPS("Steps"),
    CHECKS("Checks"),
    CONSOLE("Console"),
    TERMINAL("Terminal"),
}

enum class ConsoleLevel { LOG, INFO, WARN, ERROR }

/** One live browser console or runtime error line. */
data class ConsoleEntry(
    val elapsedMs: Long,
    val level: ConsoleLevel,
    val message: String,
    val source: String? = null,
    val line: Int? = null,
)

/** One terminal command or result line inside the >_ console. */
@Serializable
data class CommandLine(
    val id: Long,
    val text: String,
    val isCommand: Boolean = false,
    val ok: Boolean = true,
)

/** One saved screenshot thumbnail entry for Terminal `shots` gallery. */
data class ShotRecord(
    val name: String,
    val path: String,
    val widthDp: Int,
    val method: String = "pixelcopy",
)

/**
 * One walker/manual observation. Serializable — report embeds the
 * transcript in findings.json / report.html.
 */
@Serializable
data class TranscriptEntry(
    val elapsedMs: Long,
    val action: String,
    val target: String? = null,
    val note: String? = null,
    val ok: Boolean = true,
)

/** Safe scripted-walker script (never touches forms/logins/purchases). */
@Serializable
data class WalkStep(
    val kind: String,
    val arg: String? = null,
)

enum class Phase { LOADING, MANUAL, WALKING, CAPTURING, DONE, ERROR, CANCELLED }

/**
 * Immutable snapshot the UI renders. Flat on purpose (suppressed
 * LongParameterList — a UI state bag, not a function signature).
 */
@Suppress("LongParameterList")
data class AuditRunState(
    val url: String = "",
    val pageTitle: String? = null,
    val mode: RunMode = RunMode.SCRIPTED,
    val crawlMode: CrawlMode = CrawlMode.SINGLE,
    val crawlCurrent: Int = 0,
    val crawlTotal: Int = 1,
    val crawledPages: List<PageAuditSummary> = emptyList(),
    val brokenLinks: List<BrokenLink> = emptyList(),
    val discoveredRoutes: List<String> = emptyList(),
    val phase: Phase = Phase.LOADING,
    val auditId: String? = null,
    val widthDp: Int = 360,
    val heightDp: Int = 640,
    val activeWidths: List<Int> = Width.DEFAULT_AUDIT_WIDTHS.map { it.dp },
    val capturedWidths: Set<Int> = emptySet(),
    val desktopMode: Boolean = false,
    val landscape: Boolean = false,
    val fitToWidth: Boolean = true,
    val textZoomPercent: Int = 100,
    val transcript: List<TranscriptEntry> = emptyList(),
    val console: List<ConsoleEntry> = emptyList(),
    val subresourceErrors: List<String> = emptyList(),
    val terminal: List<CommandLine> = emptyList(),
    val commandHistory: List<String> = emptyList(),
    val terminalBusy: Boolean = false,
    val queuedCommands: Int = 0,
    val reportSyncing: Boolean = false,
    val loadProgress: Int = 0,
    val loadStage: String? = null,
    val shots: List<ShotRecord> = emptyList(),
    val error: String? = null,
    val findings: List<Finding> = emptyList(),
    val score: Int? = null,
    val scoreResult: ScoreResult? = null,
    val motionReport: MotionReport? = null,
    val deepHealth: DeepHealthReport? = null,
    val pinnedNotes: List<String> = emptyList(),
    val manualTapCount: Int = 0,
    val reportReady: Boolean = false,
    val highlightsActive: Boolean = false,
    val canGoBackInPage: Boolean = false,
)
