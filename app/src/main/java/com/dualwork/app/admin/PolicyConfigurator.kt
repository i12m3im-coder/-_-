package com.dualwork.app.admin

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.UserManager
import com.dualwork.app.bridge.CrossProfileActions
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.data.NativeFeatureCheck
import com.dualwork.app.data.PrivacyState

object PolicyConfigurator {

    const val DEFAULT_PROFILE_NAME = "Công việc"

    private val TWO_WAY_FLAGS =
        DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT or
            DevicePolicyManager.FLAG_PARENT_CAN_ACCESS_MANAGED

    private val CROSS_PROFILE_MIME_TYPES = listOf(
        "image/*",
        "video/*",
        "audio/*",
        "application/*",
        "text/*",
        "*/*"
    )

    private val RESTRICTIONS_TO_KEEP_CLEAR = buildList {
        add(UserManager.DISALLOW_CROSS_PROFILE_COPY_PASTE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            add(UserManager.DISALLOW_SHARE_INTO_MANAGED_PROFILE)
        }
        add(UserManager.DISALLOW_BLUETOOTH)
        add(UserManager.DISALLOW_BLUETOOTH_SHARING)
        add(UserManager.DISALLOW_UNINSTALL_APPS)
        add(UserManager.DISALLOW_SHARE_LOCATION)
        add(UserManager.DISALLOW_CONFIG_LOCATION)
        add(UserManager.DISALLOW_OUTGOING_CALLS)
        add(UserManager.DISALLOW_SMS)
        add(UserManager.DISALLOW_ADJUST_VOLUME)
        add(UserManager.DISALLOW_USB_FILE_TRANSFER)
    }

    /**
     * Full initial configuration called once Work Profile provisioning completes
     * (both in DualWorkAdminReceiver.onProfileProvisioningComplete and PolicyComplianceActivity).
     */
    fun applyInitialSetup(context: Context) {
        if (!ProfileManager.isWorkProfileOwner(context)) return
        val dpm = ProfileManager.dpm(context)
        val admin = ProfileManager.adminComponent(context)
        val prefs = DualWorkPrefs(context)

        runCatching { dpm.setProfileName(admin, DEFAULT_PROFILE_NAME) }
        prefs.setProfileName(DEFAULT_PROFILE_NAME)

        // Keep all native hardware & UX capabilities enabled.
        RESTRICTIONS_TO_KEEP_CLEAR.forEach { restriction ->
            runCatching { dpm.clearUserRestriction(admin, restriction) }
        }
        runCatching { dpm.setCameraDisabled(admin, false) }
        runCatching { dpm.setScreenCaptureDisabled(admin, false) }
        runCatching { dpm.setCrossProfileCallerIdDisabled(admin, false) }
        runCatching { dpm.setCrossProfileContactsSearchDisabled(admin, false) }
        runCatching { dpm.setBluetoothContactSharingDisabled(admin, false) }
        runCatching { dpm.setPermissionPolicy(admin, DevicePolicyManager.PERMISSION_POLICY_PROMPT) }

        // Enable critical system apps inside the Work Profile so camera/keyboard/telephony work naturally.
        enableDefaultSystemHandlersIfAvailable(context)

        // Configure bidirectional cross-profile intent filters.
        ensureCrossProfileFilters(context)

        // Enable the profile itself.
        runCatching { dpm.setProfileEnabled(admin) }

        prefs.saveCachedPrivacyState(readPrivacyState(context))
    }

    /**
     * Registers bidirectional cross-profile intent filters for file/media sharing and DualWork bridge commands.
     */
    fun ensureCrossProfileFilters(context: Context) {
        if (!ProfileManager.isWorkProfileOwner(context)) return
        val dpm = ProfileManager.dpm(context)
        val admin = ProfileManager.adminComponent(context)

        runCatching { dpm.clearCrossProfileIntentFilters(admin) }

        val sendActions = listOf(Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE)
        for (action in sendActions) {
            val filter = IntentFilter(action).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                CROSS_PROFILE_MIME_TYPES.forEach { mime ->
                    runCatching { addDataType(mime) }
                }
            }
            runCatching { dpm.addCrossProfileIntentFilter(admin, filter, TWO_WAY_FLAGS) }
        }

        val pickDocActions = listOf(Intent.ACTION_GET_CONTENT, Intent.ACTION_OPEN_DOCUMENT)
        for (action in pickDocActions) {
            val filter = IntentFilter(action).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_OPENABLE)
                CROSS_PROFILE_MIME_TYPES.forEach { mime ->
                    runCatching { addDataType(mime) }
                }
            }
            runCatching { dpm.addCrossProfileIntentFilter(admin, filter, TWO_WAY_FLAGS) }
        }

        val pickFilter = IntentFilter(Intent.ACTION_PICK).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            CROSS_PROFILE_MIME_TYPES.forEach { mime ->
                runCatching { addDataType(mime) }
            }
        }
        runCatching { dpm.addCrossProfileIntentFilter(admin, pickFilter, TWO_WAY_FLAGS) }

        // Also allow opening the cross-profile shuttle receiver & DualWork bridge commands.
        val shuttleFilter = IntentFilter(CrossProfileActions.ACTION_SHUTTLE_RECEIVE).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            CROSS_PROFILE_MIME_TYPES.forEach { mime ->
                runCatching { addDataType(mime) }
            }
        }
        runCatching { dpm.addCrossProfileIntentFilter(admin, shuttleFilter, TWO_WAY_FLAGS) }

        CrossProfileActions.BRIDGE_ACTIONS.forEach { action ->
            val cmdFilter = IntentFilter(action).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            }
            runCatching { dpm.addCrossProfileIntentFilter(admin, cmdFilter, TWO_WAY_FLAGS) }
        }

        // Allow VIEW for opening documents/images shuttled to the other profile.
        val viewFilter = IntentFilter(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addDataType("image/*")
            addDataType("video/*")
            addDataType("audio/*")
            addDataType("application/pdf")
        }
        runCatching { dpm.addCrossProfileIntentFilter(admin, viewFilter, TWO_WAY_FLAGS) }
    }

    private fun enableDefaultSystemHandlersIfAvailable(context: Context) {
        val dpm = ProfileManager.dpm(context)
        val admin = ProfileManager.adminComponent(context)
        val commonCameraActions = listOf(
            Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE),
            Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE)
        )
        commonCameraActions.forEach { intent ->
            val resolved = runCatching {
                context.packageManager.queryIntentActivities(intent, 0)
            }.getOrDefault(emptyList())
            resolved.forEach { info ->
                runCatching {
                    dpm.enableSystemApp(admin, info.activityInfo.packageName)
                }
            }
        }
    }

    fun readPrivacyState(context: Context): PrivacyState {
        val prefs = DualWorkPrefs(context)
        if (!ProfileManager.isWorkProfileOwner(context)) {
            return prefs.loadCachedPrivacyState()
        }
        val dpm = ProfileManager.dpm(context)
        val admin = ProfileManager.adminComponent(context)
        val restrictions = runCatching { dpm.getUserRestrictions(admin) }.getOrNull()

        val callerIdEnabled = runCatching { !dpm.getCrossProfileCallerIdDisabled(admin) }.getOrDefault(true)
        val contactsEnabled =
            runCatching { !dpm.getCrossProfileContactsSearchDisabled(admin) }.getOrDefault(true)
        val clipboardEnabled =
            restrictions?.getBoolean(UserManager.DISALLOW_CROSS_PROFILE_COPY_PASTE, false) != true
        val shareIntoWorkEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            restrictions?.getBoolean(UserManager.DISALLOW_SHARE_INTO_MANAGED_PROFILE, false) != true
        } else {
            true
        }
        val strictPermissions =
            runCatching {
                dpm.getPermissionPolicy(admin) == DevicePolicyManager.PERMISSION_POLICY_AUTO_DENY
            }.getOrDefault(false)
        val blockUsb =
            restrictions?.getBoolean(UserManager.DISALLOW_USB_FILE_TRANSFER, false) == true

        val state = PrivacyState(
            crossProfileCallerIdEnabled = callerIdEnabled,
            crossProfileContactsSearchEnabled = contactsEnabled,
            clipboardSharingEnabled = clipboardEnabled,
            shareIntoWorkEnabled = shareIntoWorkEnabled,
            strictPermissionPolicyEnabled = strictPermissions,
            blockUsbFileTransfer = blockUsb
        )
        prefs.saveCachedPrivacyState(state)
        return state
    }

    fun applyPrivacyState(context: Context, state: PrivacyState): Boolean {
        val prefs = DualWorkPrefs(context)
        prefs.saveCachedPrivacyState(state)
        if (!ProfileManager.isWorkProfileOwner(context)) return false
        val dpm = ProfileManager.dpm(context)
        val admin = ProfileManager.adminComponent(context)

        runCatching { dpm.setCrossProfileCallerIdDisabled(admin, !state.crossProfileCallerIdEnabled) }
        runCatching {
            dpm.setCrossProfileContactsSearchDisabled(admin, !state.crossProfileContactsSearchEnabled)
        }
        runCatching {
            dpm.setBluetoothContactSharingDisabled(admin, !state.crossProfileCallerIdEnabled)
        }

        if (state.clipboardSharingEnabled) {
            runCatching { dpm.clearUserRestriction(admin, UserManager.DISALLOW_CROSS_PROFILE_COPY_PASTE) }
        } else {
            runCatching { dpm.addUserRestriction(admin, UserManager.DISALLOW_CROSS_PROFILE_COPY_PASTE) }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (state.shareIntoWorkEnabled) {
                runCatching {
                    dpm.clearUserRestriction(admin, UserManager.DISALLOW_SHARE_INTO_MANAGED_PROFILE)
                }
            } else {
                runCatching {
                    dpm.addUserRestriction(admin, UserManager.DISALLOW_SHARE_INTO_MANAGED_PROFILE)
                }
            }
        }

        val permissionPolicy = if (state.strictPermissionPolicyEnabled) {
            DevicePolicyManager.PERMISSION_POLICY_AUTO_DENY
        } else {
            DevicePolicyManager.PERMISSION_POLICY_PROMPT
        }
        runCatching { dpm.setPermissionPolicy(admin, permissionPolicy) }

        if (state.blockUsbFileTransfer) {
            runCatching { dpm.addUserRestriction(admin, UserManager.DISALLOW_USB_FILE_TRANSFER) }
        } else {
            runCatching { dpm.clearUserRestriction(admin, UserManager.DISALLOW_USB_FILE_TRANSFER) }
        }
        return true
    }

    /**
     * Checks native device capabilities to confirm no unwanted DISALLOW_* restriction is active.
     */
    fun runNativeFeatureHealthCheck(context: Context): List<NativeFeatureCheck> {
        if (!ProfileManager.isWorkProfileOwner(context)) {
            val cached = DualWorkPrefs(context).loadCachedPrivacyState()
            return listOf(
                NativeFeatureCheck(
                    "mode",
                    "Trạng thái kiểm tra",
                    true,
                    "Mở DualWork bên Công việc để đọc trực tiếp cờ DevicePolicyManager."
                ),
                NativeFeatureCheck(
                    "clipboard",
                    "Clipboard hai chiều",
                    cached.clipboardSharingEnabled,
                    if (cached.clipboardSharingEnabled) "Đang cho phép (đồng bộ)" else "Đang tắt"
                ),
                NativeFeatureCheck(
                    "caller_id",
                    "Caller ID & Danh bạ",
                    cached.crossProfileCallerIdEnabled,
                    if (cached.crossProfileCallerIdEnabled) "Đang cho phép" else "Đang tắt"
                )
            )
        }
        val dpm = ProfileManager.dpm(context)
        val admin = ProfileManager.adminComponent(context)
        val restrictions = runCatching { dpm.getUserRestrictions(admin) }.getOrNull()

        fun isAllowed(restriction: String): Boolean = restrictions?.getBoolean(restriction, false) != true

        val cameraEnabled = runCatching { !dpm.getCameraDisabled(admin) }.getOrDefault(true)
        val screenCaptureEnabled = runCatching { !dpm.getScreenCaptureDisabled(admin) }.getOrDefault(true)
        val callerIdEnabled = runCatching { !dpm.getCrossProfileCallerIdDisabled(admin) }.getOrDefault(true)
        val contactsEnabled = runCatching { !dpm.getCrossProfileContactsSearchDisabled(admin) }.getOrDefault(true)

        return buildList {
            add(
                NativeFeatureCheck(
                    "camera",
                    "Camera",
                    cameraEnabled,
                    if (cameraEnabled) "Bật (cameraDisabled = false)" else "Đang bị tắt"
                )
            )
            add(
                NativeFeatureCheck(
                    "clipboard",
                    "Chia sẻ Clipboard",
                    isAllowed(UserManager.DISALLOW_CROSS_PROFILE_COPY_PASTE),
                    if (isAllowed(UserManager.DISALLOW_CROSS_PROFILE_COPY_PASTE)) {
                        "Cho phép sao chép 2 chiều"
                    } else {
                        "Đang chặn theo cài đặt"
                    }
                )
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                add(
                    NativeFeatureCheck(
                        "share_in",
                        "Chia sẻ file vào Công việc",
                        isAllowed(UserManager.DISALLOW_SHARE_INTO_MANAGED_PROFILE),
                        if (isAllowed(UserManager.DISALLOW_SHARE_INTO_MANAGED_PROFILE)) {
                            "Không bật DISALLOW_SHARE_INTO_MANAGED_PROFILE"
                        } else {
                            "Đang chặn chia sẻ vào Công việc"
                        }
                    )
                )
            }
            add(
                NativeFeatureCheck(
                    "bluetooth",
                    "Bluetooth",
                    isAllowed(UserManager.DISALLOW_BLUETOOTH),
                    if (isAllowed(UserManager.DISALLOW_BLUETOOTH)) "Bật đầy đủ" else "Đang bị hạn chế"
                )
            )
            add(
                NativeFeatureCheck(
                    "uninstall",
                    "Gỡ cài đặt ứng dụng",
                    isAllowed(UserManager.DISALLOW_UNINSTALL_APPS),
                    if (isAllowed(UserManager.DISALLOW_UNINSTALL_APPS)) "Cho phép tự gỡ app" else "Đang bị chặn"
                )
            )
            add(
                NativeFeatureCheck(
                    "location",
                    "Định vị & Chia sẻ vị trí",
                    isAllowed(UserManager.DISALLOW_SHARE_LOCATION),
                    if (isAllowed(UserManager.DISALLOW_SHARE_LOCATION)) "Bật bình thường" else "Đang bị chặn"
                )
            )
            add(
                NativeFeatureCheck(
                    "calls_sms",
                    "Cuộc gọi & SMS",
                    isAllowed(UserManager.DISALLOW_OUTGOING_CALLS) && isAllowed(UserManager.DISALLOW_SMS),
                    "Không chặn gọi điện/nhắn tin"
                )
            )
            add(
                NativeFeatureCheck(
                    "screenshot",
                    "Chụp màn hình",
                    screenCaptureEnabled,
                    if (screenCaptureEnabled) "Cho phép chụp màn hình" else "Đang bị chặn"
                )
            )
            add(
                NativeFeatureCheck(
                    "caller_id",
                    "Caller ID & Tìm danh bạ chéo",
                    callerIdEnabled && contactsEnabled,
                    if (callerIdEnabled && contactsEnabled) "Đang chia sẻ 2 chiều" else "Đang hạn chế"
                )
            )
            add(
                NativeFeatureCheck(
                    "biometrics",
                    "Bàn phím, Thông báo & Sinh trắc học",
                    true,
                    "Giữ nguyên cấu hình mặc định của hệ thống"
                )
            )
        }
    }

    fun renameProfile(context: Context, name: String): Boolean {
        val clean = name.trim().ifBlank { DEFAULT_PROFILE_NAME }
        DualWorkPrefs(context).setProfileName(clean)
        if (!ProfileManager.isWorkProfileOwner(context)) return false
        return runCatching {
            ProfileManager.dpm(context).setProfileName(ProfileManager.adminComponent(context), clean)
            true
        }.getOrDefault(false)
    }

    fun wipeWorkProfile(context: Context): Boolean {
        if (!ProfileManager.isWorkProfileOwner(context)) return false
        return runCatching {
            ProfileManager.dpm(context).wipeData(0)
            true
        }.getOrDefault(false)
    }
}
