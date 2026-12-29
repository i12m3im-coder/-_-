package com.dualwork.app.freezer

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.dualwork.app.bridge.CrossProfileActions
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.widget.WorkProfileWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Translucent shortcut trampoline:
 * Unfreezes (unhides & unsuspends) the target Work app, launches it, and optionally queues it
 * to be re-frozen automatically when the screen turns off.
 */
class UnfreezeLaunchActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra(CrossProfileActions.EXTRA_PACKAGE_NAME)
        if (pkg.isNullOrBlank()) {
            finish()
            return
        }
        val prefs = DualWorkPrefs(this)
        val autoRefreeze = intent.getBooleanExtra(
            CrossProfileActions.EXTRA_AUTO_REFREEZE,
            prefs.autoRefreezeScreenOff.value || pkg in prefs.autoRefreezePackages.value
        )

        if (!ProfileManager.isWorkProfileOwner(this)) {
            val forward = Intent(CrossProfileActions.ACTION_UNFREEZE_AND_LAUNCH).apply {
                putExtra(CrossProfileActions.EXTRA_PACKAGE_NAME, pkg)
                putExtra(CrossProfileActions.EXTRA_AUTO_REFREEZE, autoRefreeze)
            }
            CrossProfileActions.forwardToOppositeProfile(this, forward)
            finish()
            return
        }

        lifecycleScope.launch {
            AppFreezer.unfreezeApp(this@UnfreezeLaunchActivity, pkg)

            if (autoRefreeze) {
                prefs.addPendingRefreezePackage(pkg)
                ScreenOffMonitorService.startIfNeeded(this@UnfreezeLaunchActivity)
            }

            // Retry briefly in case PackageManager takes a moment to re-publish launch intent.
            var launched = false
            repeat(6) {
                val launch = packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    launched = runCatching {
                        startActivity(launch)
                        true
                    }.getOrDefault(false)
                    if (launched) return@repeat
                }
                delay(120)
            }

            if (!launched) {
                Toast.makeText(
                    this@UnfreezeLaunchActivity,
                    "Đã mở băng nhưng không tìm thấy màn hình khởi chạy cho $pkg",
                    Toast.LENGTH_LONG
                ).show()
            }
            WorkProfileWidgetProvider.refreshAll(this@UnfreezeLaunchActivity)
            finish()
        }
    }
}
