package com.dualwork.app.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.os.UserHandle
import android.widget.Toast
import com.dualwork.app.MainActivity
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.widget.WorkProfileWidgetProvider

class DualWorkAdminReceiver : DeviceAdminReceiver() {

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        super.onProfileProvisioningComplete(context, intent)
        PolicyConfigurator.applyInitialSetup(context)

        val launch = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_JUST_PROVISIONED, true)
        }
        runCatching { context.startActivity(launch) }
        WorkProfileWidgetProvider.refreshAll(context)
    }

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        if (ProfileManager.isWorkProfileOwner(context)) {
            PolicyConfigurator.ensureCrossProfileFilters(context)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_MANAGED_PROFILE_ADDED -> {
                Toast.makeText(
                    context,
                    "Đã tạo Hồ sơ công việc \"Công việc\" thành công!",
                    Toast.LENGTH_LONG
                ).show()
                WorkProfileWidgetProvider.refreshAll(context)
            }
            ACTION_MANAGED_PROFILE_REMOVED -> {
                DualWorkPrefs(context).setWorkPaused(false)
                WorkProfileWidgetProvider.refreshAll(context)
            }
            ACTION_MANAGED_PROFILE_AVAILABLE -> {
                DualWorkPrefs(context).setWorkPaused(false)
                WorkProfileWidgetProvider.refreshAll(context)
            }
            ACTION_MANAGED_PROFILE_UNAVAILABLE -> {
                DualWorkPrefs(context).setWorkPaused(true)
                WorkProfileWidgetProvider.refreshAll(context)
            }
        }
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Tắt quyền quản trị sẽ vô hiệu hóa việc quản lý Hồ sơ công việc DualWork."
    }

    companion object {
        const val EXTRA_JUST_PROVISIONED = "extra_just_provisioned"
        const val ACTION_MANAGED_PROFILE_ADDED = "android.intent.action.MANAGED_PROFILE_ADDED"
        const val ACTION_MANAGED_PROFILE_REMOVED = "android.intent.action.MANAGED_PROFILE_REMOVED"
        const val ACTION_MANAGED_PROFILE_AVAILABLE = "android.intent.action.MANAGED_PROFILE_AVAILABLE"
        const val ACTION_MANAGED_PROFILE_UNAVAILABLE = "android.intent.action.MANAGED_PROFILE_UNAVAILABLE"
    }
}
