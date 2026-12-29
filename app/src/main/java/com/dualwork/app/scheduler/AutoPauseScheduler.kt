package com.dualwork.app.scheduler

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.dualwork.app.data.AutoPausePreset
import com.dualwork.app.data.DailyPauseSchedule
import java.util.Calendar
import java.util.concurrent.TimeUnit

object AutoPauseScheduler {
    private const val WORK_TIMER = "dualwork_auto_pause_timer"
    private const val WORK_DAILY = "dualwork_daily_pause"

    fun scheduleTimerPause(context: Context, preset: AutoPausePreset) {
        val wm = WorkManager.getInstance(context)
        if (preset.minutes <= 0L) {
            wm.cancelUniqueWork(WORK_TIMER)
            return
        }
        val req = OneTimeWorkRequestBuilder<AutoPauseWorker>()
            .setInitialDelay(preset.minutes, TimeUnit.MINUTES)
            .setInputData(Data.Builder().putBoolean(AutoPauseWorker.KEY_IS_DAILY, false).build())
            .build()
        wm.enqueueUniqueWork(WORK_TIMER, ExistingWorkPolicy.REPLACE, req)
    }

    fun scheduleDailyPause(context: Context, schedule: DailyPauseSchedule) {
        val wm = WorkManager.getInstance(context)
        if (!schedule.enabled) {
            wm.cancelUniqueWork(WORK_DAILY)
            return
        }
        val delayMs = computeNextDelayMillis(schedule.pauseHour, schedule.pauseMinute)
        val req = OneTimeWorkRequestBuilder<AutoPauseWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putBoolean(AutoPauseWorker.KEY_IS_DAILY, true).build())
            .build()
        wm.enqueueUniqueWork(WORK_DAILY, ExistingWorkPolicy.REPLACE, req)
    }

    internal fun computeNextDelayMillis(hour: Int, minute: Int, nowMillis: Long = System.currentTimeMillis()): Long {
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }
}
