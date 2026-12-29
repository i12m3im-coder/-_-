package com.dualwork.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class DualWorkPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(prefs.getBoolean(KEY_DYNAMIC_COLOR, true))
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _freezeMode = MutableStateFlow(loadFreezeMode())
    val freezeMode: StateFlow<FreezeMode> = _freezeMode.asStateFlow()

    private val _autoRefreezeScreenOff =
        MutableStateFlow(prefs.getBoolean(KEY_AUTO_REFREEZE_SCREEN_OFF, false))
    val autoRefreezeScreenOff: StateFlow<Boolean> = _autoRefreezeScreenOff.asStateFlow()

    private val _autoPausePreset = MutableStateFlow(loadAutoPausePreset())
    val autoPausePreset: StateFlow<AutoPausePreset> = _autoPausePreset.asStateFlow()

    private val _autoPauseOnScreenOff =
        MutableStateFlow(prefs.getBoolean(KEY_AUTO_PAUSE_ON_SCREEN_OFF, false))
    val autoPauseOnScreenOff: StateFlow<Boolean> = _autoPauseOnScreenOff.asStateFlow()

    private val _dailySchedule = MutableStateFlow(loadDailySchedule())
    val dailySchedule: StateFlow<DailyPauseSchedule> = _dailySchedule.asStateFlow()

    private val _isWorkPaused = MutableStateFlow(prefs.getBoolean(KEY_WORK_PAUSED, false))
    val isWorkPaused: StateFlow<Boolean> = _isWorkPaused.asStateFlow()

    private val _transferHistory = MutableStateFlow(loadTransferHistory())
    val transferHistory: StateFlow<List<TransferRecord>> = _transferHistory.asStateFlow()

    private val _shuttleTarget = MutableStateFlow(loadShuttleTarget())
    val shuttleTarget: StateFlow<ShuttleTargetFolder> = _shuttleTarget.asStateFlow()

    private val _autoRefreezePackages = MutableStateFlow(loadStringSet(KEY_AUTO_REFREEZE_PKGS))
    val autoRefreezePackages: StateFlow<Set<String>> = _autoRefreezePackages.asStateFlow()

    private val _knownFrozenPackages = MutableStateFlow(loadStringSet(KEY_KNOWN_FROZEN_PKGS))
    val knownFrozenPackages: StateFlow<Set<String>> = _knownFrozenPackages.asStateFlow()

    private val _profileName = MutableStateFlow(prefs.getString(KEY_PROFILE_NAME, "Công việc") ?: "Công việc")
    val profileName: StateFlow<String> = _profileName.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
        _dynamicColor.value = enabled
    }

    fun setFreezeMode(mode: FreezeMode) {
        prefs.edit().putString(KEY_FREEZE_MODE, mode.name).apply()
        _freezeMode.value = mode
    }

    fun setAutoRefreezeScreenOff(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_REFREEZE_SCREEN_OFF, enabled).apply()
        _autoRefreezeScreenOff.value = enabled
    }

    fun setAutoPausePreset(preset: AutoPausePreset) {
        prefs.edit().putString(KEY_AUTO_PAUSE_PRESET, preset.name).apply()
        _autoPausePreset.value = preset
    }

    fun setAutoPauseOnScreenOff(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_PAUSE_ON_SCREEN_OFF, enabled).apply()
        _autoPauseOnScreenOff.value = enabled
    }

    fun setDailySchedule(schedule: DailyPauseSchedule) {
        prefs.edit()
            .putBoolean(KEY_DAILY_ENABLED, schedule.enabled)
            .putInt(KEY_DAILY_HOUR, schedule.pauseHour)
            .putInt(KEY_DAILY_MINUTE, schedule.pauseMinute)
            .apply()
        _dailySchedule.value = schedule
    }

    fun setWorkPaused(paused: Boolean) {
        prefs.edit().putBoolean(KEY_WORK_PAUSED, paused).apply()
        _isWorkPaused.value = paused
    }

    fun setShuttleTarget(target: ShuttleTargetFolder) {
        prefs.edit().putString(KEY_SHUTTLE_TARGET, target.name).apply()
        _shuttleTarget.value = target
    }

    fun setProfileName(name: String) {
        prefs.edit().putString(KEY_PROFILE_NAME, name).apply()
        _profileName.value = name
    }

    fun addAutoRefreezePackage(packageName: String) {
        val updated = _autoRefreezePackages.value + packageName
        saveStringSet(KEY_AUTO_REFREEZE_PKGS, updated)
        _autoRefreezePackages.value = updated
    }

    fun removeAutoRefreezePackage(packageName: String) {
        val updated = _autoRefreezePackages.value - packageName
        saveStringSet(KEY_AUTO_REFREEZE_PKGS, updated)
        _autoRefreezePackages.value = updated
    }

    fun setPendingRefreezeQueue(packages: Set<String>) {
        saveStringSet(KEY_PENDING_REFREEZE_QUEUE, packages)
    }

    fun getPendingRefreezeQueue(): Set<String> = loadStringSet(KEY_PENDING_REFREEZE_QUEUE)

    fun addPendingRefreezePackage(packageName: String) {
        val updated = getPendingRefreezeQueue() + packageName
        saveStringSet(KEY_PENDING_REFREEZE_QUEUE, updated)
    }

    fun clearPendingRefreezeQueue() {
        saveStringSet(KEY_PENDING_REFREEZE_QUEUE, emptySet())
    }

    fun updateKnownFrozenPackages(packages: Set<String>) {
        saveStringSet(KEY_KNOWN_FROZEN_PKGS, packages)
        _knownFrozenPackages.value = packages
    }

    fun savePrePauseSnapshot(packages: Set<String>) {
        saveStringSet(KEY_PRE_PAUSE_FROZEN_SNAPSHOT, packages)
    }

    fun getPrePauseSnapshot(): Set<String> = loadStringSet(KEY_PRE_PAUSE_FROZEN_SNAPSHOT)

    fun addTransferRecord(record: TransferRecord) {
        val updated = (listOf(record) + _transferHistory.value).take(50)
        persistTransferHistory(updated)
        _transferHistory.value = updated
    }

    fun clearTransferHistory() {
        prefs.edit().remove(KEY_TRANSFER_HISTORY).apply()
        _transferHistory.value = emptyList()
    }

    fun saveCachedPrivacyState(state: PrivacyState) {
        prefs.edit()
            .putBoolean("priv_caller_id", state.crossProfileCallerIdEnabled)
            .putBoolean("priv_contacts", state.crossProfileContactsSearchEnabled)
            .putBoolean("priv_clipboard", state.clipboardSharingEnabled)
            .putBoolean("priv_share_in", state.shareIntoWorkEnabled)
            .putBoolean("priv_strict", state.strictPermissionPolicyEnabled)
            .putBoolean("priv_usb", state.blockUsbFileTransfer)
            .apply()
    }

    fun loadCachedPrivacyState(): PrivacyState = PrivacyState(
        crossProfileCallerIdEnabled = prefs.getBoolean("priv_caller_id", true),
        crossProfileContactsSearchEnabled = prefs.getBoolean("priv_contacts", true),
        clipboardSharingEnabled = prefs.getBoolean("priv_clipboard", true),
        shareIntoWorkEnabled = prefs.getBoolean("priv_share_in", true),
        strictPermissionPolicyEnabled = prefs.getBoolean("priv_strict", false),
        blockUsbFileTransfer = prefs.getBoolean("priv_usb", false)
    )

    private fun loadThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    private fun loadFreezeMode(): FreezeMode {
        val raw = prefs.getString(KEY_FREEZE_MODE, FreezeMode.HIDE.name)
        return runCatching { FreezeMode.valueOf(raw ?: FreezeMode.HIDE.name) }
            .getOrDefault(FreezeMode.HIDE)
    }

    private fun loadAutoPausePreset(): AutoPausePreset {
        val raw = prefs.getString(KEY_AUTO_PAUSE_PRESET, AutoPausePreset.OFF.name)
        return runCatching { AutoPausePreset.valueOf(raw ?: AutoPausePreset.OFF.name) }
            .getOrDefault(AutoPausePreset.OFF)
    }

    private fun loadShuttleTarget(): ShuttleTargetFolder {
        val raw = prefs.getString(KEY_SHUTTLE_TARGET, ShuttleTargetFolder.DOWNLOADS.name)
        return runCatching { ShuttleTargetFolder.valueOf(raw ?: ShuttleTargetFolder.DOWNLOADS.name) }
            .getOrDefault(ShuttleTargetFolder.DOWNLOADS)
    }

    private fun loadDailySchedule(): DailyPauseSchedule = DailyPauseSchedule(
        enabled = prefs.getBoolean(KEY_DAILY_ENABLED, false),
        pauseHour = prefs.getInt(KEY_DAILY_HOUR, 18),
        pauseMinute = prefs.getInt(KEY_DAILY_MINUTE, 0)
    )

    private fun loadStringSet(key: String): Set<String> =
        prefs.getStringSet(key, emptySet())?.toSet() ?: emptySet()

    private fun saveStringSet(key: String, values: Set<String>) {
        prefs.edit().putStringSet(key, HashSet(values)).apply()
    }

    private fun loadTransferHistory(): List<TransferRecord> {
        val raw = prefs.getString(KEY_TRANSFER_HISTORY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        TransferRecord(
                            id = obj.optString("id"),
                            fileName = obj.optString("fileName"),
                            mimeType = obj.optString("mimeType", "*/*"),
                            sizeBytes = obj.optLong("sizeBytes", 0L),
                            directionLabel = obj.optString("directionLabel"),
                            targetFolder = obj.optString("targetFolder"),
                            timestampMillis = obj.optLong("timestampMillis", 0L),
                            savedUri = obj.optString("savedUri").takeIf { it.isNotBlank() },
                            success = obj.optBoolean("success", true),
                            note = obj.optString("note")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistTransferHistory(records: List<TransferRecord>) {
        val array = JSONArray()
        records.forEach { rec ->
            array.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("fileName", rec.fileName)
                    put("mimeType", rec.mimeType)
                    put("sizeBytes", rec.sizeBytes)
                    put("directionLabel", rec.directionLabel)
                    put("targetFolder", rec.targetFolder)
                    put("timestampMillis", rec.timestampMillis)
                    put("savedUri", rec.savedUri ?: "")
                    put("success", rec.success)
                    put("note", rec.note)
                }
            )
        }
        prefs.edit().putString(KEY_TRANSFER_HISTORY, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "dualwork_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_FREEZE_MODE = "freeze_mode"
        private const val KEY_AUTO_REFREEZE_SCREEN_OFF = "auto_refreeze_screen_off"
        private const val KEY_AUTO_PAUSE_PRESET = "auto_pause_preset"
        private const val KEY_AUTO_PAUSE_ON_SCREEN_OFF = "auto_pause_on_screen_off"
        private const val KEY_DAILY_ENABLED = "daily_pause_enabled"
        private const val KEY_DAILY_HOUR = "daily_pause_hour"
        private const val KEY_DAILY_MINUTE = "daily_pause_minute"
        private const val KEY_WORK_PAUSED = "work_paused"
        private const val KEY_TRANSFER_HISTORY = "transfer_history"
        private const val KEY_SHUTTLE_TARGET = "shuttle_target"
        private const val KEY_AUTO_REFREEZE_PKGS = "auto_refreeze_pkgs"
        private const val KEY_PENDING_REFREEZE_QUEUE = "pending_refreeze_queue"
        private const val KEY_KNOWN_FROZEN_PKGS = "known_frozen_pkgs"
        private const val KEY_PRE_PAUSE_FROZEN_SNAPSHOT = "pre_pause_frozen_snapshot"
        private const val KEY_PROFILE_NAME = "profile_name"
    }
}
