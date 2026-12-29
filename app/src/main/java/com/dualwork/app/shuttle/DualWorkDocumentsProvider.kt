package com.dualwork.app.shuttle

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import com.dualwork.app.R
import com.dualwork.app.core.ProfileManager
import java.io.File
import java.io.FileNotFoundException

/**
 * Shelter-style DocumentsProvider exposing DualWork's shuttle folder to the system file picker (SAF)
 * across Personal and Work profiles via cross-profile ACTION_OPEN_DOCUMENT / ACTION_GET_CONTENT filters.
 */
class DualWorkDocumentsProvider : DocumentsProvider() {

    private val defaultRootProjection = arrayOf(
        Root.COLUMN_ROOT_ID,
        Root.COLUMN_FLAGS,
        Root.COLUMN_ICON,
        Root.COLUMN_TITLE,
        Root.COLUMN_SUMMARY,
        Root.COLUMN_DOCUMENT_ID,
        Root.COLUMN_MIME_TYPES
    )

    private val defaultDocumentProjection = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_LAST_MODIFIED,
        Document.COLUMN_FLAGS,
        Document.COLUMN_SIZE
    )

    override fun onCreate(): Boolean = true

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val ctx = context ?: return MatrixCursor(projection ?: defaultRootProjection)
        val result = MatrixCursor(projection ?: defaultRootProjection)
        val isWork = ProfileManager.isWorkProfileOwner(ctx)
        val profileTag = if (isWork) "Công việc" else "Cá nhân"

        result.newRow().apply {
            add(Root.COLUMN_ROOT_ID, ROOT_ID)
            add(
                Root.COLUMN_FLAGS,
                Root.FLAG_LOCAL_ONLY or Root.FLAG_SUPPORTS_CREATE or Root.FLAG_SUPPORTS_RECENTS
            )
            add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
            add(Root.COLUMN_TITLE, "${ctx.getString(R.string.documents_provider_title)} ($profileTag)")
            add(Root.COLUMN_SUMMARY, ctx.getString(R.string.documents_provider_summary))
            add(Root.COLUMN_DOCUMENT_ID, getDocIdForFile(getBaseDir()))
            add(Root.COLUMN_MIME_TYPES, "*/*")
        }
        return result
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: defaultDocumentProjection)
        includeFile(result, getFileForDocId(documentId))
        return result
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val result = MatrixCursor(projection ?: defaultDocumentProjection)
        val parent = getFileForDocId(parentDocumentId)
        parent.listFiles()?.sortedByDescending { it.lastModified() }?.forEach { file ->
            includeFile(result, file)
        }
        return result
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?
    ): ParcelFileDescriptor {
        val file = getFileForDocId(documentId)
        val accessMode = ParcelFileDescriptor.parseMode(mode)
        return ParcelFileDescriptor.open(file, accessMode)
    }

    override fun createDocument(
        parentDocumentId: String,
        mimeType: String,
        displayName: String
    ): String {
        val parent = getFileForDocId(parentDocumentId)
        val cleanName = FileShuttleManager.sanitizeFileName(displayName)
        val file = if (mimeType == Document.MIME_TYPE_DIR) {
            File(parent, FileShuttleManager.uniqueFileName(parent, cleanName)).apply { mkdirs() }
        } else {
            File(parent, FileShuttleManager.uniqueFileName(parent, cleanName)).apply {
                createNewFile()
            }
        }
        return getDocIdForFile(file)
    }

    override fun deleteDocument(documentId: String) {
        val file = getFileForDocId(documentId)
        if (!file.deleteRecursively()) {
            throw FileNotFoundException("Không thể xóa tệp: $documentId")
        }
    }

    private fun getBaseDir(): File {
        val ctx = context ?: throw FileNotFoundException("Missing context")
        return FileShuttleManager.getProviderRootDir(ctx)
    }

    private fun getDocIdForFile(file: File): String {
        val rootPath = getBaseDir().canonicalPath
        val filePath = file.canonicalPath
        val rel = filePath.removePrefix(rootPath).trimStart('/')
        return if (rel.isEmpty()) DOC_ROOT_PREFIX else "$DOC_ROOT_PREFIX:$rel"
    }

    private fun getFileForDocId(docId: String): File {
        val base = getBaseDir()
        if (docId == DOC_ROOT_PREFIX) return base
        val rel = docId.removePrefix("$DOC_ROOT_PREFIX:")
        val target = File(base, rel).canonicalFile
        if (!target.path.startsWith(base.canonicalPath)) {
            throw SecurityException("Invalid document path")
        }
        return target
    }

    private fun includeFile(result: MatrixCursor, file: File) {
        val flags = if (file.isDirectory) {
            Document.FLAG_DIR_SUPPORTS_CREATE
        } else {
            Document.FLAG_SUPPORTS_WRITE or Document.FLAG_SUPPORTS_DELETE
        }
        result.newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, getDocIdForFile(file))
            add(Document.COLUMN_MIME_TYPE, resolveMimeType(file))
            add(Document.COLUMN_DISPLAY_NAME, if (file == getBaseDir()) "DualWork Shuttle" else file.name)
            add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
            add(Document.COLUMN_FLAGS, flags)
            add(Document.COLUMN_SIZE, if (file.isDirectory) 0L else file.length())
        }
    }

    private fun resolveMimeType(file: File): String {
        if (file.isDirectory) return Document.MIME_TYPE_DIR
        val ext = file.extension.lowercase()
        return if (ext.isNotEmpty()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        } else {
            "application/octet-stream"
        }
    }

    companion object {
        const val ROOT_ID = "dualwork_shuttle_root"
        private const val DOC_ROOT_PREFIX = "shuttle_root"
    }
}
