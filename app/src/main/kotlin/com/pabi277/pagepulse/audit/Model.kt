package com.pabi277.pagepulse.audit

import com.pabi277.pagepulse.audit.checks.Finding
import kotlinx.serialization.Serializable

/** Audit viewport widths in dp (starter scope: 360/390/430/1280). */
// The dp values ARE the domain data, not arithmetic (detekt MagicNumber).
@Suppress("MagicNumber")
enum class Width(val dp: Int, val label: String) {
    W360(360, "360"),
    W390(390, "390"),
    W430(430, "430"),
    W1280(1280, "1280"),
}

enum class RunMode { SCRIPTED, MANUAL }

/**
 * One walker/manual observation. Serializable — phase 5 embeds the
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
    val mode: RunMode = RunMode.SCRIPTED,
    val phase: Phase = Phase.LOADING,
    val auditId: String? = null,
    val widthDp: Int = 360,
    val heightDp: Int = 640,
    val transcript: List<TranscriptEntry> = emptyList(),
    val error: String? = null,
    val findings: List<Finding> = emptyList(),
    val score: Int? = null,
    val reportReady: Boolean = false,
)
