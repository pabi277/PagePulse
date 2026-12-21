package com.pabi277.pagepulse.audit.checks

import kotlin.math.round

/**
 * Feel Score (north star): six dims 0..10, equal-weight mean ×10 → 0..100.
 *
 * Deductions per finding: ERROR −2, WARN −1, INFO −0.5 (floor 0).
 * Root-cause dedup: some rules are reported by both checkers under two
 * stable IDs (see docs/REPORT-SCHEMA.md) — [dedupeRootCauses] collapses
 * them so the same problem is never penalised twice.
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

    /**
     * Alias finding ID → canonical root-cause ID. Both checkers report these
     * underlying problems under distinct stable IDs (ChecksJs vs DeepAuditJs,
     * documented in docs/REPORT-SCHEMA.md); the report keeps both signals,
     * the score counts the root cause once.
     */
    val ROOT_CAUSE_ALIASES: Map<String, String> = mapOf(
        "img-missing-alt" to "a11y-img-alt",
        "a11y-missing-lang" to "a11y-lang",
        "seo-meta-desc" to "hygiene-meta-desc",
    )

    /**
     * Collapse duplicate signals to one representative per root cause (by
     * [ROOT_CAUSE_ALIASES], exact-ID duplicates included) so the Feel Score
     * never double-penalises the same problem. Representative = the most
     * severe finding; ties prefer the canonical ID, then the first seen.
     * First-appearance order is preserved.
     */
    fun dedupeRootCauses(findings: List<Finding>): List<Finding> {
        if (findings.size < 2) return findings
        val best = LinkedHashMap<String, Finding>(findings.size)
        for (f in findings) {
            val key = ROOT_CAUSE_ALIASES[f.id] ?: f.id
            val current = best[key]
            if (current == null || preferOver(f, current, key)) best[key] = f
        }
        return if (best.size == findings.size) findings else best.values.toList()
    }

    /** True when [candidate] should replace [current] as the group's representative. */
    private fun preferOver(candidate: Finding, current: Finding, canonicalId: String): Boolean {
        if (candidate.severity != current.severity) {
            // Severity is declared ERROR, WARN, INFO — lower ordinal = more severe.
            return candidate.severity.ordinal < current.severity.ordinal
        }
        return candidate.id == canonicalId && current.id != canonicalId
    }

    private const val BASE = 10.0
    private const val SCORE_SCALE = 10.0
    private const val TOTAL_MAX = 100
    private const val MOTION_DIM_CAP_ERROR = 4.0
    private const val MOTION_DIM_CAP_WARN = 7.0
    private const val DEDUCT_ERROR = 2.0
    private const val DEDUCT_WARN = 1.0
    private const val DEDUCT_INFO = 0.5

    fun compute(findings: List<Finding>): ScoreResult {
        val effective = dedupeRootCauses(findings)
        val dims = LinkedHashMap<String, Double>()
        for (dim in ALL_DIMS) dims[dim] = dimScore(effective, dim)
        applyMotionGate(dims, effective)

        val mean = dims.values.average()
        var total = round(mean * SCORE_SCALE).toInt()
        val motionErrors = effective.any { it.dim == DIM_MOTION && it.severity == Severity.ERROR }
        val motionWarns = effective.any { it.dim == DIM_MOTION && it.severity == Severity.WARN }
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
