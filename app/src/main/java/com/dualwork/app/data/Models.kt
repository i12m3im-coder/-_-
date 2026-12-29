package com.dualwork.app.data

import android.net.Uri

/**
 * Detected execution context of this DualWork app instance.
 */
enum class ProfileMode {
    /** Running inside the managed Work Profile (DevicePolicyManager profile owner). */
    WORK,
    /** Running inside the Personal Profile and a Work Profile already exists on device. */
    PERSONAL_WITH_WORK,
    /** Running inside the Personal Profile and no Work Profile exists yet. */
    PERSONAL_NO_WORK
}

enum class FreezeMode(val label: String, val description: String) {
    HIDE(
        label = "Ẩn hoàn toàn (Shelter)",
        description = "Ngừng chạy nền, ẩn icon khỏi màn hình chính, tiết kiệm pin tối đa."
    ),
    SUSPEND(
        label = "Đóng băng tạm (Island)",
        description = "Giữ icon màu xám trên màn hình chính, chặn mở và chặn thông báo."
    )
}

enum class ThemeMode(val label: String) {
    SYSTEM("Theo hệ thống"),
    LIGHT("Sáng"),
    DARK("Tối")
}

enum class ShuttleTargetFolder(val label: String, val relativeDir: String) {
    DOWNLOADS("Downloads/DualWork", "Download/DualWork"),
    PICTURES("Pictures/DualWork", "Pictures/DualWork")
}

enum class AutoPausePreset(val label: String, val minutes: Long) {
    OFF("Tắt", 0L),
    MIN_15("Sau 15 phút", 15L),
    MIN_30("Sau 30 phút", 30L),
    HOUR_1("Sau 1 giờ", 60L),
    HOUR_2("Sau 2 giờ", 120L)
}

enum class AppStatusFilter(val label: String) {
    ALL("Tất cả"),
    ACTIVE("Đang hoạt động"),
    FROZEN("Đã đóng băng")
}

data class AppEntry(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean,
    val isClonedInWork: Boolean = false,
    val isHidden: Boolean = false,
    val isSuspended: Boolean = false,
    val isAutoRefreeze: Boolean = false,
    val sizeBytes: Long = 0L,
    val versionName: String = ""
) {
    val isFrozen: Boolean get() = isHidden || isSuspended
}

data class PrivacyState(
    val crossProfileCallerIdEnabled: Boolean = true,
    val crossProfileContactsSearchEnabled: Boolean = true,
    val clipboardSharingEnabled: Boolean = true,
    val shareIntoWorkEnabled: Boolean = true,
    val strictPermissionPolicyEnabled: Boolean = false,
    val blockUsbFileTransfer: Boolean = false
)

data class NativeFeatureCheck(
    val key: String,
    val label: String,
    val enabled: Boolean,
    val detail: String
)

data class TransferRecord(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val directionLabel: String,
    val targetFolder: String,
    val timestampMillis: Long,
    val savedUri: String? = null,
    val success: Boolean = true,
    val note: String = ""
)

data class MediaQuickItem(
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateModifiedSeconds: Long,
    val isVideo: Boolean
)

data class ProvisioningEligibility(
    val isAllowed: Boolean,
    val reason: String,
    val suggestion: String
)

data class DailyPauseSchedule(
    val enabled: Boolean = false,
    val pauseHour: Int = 18,
    val pauseMinute: Int = 0
)

data class MainTabRoute(val index: Int, val label: String)

object Formatters {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.0f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format("%.1f MB", mb)
        return String.format("%.2f GB", mb / 1024.0)
    }

    fun formatDurationLabel(minutes: Long): String {
        return when {
            minutes <= 0L -> "Tắt"
            minutes < 60L -> "$minutes phút"
            minutes % 60L == 0L -> "${minutes / 60L} giờ"
            else -> "${minutes / 60L}g ${minutes % 60L}p"
        }
    }
}
