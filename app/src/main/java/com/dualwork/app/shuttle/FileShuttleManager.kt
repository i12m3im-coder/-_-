package com.dualwork.app.shuttle

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.dualwork.app.bridge.CrossProfileActions
import com.dualwork.app.core.NotificationHelper
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs
import com.dualwork.app.data.MediaQuickItem
import com.dualwork.app.data.ShuttleTargetFolder
import com.dualwork.app.data.TransferRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object FileShuttleManager {

    const val SHUTTLE_SUBFOLDER = "DualWork"

    /**
     * App-private shuttle staging dir exposed via DualWorkDocumentsProvider (SAF cross-profile).
     */
    fun getProviderRootDir(context: Context): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, "shuttle").apply { mkdirs() }
    }

    /**
     * Dispatches selected URIs to the opposite profile's FileShuttleReceiverActivity.
     */
    fun sendFilesToOppositeProfile(
        context: Context,
        uris: List<Uri>,
        targetFolder: ShuttleTargetFolder
    ): Boolean {
        if (uris.isEmpty()) return false
        val isWork = ProfileManager.isWorkProfileOwner(context)
        val sourceProfile = if (isWork) "Công việc" else "Cá nhân"

        val intent = Intent(CrossProfileActions.ACTION_SHUTTLE_RECEIVE).apply {
            type = resolveCommonMimeType(context.contentResolver, uris)
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            putExtra(CrossProfileActions.EXTRA_TARGET_FOLDER, targetFolder.name)
            putExtra(CrossProfileActions.EXTRA_SOURCE_PROFILE, sourceProfile)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return CrossProfileActions.forwardToOppositeProfile(
            context = context,
            intent = intent,
            urisToGrant = uris,
            chooserTitle = if (isWork) "Gửi sang Hồ sơ Cá nhân" else "Gửi sang Hồ sơ Công việc"
        )
    }

    /**
     * Copies incoming URIs into Downloads/DualWork or Pictures/DualWork inside the CURRENT profile,
     * plus mirrors metadata into DualWorkPrefs history and shows a notification.
     */
    suspend fun saveIncomingUris(
        context: Context,
        uris: List<Uri>,
        targetFolder: ShuttleTargetFolder,
        sourceProfileLabel: String
    ): List<TransferRecord> = withContext(Dispatchers.IO) {
        val isWork = ProfileManager.isWorkProfileOwner(context)
        val destProfileLabel = if (isWork) "Công việc" else "Cá nhân"
        val directionLabel = "$sourceProfileLabel → $destProfileLabel"
        val prefs = DualWorkPrefs(context)
        val results = mutableListOf<TransferRecord>()

        uris.forEach { uri ->
            val meta = queryFileMeta(context.contentResolver, uri)
            val resolvedFolder = chooseBestFolder(meta.mimeType, targetFolder)
            val result = runCatching {
                val savedUri = copyUriToPublicFolder(
                    context = context,
                    sourceUri = uri,
                    displayName = meta.name,
                    mimeType = meta.mimeType,
                    folder = resolvedFolder
                )
                // Also copy small/normal files (< 50 MB) optionally? No, avoid duplicating storage;
                // DocumentsProvider browses Downloads/DualWork & Pictures/DualWork directly when possible.
                TransferRecord(
                    id = UUID.randomUUID().toString(),
                    fileName = meta.name,
                    mimeType = meta.mimeType,
                    sizeBytes = meta.sizeBytes,
                    directionLabel = directionLabel,
                    targetFolder = resolvedFolder.label,
                    timestampMillis = System.currentTimeMillis(),
                    savedUri = savedUri.toString(),
                    success = true,
                    note = "Đã lưu vào ${resolvedFolder.label}"
                )
            }.getOrElse { err ->
                TransferRecord(
                    id = UUID.randomUUID().toString(),
                    fileName = meta.name,
                    mimeType = meta.mimeType,
                    sizeBytes = meta.sizeBytes,
                    directionLabel = directionLabel,
                    targetFolder = resolvedFolder.label,
                    timestampMillis = System.currentTimeMillis(),
                    savedUri = null,
                    success = false,
                    note = err.message ?: "Lỗi sao chép file"
                )
            }
            prefs.addTransferRecord(result)
            results.add(result)
        }

        val successCount = results.count { it.success }
        if (successCount > 0) {
            val first = results.first { it.success }
            val title = if (successCount == 1) {
                "Đã nhận: ${first.fileName}"
            } else {
                "Đã nhận $successCount tệp từ $sourceProfileLabel"
            }
            val body = "$directionLabel • Lưu tại ${first.targetFolder}"
            NotificationHelper.showShuttleNotification(
                context = context,
                title = title,
                body = body,
                openUri = first.savedUri?.let(Uri::parse),
                mimeType = first.mimeType
            )
        }
        results
    }

    /**
     * Stages a file into the app's DocumentsProvider folder so the opposite profile can browse via SAF.
     */
    suspend fun stageFileToShuttleBox(context: Context, uri: Uri): File? = withContext(Dispatchers.IO) {
        runCatching {
            val meta = queryFileMeta(context.contentResolver, uri)
            val safeName = uniqueFileName(getProviderRootDir(context), sanitizeFileName(meta.name))
            val outFile = File(getProviderRootDir(context), safeName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@runCatching null
            outFile
        }.getOrNull()
    }

    suspend fun loadRecentMedia(
        context: Context,
        limit: Int = 30
    ): List<MediaQuickItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaQuickItem>()
        items += queryMediaCollection(
            context.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            isVideo = false,
            limit = limit
        )
        items += queryMediaCollection(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            isVideo = true,
            limit = limit / 2
        )
        items.sortedByDescending { it.dateModifiedSeconds }.take(limit)
    }

    private fun queryMediaCollection(
        resolver: ContentResolver,
        collection: Uri,
        isVideo: Boolean,
        limit: Int
    ): List<MediaQuickItem> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        val sort = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        return runCatching {
            buildList {
                resolver.query(collection, projection, null, null, sort)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                    while (cursor.moveToNext() && size < limit) {
                        val id = cursor.getLong(idCol)
                        val contentUri = ContentUris.withAppendedId(collection, id)
                        add(
                            MediaQuickItem(
                                uri = contentUri,
                                displayName = cursor.getString(nameCol) ?: "media_$id",
                                mimeType = cursor.getString(mimeCol) ?: if (isVideo) "video/*" else "image/*",
                                sizeBytes = cursor.getLong(sizeCol),
                                dateModifiedSeconds = cursor.getLong(dateCol),
                                isVideo = isVideo
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun copyUriToPublicFolder(
        context: Context,
        sourceUri: Uri,
        displayName: String,
        mimeType: String,
        folder: ShuttleTargetFolder
    ): Uri {
        val cleanName = sanitizeFileName(displayName)
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (folder == ShuttleTargetFolder.PICTURES &&
                (mimeType.startsWith("image/") || mimeType.startsWith("video/"))
            ) {
                if (mimeType.startsWith("video/")) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }
            } else {
                MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }

            val relativePath = when {
                folder == ShuttleTargetFolder.PICTURES && mimeType.startsWith("video/") ->
                    "${Environment.DIRECTORY_PICTURES}/$SHUTTLE_SUBFOLDER"
                folder == ShuttleTargetFolder.PICTURES && mimeType.startsWith("image/") ->
                    "${Environment.DIRECTORY_PICTURES}/$SHUTTLE_SUBFOLDER"
                else -> "${Environment.DIRECTORY_DOWNLOADS}/$SHUTTLE_SUBFOLDER"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, cleanName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val destUri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Không tạo được mục MediaStore tại $relativePath")

            try {
                resolver.openInputStream(sourceUri)?.use { input ->
                    resolver.openOutputStream(destUri)?.use { output ->
                        input.copyTo(output)
                    } ?: throw IllegalStateException("Không mở được luồng ghi đích")
                } ?: throw IllegalStateException("Không mở được file nguồn (có thể mất quyền URI)")

                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(destUri, done, null, null)
                return destUri
            } catch (e: Exception) {
                resolver.delete(destUri, null, null)
                throw e
            }
        } else {
            val baseDir = if (folder == ShuttleTargetFolder.PICTURES) {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            } else {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            }
            val dir = File(baseDir, SHUTTLE_SUBFOLDER).apply { mkdirs() }
            val uniqueName = uniqueFileName(dir, cleanName)
            val targetFile = File(dir, uniqueName)
            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Không đọc được file nguồn")
            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                arrayOf(mimeType),
                null
            )
            return Uri.fromFile(targetFile)
        }
    }

    private fun chooseBestFolder(mimeType: String, preferred: ShuttleTargetFolder): ShuttleTargetFolder {
        if (preferred == ShuttleTargetFolder.DOWNLOADS) return ShuttleTargetFolder.DOWNLOADS
        return if (mimeType.startsWith("image/") || mimeType.startsWith("video/")) {
            ShuttleTargetFolder.PICTURES
        } else {
            ShuttleTargetFolder.DOWNLOADS
        }
    }

    private data class FileMeta(val name: String, val mimeType: String, val sizeBytes: Long)

    private fun queryFileMeta(resolver: ContentResolver, uri: Uri): FileMeta {
        var name: String? = null
        var size = 0L
        runCatching {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = c.getString(nameIdx)
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
                }
            }
        }
        val mime = resolver.getType(uri)
            ?: name?.substringAfterLast('.', "")
                ?.lowercase()
                ?.let { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
            ?: "application/octet-stream"
        val finalName = name?.takeIf { it.isNotBlank() } ?: run {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
            "dualwork_${System.currentTimeMillis()}.$ext"
        }
        return FileMeta(finalName, mime, size)
    }

    private fun resolveCommonMimeType(resolver: ContentResolver, uris: List<Uri>): String {
        val mimes = uris.mapNotNull { resolver.getType(it) }.distinct()
        if (mimes.isEmpty()) return "*/*"
        if (mimes.size == 1) return mimes.first()
        val prefixes = mimes.map { it.substringBefore('/') }.distinct()
        return if (prefixes.size == 1) "${prefixes.first()}/*" else "*/*"
    }

    internal fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "file_${System.currentTimeMillis()}" }
    }

    internal fun uniqueFileName(dir: File, desired: String): String {
        var candidate = File(dir, desired)
        if (!candidate.exists()) return desired
        val dot = desired.lastIndexOf('.')
        val base = if (dot > 0) desired.substring(0, dot) else desired
        val ext = if (dot > 0) desired.substring(dot) else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($index)$ext")
            index++
        }
        return candidate.name
    }
}
