package com.zxlinux.app.core

import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class StorageAnalyzer(private val bootstrap: UbuntuBootstrap) {

    suspend fun analyze(): StorageStats = withContext(Dispatchers.IO) {
        val rootfs = bootstrap.rootfsDir
        val home = bootstrap.homeDir

        val projectsBytes = safeDirSize(File(home, "Projects"))
        val downloadsBytes = safeDirSize(File(home, "Downloads"))
        val aptCacheBytes = safeDirSize(File(rootfs, "var/cache/apt/archives"))
        val tmpBytes = safeDirSize(File(rootfs, "tmp")) + safeDirSize(bootstrap.prootTmpDir)

        val usrBytes = safeDirSize(File(rootfs, "usr"))
        val libBytes = safeDirSize(File(rootfs, "lib"))
        val toolsBytes = usrBytes + libBytes

        val totalRootBytes = safeDirSize(rootfs)
        val othersBytes = (totalRootBytes - projectsBytes - downloadsBytes - toolsBytes).coerceAtLeast(0L)

        val statFs = try {
            StatFs(bootstrap.ubuntuRoot.absolutePath)
        } catch (_: Exception) {
            StatFs("/")
        }

        StorageStats(
            totalUsedBytes = totalRootBytes,
            quotaBytes = 20L * 1024L * 1024L * 1024L,
            deviceFreeBytes = statFs.availableBytes,
            deviceTotalBytes = statFs.totalBytes,
            categories = listOf(
                StorageCategoryStat("Projects", projectsBytes, 0xFFF59E0B),  // orange
                StorageCategoryStat("Downloads", downloadsBytes, 0xFF38BDF8), // sky blue
                StorageCategoryStat("Tools", toolsBytes, 0xFF3B82F6),        // blue
                StorageCategoryStat("Others", othersBytes, 0xFFA855F7)       // violet
            ),
            aptCacheBytes = aptCacheBytes,
            tmpBytes = tmpBytes,
            downloadsBytes = downloadsBytes
        )
    }

    suspend fun cleanAptCache(): Long = withContext(Dispatchers.IO) {
        val dir = File(bootstrap.rootfsDir, "var/cache/apt/archives")
        val before = safeDirSize(dir)
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.name.endsWith(".deb")) f.delete()
        }
        (before - safeDirSize(dir)).coerceAtLeast(0L)
    }

    suspend fun cleanTempFiles(): Long = withContext(Dispatchers.IO) {
        val rTmp = File(bootstrap.rootfsDir, "tmp")
        val pTmp = bootstrap.prootTmpDir
        val before = safeDirSize(rTmp) + safeDirSize(pTmp)
        rTmp.listFiles()?.forEach { bootstrap.deleteRecursively(it) }
        pTmp.listFiles()?.forEach { bootstrap.deleteRecursively(it) }
        rTmp.mkdirs()
        pTmp.mkdirs()
        (before - (safeDirSize(rTmp) + safeDirSize(pTmp))).coerceAtLeast(0L)
    }

    suspend fun cleanDownloads(): Long = withContext(Dispatchers.IO) {
        val dir = File(bootstrap.homeDir, "Downloads")
        val before = safeDirSize(dir)
        dir.listFiles()?.forEach { bootstrap.deleteRecursively(it) }
        dir.mkdirs()
        (before - safeDirSize(dir)).coerceAtLeast(0L)
    }

    private fun safeDirSize(dir: File): Long {
        if (!dir.exists() || !dir.isDirectory) return 0L
        var total = 0L
        val stack = ArrayDeque<File>()
        val visited = HashSet<String>()
        stack.add(dir)
        var guard = 0
        while (stack.isNotEmpty() && guard < 120_000) {
            guard++
            val current = stack.removeLast()
            val files = current.listFiles() ?: continue
            for (f in files) {
                if (f.isDirectory) {
                    val path = try { f.canonicalPath } catch (_: Exception) { continue }
                    if (visited.add(path)) stack.add(f)
                } else {
                    total += f.length()
                }
            }
        }
        return total
    }
}
