package com.dualwork.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dualwork.app.data.Formatters
import com.dualwork.app.data.MediaQuickItem
import com.dualwork.app.data.ProfileMode
import com.dualwork.app.data.ShuttleTargetFolder
import com.dualwork.app.data.TransferRecord
import com.dualwork.app.ui.MainUiState
import com.dualwork.app.ui.theme.SuccessGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ShuttleTabScreen(
    state: MainUiState,
    hasMediaPermission: Boolean,
    onRequestMediaPermission: () -> Unit,
    onSelectTargetFolder: (ShuttleTargetFolder) -> Unit,
    onPickMedia: () -> Unit,
    onPickAnyFiles: () -> Unit,
    onOpenCrossProfileSaf: () -> Unit,
    onToggleMediaSelect: (Uri) -> Unit,
    onSendSelectedMedia: () -> Unit,
    onClearMediaSelection: () -> Unit,
    onOpenHistoryRecord: (TransferRecord) -> Unit,
    onClearHistory: () -> Unit
) {
    val isWork = state.profileMode == ProfileMode.WORK
    val directionText = if (isWork) "Công việc → Cá nhân" else "Cá nhân → Công việc"
    val hasOpposite = state.profileMode != ProfileMode.PERSONAL_NO_WORK

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "File Shuttle hai chiều",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (hasOpposite) "Chiều gửi nhanh: $directionText"
                                else "Cần tạo Hồ sơ công việc trước khi chuyển file",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }

                    Text(
                        text = "Thư mục đích ở hồ sơ nhận:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShuttleTargetFolder.entries.forEach { folder ->
                            FilterChip(
                                selected = state.shuttleTarget == folder,
                                onClick = { onSelectTargetFolder(folder) },
                                label = { Text(folder.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onPickMedia,
                            enabled = hasOpposite,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PermMedia, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ảnh / Video")
                        }
                        FilledTonalButton(
                            onClick = onPickAnyFiles,
                            enabled = hasOpposite,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.InsertDriveFile, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Chọn tệp")
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenCrossProfileSaf,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Mở kho file chéo (DocumentsProvider / SAF)")
                    }
                }
            }
        }

        // Quick in-app media strip
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Chọn nhanh ảnh & video gần đây",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (state.selectedMediaUris.isNotEmpty()) {
                            Text(
                                text = "Đã chọn ${state.selectedMediaUris.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (!hasMediaPermission) {
                        Text(
                            text = "Cấp quyền đọc ảnh/video để chọn nhanh nhiều tệp ngay trong ứng dụng (hoặc dùng nút Ảnh / Video ở trên để chọn qua trình chọn hệ thống không cần cấp quyền).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(onClick = onRequestMediaPermission) {
                            Text("Hiện ảnh & video gần đây")
                        }
                    } else if (state.recentMedia.isEmpty()) {
                        Text(
                            text = "Chưa có ảnh/video gần đây trong hồ sơ này.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.recentMedia, key = { it.uri.toString() }) { media ->
                                QuickMediaTile(
                                    item = media,
                                    selected = media.uri in state.selectedMediaUris,
                                    onClick = { onToggleMediaSelect(media.uri) }
                                )
                            }
                        }
                        if (state.selectedMediaUris.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(onClick = onClearMediaSelection) {
                                    Text("Bỏ chọn")
                                }
                                Button(
                                    onClick = onSendSelectedMedia,
                                    enabled = hasOpposite,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Send, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Gửi ${state.selectedMediaUris.size} tệp ($directionText)")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tip card for Share sheet
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Mẹo nhanh: Từ bất kỳ app nào (Thư viện, Zalo, Telegram, Chrome...), bấm Chia sẻ → chọn \"DualWork Shuttle\" để gửi thẳng sang hồ sơ đối diện.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        // History header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lịch sử chuyển file (${state.transferHistory.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (state.transferHistory.isNotEmpty()) {
                    IconButton(onClick = onClearHistory) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Xóa lịch sử")
                    }
                }
            }
        }

        if (state.transferHistory.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Chưa có giao dịch chuyển file nào trong hồ sơ này.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(state.transferHistory, key = { it.id }) { record ->
                TransferHistoryRow(record = record, onOpen = { onOpenHistoryRecord(record) })
            }
        }
    }
}

@Composable
private fun QuickMediaTile(
    item: MediaQuickItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        modifier = Modifier
            .width(128.dp)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.isVideo) Icons.Rounded.VideoLibrary else Icons.Rounded.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = Formatters.formatBytes(item.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TransferHistoryRow(
    record: TransferRecord,
    onOpen: () -> Unit
) {
    val dateStr = SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(record.timestampMillis))
    Surface(
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (record.mimeType.startsWith("image/")) {
                    Icons.Rounded.Image
                } else if (record.mimeType.startsWith("video/")) {
                    Icons.Rounded.VideoLibrary
                } else {
                    Icons.Rounded.InsertDriveFile
                },
                contentDescription = null,
                tint = if (record.success) SuccessGreen else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${record.directionLabel} • ${Formatters.formatBytes(record.sizeBytes)} • $dateStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = record.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (record.success) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                )
            }
            if (record.savedUri != null && record.success) {
                IconButton(onClick = onOpen) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Mở tệp")
                }
            }
        }
    }
}
