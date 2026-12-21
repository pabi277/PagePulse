package com.pabi277.pagepulse.reaudit

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Re-audit result notifications. Silent no-op when the user denied
 * POST_NOTIFICATIONS (the schedule itself still runs).
 */
object NotificationHelper {

    private const val CHANNEL_ID = "reaudit"
    private const val POST_NOTIFICATIONS_SDK = 33
    private const val CHANNEL_SDK = 26
    private const val CHANNEL_NAME = "Scheduled re-audits"

    fun notifyScore(context: Context, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= POST_NOTIFICATIONS_SDK &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= CHANNEL_SDK) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            manager.createNotificationChannel(channel)
        }
        val notification = androidx.core.app.NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()
        manager.notify(id, notification)
    }
}
