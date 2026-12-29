package com.dualwork.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dualwork.app.data.AutoPausePreset
import com.dualwork.app.data.DailyPauseSchedule
import com.dualwork.app.data.FreezeMode
import com.dualwork.app.data.PrivacyState
import com.dualwork.app.data.ProfileMode
import com.dualwork.app.data.ThemeMode
import com.dualwork.app.ui.MainUiState
import com.dualwork.app.ui.theme.SuccessGreen
import com.dualwork.app.ui.theme.WarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsTabScreen(
    state: MainUiState,
    onSwitchOppositeProfile: () -> Unit,
    onRenameProfile: (String) -> Unit,
    onSetFreezeMode: (FreezeMode) -> Unit,
    onSetAutoRefreezeScreenOff: (Boolean) -> Unit,
    onSetAutoPausePreset: (AutoPausePreset) -> Unit,
    onSetAutoPauseOnScreenOff: (Boolean) -> Unit,
    onSetDailySchedule: (DailyPauseSchedule) -> Unit,
    onPinWidget: () -> Unit,
    onOpenSystemWorkSettings: () -> Unit,
    onUpdatePrivacy: ((PrivacyState) -> PrivacyState) -> Unit,
    onReapplyNativeDefaults: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onConfirmWipeWorkProfile: () -> Unit
) {
    var showRenameDialog by remember { mutableStateOf(false) }
    var wipeStep by remember { mutableIntStateOf(0) }
    var wipeConfirmText by remember { mutableStateOf("") }
    var showOemTips by remember { mutableStateOf(false) }
    var showSchedulePicker by remember { mutableStateOf(false) }

    val hasWork = state.profileMode != ProfileMode.PERSONAL_NO_WORK

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Profile info card
        item {
            SectionCard(title = "Hồ sơ hiện tại") {
                val roleLabel = when (state.profileMode) {
                    ProfileMode.WORK -> "Hồ sơ công việc (Profile Owner)"
                    ProfileMode.PERSONAL_WITH_WORK -> "Hồ sơ cá nhân (Đã liên kết CV)"
                    ProfileMode.PERSONAL_NO_WORK -> "Hồ sơ cá nhân (Chưa tạo CV)"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(roleLabel, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Tên Hồ sơ công việc: ${state.profileName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (hasWork) {
                        IconButton(onClick = { showRenameDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Đổi tên")
                        }
                    }
                }
                if (hasWork) {
                    FilledTonalButton(
                        onClick = onSwitchOppositeProfile,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (state.profileMode == ProfileMode.WORK) "Chuyển sang DualWork (Cá nhân)"
                            else "Chuyển sang DualWork (Công việc)"
                        )
                    }
                }
            }
        }

        // Freeze & shortcut settings
        item {
            SectionCard(title = "Đóng băng ứng dụng & Shortcut") {
                FreezeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = state.freezeMode == mode,
                            onClick = { onSetFreezeMode(mode) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                HorizontalDivider()
                SwitchRow(
                    title = "Tự đóng băng lại khi tắt màn hình",
                    subtitle = "Áp dụng cho app mở qua Shortcut tự rã đông (chạy dịch vụ nhẹ theo dõi ACTION_SCREEN_OFF).",
                    checked = state.autoRefreezeScreenOff,
                    onCheckedChange = onSetAutoRefreezeScreenOff
                )
            }
        }

        // Auto-pause, QS tile & widget
        item {
            SectionCard(title = "Tạm dừng nhanh & Hẹn giờ") {
                Text(
                    "Tự tạm dừng sau khoảng thời gian:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AutoPausePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = state.autoPausePreset == preset,
                            onClick = { onSetAutoPausePreset(preset) },
                            label = { Text(preset.label) }
                        )
                    }
                }
                SwitchRow(
                    title = "Tự tạm dừng hồ sơ khi tắt màn hình",
                    subtitle = "Tự đóng băng ứng dụng người dùng trong Công việc mỗi khi khóa máy.",
                    checked = state.autoPauseOnScreenOff,
                    onCheckedChange = onSetAutoPauseOnScreenOff
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Lịch tạm dừng hàng ngày", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (state.dailySchedule.enabled) {
                                String.format(
                                    "Tạm dừng lúc %02d:%02d mỗi ngày",
                                    state.dailySchedule.pauseHour,
                                    state.dailySchedule.pauseMinute
                                )
                            } else {
                                "Đang tắt"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { showSchedulePicker = true }) {
                        Text("Cài giờ")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onPinWidget,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Widgets, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ghim Widget")
                    }
                    OutlinedButton(
                        onClick = onOpenSystemWorkSettings,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Settings, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Cài đặt HT")
                    }
                }
                Text(
                    text = "Mẹo: Kéo thanh thông báo xuống → nhấn Chỉnh sửa → thêm ô \"Hồ sơ CV\" (Quick Settings Tile) để tạm dừng/bật lại 1 chạm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Privacy settings
        item {
            SectionCard(title = "Quyền riêng tư hai hồ sơ") {
                SwitchRow(
                    title = "Chia sẻ Danh bạ & Caller ID qua lại",
                    subtitle = "Hiển thị tên người gọi từ danh bạ Công việc/Cá nhân khi có cuộc gọi đến.",
                    checked = state.privacyState.crossProfileCallerIdEnabled,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy {
                            it.copy(
                                crossProfileCallerIdEnabled = enabled,
                                crossProfileContactsSearchEnabled = enabled
                            )
                        }
                    }
                )
                SwitchRow(
                    title = "Chia sẻ Clipboard giữa 2 hồ sơ",
                    subtitle = "Bật để sao chép/dán chữ qua lại (tắt DISALLOW_CROSS_PROFILE_COPY_PASTE).",
                    checked = state.privacyState.clipboardSharingEnabled,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(clipboardSharingEnabled = enabled) }
                    }
                )
                SwitchRow(
                    title = "Cho phép chia sẻ file vào Công việc",
                    subtitle = "Không đặt DISALLOW_SHARE_INTO_MANAGED_PROFILE để gửi ảnh/file từ Cá nhân.",
                    checked = state.privacyState.shareIntoWorkEnabled,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(shareIntoWorkEnabled = enabled) }
                    }
                )
                SwitchRow(
                    title = "Chặn tự cấp quyền nhạy cảm (Chế độ chặt)",
                    subtitle = "Đặt PERMISSION_POLICY_AUTO_DENY để app Công việc không tự đọc dữ liệu không cần thiết.",
                    checked = state.privacyState.strictPermissionPolicyEnabled,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(strictPermissionPolicyEnabled = enabled) }
                    }
                )
                SwitchRow(
                    title = "Chặn truyền file qua USB ở Công việc",
                    subtitle = "Tùy chọn nâng cao (mặc định tắt để giữ nguyên tính năng gốc).",
                    checked = state.privacyState.blockUsbFileTransfer,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(blockUsbFileTransfer = enabled) }
                    }
                )
            }
        }

        // Native feature health check
        item {
            SectionCard(title = "Kiểm tra tính năng gốc (Health Check)") {
                state.healthChecks.forEach { check ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (check.enabled) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (check.enabled) SuccessGreen else WarningAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(check.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                check.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (state.profileMode == ProfileMode.WORK) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onReapplyNativeDefaults,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Khôi phục tính năng gốc & bộ lọc chéo")
                    }
                }
            }
        }

        // Theme & appearance
        item {
            SectionCard(title = "Giao diện") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                SwitchRow(
                    title = "Màu động (Dynamic Color - Android 12+)",
                    subtitle = "Đồng bộ bảng màu Material You theo hình nền thiết bị.",
                    checked = state.dynamicColor,
                    onCheckedChange = onSetDynamicColor
                )
            }
        }

        // OEM troubleshooting guide
        item {
            SectionCard(title = "Lưu ý theo hãng máy (Xiaomi / Samsung / Oppo)") {
                TextButton(
                    onClick = { showOemTips = !showOemTips },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(if (showOemTips) "Ẩn hướng dẫn" else "Xem lưu ý tương thích các dòng máy")
                }
                if (showOemTips) {
                    Text(
                        text = "• Xiaomi / Redmi / POCO (MIUI / HyperOS): Tắt \"Không gian thứ hai (Second Space)\" trước khi tạo Work Profile. Cấp \"Tự khởi chạy\" & tắt tiết kiệm pin cho DualWork.\n" +
                            "• Samsung (One UI): Secure Folder có thể xung đột nếu bạn bật cùng tài khoản MDM; Work Profile bình thường vẫn chạy tốt và giữ nguyên vân tay.\n" +
                            "• Oppo / Realme / OnePlus (ColorOS): Kiểm tra \"System Cloner\" / \"Nhiều người dùng\" đang tắt nếu gặp lỗi không tạo được hồ sơ.\n" +
                            "• Android 15 (Pixel / mới): Nếu đã dùng Private Space có thể vẫn tạo song song tùy ROM, nhưng một số máy chỉ cho 1 hồ sơ quản lý.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Danger Zone: safe wipe
        if (hasWork) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Security,
                                null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Vùng nguy hiểm",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Text(
                            "Gỡ bỏ hoàn toàn Hồ sơ công việc (wipeData(0)). Dữ liệu Cá nhân KHÔNG bị ảnh hưởng.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = {
                                wipeConfirmText = ""
                                wipeStep = 1
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(Icons.Rounded.DeleteForever, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Xóa Hồ sơ công việc")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showRenameDialog) {
        var text by remember(state.profileName) { mutableStateOf(state.profileName) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Đổi tên Hồ sơ công việc") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Tên hiển thị") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameProfile(text)
                    showRenameDialog = false
                }) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Hủy") }
            }
        )
    }

    if (showSchedulePicker) {
        var enabled by remember(state.dailySchedule) { mutableStateOf(state.dailySchedule.enabled) }
        var hourText by remember(state.dailySchedule) { mutableStateOf(state.dailySchedule.pauseHour.toString()) }
        var minText by remember(state.dailySchedule) { mutableStateOf(state.dailySchedule.pauseMinute.toString()) }
        AlertDialog(
            onDismissRequest = { showSchedulePicker = false },
            title = { Text("Lịch tạm dừng hàng ngày") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SwitchRow(
                        title = "Bật lịch tạm dừng",
                        subtitle = "Mỗi ngày tự tạm dừng Hồ sơ công việc theo giờ chọn.",
                        checked = enabled,
                        onCheckedChange = { enabled = it }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = hourText,
                            onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Giờ (0-23)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minText,
                            onValueChange = { minText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Phút (0-59)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val h = (hourText.toIntOrNull() ?: 18).coerceIn(0, 23)
                    val m = (minText.toIntOrNull() ?: 0).coerceIn(0, 59)
                    onSetDailySchedule(DailyPauseSchedule(enabled, h, m))
                    showSchedulePicker = false
                }) { Text("Lưu lịch") }
            },
            dismissButton = {
                TextButton(onClick = { showSchedulePicker = false }) { Text("Hủy") }
            }
        )
    }

    // 2-step safe wipe dialog
    if (wipeStep == 1) {
        AlertDialog(
            onDismissRequest = { wipeStep = 0 },
            title = { Text("Xóa Hồ sơ công việc? (Bước 1/2)") },
            text = {
                Text(
                    "Tất cả ứng dụng đã nhân bản và dữ liệu bên trong Hồ sơ công việc sẽ bị xóa vĩnh viễn.\n\n" +
                        "Dữ liệu bên Hồ sơ cá nhân hoàn toàn an toàn. Hãy đảm bảo bạn đã dùng File Shuttle để chuyển các tệp quan trọng sang Cá nhân trước khi tiếp tục."
                )
            },
            confirmButton = {
                Button(
                    onClick = { wipeStep = 2 },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Tiếp tục") }
            },
            dismissButton = {
                TextButton(onClick = { wipeStep = 0 }) { Text("Hủy") }
            }
        )
    } else if (wipeStep == 2) {
        AlertDialog(
            onDismissRequest = { wipeStep = 0 },
            title = { Text("Xác nhận lần cuối (Bước 2/2)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nhập chữ XOA (không dấu) để xác nhận gỡ bỏ toàn bộ Hồ sơ công việc:")
                    OutlinedTextField(
                        value = wipeConfirmText,
                        onValueChange = { wipeConfirmText = it },
                        placeholder = { Text("XOA") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        wipeStep = 0
                        onConfirmWipeWorkProfile()
                    },
                    enabled = wipeConfirmText.trim().equals("XOA", ignoreCase = true),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Xóa vĩnh viễn") }
            },
            dismissButton = {
                TextButton(onClick = { wipeStep = 0 }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
