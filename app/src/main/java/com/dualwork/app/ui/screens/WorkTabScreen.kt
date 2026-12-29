package com.dualwork.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Shortcut
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dualwork.app.data.AppEntry
import com.dualwork.app.data.AppStatusFilter
import com.dualwork.app.data.Formatters
import com.dualwork.app.data.ProfileMode
import com.dualwork.app.ui.MainUiState
import com.dualwork.app.ui.components.AppIconImage
import com.dualwork.app.ui.theme.FrozenAccent
import com.dualwork.app.ui.theme.SuccessGreen
import com.dualwork.app.ui.theme.WarningAmber

@Composable
fun WorkTabScreen(
    state: MainUiState,
    onStartProvisioning: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterChange: (AppStatusFilter) -> Unit,
    onToggleSystemApps: (Boolean) -> Unit,
    onTogglePauseProfile: (Boolean) -> Unit,
    onToggleMultiSelect: () -> Unit,
    onToggleSelectPkg: (String) -> Unit,
    onSelectAllFiltered: (List<String>) -> Unit,
    onBatchFreezeSelected: () -> Unit,
    onBatchFreezeAllUser: () -> Unit,
    onBatchUnfreezeAll: () -> Unit,
    onOpenApp: (String) -> Unit,
    onToggleFreeze: (AppEntry) -> Unit,
    onPinShortcut: (AppEntry) -> Unit,
    onToggleAutoRefreeze: (AppEntry) -> Unit,
    onUninstallApp: (AppEntry) -> Unit,
    onPickLocalApk: () -> Unit,
    onSwitchToWorkDualWork: () -> Unit
) {
    if (state.profileMode == ProfileMode.PERSONAL_NO_WORK) {
        WorkOnboardingScreen(
            state = state,
            onStartProvisioning = onStartProvisioning
        )
        return
    }

    val filtered = remember(state.workApps, state.workSearch, state.workFilter) {
        val q = state.workSearch.trim().lowercase()
        state.workApps
            .filter {
                when (state.workFilter) {
                    AppStatusFilter.ALL -> true
                    AppStatusFilter.ACTIVE -> !it.isFrozen
                    AppStatusFilter.FROZEN -> it.isFrozen
                }
            }
            .filter {
                q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
    }
    val activeCount = state.workApps.count { !it.isFrozen }
    val frozenCount = state.workApps.count { it.isFrozen }
    val totalSize = state.workApps.sumOf { it.sizeBytes }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (state.isWorkPaused) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hồ sơ \"${state.profileName}\"",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (state.isWorkPaused) "Đang tạm dừng • Các app đã đóng băng"
                                else "$activeCount hoạt động • $frozenCount đóng băng • ${Formatters.formatBytes(totalSize)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onTogglePauseProfile(!state.isWorkPaused) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isWorkPaused) SuccessGreen else MaterialTheme.colorScheme.secondary
                            )
                        ) {
                            Icon(
                                imageVector = if (state.isWorkPaused) Icons.Rounded.PlayArrow else Icons.Rounded.PauseCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (state.isWorkPaused) "Bật lại" else "Tạm dừng")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = onPickLocalApk) {
                            Icon(Icons.Rounded.FileUpload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cài APK", style = MaterialTheme.typography.labelMedium)
                        }
                        if (state.profileMode == ProfileMode.PERSONAL_WITH_WORK) {
                            OutlinedButton(onClick = onSwitchToWorkDualWork) {
                                Text("Mở quản trị CV", style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            OutlinedButton(onClick = onBatchFreezeAllUser) {
                                Icon(Icons.Rounded.AcUnit, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Đóng băng tất cả", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = state.workSearch,
                onValueChange = onSearchChange,
                placeholder = { Text("Tìm ứng dụng trong Hồ sơ công việc...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (state.workSearch.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Xóa")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppStatusFilter.entries.forEach { f ->
                    FilterChip(
                        selected = state.workFilter == f,
                        onClick = { onFilterChange(f) },
                        label = { Text(f.label, maxLines = 1) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = state.includeSystemApps,
                    onClick = { onToggleSystemApps(!state.includeSystemApps) },
                    label = { Text("App hệ thống") }
                )
                if (state.profileMode == ProfileMode.WORK) {
                    FilterChip(
                        selected = state.isMultiSelectWork,
                        onClick = onToggleMultiSelect,
                        label = { Text("Chọn nhiều") }
                    )
                }
                if (frozenCount > 0) {
                    AssistChip(
                        onClick = onBatchUnfreezeAll,
                        label = { Text("Mở băng hết") }
                    )
                }
            }
        }

        if (state.isMultiSelectWork && state.profileMode == ProfileMode.WORK) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Đã chọn ${state.selectedWorkPackages.size} app",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { onSelectAllFiltered(filtered.map { it.packageName }) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.SelectAll, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Tất cả", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = onBatchFreezeSelected,
                                enabled = state.selectedWorkPackages.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("Đóng băng", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        if (state.isLoadingApps && state.workApps.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        } else if (filtered.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (state.workApps.isEmpty()) {
                            "Chưa có ứng dụng nào. Hãy nhân bản từ tab \"Cá nhân\" hoặc cài file APK cục bộ."
                        } else {
                            "Không có ứng dụng khớp bộ lọc."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filtered, key = { it.packageName }) { entry ->
                WorkAppRow(
                    entry = entry,
                    isMultiSelect = state.isMultiSelectWork,
                    isSelected = entry.packageName in state.selectedWorkPackages,
                    onToggleSelect = { onToggleSelectPkg(entry.packageName) },
                    onOpen = { onOpenApp(entry.packageName) },
                    onToggleFreeze = { onToggleFreeze(entry) },
                    onPinShortcut = { onPinShortcut(entry) },
                    onToggleAutoRefreeze = { onToggleAutoRefreeze(entry) },
                    onUninstall = { onUninstallApp(entry) }
                )
            }
        }
    }
}

@Composable
private fun WorkAppRow(
    entry: AppEntry,
    isMultiSelect: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onOpen: () -> Unit,
    onToggleFreeze: () -> Unit,
    onPinShortcut: () -> Unit,
    onToggleAutoRefreeze: () -> Unit,
    onUninstall: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isMultiSelect) {
                Checkbox(checked = isSelected, onCheckedChange = { onToggleSelect() })
            }
            AppIconImage(
                packageName = entry.packageName,
                fromWorkProfile = true,
                isFrozen = entry.isFrozen,
                size = 46.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.packageName} • ${Formatters.formatBytes(entry.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (entry.isFrozen) {
                        Text(
                            text = if (entry.isHidden) "Đã ẩn (đóng băng)" else "Đã tạm dừng",
                            style = MaterialTheme.typography.labelSmall,
                            color = FrozenAccent,
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        Text(
                            text = "Đang hoạt động",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessGreen
                        )
                    }
                    if (entry.isAutoRefreeze) {
                        Text(
                            text = "• Tự đóng băng lại",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
            if (!isMultiSelect) {
                IconButton(onClick = onToggleFreeze) {
                    Icon(
                        imageVector = if (entry.isFrozen) Icons.Rounded.PlayArrow else Icons.Rounded.AcUnit,
                        contentDescription = if (entry.isFrozen) "Mở băng" else "Đóng băng",
                        tint = if (entry.isFrozen) SuccessGreen else FrozenAccent
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Tùy chọn")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (!entry.isFrozen) {
                            DropdownMenuItem(
                                text = { Text("Mở ứng dụng") },
                                leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpen()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Ghim shortcut tự rã đông") },
                            leadingIcon = { Icon(Icons.Rounded.Shortcut, null) },
                            onClick = {
                                menuExpanded = false
                                onPinShortcut()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (entry.isAutoRefreeze) "Tắt tự đóng băng khi tắt màn hình"
                                    else "Bật tự đóng băng khi tắt màn hình"
                                )
                            },
                            leadingIcon = { Icon(Icons.Rounded.AcUnit, null) },
                            onClick = {
                                menuExpanded = false
                                onToggleAutoRefreeze()
                            }
                        )
                        if (!entry.isSystemApp) {
                            DropdownMenuItem(
                                text = { Text("Gỡ cài đặt khỏi Công việc") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                                onClick = {
                                    menuExpanded = false
                                    onUninstall()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkOnboardingScreen(
    state: MainUiState,
    onStartProvisioning: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Work,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "Tạo Hồ sơ công việc độc lập",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "DualWork sử dụng API chính thức DevicePolicyManager của Android — không cần root, không cần Shizuku, không cần Wi-Fi sau khi thiết lập.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Camera gốc",
                            "Thông báo đầy đủ",
                            "Sinh trắc học",
                            "Bluetooth",
                            "Định vị & SMS",
                            "Clipboard 2 chiều",
                            "Chuyển file nhanh"
                        ).forEach { badge ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        null,
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(badge, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onStartProvisioning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.AddToHomeScreen, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Tạo Hồ sơ công việc \"Công việc\"")
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (state.eligibility.isAllowed) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = if (state.eligibility.isAllowed) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.WarningAmber
                        },
                        contentDescription = null,
                        tint = if (state.eligibility.isAllowed) SuccessGreen else WarningAmber
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (state.eligibility.isAllowed) {
                                "Kiểm tra tương thích: Sẵn sàng"
                            } else {
                                "Kiểm tra tương thích: Cần lưu ý"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = state.eligibility.reason,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = state.eligibility.suggestion,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
