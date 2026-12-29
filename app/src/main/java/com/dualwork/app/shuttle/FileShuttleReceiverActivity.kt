package com.dualwork.app.shuttle

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.dualwork.app.bridge.CrossProfileActions
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.data.ShuttleTargetFolder
import kotlinx.coroutines.launch

/**
 * Accepts ACTION_SEND, ACTION_SEND_MULTIPLE, and ACTION_SHUTTLE_RECEIVE.
 * - From internal shuttle action: saves directly into Downloads/DualWork or Pictures/DualWork.
 * - From system Share Sheet: saves locally OR forwards straight to the opposite profile.
 */
class FileShuttleReceiverActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uris = extractUris(intent)
        if (uris.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy tệp hoặc ảnh được chia sẻ.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val prefs = DualWorkPrefs(this)
        val folderRaw = intent.getStringExtra(CrossProfileActions.EXTRA_TARGET_FOLDER)
        val targetFolder = folderRaw?.let {
            runCatching { ShuttleTargetFolder.valueOf(it) }.getOrNull()
        } ?: prefs.shuttleTarget.value

        if (intent.action == CrossProfileActions.ACTION_SHUTTLE_RECEIVE) {
            val sourceProfile = intent.getStringExtra(CrossProfileActions.EXTRA_SOURCE_PROFILE)
                ?: if (ProfileManager.isWorkProfileOwner(this)) "Cá nhân" else "Công việc"
            lifecycleScope.launch {
                val results = FileShuttleManager.saveIncomingUris(
                    context = this@FileShuttleReceiverActivity,
                    uris = uris,
                    targetFolder = targetFolder,
                    sourceProfileLabel = sourceProfile
                )
                val ok = results.count { it.success }
                Toast.makeText(
                    this@FileShuttleReceiverActivity,
                    if (ok > 0) "Đã lưu $ok tệp vào ${results.first { it.success }.targetFolder}"
                    else "Chuyển tệp thất bại: ${results.firstOrNull()?.note.orEmpty()}",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
        } else {
            // Came from external app Share Sheet -> forward to opposite profile if one exists!
            if (ProfileManager.findOtherProfileHandle(this) != null) {
                val forwarded = FileShuttleManager.sendFilesToOppositeProfile(this, uris, targetFolder)
                Toast.makeText(
                    this,
                    if (forwarded) "Đang chuyển ${uris.size} tệp sang hồ sơ đối diện..."
                    else "Không gửi được qua hồ sơ đối diện. Hãy kiểm tra bộ lọc cross-profile.",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            } else {
                // Save into local shuttle folder as fallback.
                lifecycleScope.launch {
                    val sourceProfile = if (ProfileManager.isWorkProfileOwner(this@FileShuttleReceiverActivity)) {
                        "Công việc"
                    } else {
                        "Cá nhân"
                    }
                    FileShuttleManager.saveIncomingUris(
                        context = this@FileShuttleReceiverActivity,
                        uris = uris,
                        targetFolder = targetFolder,
                        sourceProfileLabel = sourceProfile
                    )
                    Toast.makeText(
                        this@FileShuttleReceiverActivity,
                        "Đã lưu ${uris.size} tệp vào ${targetFolder.label}",
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                }
            }
        }
    }

    private fun extractUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val result = linkedSetOf<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val single = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                }
                single?.let(result::add)
            }
            Intent.ACTION_SEND_MULTIPLE, CrossProfileActions.ACTION_SHUTTLE_RECEIVE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
                }
                list?.forEach(result::add)
            }
        }
        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let(result::add)
            }
        }
        return result.toList()
    }
}
