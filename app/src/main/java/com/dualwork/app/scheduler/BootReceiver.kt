package com.dualwork.app.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.freezer.ScreenOffMonitorService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = DualWorkPrefs(context)
        if (prefs.dailySchedule.value.enabled) {
            AutoPauseScheduler.scheduleDailyPause(context, prefs.dailySchedule.value)
        }
        if (prefs.autoPausePreset.value.minutes > 0L) {
            AutoPauseScheduler.scheduleTimerPause(context, prefs.autoPausePreset.value)
        }
        ScreenOffMonitorService.startIfNeeded(context)
    }
}
