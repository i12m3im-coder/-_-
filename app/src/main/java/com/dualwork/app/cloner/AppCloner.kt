package com.dualwork.app.cloner

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.dualwork.app.bridge.CrossProfileActions
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.AppEntry
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.freezer.AppFreezer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object AppCloner {

    suspend fun loadPersonalApps(
        context: Context,
        includeSystemApps: Boolean
    ): List<AppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val workLaunchable = ProfileManager.getWorkLaunchablePackages(context)
        val knownFrozen = DualWorkPrefs(context).knownFrozenPackages.value
        val allWorkSet = workLaunchable + knownFrozen

        val installed = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
        }.getOrDefault(emptyList())

        installed.asSequence()
            .filter { it.packageName != context.packageName }
            .filter { app ->
                val isSys = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isUpdatedSys = (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val hasLauncher = pm.getLaunchIntentForPackage(app.packageName) != null
                if (includeSystemApps) hasLauncher || !isSys else (!isSys || isUpdatedSys) && hasLauncher
            }
            .map { app ->
                val isSys = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val ver = runCatching {
                    pm.getPackageInfo(app.packageName, 0).versionName.orEmpty()
                }.getOrDefault("")
                AppEntry(
                    packageName = app.packageName,
                    label = pm.getApplicationLabel(app).toString(),
                    isSystemApp = isSys,
                    isClonedInWork = app.packageName in allWorkSet,
                    sizeBytes = computeApkSize(app),
                    versionName = ver
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    suspend fun loadWorkApps(
        context: Context,
        includeSystemApps: Boolean
    ): List<AppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val isWork = ProfileManager.isWorkProfileOwner(context)
        val prefs = DualWorkPrefs(context)
        val autoRefreezeSet = prefs.autoRefreezePackages.value

        if (!isWork) {
            // Running in Personal Profile: read launchable Work apps via LauncherApps + cached frozen apps.
            val other = ProfileManager.findOtherProfileHandle(context) ?: return@withContext emptyList()
            val la = ProfileManager.launcherApps(context)
            val activities = runCatching { la.getActivityList(null, other) }.getOrDefault(emptyList())
            val seen = mutableSetOf<String>()
            val activeEntries = activities.mapNotNull { info ->
                val pkg = info.componentName.packageName
                if (pkg == context.packageName || !seen.add(pkg)) return@mapNotNull null
                val isSys = (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (!includeSystemApps && isSys) return@mapNotNull null
                val isSuspended = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    (info.applicationInfo.flags and ApplicationInfo.FLAG_SUSPENDED) != 0
                } else {
                    false
                }
                AppEntry(
                    packageName = pkg,
                    label = info.label.toString(),
                    isSystemApp = isSys,
                    isClonedInWork = true,
                    isHidden = false,
                    isSuspended = isSuspended,
                    isAutoRefreeze = pkg in autoRefreezeSet,
                    sizeBytes = computeApkSize(info.applicationInfo)
                )
            }
            val hiddenPlaceholders = (prefs.knownFrozenPackages.value - seen).map { pkg ->
                AppEntry(
                    packageName = pkg,
                    label = pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() },
                    isSystemApp = false,
                    isClonedInWork = true,
                    isHidden = true,
                    isAutoRefreeze = pkg in autoRefreezeSet
                )
            }
            return@withContext (activeEntries + hiddenPlaceholders).sortedBy { it.label.lowercase() }
        }

        // Running inside Work Profile: query ALL installed packages including MATCH_UNINSTALLED / hidden.
        val flags = PackageManager.MATCH_UNINSTALLED_PACKAGES
        val installed = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(flags)
            }
        }.getOrDefault(emptyList())

        val frozenPkgs = mutableSetOf<String>()
        val entries = installed.asSequence()
            .filter { it.packageName != context.packageName }
            .filter { app ->
                // Ensure the package is actually installed in this user (not uninstalled elsewhere)
                val installedFlag = (app.flags and ApplicationInfo.FLAG_INSTALLED) != 0
                if (!installedFlag) return@filter false
                val isSys = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isUpdatedSys = (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val isHidden = AppFreezer.isAppHidden(context, app.packageName)
                val hasLauncher = isHidden || pm.getLaunchIntentForPackage(app.packageName) != null
                if (includeSystemApps) hasLauncher || !isSys else (!isSys || isUpdatedSys) && hasLauncher
            }
            .map { app ->
                val isSys = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isHidden = AppFreezer.isAppHidden(context, app.packageName)
                val isSuspended = AppFreezer.isAppSuspended(context, app.packageName)
                if (isHidden || isSuspended) frozenPkgs.add(app.packageName)
                val ver = runCatching {
                    pm.getPackageInfo(app.packageName, flags).versionName.orEmpty()
                }.getOrDefault("")
                AppEntry(
                    packageName = app.packageName,
                    label = pm.getApplicationLabel(app).toString(),
                    isSystemApp = isSys,
                    isClonedInWork = true,
                    isHidden = isHidden,
                    isSuspended = isSuspended,
                    isAutoRefreeze = app.packageName in autoRefreezeSet,
                    sizeBytes = computeApkSize(app),
                    versionName = ver
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()

        prefs.updateKnownFrozenPackages(frozenPkgs)
        entries
    }

    /**
     * Initiates cloning from Personal Profile to Work Profile via CrossProfileCommandActivity.
     * Also attaches readable FileProvider URIs for base+split APKs as a fallback if installExistingPackage returns false.
     */
    suspend fun requestCloneFromPersonal(
        context: Context,
        packageName: String,
        appLabel: String
    ): Boolean = withContext(Dispatchers.IO) {
        val apkUris = exportPackageApkUris(context, packageName)
        val intent = Intent(CrossProfileActions.ACTION_CLONE_APP).apply {
            putExtra(CrossProfileActions.EXTRA_PACKAGE_NAME, packageName)
            putExtra(CrossProfileActions.EXTRA_APP_LABEL, appLabel)
            if (apkUris.isNotEmpty()) {
                putParcelableArrayListExtra(CrossProfileActions.EXTRA_APK_URIS, ArrayList(apkUris))
            }
        }
        CrossProfileActions.forwardToOppositeProfile(
            context = context,
            intent = intent,
            urisToGrant = apkUris,
            chooserTitle = "Nhân bản $appLabel sang Công việc"
        )
    }

    fun requestInstallApksFromPersonal(context: Context, uris: List<Uri>): Boolean {
        val intent = Intent(CrossProfileActions.ACTION_INSTALL_APK_IN_WORK).apply {
            putParcelableArrayListExtra(CrossProfileActions.EXTRA_APK_URIS, ArrayList(uris))
        }
        return CrossProfileActions.forwardToOppositeProfile(
            context = context,
            intent = intent,
            urisToGrant = uris,
            chooserTitle = "Cài APK vào Hồ sơ công việc"
        )
    }

    /**
     * Executed inside Work Profile (Profile Owner):
     * 1) Try DevicePolicyManager.installExistingPackage (API 28+)
     * 2) Fallback to PackageInstaller session with passed base+split APK URIs
     * 3) Fallback to ACTION_INSTALL_PACKAGE
     * 4) Fallback to opening Play Store inside Work Profile
     */
    suspend fun cloneAppIntoWork(
        context: Context,
        packageName: String,
        fallbackApkUris: List<Uri> = emptyList()
    ): String = withContext(Dispatchers.IO) {
        if (!ProfileManager.isWorkProfileOwner(context)) {
            return@withContext "Cần quyền Profile Owner trong Hồ sơ công việc."
        }
        val dpm = ProfileManager.dpm(context)
        val admin = ProfileManager.adminComponent(context)

        // Step 1: dpm.installExistingPackage (Android 9+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val installedExisting = runCatching {
                dpm.installExistingPackage(admin, packageName)
            }.getOrDefault(false)
            if (installedExisting) {
                return@withContext "Đã nhân bản thành công $packageName (installExistingPackage)!"
            }
        }

        // Step 2: PackageInstaller session with extracted APK URIs (handles user apps & split APKs)
        if (fallbackApkUris.isNotEmpty()) {
            val sessionResult = runCatching { installApksIntoWork(context, fallbackApkUris) }
            if (sessionResult.isSuccess) {
                return@withContext sessionResult.getOrThrow()
            }
            // Step 3: ACTION_INSTALL_PACKAGE fallback for single APK
            val firstUri = fallbackApkUris.first()
            @Suppress("DEPRECATION")
            val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                data = firstUri
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching {
                context.startActivity(installIntent)
                true
            }.getOrDefault(false)
            if (launched) {
                return@withContext "Đã mở trình cài đặt APK trong Hồ sơ công việc cho $packageName."
            }
        }

        // Step 4: Open Play Store inside Work Profile as last resort
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedMarket = runCatching {
            context.startActivity(market)
            true
        }.getOrDefault(false)
        if (openedMarket) {
            "Hệ thống không cho nhân bản trực tiếp. Đã mở Play Store trong Hồ sơ công việc."
        } else {
            "Không thể nhân bản $packageName. Hãy chọn file .apk cục bộ để cài trực tiếp."
        }
    }

    /**
     * Installs one or more APK URIs (supports split APKs) using PackageInstaller inside Work Profile.
     */
    suspend fun installApksIntoWork(
        context: Context,
        apkUris: List<Uri>
    ): String = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }

        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)
        try {
            apkUris.forEachIndexed { index, uri ->
                val name = resolveDisplayName(context, uri) ?: "split_$index.apk"
                val safeName = if (name.endsWith(".apk", true)) name else "$name.apk"
                session.openWrite(safeName, 0, -1).use { out ->
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.copyTo(out)
                    } ?: throw IllegalStateException("Không thể đọc file APK: $safeName")
                    session.fsync(out)
                }
            }
            val statusIntent = Intent(context, InstallStatusReceiver::class.java)
            val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                statusIntent,
                piFlags
            )
            session.commit(pendingIntent.intentSender)
            "Đã gửi yêu cầu cài đặt (${apkUris.size} file APK) vào Hồ sơ công việc."
        } catch (e: Exception) {
            runCatching { session.abandon() }
            throw e
        } finally {
            runCatching { session.close() }
        }
    }

    fun uninstallWorkApp(context: Context, packageName: String): Boolean {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun exportPackageApkUris(context: Context, packageName: String): List<Uri> {
        return runCatching {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            val paths = buildList {
                add(appInfo.sourceDir)
                appInfo.splitSourceDirs?.let { addAll(it) }
            }
            val exportDir = File(context.cacheDir, "apk_export/$packageName").apply {
                deleteRecursively()
                mkdirs()
            }
            paths.mapIndexedNotNull { idx, rawPath ->
                val src = File(rawPath)
                if (!src.exists() || !src.canRead()) return@mapIndexedNotNull null
                val destName = if (idx == 0) "base.apk" else "split_$idx.apk"
                val dest = File(exportDir, destName)
                src.inputStream().use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dest)
            }
        }.getOrDefault(emptyList())
    }

    private fun computeApkSize(info: ApplicationInfo): Long {
        var total = runCatching { File(info.sourceDir).length() }.getOrDefault(0L)
        info.splitSourceDirs?.forEach { split ->
            total += runCatching { File(split).length() }.getOrDefault(0L)
        }
        return total
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}
