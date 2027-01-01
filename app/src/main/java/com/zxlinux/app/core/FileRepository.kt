package com.zxlinux.app.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class FileRepository(
    private val context: Context,
    private val bootstrap: UbuntuBootstrap
) {

    private val sharedStorageRoot: File = android.os.Environment.getExternalStorageDirectory()

    fun hasAllFilesPermission(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            android.os.Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun toHostFile(linuxPath: String): File {
        val clean = if (linuxPath.startsWith("/")) linuxPath else "/home/zx/$linuxPath"
        val normalized = clean.replace(Regex("/+"), "/")
        // Direct Android Local Storage mapping (Termux-style /sdcard access!)
        if (normalized == "/sdcard" || normalized.startsWith("/sdcard/")) {
            val rel = normalized.removePrefix("/sdcard").removePrefix("/")
            val target = if (rel.isEmpty()) sharedStorageRoot else File(sharedStorageRoot, rel)
            return try {
                val baseCanon = sharedStorageRoot.canonicalPath
                val candCanon = target.canonicalPath
                if (candCanon.startsWith(baseCanon)) target else sharedStorageRoot
            } catch (_: Exception) {
                sharedStorageRoot
            }
        }
        if (normalized == "/storage/emulated/0" || normalized.startsWith("/storage/emulated/0/")) {
            val rel = normalized.removePrefix("/storage/emulated/0").removePrefix("/")
            return if (rel.isEmpty()) sharedStorageRoot else File(sharedStorageRoot, rel)
        }
        val candidate = File(bootstrap.rootfsDir, normalized.removePrefix("/"))
        return try {
            val rootCanon = bootstrap.rootfsDir.canonicalPath
            val candCanon = candidate.canonicalPath
            if (candCanon.startsWith(rootCanon)) candidate else bootstrap.homeDir
        } catch (_: Exception) {
            bootstrap.homeDir
        }
    }

    fun toLinuxPath(hostFile: File): String {
        val path = hostFile.absolutePath
        val sdPath = sharedStorageRoot.absolutePath
        if (path == sdPath || path.startsWith("$sdPath/")) {
            val rel = path.removePrefix(sdPath).removePrefix("/")
            return if (rel.isEmpty()) "/sdcard" else "/sdcard/$rel"
        }
        val rootPath = bootstrap.rootfsDir.absolutePath
        return if (path.startsWith(rootPath)) {
            path.removePrefix(rootPath).ifEmpty { "/" }
        } else {
            "/home/zx"
        }
    }

    suspend fun listDirectory(linuxPath: String, showHidden: Boolean = false, query: String = ""): List<FileNode> =
        withContext(Dispatchers.IO) {
            val dir = toHostFile(linuxPath)
            if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
            val q = query.trim().lowercase()
            val children = dir.listFiles() ?: return@withContext emptyList()
            children
                .filter { file ->
                    val hiddenOk = showHidden || !file.name.startsWith(".")
                    val queryOk = q.isEmpty() || file.name.lowercase().contains(q)
                    hiddenOk && queryOk
                }
                .map { file ->
                    val isDir = file.isDirectory
                    val itemCount = if (isDir) {
                        file.listFiles()?.count { showHidden || !it.name.startsWith(".") } ?: 0
                    } else 0
                    FileNode(
                        name = file.name,
                        path = file.absolutePath,
                        relativeToRootfs = toLinuxPath(file),
                        isDirectory = isDir,
                        sizeBytes = if (isDir) 0L else file.length(),
                        itemCount = itemCount,
                        lastModified = file.lastModified(),
                        isHidden = file.name.startsWith(".")
                    )
                }
                .sortedWith(compareByDescending<FileNode> { it.isDirectory }.thenBy { it.name.lowercase() })
        }

    fun createFolder(parentLinuxPath: String, name: String): Result<File> = runCatching {
        val safe = name.trim().replace("/", "_")
        require(safe.isNotEmpty()) { "Folder name cannot be empty" }
        val target = File(toHostFile(parentLinuxPath), safe)
        if (!target.exists() && !target.mkdirs()) error("Could not create folder")
        target
    }

    fun createFile(parentLinuxPath: String, name: String, content: String = ""): Result<File> = runCatching {
        val safe = name.trim().replace("/", "_")
        require(safe.isNotEmpty()) { "File name cannot be empty" }
        val target = File(toHostFile(parentLinuxPath), safe)
        target.parentFile?.mkdirs()
        target.writeText(content)
        target
    }

    fun readTextFile(linuxPath: String, maxBytes: Int = 256 * 1024): Result<String> = runCatching {
        val file = toHostFile(linuxPath)
        require(file.exists() && file.isFile) { "File not found" }
        val baos = java.io.ByteArrayOutputStream()
        file.inputStream().use { input ->
            val buf = ByteArray(8 * 1024)
            var total = 0
            while (total < maxBytes) {
                val toRead = minOf(buf.size, maxBytes - total)
                val n = input.read(buf, 0, toRead)
                if (n <= 0) break
                baos.write(buf, 0, n)
                total += n
            }
        }
        baos.toString(Charsets.UTF_8.name())
    }

    fun writeTextFile(linuxPath: String, content: String): Result<Unit> = runCatching {
        val file = toHostFile(linuxPath)
        file.parentFile?.mkdirs()
        file.writeText(content, Charsets.UTF_8)
    }

    fun rename(linuxPath: String, newName: String): Result<Boolean> = runCatching {
        val safe = newName.trim().replace("/", "_")
        require(safe.isNotEmpty()) { "Name cannot be empty" }
        val src = toHostFile(linuxPath)
        val dst = File(src.parentFile, safe)
        src.renameTo(dst)
    }

    fun delete(linuxPath: String): Result<Unit> = runCatching {
        val file = toHostFile(linuxPath)
        if (file.canonicalPath == bootstrap.rootfsDir.canonicalPath ||
            file.canonicalPath == bootstrap.homeDir.canonicalPath
        ) {
            error("Cannot delete root or home directory")
        }
        bootstrap.deleteRecursively(file)
    }

    suspend fun importFromUri(uri: Uri, targetLinuxDir: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveDisplayName(uri) ?: "imported_${System.currentTimeMillis()}"
            val dst = File(toHostFile(targetLinuxDir), fileName.replace("/", "_"))
            dst.parentFile?.mkdirs()
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dst).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            } ?: error("Cannot open selected file")
            fileName
        }
    }

    suspend fun exportHomeBackupZip(destUri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val home = bootstrap.homeDir
            var count = 0L
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                ZipOutputStream(out).use { zos ->
                    home.walkTopDown().forEach { file ->
                        if (file.isFile) {
                            val rel = file.relativeTo(home).path.replace("\\", "/")
                            if (!rel.startsWith(".cache/")) {
                                zos.putNextEntry(ZipEntry(rel))
                                FileInputStream(file).use { it.copyTo(zos, 16 * 1024) }
                                zos.closeEntry()
                                count++
                            }
                        }
                    }
                }
            } ?: error("Unable to open backup destination")
            count
        }
    }

    suspend fun restoreHomeBackupZip(srcUri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val home = bootstrap.homeDir
            home.mkdirs()
            var count = 0L
            context.contentResolver.openInputStream(srcUri)?.use { input ->
                ZipInputStream(input).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name
                        if (!name.contains("..")) {
                            val outFile = File(home, name)
                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else {
                                outFile.parentFile?.mkdirs()
                                FileOutputStream(outFile).use { fos ->
                                    zis.copyTo(fos, 16 * 1024)
                                }
                                count++
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: error("Unable to read backup file")
            count
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
