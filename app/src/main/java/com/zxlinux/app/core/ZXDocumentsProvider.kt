package com.zxlinux.app.core

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import com.zxlinux.app.R
import java.io.File
import java.io.FileNotFoundException

/**
 * Android DocumentsProvider exposing ZX Linux's `/home/zx` workspace directly inside
 * the Android system "Open from" / Files drawer (just like Termux & AIDE+ Pro).
 */
class ZXDocumentsProvider : DocumentsProvider() {

    private val defaultRootProjection = arrayOf(
        Root.COLUMN_ROOT_ID,
        Root.COLUMN_MIME_TYPES,
        Root.COLUMN_FLAGS,
        Root.COLUMN_ICON,
        Root.COLUMN_TITLE,
        Root.COLUMN_SUMMARY,
        Root.COLUMN_DOCUMENT_ID,
        Root.COLUMN_AVAILABLE_BYTES
    )

    private val defaultDocumentProjection = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_LAST_MODIFIED,
        Document.COLUMN_FLAGS,
        Document.COLUMN_SIZE
    )

    private fun baseDir(): File {
        val ctx = context ?: return File("/")
        val home = File(ctx.filesDir, "ubuntu/rootfs/home/zx")
        if (!home.exists()) home.mkdirs()
        return home
    }

    private fun getFileForDocId(docId: String): File {
        val root = baseDir()
        if (docId == ROOT_ID || docId == root.absolutePath) return root
        val file = File(docId)
        val rootCanon = try { root.canonicalPath } catch (_: Exception) { root.absolutePath }
        val fileCanon = try { file.canonicalPath } catch (_: Exception) { file.absolutePath }
        if (!fileCanon.startsWith(rootCanon)) {
            throw FileNotFoundException("Invalid document path")
        }
        return file
    }

    private fun getMimeType(file: File): String {
        if (file.isDirectory) return Document.MIME_TYPE_DIR
        val ext = file.extension.lowercase()
        if (ext.isNotEmpty()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
        }
        return when (ext) {
            "py", "sh", "kt", "java", "js", "ts", "json", "md", "yaml", "yml", "xml", "gradle", "txt", "log" -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    private fun includeFile(cursor: MatrixCursor, file: File, docId: String = file.absolutePath) {
        var flags = 0
        if (file.isDirectory) {
            if (file.canWrite()) flags = flags or Document.FLAG_DIR_SUPPORTS_CREATE
        } else if (file.canWrite()) {
            flags = flags or Document.FLAG_SUPPORTS_WRITE or Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME
        }
        cursor.newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, docId)
            add(Document.COLUMN_DISPLAY_NAME, if (docId == ROOT_ID) "ZX Linux" else file.name)
            add(Document.COLUMN_SIZE, if (file.isDirectory) 0L else file.length())
            add(Document.COLUMN_MIME_TYPE, getMimeType(file))
            add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
            add(Document.COLUMN_FLAGS, flags)
        }
    }

    override fun onCreate(): Boolean = true

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: defaultRootProjection)
        val root = baseDir()
        result.newRow().apply {
            add(Root.COLUMN_ROOT_ID, ROOT_ID)
            add(Root.COLUMN_DOCUMENT_ID, ROOT_ID)
            add(Root.COLUMN_SUMMARY, "/home/zx • Projects & Downloads")
            add(Root.COLUMN_FLAGS, Root.FLAG_SUPPORTS_CREATE or Root.FLAG_SUPPORTS_IS_CHILD)
            add(Root.COLUMN_TITLE, "ZX Linux")
            add(Root.COLUMN_MIME_TYPES, "*/*")
            add(Root.COLUMN_AVAILABLE_BYTES, root.freeSpace)
            add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
        }
        return result
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: defaultDocumentProjection)
        includeFile(result, getFileForDocId(documentId), documentId)
        return result
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val result = MatrixCursor(projection ?: defaultDocumentProjection)
        val parent = getFileForDocId(parentDocumentId)
        parent.listFiles()
            ?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            ?.forEach { includeFile(result, it) }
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

    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        val parent = getFileForDocId(parentDocumentId)
        val target = File(parent, displayName)
        if (mimeType == Document.MIME_TYPE_DIR) {
            target.mkdirs()
        } else {
            target.parentFile?.mkdirs()
            target.createNewFile()
        }
        return target.absolutePath
    }

    override fun deleteDocument(documentId: String) {
        val file = getFileForDocId(documentId)
        if (file.isDirectory) file.deleteRecursively() else file.delete()
    }

    override fun renameDocument(documentId: String, displayName: String): String {
        val src = getFileForDocId(documentId)
        val dst = File(src.parentFile, displayName)
        if (!src.renameTo(dst)) throw FileNotFoundException("Failed to rename")
        return dst.absolutePath
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        val parent = getFileForDocId(parentDocumentId)
        val doc = getFileForDocId(documentId)
        return try {
            doc.canonicalPath.startsWith(parent.canonicalPath)
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val ROOT_ID = "zx_linux_home"
    }
}
