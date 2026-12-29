package com.dualwork.app.bridge

import android.app.AlertDialog
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.dualwork.app.admin.PolicyConfigurator
import com.dualwork.app.cloner.AppCloner
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.data.PrivacyState
import com.dualwork.app.freezer.AppFreezer
import com.dualwork.app.freezer.WorkProfileToggleHelper
import com.dualwork.app.widget.WorkProfileWidgetProvider
import kotlinx.coroutines.launch

/**
 * Receives cross-profile bridge intents routed from Personal Profile into Work Profile
 * where DevicePolicyManager profile owner APIs are available.
 */
class CrossProfileCommandActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!ProfileManager.isWorkProfileOwner(this)) {
            Toast.makeText(
                this,
                "Hành động này cần chạy trong DualWork (Hồ sơ công việc).",
                Toast.LENGTH_LONG
            ).show()
            finish()
            return
        }

        handleAction(intent?.action ?: "")
    }

    private fun handleAction(action: String) {
        val prefs = DualWorkPrefs(this)
        when (action) {
            CrossProfileActions.ACTION_CLONE_APP -> {
                val pkg = intent.getStringExtra(CrossProfileActions.EXTRA_PACKAGE_NAME)
                val label = intent.getStringExtra(CrossProfileActions.EXTRA_APP_LABEL) ?: pkg.orEmpty()
                val apkUris = readUriList(CrossProfileActions.EXTRA_APK_URIS)
                if (pkg.isNullOrBlank()) {
                    finish()
                    return
                }
                showProgressAndRun("Đang nhân bản $label sang Công việc...") {
                    AppCloner.cloneAppIntoWork(
                        context = this,
                        packageName = pkg,
                        fallbackApkUris = apkUris
                    )
                }
            }

            CrossProfileActions.ACTION_INSTALL_APK_IN_WORK -> {
                val apkUris = readUriList(CrossProfileActions.EXTRA_APK_URIS)
                if (apkUris.isEmpty()) {
                    Toast.makeText(this, "Không nhận được file APK.", Toast.LENGTH_SHORT).show()
                    finish()
                    return
                }
                showProgressAndRun("Đang cài file APK vào Hồ sơ công việc...") {
                    AppCloner.installApksIntoWork(this, apkUris)
                }
            }

            CrossProfileActions.ACTION_FREEZE_APP -> {
                val pkg = intent.getStringExtra(CrossProfileActions.EXTRA_PACKAGE_NAME) ?: run {
                    finish()
                    return
                }
                val ok = AppFreezer.freezeApp(this, pkg, prefs.freezeMode.value)
                Toast.makeText(
                    this,
                    if (ok) "Đã đóng băng $pkg" else "Không thể đóng băng $pkg",
                    Toast.LENGTH_SHORT
                ).show()
                WorkProfileWidgetProvider.refreshAll(this)
                finish()
            }

            CrossProfileActions.ACTION_UNFREEZE_APP -> {
                val pkg = intent.getStringExtra(CrossProfileActions.EXTRA_PACKAGE_NAME) ?: run {
                    finish()
                    return
                }
                val ok = AppFreezer.unfreezeApp(this, pkg)
                Toast.makeText(
                    this,
                    if (ok) "Đã mở băng $pkg" else "Không thể mở băng $pkg",
                    Toast.LENGTH_SHORT
                ).show()
                WorkProfileWidgetProvider.refreshAll(this)
                finish()
            }

            CrossProfileActions.ACTION_BATCH_TOGGLE_PAUSE -> {
                val targetPause = if (intent.hasExtra(CrossProfileActions.EXTRA_PAUSE_TARGET)) {
                    intent.getBooleanExtra(CrossProfileActions.EXTRA_PAUSE_TARGET, false)
                } else {
                    !prefs.isWorkPaused.value
                }
                val msg = WorkProfileToggleHelper.setWorkPaused(this, targetPause)
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                WorkProfileWidgetProvider.refreshAll(this)
                finish()
            }

            CrossProfileActions.ACTION_PIN_UNFREEZE_SHORTCUT -> {
                val pkg = intent.getStringExtra(CrossProfileActions.EXTRA_PACKAGE_NAME) ?: run {
                    finish()
                    return
                }
                val label = intent.getStringExtra(CrossProfileActions.EXTRA_APP_LABEL) ?: pkg
                val autoRefreeze = intent.getBooleanExtra(
                    CrossProfileActions.EXTRA_AUTO_REFREEZE,
                    prefs.autoRefreezeScreenOff.value
                )
                val ok = AppFreezer.pinUnfreezeShortcut(this, pkg, label, autoRefreeze)
                Toast.makeText(
                    this,
                    if (ok) "Đã yêu cầu ghim shortcut tự rã đông cho $label" else "Launcher không hỗ trợ ghim shortcut",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }

            CrossProfileActions.ACTION_UPDATE_PRIVACY -> {
                val state = PrivacyState(
                    crossProfileCallerIdEnabled = intent.getBooleanExtra(CrossProfileActions.EXTRA_CALLER_ID, true),
                    crossProfileContactsSearchEnabled = intent.getBooleanExtra(CrossProfileActions.EXTRA_CONTACTS_SEARCH, true),
                    clipboardSharingEnabled = intent.getBooleanExtra(CrossProfileActions.EXTRA_CLIPBOARD, true),
                    shareIntoWorkEnabled = intent.getBooleanExtra(CrossProfileActions.EXTRA_SHARE_IN, true),
                    strictPermissionPolicyEnabled = intent.getBooleanExtra(CrossProfileActions.EXTRA_STRICT_PERMS, false),
                    blockUsbFileTransfer = intent.getBooleanExtra(CrossProfileActions.EXTRA_BLOCK_USB, false)
                )
                AlertDialog.Builder(this)
                    .setTitle("Cập nhật cài đặt quyền riêng tư")
                    .setMessage("Áp dụng cấu hình quyền riêng tư mới cho Hồ sơ công việc?")
                    .setPositiveButton("Áp dụng") { _, _ ->
                        val ok = PolicyConfigurator.applyPrivacyState(this, state)
                        Toast.makeText(
                            this,
                            if (ok) "Đã cập nhật chính sách quyền riêng tư!" else "Cập nhật thất bại",
                            Toast.LENGTH_SHORT
                        ).show()
                        finish()
                    }
                    .setNegativeButton("Hủy") { _, _ -> finish() }
                    .setOnCancelListener { finish() }
                    .show()
            }

            CrossProfileActions.ACTION_REQUEST_WIPE -> {
                showTwoStepWipeDialog()
            }

            else -> finish()
        }
    }

    private fun readUriList(extraKey: String): List<Uri> {
        val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(extraKey, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(extraKey)
        }
        if (!list.isNullOrEmpty()) return list
        val clip = intent.clipData ?: return emptyList()
        return buildList {
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { add(it) }
            }
        }
    }

    private fun showProgressAndRun(
        title: String,
        block: suspend () -> String
    ) {
        val dialog = AlertDialog.Builder(this)
            .setTitle("DualWork (Công việc)")
            .setMessage(title)
            .setCancelable(false)
            .show()
        lifecycleScope.launch {
            val result = block()
            dialog.dismiss()
            Toast.makeText(this@CrossProfileCommandActivity, result, Toast.LENGTH_LONG).show()
            WorkProfileWidgetProvider.refreshAll(this@CrossProfileCommandActivity)
            finish()
        }
    }

    private fun showTwoStepWipeDialog() {
        AlertDialog.Builder(this)
            .setTitle("Xóa Hồ sơ công việc? (Bước 1/2)")
            .setMessage(
                "Toàn bộ ứng dụng và dữ liệu bên trong Hồ sơ công việc sẽ bị xóa vĩnh viễn.\n\n" +
                    "Dữ liệu Hồ sơ cá nhân KHÔNG bị ảnh hưởng. Hãy chắc chắn đã chuyển hết file quan trọng về Cá nhân trước."
            )
            .setPositiveButton("Tiếp tục") { _, _ -> showWipeConfirmStep2() }
            .setNegativeButton("Hủy") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun showWipeConfirmStep2() {
        val input = EditText(this).apply {
            hint = "Nhập XOA để xác nhận"
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (20 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, 0)
            addView(TextView(context).apply {
                text = "Nhập chính xác chữ XOA (không dấu) để xóa toàn bộ Hồ sơ công việc:"
            })
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle("Xác nhận lần cuối (Bước 2/2)")
            .setView(container)
            .setPositiveButton("Xóa vĩnh viễn") { _, _ ->
                if (input.text.toString().trim().equals("XOA", ignoreCase = true)) {
                    PolicyConfigurator.wipeWorkProfile(this)
                } else {
                    Toast.makeText(this, "Mã xác nhận không khớp. Đã hủy.", Toast.LENGTH_SHORT).show()
                }
                finish()
            }
            .setNegativeButton("Hủy") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }
}
