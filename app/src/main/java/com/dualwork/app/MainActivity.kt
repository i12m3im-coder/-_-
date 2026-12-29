package com.dualwork.app

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.dualwork.app.admin.DualWorkAdminReceiver
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.ProfileMode
import com.dualwork.app.freezer.WorkProfileToggleHelper
import com.dualwork.app.ui.MainViewModel
import com.dualwork.app.ui.screens.PersonalTabScreen
import com.dualwork.app.ui.screens.SettingsTabScreen
import com.dualwork.app.ui.screens.ShuttleTabScreen
import com.dualwork.app.ui.screens.WorkTabScreen
import com.dualwork.app.ui.theme.DualWorkTheme
import com.dualwork.app.widget.WorkProfileWidgetProvider

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialTab = if (ProfileManager.isWorkProfileOwner(this) ||
            intent.getBooleanExtra(DualWorkAdminReceiver.EXTRA_JUST_PROVISIONED, false)
        ) {
            1
        } else {
            0
        }

        setContent {
            val state by viewModel.state.collectAsState()
            DualWorkTheme(
                themeMode = state.themeMode,
                dynamicColor = state.dynamicColor
            ) {
                DualWorkRootScaffold(
                    viewModel = viewModel,
                    initialTab = initialTab,
                    onLaunchProvisioning = { startProvisioning ->
                        startProvisioning(ProfileManager.buildProvisioningIntent(this))
                    },
                    onPinWidget = { pinWorkProfileWidget() },
                    onOpenSystemWorkSettings = {
                        runCatching { startActivity(WorkProfileToggleHelper.buildSystemWorkSettingsIntent()) }
                    },
                    onOpenFileUri = { uriStr, mimeType ->
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(Uri.parse(uriStr), mimeType)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { startActivity(intent) }
                            .onFailure { viewModel.emit("Không tìm thấy ứng dụng để mở tệp này.") }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAll()
    }

    private fun pinWorkProfileWidget() {
        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, WorkProfileWidgetProvider::class.java)
        if (manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(provider, null, null)
            viewModel.emit("Đã gửi yêu cầu ghim Widget DualWork ra màn hình chính.")
        } else {
            viewModel.emit("Launcher không hỗ trợ ghim tự động. Hãy giữ màn hình chính → Widget → DualWork.")
        }
    }
}

private data class NavTab(val label: String, val icon: ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DualWorkRootScaffold(
    viewModel: MainViewModel,
    initialTab: Int,
    onLaunchProvisioning: ((Intent) -> Unit) -> Unit,
    onPinWidget: () -> Unit,
    onOpenSystemWorkSettings: () -> Unit,
    onOpenFileUri: (String, String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }

    val mediaPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    var hasMediaPermission by remember {
        mutableStateOf(
            mediaPermissions.any {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val mediaPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasMediaPermission = result.values.any { it }
        if (hasMediaPermission) {
            viewModel.refreshRecentMedia()
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* optional */ }

    val provisioningLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            viewModel.emit("Đã khởi tạo Hồ sơ công việc \"Công việc\" thành công!")
            viewModel.refreshAll()
            selectedTab = 1
        } else {
            viewModel.emit("Thiết lập Hồ sơ công việc đã hủy hoặc bị hệ thống từ chối.")
            viewModel.refreshAll()
        }
    }

    val apkPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.installLocalApks(uris)
        }
    }

    val shuttleMediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.sendFilesToOpposite(uris)
        }
    }

    val safCrossProfileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.sendFilesToOpposite(uris)
        }
    }

    LaunchedEffect(Unit) {
        if (hasMediaPermission) {
            viewModel.refreshRecentMedia()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val tabs = remember {
        listOf(
            NavTab("Cá nhân", Icons.Rounded.Person),
            NavTab("Công việc", Icons.Rounded.Work),
            NavTab("Chuyển file", Icons.Rounded.SwapHoriz),
            NavTab("Cài đặt", Icons.Rounded.Settings)
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "DualWork",
                            fontWeight = FontWeight.ExtraBold
                        )
                        val isWork = state.profileMode == ProfileMode.WORK
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isWork) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isWork) Icons.Rounded.Work else Icons.Rounded.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (isWork) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isWork) state.profileName else "Cá nhân",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isWork) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (state.profileMode != ProfileMode.PERSONAL_NO_WORK) {
                        IconButton(onClick = { viewModel.switchOppositeProfileApp() }) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = "Đổi hồ sơ")
                        }
                    }
                    IconButton(onClick = { viewModel.refreshAll() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> PersonalTabScreen(
                    state = state,
                    onSearchChange = viewModel::setPersonalSearch,
                    onToggleSystemApps = viewModel::setIncludeSystemApps,
                    onCloneApp = viewModel::cloneApp,
                    onOpenWorkApp = viewModel::openWorkApp,
                    onPickLocalApk = {
                        apkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
                    },
                    onSwitchToWorkDualWork = viewModel::switchOppositeProfileApp,
                    onGoToWorkTab = { selectedTab = 1 }
                )
                1 -> WorkTabScreen(
                    state = state,
                    onStartProvisioning = {
                        onLaunchProvisioning { intent ->
                            runCatching { provisioningLauncher.launch(intent) }
                                .onFailure { viewModel.emit("Thiết bị không hỗ trợ ACTION_PROVISION_MANAGED_PROFILE.") }
                        }
                    },
                    onSearchChange = viewModel::setWorkSearch,
                    onFilterChange = viewModel::setWorkFilter,
                    onToggleSystemApps = viewModel::setIncludeSystemApps,
                    onTogglePauseProfile = viewModel::toggleWorkProfilePause,
                    onToggleMultiSelect = viewModel::toggleMultiSelectWork,
                    onToggleSelectPkg = viewModel::toggleSelectWorkPackage,
                    onSelectAllFiltered = viewModel::selectAllFilteredWorkPackages,
                    onBatchFreezeSelected = viewModel::batchFreezeSelected,
                    onBatchFreezeAllUser = viewModel::batchFreezeAllUserApps,
                    onBatchUnfreezeAll = viewModel::batchUnfreezeAll,
                    onOpenApp = viewModel::openWorkApp,
                    onToggleFreeze = viewModel::toggleFreezeApp,
                    onPinShortcut = viewModel::pinUnfreezeShortcut,
                    onToggleAutoRefreeze = viewModel::toggleAutoRefreezeForApp,
                    onUninstallApp = viewModel::uninstallWorkApp,
                    onPickLocalApk = {
                        apkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
                    },
                    onSwitchToWorkDualWork = viewModel::switchOppositeProfileApp
                )
                2 -> ShuttleTabScreen(
                    state = state,
                    hasMediaPermission = hasMediaPermission,
                    onRequestMediaPermission = { mediaPermLauncher.launch(mediaPermissions) },
                    onSelectTargetFolder = viewModel::setShuttleTarget,
                    onPickMedia = {
                        shuttleMediaLauncher.launch(arrayOf("image/*", "video/*"))
                    },
                    onPickAnyFiles = {
                        shuttleMediaLauncher.launch(arrayOf("*/*"))
                    },
                    onOpenCrossProfileSaf = {
                        safCrossProfileLauncher.launch(arrayOf("*/*"))
                    },
                    onToggleMediaSelect = viewModel::toggleMediaSelection,
                    onSendSelectedMedia = {
                        viewModel.sendFilesToOpposite(state.selectedMediaUris.toList())
                    },
                    onClearMediaSelection = viewModel::clearMediaSelection,
                    onOpenHistoryRecord = { rec ->
                        rec.savedUri?.let { uri -> onOpenFileUri(uri, rec.mimeType) }
                    },
                    onClearHistory = viewModel::clearTransferHistory
                )
                3 -> SettingsTabScreen(
                    state = state,
                    onSwitchOppositeProfile = viewModel::switchOppositeProfileApp,
                    onRenameProfile = viewModel::renameWorkProfile,
                    onSetFreezeMode = viewModel::setFreezeMode,
                    onSetAutoRefreezeScreenOff = viewModel::setAutoRefreezeScreenOff,
                    onSetAutoPausePreset = viewModel::setAutoPausePreset,
                    onSetAutoPauseOnScreenOff = viewModel::setAutoPauseOnScreenOff,
                    onSetDailySchedule = viewModel::setDailySchedule,
                    onPinWidget = onPinWidget,
                    onOpenSystemWorkSettings = onOpenSystemWorkSettings,
                    onUpdatePrivacy = viewModel::updatePrivacy,
                    onReapplyNativeDefaults = viewModel::reapplyNativeFriendlyDefaults,
                    onSetThemeMode = viewModel::setThemeMode,
                    onSetDynamicColor = viewModel::setDynamicColor,
                    onConfirmWipeWorkProfile = viewModel::wipeWorkProfile
                )
            }
        }
    }
}
