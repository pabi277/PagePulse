package com.pabi277.pagepulse.reaudit

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.pabi277.pagepulse.data.AuditRecord
import java.util.concurrent.TimeUnit

/**
 * Schedules (or cancels) a one-shot re-audit of a past audit's URL —
 * 24 h out, network required. Unique work per audit id.
 */
object ReauditScheduler {

    const val DELAY_HOURS = 24L

    fun schedule(
        context: Context,
        record: AuditRecord,
        delayHours: Long = DELAY_HOURS,
    ): Boolean {
        val hours = delayHours.coerceAtLeast(1L)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<ReauditWorker>()
            .setInitialDelay(hours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInputData(
                workDataOf(
                    ReauditWorker.KEY_URL to record.url,
                    ReauditWorker.KEY_AUDIT_ID to record.id,
                    ReauditWorker.KEY_PREVIOUS_SCORE to (record.feelScore ?: -1),
                ),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueName(record.id),
            ExistingWorkPolicy.REPLACE,
            request,
        )
        ScheduleStore(context).set(
            record.id,
            System.currentTimeMillis() + hours * MILLIS_PER_HOUR,
        )
        return true
    }

    fun cancel(context: Context, auditId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(uniqueName(auditId))
        ScheduleStore(context).clear(auditId)
    }

    fun isScheduled(context: Context, auditId: String): Boolean =
        ScheduleStore(context).scheduledAt(auditId) != null

    private fun uniqueName(auditId: String): String = "reaudit-$auditId"

    private const val MILLIS_PER_HOUR = 3_600_000L
}
