package com.dualwork.app.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dualwork.app.admin.PolicyConfigurator
import com.dualwork.app.bridge.CrossProfileActions
import com.dualwork.app.cloner.AppCloner
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.AppEntry
import com.dualwork.app.data.AppStatusFilter
import com.dualwork.app.data.AutoPausePreset
import com.dualwork.app.data.DailyPauseSchedule
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.data.FreezeMode
import com.dualwork.app.data.MediaQuickItem
import com.dualwork.app.data.NativeFeatureCheck
import com.dualwork.app.data.PrivacyState
import com.dualwork.app.data.ProfileMode
import com.dualwork.app.data.ProvisioningEligibility
import com.dualwork.app.data.ShuttleTargetFolder
import com.dualwork.app.data.ThemeMode
import com.dualwork.app.data.TransferRecord
import com.dualwork.app.freezer.AppFreezer
import com.dualwork.app.freezer.ScreenOffMonitorService
import com.dualwork.app.freezer.WorkProfileToggleHelper
import com.dualwork.app.scheduler.AutoPauseScheduler
import com.dualwork.app.shuttle.FileShuttleManager
import com.dualwork.app.widget.WorkProfileWidgetProvider
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val profileMode: ProfileMode = ProfileMode.PERSONAL_NO_WORK,
    val profileName: String = "Công việc",
    val eligibility: ProvisioningEligibility = ProvisioningEligibility(true, "", ""),
    val isLoadingApps: Boolean = false,
    val includeSystemApps: Boolean = false,
    val personalSearch: String = "",
    val workSearch: String = "",
    val workFilter: AppStatusFilter = AppStatusFilter.ALL,
    val personalApps: List<AppEntry> = emptyList(),
    val workApps: List<AppEntry> = emptyList(),
    val selectedWorkPackages: Set<String> = emptySet(),
    val isMultiSelectWork: Boolean = false,
    val isWorkPaused: Boolean = false,
    val freezeMode: FreezeMode = FreezeMode.HIDE,
    val autoRefreezeScreenOff: Boolean = false,
    val autoPausePreset: AutoPausePreset = AutoPausePreset.OFF,
    val autoPauseOnScreenOff: Boolean = false,
    val dailySchedule: DailyPauseSchedule = DailyPauseSchedule(),
    val privacyState: PrivacyState = PrivacyState(),
    val healthChecks: List<NativeFeatureCheck> = emptyList(),
    val shuttleTarget: ShuttleTargetFolder = ShuttleTargetFolder.DOWNLOADS,
    val recentMedia: List<MediaQuickItem> = emptyList(),
    val selectedMediaUris: Set<Uri> = emptySet(),
    val transferHistory: List<TransferRecord> = emptyList(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val isCloningPackage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = DualWorkPrefs(appContext)

    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        observePrefs()
        refreshAll()
    }

    private fun observePrefs() {
        viewModelScope.launch {
            prefs.themeMode.collect { v -> _state.update { it.copy(themeMode = v) } }
        }
        viewModelScope.launch {
            prefs.dynamicColor.collect { v -> _state.update { it.copy(dynamicColor = v) } }
        }
        viewModelScope.launch {
            prefs.freezeMode.collect { v -> _state.update { it.copy(freezeMode = v) } }
        }
        viewModelScope.launch {
            prefs.autoRefreezeScreenOff.collect { v -> _state.update { it.copy(autoRefreezeScreenOff = v) } }
        }
        viewModelScope.launch {
            prefs.autoPausePreset.collect { v -> _state.update { it.copy(autoPausePreset = v) } }
        }
        viewModelScope.launch {
            prefs.autoPauseOnScreenOff.collect { v -> _state.update { it.copy(autoPauseOnScreenOff = v) } }
        }
        viewModelScope.launch {
            prefs.dailySchedule.collect { v -> _state.update { it.copy(dailySchedule = v) } }
        }
        viewModelScope.launch {
            prefs.isWorkPaused.collect { v -> _state.update { it.copy(isWorkPaused = v) } }
        }
        viewModelScope.launch {
            prefs.shuttleTarget.collect { v -> _state.update { it.copy(shuttleTarget = v) } }
        }
        viewModelScope.launch {
            prefs.transferHistory.collect { v -> _state.update { it.copy(transferHistory = v) } }
        }
        viewModelScope.launch {
            prefs.profileName.collect { v -> _state.update { it.copy(profileName = v) } }
        }
    }

    fun refreshAll() {
        val mode = ProfileManager.detectProfileMode(appContext)
        val eligibility = ProfileManager.checkProvisioningEligibility(appContext)
        val privacy = PolicyConfigurator.readPrivacyState(appContext)
        val checks = PolicyConfigurator.runNativeFeatureHealthCheck(appContext)
        val paused = if (mode == ProfileMode.WORK) {
            prefs.isWorkPaused.value
        } else {
            ProfileManager.isManagedProfileQuiet(appContext) || prefs.isWorkPaused.value
        }

        _state.update {
            it.copy(
                profileMode = mode,
                eligibility = eligibility,
                privacyState = privacy,
                healthChecks = checks,
                isWorkPaused = paused
            )
        }
        refreshApps()
    }

    fun refreshApps() {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingApps = true) }
            val includeSys = _state.value.includeSystemApps
            val mode = ProfileManager.detectProfileMode(appContext)
            val personal = if (mode != ProfileMode.WORK) {
                AppCloner.loadPersonalApps(appContext, includeSys)
            } else {
                emptyList()
            }
            val work = if (mode != ProfileMode.PERSONAL_NO_WORK) {
                AppCloner.loadWorkApps(appContext, includeSys)
            } else {
                emptyList()
            }
            _state.update {
                it.copy(
                    profileMode = mode,
                    personalApps = personal,
                    workApps = work,
                    isLoadingApps = false,
                    selectedWorkPackages = it.selectedWorkPackages.intersect(work.map { e -> e.packageName }.toSet())
                )
            }
            WorkProfileWidgetProvider.refreshAll(appContext)
        }
    }

    fun refreshRecentMedia() {
        viewModelScope.launch {
            val media = FileShuttleManager.loadRecentMedia(appContext, limit = 30)
            _state.update { it.copy(recentMedia = media) }
        }
    }

    fun setIncludeSystemApps(include: Boolean) {
        _state.update { it.copy(includeSystemApps = include) }
        refreshApps()
    }

    fun setPersonalSearch(query: String) {
        _state.update { it.copy(personalSearch = query) }
    }

    fun setWorkSearch(query: String) {
        _state.update { it.copy(workSearch = query) }
    }

    fun setWorkFilter(filter: AppStatusFilter) {
        _state.update { it.copy(workFilter = filter) }
    }

    fun toggleMultiSelectWork() {
        _state.update {
            it.copy(
                isMultiSelectWork = !it.isMultiSelectWork,
                selectedWorkPackages = if (it.isMultiSelectWork) emptySet() else it.selectedWorkPackages
            )
        }
    }

    fun toggleSelectWorkPackage(pkg: String) {
        _state.update {
            val next = if (pkg in it.selectedWorkPackages) {
                it.selectedWorkPackages - pkg
            } else {
                it.selectedWorkPackages + pkg
            }
            it.copy(selectedWorkPackages = next)
        }
    }

    fun selectAllFilteredWorkPackages(packages: List<String>) {
        _state.update { it.copy(selectedWorkPackages = packages.toSet(), isMultiSelectWork = true) }
    }

    fun cloneApp(entry: AppEntry) {
        val mode = _state.value.profileMode
        if (mode == ProfileMode.PERSONAL_NO_WORK) {
            emit("Hãy tạo Hồ sơ công việc ở tab \"Công việc\" trước khi nhân bản ứng dụng.")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isCloningPackage = entry.packageName) }
            if (mode == ProfileMode.WORK) {
                val msg = AppCloner.cloneAppIntoWork(appContext, entry.packageName)
                emit(msg)
                refreshApps()
            } else {
                val sent = AppCloner.requestCloneFromPersonal(appContext, entry.packageName, entry.label)
                if (!sent) {
                    emit("Không thể chuyển lệnh sang Hồ sơ công việc. Hãy mở DualWork bản Công việc.")
                }
            }
            _state.update { it.copy(isCloningPackage = null) }
        }
    }

    fun installLocalApks(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val mode = _state.value.profileMode
        if (mode == ProfileMode.PERSONAL_NO_WORK) {
            emit("Hãy tạo Hồ sơ công việc trước khi cài APK riêng vào Công việc.")
            return
        }
        viewModelScope.launch {
            if (mode == ProfileMode.WORK) {
                val result = runCatching { AppCloner.installApksIntoWork(appContext, uris) }
                    .getOrElse { "Lỗi cài APK: ${it.message}" }
                emit(result)
            } else {
                val ok = AppCloner.requestInstallApksFromPersonal(appContext, uris)
                emit(
                    if (ok) "Đang mở trình cài đặt APK trong Hồ sơ công việc..."
                    else "Không gửi được file APK sang Hồ sơ công việc."
                )
            }
        }
    }

    fun openWorkApp(pkg: String) {
        if (!ProfileManager.launchAppInWork(appContext, pkg)) {
            emit("Ứng dụng có thể đang bị đóng băng hoặc chưa sẵn sàng.")
        }
    }

    fun toggleFreezeApp(entry: AppEntry) {
        val ok = if (entry.isFrozen) {
            AppFreezer.unfreezeApp(appContext, entry.packageName)
        } else {
            AppFreezer.freezeApp(appContext, entry.packageName, prefs.freezeMode.value)
        }
        if (ok) {
            emit(
                if (entry.isFrozen) "Đã mở băng ${entry.label}"
                else "Đã đóng băng ${entry.label}"
            )
            refreshApps()
        } else {
            emit("Không thực hiện được với ${entry.label}. Hãy mở DualWork bản Công việc nếu bị hạn chế.")
        }
    }

    fun batchFreezeSelected() {
        val targets = _state.value.selectedWorkPackages
        if (targets.isEmpty()) return
        if (!ProfileManager.isWorkProfileOwner(appContext)) {
            emit("Hãy mở DualWork bên Hồ sơ công việc để đóng băng hàng loạt.")
            return
        }
        val count = AppFreezer.batchFreeze(appContext, targets, prefs.freezeMode.value)
        emit("Đã đóng băng $count ứng dụng.")
        _state.update { it.copy(selectedWorkPackages = emptySet(), isMultiSelectWork = false) }
        refreshApps()
    }

    fun batchUnfreezeAll() {
        if (!ProfileManager.isWorkProfileOwner(appContext)) {
            val ok = CrossProfileActions.forwardToOppositeProfile(
                appContext,
                Intent(CrossProfileActions.ACTION_BATCH_TOGGLE_PAUSE).apply {
                    putExtra(CrossProfileActions.EXTRA_PAUSE_TARGET, false)
                }
            )
            emit(
                if (ok) "Đã gửi lệnh mở băng toàn bộ sang Hồ sơ công việc."
                else "Hãy mở DualWork bên Hồ sơ công việc để mở băng tất cả."
            )
            return
        }
        val frozen = _state.value.workApps.filter { it.isFrozen }.map { it.packageName }
        val count = AppFreezer.batchUnfreeze(appContext, frozen)
        prefs.setWorkPaused(false)
        emit("Đã mở băng $count ứng dụng.")
        refreshApps()
    }

    fun batchFreezeAllUserApps() {
        if (!ProfileManager.isWorkProfileOwner(appContext)) {
            toggleWorkProfilePause(true)
            return
        }
        val userPkgs = _state.value.workApps.filter { !it.isSystemApp && !it.isFrozen }.map { it.packageName }
        val count = AppFreezer.batchFreeze(appContext, userPkgs, prefs.freezeMode.value)
        emit("Đã đóng băng $count ứng dụng người dùng.")
        refreshApps()
    }

    fun pinUnfreezeShortcut(entry: AppEntry) {
        val autoRefreeze = prefs.autoRefreezeScreenOff.value || entry.isAutoRefreeze
        val ok = AppFreezer.pinUnfreezeShortcut(appContext, entry.packageName, entry.label, autoRefreeze)
        emit(
            if (ok) "Đã gửi yêu cầu ghim shortcut tự rã đông cho ${entry.label}."
            else "Launcher hiện tại không hỗ trợ ghim shortcut."
        )
    }

    fun toggleAutoRefreezeForApp(entry: AppEntry) {
        if (entry.isAutoRefreeze) {
            prefs.removeAutoRefreezePackage(entry.packageName)
            emit("Đã tắt tự đóng băng lại cho ${entry.label}.")
        } else {
            prefs.addAutoRefreezePackage(entry.packageName)
            emit("Đã bật tự đóng băng lại cho ${entry.label} khi dùng shortcut.")
        }
        refreshApps()
    }

    fun uninstallWorkApp(entry: AppEntry) {
        if (!AppCloner.uninstallWorkApp(appContext, entry.packageName)) {
            emit("Không mở được hộp thoại gỡ cài đặt cho ${entry.label}.")
        }
    }

    fun toggleWorkProfilePause(pause: Boolean) {
        val msg = WorkProfileToggleHelper.setWorkPaused(appContext, pause)
        emit(msg)
        WorkProfileWidgetProvider.refreshAll(appContext)
        refreshApps()
    }

    fun switchOppositeProfileApp() {
        if (!ProfileManager.openOppositeProfileApp(appContext)) {
            emit("Không tìm thấy DualWork ở hồ sơ đối diện.")
        }
    }

    fun setShuttleTarget(target: ShuttleTargetFolder) {
        prefs.setShuttleTarget(target)
    }

    fun toggleMediaSelection(uri: Uri) {
        _state.update {
            val next = if (uri in it.selectedMediaUris) it.selectedMediaUris - uri else it.selectedMediaUris + uri
            it.copy(selectedMediaUris = next)
        }
    }

    fun clearMediaSelection() {
        _state.update { it.copy(selectedMediaUris = emptySet()) }
    }

    fun sendFilesToOpposite(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (_state.value.profileMode == ProfileMode.PERSONAL_NO_WORK) {
            emit("Chưa có Hồ sơ công việc để gửi tệp.")
            return
        }
        val ok = FileShuttleManager.sendFilesToOppositeProfile(appContext, uris, prefs.shuttleTarget.value)
        if (ok) {
            emit("Đang chuyển ${uris.size} tệp sang hồ sơ đối diện...")
            _state.update { it.copy(selectedMediaUris = emptySet()) }
        } else {
            emit("Không gửi được tệp. Hãy đảm bảo DualWork bên Công việc đã hoàn tất thiết lập.")
        }
    }

    fun clearTransferHistory() {
        prefs.clearTransferHistory()
        emit("Đã xóa lịch sử chuyển file.")
    }

    fun setFreezeMode(mode: FreezeMode) {
        prefs.setFreezeMode(mode)
    }

    fun setAutoRefreezeScreenOff(enabled: Boolean) {
        prefs.setAutoRefreezeScreenOff(enabled)
        ScreenOffMonitorService.startIfNeeded(appContext)
    }

    fun setAutoPausePreset(preset: AutoPausePreset) {
        prefs.setAutoPausePreset(preset)
        AutoPauseScheduler.scheduleTimerPause(appContext, preset)
        emit(
            if (preset == AutoPausePreset.OFF) "Đã tắt hẹn giờ tự tạm dừng."
            else "Sẽ tự tạm dừng Hồ sơ công việc ${preset.label.lowercase()}."
        )
    }

    fun setAutoPauseOnScreenOff(enabled: Boolean) {
        prefs.setAutoPauseOnScreenOff(enabled)
        ScreenOffMonitorService.startIfNeeded(appContext)
        emit(
            if (enabled) "Sẽ tự tạm dừng Hồ sơ công việc khi tắt màn hình."
            else "Đã tắt tự tạm dừng khi tắt màn hình."
        )
    }

    fun setDailySchedule(schedule: DailyPauseSchedule) {
        prefs.setDailySchedule(schedule)
        AutoPauseScheduler.scheduleDailyPause(appContext, schedule)
        emit(
            if (schedule.enabled) {
                String.format("Đã đặt lịch tạm dừng hàng ngày lúc %02d:%02d.", schedule.pauseHour, schedule.pauseMinute)
            } else {
                "Đã tắt lịch tạm dừng hàng ngày."
            }
        )
    }

    fun updatePrivacy(transform: (PrivacyState) -> PrivacyState) {
        val next = transform(_state.value.privacyState)
        _state.update { it.copy(privacyState = next) }
        if (ProfileManager.isWorkProfileOwner(appContext)) {
            PolicyConfigurator.applyPrivacyState(appContext, next)
            _state.update { it.copy(healthChecks = PolicyConfigurator.runNativeFeatureHealthCheck(appContext)) }
            emit("Đã cập nhật chính sách quyền riêng tư.")
        } else {
            val intent = Intent(CrossProfileActions.ACTION_UPDATE_PRIVACY).apply {
                putExtra(CrossProfileActions.EXTRA_CALLER_ID, next.crossProfileCallerIdEnabled)
                putExtra(CrossProfileActions.EXTRA_CONTACTS_SEARCH, next.crossProfileContactsSearchEnabled)
                putExtra(CrossProfileActions.EXTRA_CLIPBOARD, next.clipboardSharingEnabled)
                putExtra(CrossProfileActions.EXTRA_SHARE_IN, next.shareIntoWorkEnabled)
                putExtra(CrossProfileActions.EXTRA_STRICT_PERMS, next.strictPermissionPolicyEnabled)
                putExtra(CrossProfileActions.EXTRA_BLOCK_USB, next.blockUsbFileTransfer)
            }
            val ok = CrossProfileActions.forwardToOppositeProfile(appContext, intent)
            emit(
                if (ok) "Đã gửi cấu hình quyền riêng tư sang Hồ sơ công việc để xác nhận."
                else "Hãy mở DualWork bản Công việc để áp dụng cài đặt này."
            )
        }
    }

    fun reapplyNativeFriendlyDefaults() {
        if (!ProfileManager.isWorkProfileOwner(appContext)) {
            emit("Hãy mở DualWork bản Công việc để áp dụng lại bộ lọc và quyền gốc.")
            return
        }
        PolicyConfigurator.applyInitialSetup(appContext)
        refreshAll()
        emit("Đã khôi phục toàn bộ tính năng gốc & bộ lọc chia sẻ hai chiều.")
    }

    fun renameWorkProfile(newName: String) {
        val ok = PolicyConfigurator.renameProfile(appContext, newName)
        emit(
            if (ok) "Đã đổi tên Hồ sơ công việc thành \"$newName\"."
            else "Đã lưu tên cục bộ. Mở bản Công việc để cập nhật lên hệ thống."
        )
        WorkProfileWidgetProvider.refreshAll(appContext)
    }

    fun wipeWorkProfile() {
        if (ProfileManager.isWorkProfileOwner(appContext)) {
            PolicyConfigurator.wipeWorkProfile(appContext)
        } else {
            val ok = CrossProfileActions.forwardToOppositeProfile(
                appContext,
                Intent(CrossProfileActions.ACTION_REQUEST_WIPE)
            )
            if (!ok) {
                emit("Hãy mở DualWork bên Hồ sơ công việc để xóa hồ sơ an toàn.")
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) = prefs.setThemeMode(mode)
    fun setDynamicColor(enabled: Boolean) = prefs.setDynamicColor(enabled)

    fun emit(message: String) {
        _messages.tryEmit(message)
    }
}
