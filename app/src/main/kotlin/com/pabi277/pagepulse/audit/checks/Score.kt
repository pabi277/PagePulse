package com.pabi277.pagepulse.audit.checks

import kotlin.math.round

/**
 * Feel Score (north star): six dims 0..10, equal-weight mean ×10 → 0..100.
 *
 * Deductions per finding: ERROR −2, WARN −1, INFO −0.5 (floor 0).
 * MOTION GATE (motion-alive doctrine): unresolved motion problems cap the
 * score — a banned `transition: all` or missing reduced-motion fallback
 * cannot be bought off with good spacing. v1 calibration (agent, tunable
 * on owner feedback; recorded in the phase record):
 *   - motion ERROR present   → total capped at 70, motion dim ≤ 4
 *   - motion WARN present    → total capped at 85, motion dim ≤ 7
 */
object Score {

    const val DIM_SPACING = "spacing"
    const val DIM_COLOUR = "colour"
    const val DIM_TYPOGRAPHY = "typography"
    const val DIM_CONSISTENCY = "consistency"
    const val DIM_STATE = "state"
    const val DIM_MOTION = "motion"

    val ALL_DIMS = listOf(
        DIM_SPACING, DIM_COLOUR, DIM_TYPOGRAPHY, DIM_CONSISTENCY, DIM_STATE, DIM_MOTION,
    )

    const val TOTAL_CAP_MOTION_ERROR = 70
    const val TOTAL_CAP_MOTION_WARN = 85

    private const val BASE = 10.0
    private const val SCORE_SCALE = 10.0
    private const val TOTAL_MAX = 100
    private const val MOTION_DIM_CAP_ERROR = 4.0
    private const val MOTION_DIM_CAP_WARN = 7.0
    private const val DEDUCT_ERROR = 2.0
    private const val DEDUCT_WARN = 1.0
    private const val DEDUCT_INFO = 0.5

    fun compute(findings: List<Finding>): ScoreResult {
        val dims = LinkedHashMap<String, Double>()
        for (dim in ALL_DIMS) dims[dim] = dimScore(findings, dim)
        applyMotionGate(dims, findings)

        val mean = dims.values.average()
        var total = round(mean * SCORE_SCALE).toInt()
        val motionErrors = findings.any { it.dim == DIM_MOTION && it.severity == Severity.ERROR }
        val motionWarns = findings.any { it.dim == DIM_MOTION && it.severity == Severity.WARN }
        if (motionErrors) total = minOf(total, TOTAL_CAP_MOTION_ERROR)
        if (motionWarns && !motionErrors) total = minOf(total, TOTAL_CAP_MOTION_WARN)

        return ScoreResult(
            dims = dims,
            total = total.coerceIn(0, TOTAL_MAX),
            motionGated = motionErrors || motionWarns,
        )
    }

    private fun dimScore(findings: List<Finding>, dim: String): Double {
        var v = BASE
        for (f in findings) {
            if (f.dim != dim) continue
            v -= when (f.severity) {
                Severity.ERROR -> DEDUCT_ERROR
                Severity.WARN -> DEDUCT_WARN
                Severity.INFO -> DEDUCT_INFO
            }
            if (v < 0.0) v = 0.0
        }
        return v
    }

    private fun applyMotionGate(dims: MutableMap<String, Double>, findings: List<Finding>) {
        val motionErrors = findings.any { it.dim == DIM_MOTION && it.severity == Severity.ERROR }
        val motionWarns = findings.any { it.dim == DIM_MOTION && it.severity == Severity.WARN }
        if (motionErrors) dims[DIM_MOTION] = minOf(dims.getValue(DIM_MOTION), MOTION_DIM_CAP_ERROR)
        if (motionWarns && !motionErrors) dims[DIM_MOTION] = minOf(dims.getValue(DIM_MOTION), MOTION_DIM_CAP_WARN)
    }
}
