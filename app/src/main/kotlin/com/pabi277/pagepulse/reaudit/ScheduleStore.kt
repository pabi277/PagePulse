package com.pabi277.pagepulse.reaudit

import android.content.Context

/**
 * Which audits have a re-audit scheduled (auditId → epoch ms). Small
 * enough for SharedPreferences — the index stays the JSON source of truth.
 */
class ScheduleStore(context: Context) {

    private val prefs = context.getSharedPreferences("reaudit", Context.MODE_PRIVATE)

    fun scheduledAt(auditId: String): Long? =
        if (prefs.contains(auditId)) prefs.getLong(auditId, 0L) else null

    fun set(auditId: String, epochMs: Long) {
        prefs.edit().putLong(auditId, epochMs).apply()
    }

    fun clear(auditId: String) {
        prefs.edit().remove(auditId).apply()
    }

    /** Snapshot of all active schedules (auditId → next run epoch ms). */
    fun allScheduled(): Map<String, Long> =
        prefs.all.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }.toMap()
}
