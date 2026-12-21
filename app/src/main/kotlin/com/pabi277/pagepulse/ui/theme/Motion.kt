package com.pabi277.pagepulse.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing

/**
 * Motion personality — DECIDE-ONCE: **calm-but-alive** (owner digest,
 * 2026-12-20). Calm = short, eased fades (never bouncy, never
 * distracting); alive = gentle list placement springs and small hover/press
 * feedback. Durations are the single source of truth for the app AND the
 * report's CSS.
 */
object Motion {
    /** Screen crossfade (Home ⇄ AuditRun). */
    const val SCREEN_FADE_MS = 200

    /** Soft reveals (report actions, small state changes). */
    const val SOFT_FADE_MS = 180

    /** Hover/press feedback in report.html (specific properties only). */
    const val PRESS_MS = 150

    val CalmEase = FastOutSlowInEasing
}
