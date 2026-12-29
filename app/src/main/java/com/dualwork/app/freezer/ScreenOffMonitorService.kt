package com.dualwork.app.freezer

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.dualwork.app.core.NotificationHelper
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.widget.WorkProfileWidgetProvider

/**
 * Listens dynamically to ACTION_SCREEN_OFF (cannot be registered in manifest) to:
 * 1) Re-freeze apps opened via auto-unfreeze shortcuts when autoRefreezeScreenOff is active.
 * 2) Pause Work Profile automatically on screen off when enabled by user.
 */
class ScreenOffMonitorService : Service() {

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_SCREEN_OFF) return
            if (!ProfileManager.isWorkProfileOwner(context)) {
                stopSelf()
                return
            }
            val prefs = DualWorkPrefs(context)
            val pending = prefs.getPendingRefreezeQueue()
            if (pending.isNotEmpty()) {
                AppFreezer.batchFreeze(context, pending, prefs.freezeMode.value)
                prefs.clearPendingRefreezeQueue()
                WorkProfileWidgetProvider.refreshAll(context)
            }
            if (prefs.autoPauseOnScreenOff.value && !prefs.isWorkPaused.value) {
                WorkProfileToggleHelper.setWorkPaused(context, true)
                WorkProfileWidgetProvider.refreshAll(context)
            }
            // Stop automatically once nothing remains to monitor.
            if (!prefs.autoPauseOnScreenOff.value && prefs.getPendingRefreezeQueue().isEmpty()) {
                stopSelf()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = DualWorkPrefs(this)
        val pendingCount = prefs.getPendingRefreezeQueue().size
        val notification = NotificationHelper.buildMonitorNotification(this, pendingCount)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NotificationHelper.NOTIF_MONITOR_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NotificationHelper.NOTIF_MONITOR_ID, notification)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenOffReceiver) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun startIfNeeded(context: Context) {
            if (!ProfileManager.isWorkProfileOwner(context)) return
            val prefs = DualWorkPrefs(context)
            val needService = prefs.autoPauseOnScreenOff.value || prefs.getPendingRefreezeQueue().isNotEmpty()
            if (!needService) {
                stop(context)
                return
            }
            val intent = Intent(context, ScreenOffMonitorService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, ScreenOffMonitorService::class.java))
            }
        }
    }
}
