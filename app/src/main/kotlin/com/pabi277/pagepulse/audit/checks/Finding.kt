package com.pabi277.pagepulse.audit.checks

import kotlinx.serialization.Serializable

enum class Severity { ERROR, WARN, INFO }

/**
 * One auditable problem. [id] is STABLE across runs of the same page —
 * Fix-Diff (phase 5) matches findings by id, so never derive ids from
 * timestamps or positions.
 */
@Serializable
data class Finding(
    val id: String,
    val dim: String,
    val severity: Severity,
    val message: String,
    val widthDp: Int? = null,
)

/** Score breakdown: dim name → 0..10, plus the gated 0..100 total. */
@Serializable
data class ScoreResult(
    val dims: Map<String, Double>,
    val total: Int,
    val motionGated: Boolean,
)
