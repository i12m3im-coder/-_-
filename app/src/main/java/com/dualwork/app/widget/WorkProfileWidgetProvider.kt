package com.dualwork.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.Toast
import com.dualwork.app.MainActivity
import com.dualwork.app.R
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.freezer.WorkProfileToggleHelper

class WorkProfileWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id ->
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_WIDGET_TOGGLE_PAUSE -> {
                val prefs = DualWorkPrefs(context)
                val targetPause = !prefs.isWorkPaused.value
                val msg = WorkProfileToggleHelper.setWorkPaused(context, targetPause)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                refreshAll(context)
            }
            ACTION_WIDGET_REFRESH -> refreshAll(context)
        }
    }

    companion object {
        const val ACTION_WIDGET_TOGGLE_PAUSE = "com.dualwork.app.action.WIDGET_TOGGLE_PAUSE"
        const val ACTION_WIDGET_REFRESH = "com.dualwork.app.action.WIDGET_REFRESH"

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, WorkProfileWidgetProvider::class.java)
            )
            ids.forEach { id -> updateWidget(context, manager, id) }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val prefs = DualWorkPrefs(context)
            val hasWork = ProfileManager.isWorkProfileOwner(context) ||
                ProfileManager.findOtherProfileHandle(context) != null
            val paused = if (ProfileManager.isWorkProfileOwner(context)) {
                prefs.isWorkPaused.value
            } else {
                ProfileManager.isManagedProfileQuiet(context) || prefs.isWorkPaused.value
            }

            val views = RemoteViews(context.packageName, R.layout.widget_work_profile)
            views.setTextViewText(R.id.widget_title, "Hồ sơ ${prefs.profileName.value}")

            val frozenCount = prefs.knownFrozenPackages.value.size
            val statusText = when {
                !hasWork -> "Chưa tạo hồ sơ"
                paused -> "Đang tạm dừng"
                frozenCount > 0 -> "Đang bật • $frozenCount app đóng băng"
                else -> "Đang hoạt động"
            }
            views.setTextViewText(R.id.widget_subtitle, statusText)
            views.setTextViewText(
                R.id.widget_toggle_button,
                when {
                    !hasWork -> "Mở"
                    paused -> "Bật lại"
                    else -> "Tạm dừng"
                }
            )
            views.setInt(
                R.id.widget_toggle_button,
                "setBackgroundResource",
                if (paused || !hasWork) R.drawable.widget_btn_paused else R.drawable.widget_btn_active
            )
            views.setInt(
                R.id.widget_icon,
                "setBackgroundResource",
                if (paused || !hasWork) R.drawable.widget_btn_paused else R.drawable.widget_btn_active
            )

            val openIntent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val openPending = PendingIntent.getActivity(
                context,
                1001,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_open_area, openPending)
            views.setOnClickPendingIntent(R.id.widget_icon, openPending)

            val togglePending = if (hasWork) {
                val toggleIntent = Intent(context, WorkProfileWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_TOGGLE_PAUSE
                }
                PendingIntent.getBroadcast(
                    context,
                    1002,
                    toggleIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                openPending
            }
            views.setOnClickPendingIntent(R.id.widget_toggle_button, togglePending)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
