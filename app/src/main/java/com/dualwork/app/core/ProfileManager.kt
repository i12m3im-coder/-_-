package com.dualwork.app.core

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.CrossProfileApps
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.dualwork.app.admin.DualWorkAdminReceiver
import com.dualwork.app.data.ProfileMode
import com.dualwork.app.data.ProvisioningEligibility

object ProfileManager {

    fun adminComponent(context: Context): ComponentName =
        ComponentName(context.applicationContext, DualWorkAdminReceiver::class.java)

    fun dpm(context: Context): DevicePolicyManager =
        context.getSystemService(DevicePolicyManager::class.java)

    fun userManager(context: Context): UserManager =
        context.getSystemService(UserManager::class.java)

    fun launcherApps(context: Context): LauncherApps =
        context.getSystemService(LauncherApps::class.java)

    fun isWorkProfileOwner(context: Context): Boolean =
        runCatching { dpm(context).isProfileOwnerApp(context.packageName) }.getOrDefault(false)

    fun detectProfileMode(context: Context): ProfileMode {
        if (isWorkProfileOwner(context)) {
            return ProfileMode.WORK
        }
        return if (findOtherProfileHandle(context) != null) {
            ProfileMode.PERSONAL_WITH_WORK
        } else {
            ProfileMode.PERSONAL_NO_WORK
        }
    }

    /**
     * Finds the opposite profile UserHandle (Work when running in Personal, Personal when in Work).
     */
    fun findOtherProfileHandle(context: Context): UserHandle? {
        val myHandle = Process.myUserHandle()
        val um = userManager(context)
        val profiles = runCatching { um.userProfiles }.getOrDefault(emptyList())
        return profiles.firstOrNull { it != myHandle }
    }

    fun isManagedProfileQuiet(context: Context): Boolean {
        val other = findOtherProfileHandle(context) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { userManager(context).isQuietModeEnabled(other) }.getOrDefault(false)
        } else {
            false
        }
    }

    fun checkProvisioningEligibility(context: Context): ProvisioningEligibility {
        val pm = context.packageManager
        if (!pm.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)) {
            return ProvisioningEligibility(
                isAllowed = false,
                reason = "Thiết bị hoặc ROM này không khai báo hỗ trợ Hồ sơ công việc (managed_users).",
                suggestion = "Kiểm tra xem ROM đã bị tắt tính năng multi-user/work profile hay chưa."
            )
        }
        if (isWorkProfileOwner(context)) {
            return ProvisioningEligibility(
                isAllowed = false,
                reason = "DualWork đang chạy trực tiếp bên trong Hồ sơ công việc.",
                suggestion = "Không cần tạo thêm hồ sơ mới."
            )
        }
        if (findOtherProfileHandle(context) != null) {
            return ProvisioningEligibility(
                isAllowed = false,
                reason = "Thiết bị đã có sẵn một Hồ sơ công việc khác (từ DualWork, Island, Insular, Shelter hoặc cơ quan).",
                suggestion = "Android chỉ cho phép 1 Hồ sơ công việc mỗi máy. Hãy mở DualWork bản Công việc hoặc gỡ hồ sơ cũ trước."
            )
        }
        val allowed = runCatching {
            dpm(context).isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)
        }.getOrDefault(false)
        return if (allowed) {
            ProvisioningEligibility(
                isAllowed = true,
                reason = "Thiết bị sẵn sàng tạo Hồ sơ công việc độc lập (không cần root, không cần Shizuku).",
                suggestion = "Camera, thông báo, Bluetooth, vị trí, sinh trắc học và clipboard sẽ được giữ nguyên."
            )
        } else {
            val brand = Build.MANUFACTURER.lowercase()
            val oemHint = when {
                brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") ->
                    "Trên Xiaomi/HyperOS/MIUI: hãy tắt Không gian thứ hai (Second Space) hoặc các ứng dụng nhân bản hệ thống gây xung đột, đồng thời đảm bảo đủ dung lượng trống."
                brand.contains("samsung") ->
                    "Trên Samsung/One UI: kiểm tra Secure Folder hoặc tài khoản công ty/Google Workspace có chặn Work Profile không."
                brand.contains("oppo") || brand.contains("realme") || brand.contains("oneplus") ->
                    "Trên Oppo/Realme/OnePlus (ColorOS): kiểm tra tính năng Multi-user hoặc System Cloner đang bật."
                else ->
                    "Kiểm tra xem thiết bị có đang đăng nhập tài khoản doanh nghiệp (MDM), không gian riêng tư (Private Space) hoặc đang sắp hết bộ nhớ hay không."
            }
            ProvisioningEligibility(
                isAllowed = false,
                reason = "Hệ thống Android hiện từ chối tạo Hồ sơ công việc (isProvisioningAllowed = false).",
                suggestion = oemHint
            )
        }
    }

    fun buildProvisioningIntent(context: Context): Intent {
        return Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).apply {
            putExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                adminComponent(context)
            )
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_LEAVE_ALL_SYSTEM_APPS_ENABLED, true)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                putExtra(DevicePolicyManager.EXTRA_PROVISIONING_SKIP_ENCRYPTION, true)
            }
        }
    }

    /**
     * Switches to DualWork inside the opposite profile (Personal <-> Work).
     */
    fun openOppositeProfileApp(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val cpa = context.getSystemService(CrossProfileApps::class.java)
            val target = cpa?.targetUserProfiles?.firstOrNull()
            if (cpa != null && target != null) {
                val mainComponent = ComponentName(context.packageName, "com.dualwork.app.MainActivity")
                val ok = runCatching {
                    cpa.startMainActivity(mainComponent, target)
                    true
                }.getOrDefault(false)
                if (ok) return true
            }
        }
        val other = findOtherProfileHandle(context) ?: return false
        val la = launcherApps(context)
        val activities = runCatching { la.getActivityList(context.packageName, other) }.getOrDefault(emptyList())
        val targetComponent = activities.firstOrNull()?.componentName ?: return false
        return runCatching {
            la.startMainActivity(targetComponent, other, null, null)
            true
        }.getOrDefault(false)
    }

    fun getWorkLaunchablePackages(context: Context): Set<String> {
        val other = if (isWorkProfileOwner(context)) {
            Process.myUserHandle()
        } else {
            findOtherProfileHandle(context) ?: return emptySet()
        }
        return runCatching {
            launcherApps(context).getActivityList(null, other)
                .map { it.componentName.packageName }
                .toSet()
        }.getOrDefault(emptySet())
    }

    fun launchAppInWork(context: Context, packageName: String): Boolean {
        if (isWorkProfileOwner(context)) {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
        val workHandle = findOtherProfileHandle(context) ?: return false
        val la = launcherApps(context)
        val act = runCatching { la.getActivityList(packageName, workHandle).firstOrNull() }.getOrNull()
            ?: return false
        return runCatching {
            la.startMainActivity(act.componentName, workHandle, null, null)
            true
        }.getOrDefault(false)
    }
}
