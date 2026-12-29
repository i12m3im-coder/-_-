package com.dualwork.app.scheduler

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.dualwork.app.core.NotificationHelper
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.freezer.WorkProfileToggleHelper
import com.dualwork.app.widget.WorkProfileWidgetProvider

class AutoPauseWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    override fun doWork(): Result {
        val prefs = DualWorkPrefs(applicationContext)
        val isScheduleDaily = inputData.getBoolean(KEY_IS_DAILY, false)

        if (!prefs.isWorkPaused.value) {
            if (ProfileManager.isWorkProfileOwner(applicationContext)) {
                val msg = WorkProfileToggleHelper.setWorkPaused(applicationContext, true)
                NotificationHelper.showScheduleNotification(
                    applicationContext,
                    "Hồ sơ công việc đã tự tạm dừng",
                    msg
                )
            } else {
                NotificationHelper.showScheduleNotification(
                    applicationContext,
                    "Đã đến giờ tạm dừng Hồ sơ công việc",
                    "Chạm để mở DualWork hoặc nhấn ô Hồ sơ CV trên thanh trạng thái."
                )
            }
            WorkProfileWidgetProvider.refreshAll(applicationContext)
        }

        if (isScheduleDaily && prefs.dailySchedule.value.enabled) {
            AutoPauseScheduler.scheduleDailyPause(applicationContext, prefs.dailySchedule.value)
        }
        return Result.success()
    }

    companion object {
        const val KEY_IS_DAILY = "is_daily"
    }
}
