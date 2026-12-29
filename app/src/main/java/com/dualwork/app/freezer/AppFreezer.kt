package com.dualwork.app.freezer

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.dualwork.app.R
import com.dualwork.app.bridge.CrossProfileActions
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.data.FreezeMode

object AppFreezer {

    fun isAppHidden(context: Context, packageName: String): Boolean {
        if (!ProfileManager.isWorkProfileOwner(context)) return false
        return runCatching {
            ProfileManager.dpm(context).isApplicationHidden(ProfileManager.adminComponent(context), packageName)
        }.getOrDefault(false)
    }

    fun isAppSuspended(context: Context, packageName: String): Boolean {
        if (!ProfileManager.isWorkProfileOwner(context)) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                ProfileManager.dpm(context)
                    .isPackageSuspended(ProfileManager.adminComponent(context), packageName)
            }.getOrDefault(false)
        } else {
            false
        }
    }

    fun freezeApp(
        context: Context,
        packageName: String,
        mode: FreezeMode = DualWorkPrefs(context).freezeMode.value
    ): Boolean {
        if (packageName == context.packageName) return false
        if (!ProfileManager.isWorkProfileOwner(context)) {
            return sendBridgeCommand(context, CrossProfileActions.ACTION_FREEZE_APP, packageName)
        }
        val dpm = ProfileManager.dpm(context)
        val admin = ProfileManager.adminComponent(context)
        val ok = when (mode) {
            FreezeMode.HIDE -> runCatching {
                dpm.setApplicationHidden(admin, packageName, true)
            }.getOrDefault(false)
            FreezeMode.SUSPEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    val unsuspended = runCatching {
                        dpm.setPackagesSuspended(admin, arrayOf(packageName), true)
                    }.getOrNull()
                    unsuspended != null && packageName !in unsuspended
                } else {
                    runCatching { dpm.setApplicationHidden(admin, packageName, true) }.getOrDefault(false)
                }
            }
        }
        if (ok) {
            val prefs = DualWorkPrefs(context)
            prefs.updateKnownFrozenPackages(prefs.knownFrozenPackages.value + packageName)
        }
        return ok
    }

    fun unfreezeApp(context: Context, packageName: String): Boolean {
        if (!ProfileManager.isWorkProfileOwner(context)) {
            return sendBridgeCommand(context, CrossProfileActions.ACTION_UNFREEZE_APP, packageName)
        }
        val dpm = ProfileManager.dpm(context)
        val admin = ProfileManager.adminComponent(context)
        val unhideOk = runCatching { dpm.setApplicationHidden(admin, packageName, false) }.getOrDefault(false)
        val unsuspendOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val failed = runCatching {
                dpm.setPackagesSuspended(admin, arrayOf(packageName), false)
            }.getOrNull()
            failed != null && packageName !in failed
        } else {
            true
        }
        val prefs = DualWorkPrefs(context)
        prefs.updateKnownFrozenPackages(prefs.knownFrozenPackages.value - packageName)
        return unhideOk || unsuspendOk
    }

    fun batchFreeze(
        context: Context,
        packages: Collection<String>,
        mode: FreezeMode = DualWorkPrefs(context).freezeMode.value
    ): Int {
        if (!ProfileManager.isWorkProfileOwner(context)) return 0
        var count = 0
        packages.filter { it != context.packageName }.forEach { pkg ->
            if (freezeApp(context, pkg, mode)) count++
        }
        return count
    }

    fun batchUnfreeze(context: Context, packages: Collection<String>): Int {
        if (!ProfileManager.isWorkProfileOwner(context)) return 0
        var count = 0
        packages.forEach { pkg ->
            if (unfreezeApp(context, pkg)) count++
        }
        return count
    }

    fun getAllUserWorkPackages(context: Context): List<String> {
        val pm = context.packageManager
        val flags = PackageManager.MATCH_UNINSTALLED_PACKAGES
        val apps = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(flags)
            }
        }.getOrDefault(emptyList())

        return apps.asSequence()
            .filter { it.packageName != context.packageName }
            .filter { (it.flags and ApplicationInfo.FLAG_INSTALLED) != 0 }
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .map { it.packageName }
            .toList()
    }

    fun pinUnfreezeShortcut(
        context: Context,
        packageName: String,
        label: String,
        autoRefreeze: Boolean
    ): Boolean {
        if (!ProfileManager.isWorkProfileOwner(context)) {
            val intent = Intent(CrossProfileActions.ACTION_PIN_UNFREEZE_SHORTCUT).apply {
                putExtra(CrossProfileActions.EXTRA_PACKAGE_NAME, packageName)
                putExtra(CrossProfileActions.EXTRA_APP_LABEL, label)
                putExtra(CrossProfileActions.EXTRA_AUTO_REFREEZE, autoRefreeze)
            }
            return CrossProfileActions.forwardToOppositeProfile(context, intent, chooserTitle = "Ghim shortcut tự rã đông")
        }

        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return false
        }

        val icon = runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            IconCompat.createWithBitmap(drawableToBitmap(drawable))
        }.getOrElse {
            IconCompat.createWithResource(context, R.drawable.ic_work_badge)
        }

        val launchIntent = Intent(context, UnfreezeLaunchActivity::class.java).apply {
            action = CrossProfileActions.ACTION_UNFREEZE_AND_LAUNCH
            putExtra(CrossProfileActions.EXTRA_PACKAGE_NAME, packageName)
            putExtra(CrossProfileActions.EXTRA_AUTO_REFREEZE, autoRefreeze)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }

        val shortcut = ShortcutInfoCompat.Builder(context, "unfreeze_$packageName")
            .setShortLabel("⚡ $label")
            .setLongLabel("Mở & tự rã đông: $label")
            .setIcon(icon)
            .setIntent(launchIntent)
            .build()

        if (autoRefreeze) {
            DualWorkPrefs(context).addAutoRefreezePackage(packageName)
        }

        return ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }

    private fun sendBridgeCommand(context: Context, action: String, packageName: String): Boolean {
        val intent = Intent(action).apply {
            putExtra(CrossProfileActions.EXTRA_PACKAGE_NAME, packageName)
        }
        return CrossProfileActions.forwardToOppositeProfile(context, intent)
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bitmap
    }
}
