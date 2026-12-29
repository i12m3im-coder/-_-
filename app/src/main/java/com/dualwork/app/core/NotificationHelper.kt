package com.dualwork.app.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.dualwork.app.MainActivity
import com.dualwork.app.R

object NotificationHelper {
    const val CHANNEL_SHUTTLE = "dualwork_shuttle"
    const val CHANNEL_MONITOR = "dualwork_monitor"
    const val CHANNEL_SCHEDULE = "dualwork_schedule"
    const val NOTIF_MONITOR_ID = 4101
    private const val NOTIF_SHUTTLE_BASE = 4200
    private const val NOTIF_SCHEDULE_ID = 4301

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val shuttleChannel = NotificationChannel(
            CHANNEL_SHUTTLE,
            context.getString(R.string.channel_shuttle_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_shuttle_desc)
        }
        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR,
            context.getString(R.string.channel_monitor_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_monitor_desc)
            setShowBadge(false)
        }
        val scheduleChannel = NotificationChannel(
            CHANNEL_SCHEDULE,
            context.getString(R.string.channel_schedule_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_schedule_desc)
        }
        manager.createNotificationChannels(listOf(shuttleChannel, monitorChannel, scheduleChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }

    fun showShuttleNotification(
        context: Context,
        title: String,
        body: String,
        openUri: Uri? = null,
        mimeType: String? = null
    ) {
        if (!hasNotificationPermission(context)) return
        val intent = if (openUri != null && !mimeType.isNullOrBlank()) {
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(openUri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        }
        val pending = PendingIntent.getActivity(
            context,
            (System.currentTimeMillis() and 0x7FFF).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_SHUTTLE)
            .setSmallIcon(R.drawable.ic_shuttle)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context)
            .notify(NOTIF_SHUTTLE_BASE + ((System.currentTimeMillis() % 100).toInt()), notification)
    }

    fun showScheduleNotification(context: Context, title: String, body: String) {
        if (!hasNotificationPermission(context)) return
        val intent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context,
            NOTIF_SCHEDULE_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_SCHEDULE)
            .setSmallIcon(R.drawable.ic_work_badge)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_SCHEDULE_ID, notification)
    }

    fun buildMonitorNotification(context: Context, pendingCount: Int) =
        NotificationCompat.Builder(context, CHANNEL_MONITOR)
            .setSmallIcon(R.drawable.ic_work_badge)
            .setContentTitle("DualWork đang theo dõi màn hình")
            .setContentText(
                if (pendingCount > 0) {
                    "Sẽ tự đóng băng $pendingCount ứng dụng khi tắt màn hình"
                } else {
                    "Sẵn sàng tự tạm dừng Hồ sơ công việc khi tắt màn hình"
                }
            )
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
}
