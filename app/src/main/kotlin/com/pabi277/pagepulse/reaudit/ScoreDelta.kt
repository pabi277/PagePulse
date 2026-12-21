package com.pabi277.pagepulse.reaudit

/**
 * Notification copy for a scheduled re-audit (north-star line:
 * "Feel score improved 62 → 78"). Pure — unit-tested.
 */
object ScoreDelta {

    fun message(previous: Int?, current: Int, url: String): String {
        val host = url.substringAfter("://").substringBefore("/").ifBlank { url }
        if (previous == null) return "Feel Score $current for $host"
        val delta = current - previous
        return when {
            delta > 0 -> "Feel score improved $previous → $current (+$delta) for $host"
            delta < 0 -> "Feel score dropped $previous → $current ($delta) for $host"
            else -> "Feel score unchanged at $current for $host"
        }
    }
}
