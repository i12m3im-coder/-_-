package com.dualwork.app.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.freezer.WorkProfileToggleHelper
import com.dualwork.app.widget.WorkProfileWidgetProvider

class WorkProfileTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val prefs = DualWorkPrefs(this)
        val hasWork = ProfileManager.isWorkProfileOwner(this) ||
            ProfileManager.findOtherProfileHandle(this) != null

        if (!hasWork) {
            openSettingsSafely(WorkProfileToggleHelper.buildSystemWorkSettingsIntent())
            return
        }

        val currentPaused = if (ProfileManager.isWorkProfileOwner(this)) {
            prefs.isWorkPaused.value
        } else {
            ProfileManager.isManagedProfileQuiet(this) || prefs.isWorkPaused.value
        }
        val targetPause = !currentPaused
        val message = WorkProfileToggleHelper.setWorkPaused(this, targetPause)

        if (message.contains("hạn chế", ignoreCase = true)) {
            openSettingsSafely(WorkProfileToggleHelper.buildSystemWorkSettingsIntent())
        } else {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
        refreshTile()
        WorkProfileWidgetProvider.refreshAll(this)
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val prefs = DualWorkPrefs(this)
        val hasWork = ProfileManager.isWorkProfileOwner(this) ||
            ProfileManager.findOtherProfileHandle(this) != null

        if (!hasWork) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.label = "Hồ sơ CV"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Chưa thiết lập"
            }
        } else {
            val paused = if (ProfileManager.isWorkProfileOwner(this)) {
                prefs.isWorkPaused.value
            } else {
                ProfileManager.isManagedProfileQuiet(this) || prefs.isWorkPaused.value
            }
            tile.state = if (paused) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            tile.label = prefs.profileName.value.ifBlank { "Hồ sơ CV" }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (paused) "Đang tạm dừng" else "Đang hoạt động"
            }
        }
        tile.updateTile()
    }

    private fun openSettingsSafely(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                9101,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
