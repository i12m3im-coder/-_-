package com.dualwork.app.bridge

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

object CrossProfileActions {
    const val ACTION_CLONE_APP = "com.dualwork.app.action.CLONE_APP"
    const val ACTION_INSTALL_APK_IN_WORK = "com.dualwork.app.action.INSTALL_APK_IN_WORK"
    const val ACTION_FREEZE_APP = "com.dualwork.app.action.FREEZE_APP"
    const val ACTION_UNFREEZE_APP = "com.dualwork.app.action.UNFREEZE_APP"
    const val ACTION_BATCH_TOGGLE_PAUSE = "com.dualwork.app.action.BATCH_TOGGLE_PAUSE"
    const val ACTION_UPDATE_PRIVACY = "com.dualwork.app.action.UPDATE_PRIVACY"
    const val ACTION_PIN_UNFREEZE_SHORTCUT = "com.dualwork.app.action.PIN_UNFREEZE_SHORTCUT"
    const val ACTION_REQUEST_WIPE = "com.dualwork.app.action.REQUEST_WIPE"
    const val ACTION_SYNC_HEALTH = "com.dualwork.app.action.SYNC_HEALTH"
    const val ACTION_SHUTTLE_RECEIVE = "com.dualwork.app.action.SHUTTLE_RECEIVE"
    const val ACTION_UNFREEZE_AND_LAUNCH = "com.dualwork.app.action.UNFREEZE_AND_LAUNCH"

    const val EXTRA_PACKAGE_NAME = "extra_package_name"
    const val EXTRA_APP_LABEL = "extra_app_label"
    const val EXTRA_APK_URIS = "extra_apk_uris"
    const val EXTRA_TARGET_FOLDER = "extra_target_folder"
    const val EXTRA_SOURCE_PROFILE = "extra_source_profile"
    const val EXTRA_AUTO_REFREEZE = "extra_auto_refreeze"
    const val EXTRA_PAUSE_TARGET = "extra_pause_target"
    const val EXTRA_CALLER_ID = "extra_caller_id"
    const val EXTRA_CONTACTS_SEARCH = "extra_contacts_search"
    const val EXTRA_CLIPBOARD = "extra_clipboard"
    const val EXTRA_SHARE_IN = "extra_share_in"
    const val EXTRA_STRICT_PERMS = "extra_strict_perms"
    const val EXTRA_BLOCK_USB = "extra_block_usb"

    val BRIDGE_ACTIONS = listOf(
        ACTION_CLONE_APP,
        ACTION_INSTALL_APK_IN_WORK,
        ACTION_FREEZE_APP,
        ACTION_UNFREEZE_APP,
        ACTION_BATCH_TOGGLE_PAUSE,
        ACTION_UPDATE_PRIVACY,
        ACTION_PIN_UNFREEZE_SHORTCUT,
        ACTION_REQUEST_WIPE,
        ACTION_SYNC_HEALTH,
        ACTION_UNFREEZE_AND_LAUNCH
    )

    /**
     * Resolves AOSP's IntentForwarderActivity inserted by addCrossProfileIntentFilter so
     * intents jump directly to the opposite profile without matching the local profile first.
     */
    fun forwardToOppositeProfile(
        context: Context,
        intent: Intent,
        urisToGrant: List<Uri> = emptyList(),
        chooserTitle: String? = null
    ): Boolean {
        if (urisToGrant.isNotEmpty()) {
            val clip = ClipData.newUri(context.contentResolver, "DualWork", urisToGrant.first())
            urisToGrant.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            intent.clipData = clip
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val pm = context.packageManager
        val resolves = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())

        val forwarder = resolves.firstOrNull { info ->
            val name = info.activityInfo.name
            val pkg = info.activityInfo.packageName
            name.contains("IntentForwarder", ignoreCase = true) || pkg == "android"
        }

        if (forwarder != null) {
            intent.component = ComponentName(
                forwarder.activityInfo.packageName,
                forwarder.activityInfo.name
            )
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        // Fallback: open chooser if OEM customizes forwarder naming.
        return if (chooserTitle != null) {
            runCatching {
                val chooser = Intent.createChooser(intent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (urisToGrant.isNotEmpty()) {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
                context.startActivity(chooser)
                true
            }.getOrDefault(false)
        } else {
            false
        }
    }
}
