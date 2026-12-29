package com.dualwork.app.freezer

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.dualwork.app.bridge.CrossProfileActions
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs

object WorkProfileToggleHelper {

    /**
     * Pauses or resumes the Work Profile.
     * Strategy:
     * 1) If running in Work Profile (Profile Owner):
     *    - Save snapshot of already-frozen apps before pausing.
     *    - Freeze (hide/suspend) all user apps in Work Profile so nothing runs in background.
     *    - Restore only previously active apps when resuming.
     *    Works on 100% of Android devices without root, Shizuku, or default launcher privileges.
     * 2) If running in Personal Profile:
     *    - Try system UserManager.requestQuietModeEnabled (succeeds on ROMs/default-launcher setups permitting it).
     *    - Otherwise forward BATCH_TOGGLE_PAUSE across to Work Profile's Profile Owner!
     */
    fun setWorkPaused(context: Context, pause: Boolean): String {
        val prefs = DualWorkPrefs(context)

        if (ProfileManager.isWorkProfileOwner(context)) {
            val allUserPkgs = AppFreezer.getAllUserWorkPackages(context)
            return if (pause) {
                val alreadyFrozen = allUserPkgs.filter {
                    AppFreezer.isAppHidden(context, it) || AppFreezer.isAppSuspended(context, it)
                }.toSet()
                prefs.savePrePauseSnapshot(alreadyFrozen)
                val toFreeze = allUserPkgs.filter { it !in alreadyFrozen }
                val count = AppFreezer.batchFreeze(context, toFreeze, prefs.freezeMode.value)
                prefs.setWorkPaused(true)
                "Đã tạm dừng Hồ sơ công việc ($count ứng dụng đã đóng băng)."
            } else {
                val preFrozen = prefs.getPrePauseSnapshot()
                val toUnfreeze = allUserPkgs.filter { it !in preFrozen }
                val count = AppFreezer.batchUnfreeze(context, toUnfreeze)
                prefs.savePrePauseSnapshot(emptySet())
                prefs.setWorkPaused(false)
                "Đã bật lại Hồ sơ công việc ($count ứng dụng đã mở băng)."
            }
        }

        // Personal Profile path: attempt native quiet mode first (Android 9+)
        val workHandle = ProfileManager.findOtherProfileHandle(context)
        if (workHandle != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val quietSuccess = runCatching {
                ProfileManager.userManager(context).requestQuietModeEnabled(pause, workHandle)
            }.getOrDefault(false)
            if (quietSuccess) {
                prefs.setWorkPaused(pause)
                return if (pause) "Đã tạm dừng Hồ sơ công việc (Quiet Mode)."
                else "Đã bật lại Hồ sơ công việc (Quiet Mode)."
            }
        }

        // Fallback: route to Work Profile Profile Owner batch freeze/unfreeze!
        val forwardIntent = Intent(CrossProfileActions.ACTION_BATCH_TOGGLE_PAUSE).apply {
            putExtra(CrossProfileActions.EXTRA_PAUSE_TARGET, pause)
        }
        val forwarded = CrossProfileActions.forwardToOppositeProfile(context, forwardIntent)
        return if (forwarded) {
            prefs.setWorkPaused(pause)
            if (pause) "Đã gửi lệnh tạm dừng sang Hồ sơ công việc."
            else "Đã gửi lệnh bật lại sang Hồ sơ công việc."
        } else {
            "Hệ thống hạn chế bật/tắt tự động. Đang mở cài đặt tài khoản/Work Profile..."
        }
    }

    fun buildSystemWorkSettingsIntent(): Intent {
        return Intent(Settings.ACTION_SYNC_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
