package com.pabi277.pagepulse.ui.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pabi277.pagepulse.data.AuditRecord
import com.pabi277.pagepulse.reaudit.ReauditScheduler

/**
 * Schedule-re-audit surfaces: the permission rationale (justifies
 * POST_NOTIFICATIONS in-UI) and the API-33 grant check.
 */
private const val POST_NOTIFICATIONS_SDK = 33

/** API 33+ needs the runtime grant before a notification can show. */
internal fun notificationsDenied(context: android.content.Context): Boolean =
    Build.VERSION.SDK_INT >= POST_NOTIFICATIONS_SDK &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

@Composable
internal fun ScheduleDialog(
    host: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule re-audit?") },
        text = {
            Text(
                "PagePulse will re-audit $host in 24 hours — same safe checks, " +
                    "entirely on your phone — and tell you whether the score " +
                    "improved. We ask for notification permission only so the " +
                    "result can reach you.",
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Schedule") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}

/** auditId → scheduled?, recomputed when [version] bumps (schedule/cancel). */
@Composable
internal fun rememberScheduledIds(
    records: List<AuditRecord>,
    version: Int,
): Map<String, Boolean> {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember(records, version) {
        records.associate { it.id to ReauditScheduler.isScheduled(context, it.id) }
    }
}
