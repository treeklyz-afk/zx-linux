package com.zxlinux.app.core

import android.content.Context
import android.system.Os
import android.system.OsConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Clean Modular Termux Pack Manager (v7.0.0).
 *
 * Replaces the bloated 250 MB `zx1.tar` with two lean, independent Termux ARM64 packs:
 *  - `media`  (`zx-media.tar.xz`)  : yt-dlp, ffmpeg, ffprobe, aria2, python
 *  - `deploy` (`zx-deploy.tar.xz`) : cloudflared, gh, git, openssh, python
 *
 * Packs are cached permanently inside `/sdcard/ZXLinux/packs/` so even after
 * uninstalling and reinstalling the app, they extract locally offline with 0 MB re-downloaded!
 */
class ZxPackManager(
    private val context: Context,
    private val engine: UbuntuEngine,
    private val prefs: AppPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    private val sdPacksDir: File
        get() = engine.bootstrap.persistentPacksDir

    private fun packMarker(id: String): File =
        File(engine.bootstrap.rootfsDir, "etc/zx-packs/$id.installed")

    private fun cachedArchive(id: String): File =
        File(sdPacksDir, "zx-$id.tar.xz")

    private fun fallbackCacheArchive(id: String): File =
        File(File(context.filesDir, "packs_cache"), "zx-$id.tar.xz")

    private val _status = MutableStateFlow(
        ZxPackStatus(
            installed = isAlreadyInstalled(),
            installedVersion = readInstalledVersion(),
            modules = buildModulesList()
        )
    )
    val status: StateFlow<ZxPackStatus> = _status.asStateFlow()

    val packUrl: String =
        "https://github.com/treeklyz-afk/zx-linux/releases/latest/download/zx-media.tar.xz"

    fun isRealVSCodeInstalled(): Boolean {
        val bin1 = File(engine.bootstrap.rootfsDir, "bin/code-server")
        val bin2 = File(engine.bootstrap.rootfsDir, "usr/local/lib/code-server/bin/code-server")
        return bin1.exists() || bin2.exists()
    }

    fun isPackInstalled(id: String): Boolean {
        return when (id) {
            "media" -> packMarker("media").exists() ||
                (File(engine.bootstrap.rootfsDir, "bin/yt-dlp").exists() &&
                    File(engine.bootstrap.rootfsDir, "bin/ffmpeg").exists())
            "deploy" -> packMarker("deploy").exists() ||
                (File(engine.bootstrap.rootfsDir, "bin/cloudflared").exists() &&
                    File(engine.bootstrap.rootfsDir, "bin/gh").exists())
            else -> packMarker(id).exists()
        }
    }

    fun isPackCachedOnSd(id: String): Boolean {
        val f = cachedArchive(id)
        return f.exists() && f.length() > 100_000L
    }

    fun isAlreadyInstalled(): Boolean {
        return isPackInstalled("media") || isPackInstalled("deploy")
    }

    private fun readInstalledVersion(): String {
        val m1 = packMarker("media")
        val m2 = packMarker("deploy")
        return when {
            m1.exists() -> m1.readText().substringAfter("=").trim().ifBlank { "7.0.0" }
            m2.exists() -> m2.readText().substringAfter("=").trim().ifBlank { "7.0.0" }
            else -> ""
        }
    }

    private fun buildModulesList(): List<ZxPackModule> = listOf(
        ZxPackModule(
            id = "media",
            name = "Media Tools Pack",
            description = "yt-dlp, ffmpeg, ffprobe, aria2 & python (SDCard cached)",
            command = "zx-pack install media",
            category = "Media"
        ),
        ZxPackModule(
            id = "deploy",
            name = "Deploy Tools Pack",
            description = "cloudflared tunnel, GitHub CLI (gh), git, ssh & python",
            command = "zx-pack install deploy",
            category = "Deploy"
        ),
        ZxPackModule(
            id = "video",
            name = "Floating Video Downloader",
            description = "Download YouTube, IG & Reels directly to /sdcard/Download",
            command = "yt-dlp --version",
            category = "Video"
        ),
        ZxPackModule(
            id = "airgorah",
            name = "Airgorah WiFi Connect",
            description = "Live WiFi scanner, Connect & security audit report",
            command = "zx-airgorah status",
            category = "Network"
        )
    )

    fun refreshInstalledState() {
        val inst = isAlreadyInstalled()
        _status.value = _status.value.copy(
            installed = inst,
            installedVersion = if (inst) readInstalledVersion().ifBlank { "7.0.0" } else "",
            modules = buildModulesList()
        )
        prefs.setZxPackInstalled(inst)
    }

    fun checkForPackUpdate() {
        _status.value = _status.value.copy(checkingUpdate = true)
        scope.launch {
            try {
                val conn = (URL("https://github.com/treeklyz-afk/zx-linux/releases/latest/download/manifest.json").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "ZXLinux/7.0")
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().readText()
                    val ver = Regex(""""version"\s*:\s*"([^"]+)"""").find(body)?.groupValues?.get(1) ?: "7.0.0"
                    val cur = readInstalledVersion()
                    _status.value = _status.value.copy(
                        checkingUpdate = false,
                        latestTag = "v$ver",
                        updateAvailable = cur.isNotBlank() && cur != ver
                    )
                } else {
                    _status.value = _status.value.copy(checkingUpdate = false)
                }
                conn.disconnect()
            } catch (_: Exception) {
                _status.value = _status.value.copy(checkingUpdate = false)
            }
        }
    }

    fun ensureMobileDarkVSCodeConfig() {
        // Legacy compatibility no-op (v7.0 uses lightweight built-in Code Editor)
    }

    fun startDownloadAndInstall(customUrl: String = packUrl, forceReinstall: Boolean = false) {
        val packId = if (customUrl.contains("deploy")) "deploy" else "media"
        installModularPack(packId, customUrl, forceReinstall)
    }

    fun installModularPack(packId: String, customUrl: String? = null, forceReinstall: Boolean = false) {
        if (_status.value.isInstalling) return
        if (!forceReinstall && isPackInstalled(packId)) {
            _status.value = _status.value.copy(message = "$packId pack already installed!")
            return
        }
        val url = customUrl?.takeIf { it.isNotBlank() }
            ?: "https://github.com/treeklyz-afk/zx-linux/releases/latest/download/zx-$packId.tar.xz"

        activeJob = scope.launch {
            runInstallPack(packId, url)
        }
    }

    fun cancelDownload() {
        activeJob?.cancel()
        activeJob = null
        _status.value = _status.value.copy(
            isInstalling = false,
            progress = 0f,
            message = "Cancelled",
            speedText = ""
        )
    }

    private suspend fun runInstallPack(packId: String, url: String): Boolean {
        return try {
            val targetArchive = try {
                sdPacksDir.mkdirs()
                if (sdPacksDir.canWrite()) cachedArchive(packId) else {
                    fallbackCacheArchive(packId).apply { parentFile?.mkdirs() }
                }
            } catch (_: Exception) {
                fallbackCacheArchive(packId).apply { parentFile?.mkdirs() }
            }

            // 1. Check persistent SDCard cache FIRST (zero re-download across reinstalls!)
            val archiveReady = targetArchive.exists() && targetArchive.length() > 100_000L
            if (archiveReady) {
                _status.value = _status.value.copy(
                    isInstalling = true,
                    progress = 0.45f,
                    message = "Found cached zx-$packId.tar.xz on SDCard! Installing offline...",
                    error = null
                )
            } else {
                _status.value = _status.value.copy(
                    isInstalling = true,
                    progress = 0.04f,
                    message = "Downloading zx-$packId.tar.xz to /sdcard/ZXLinux/packs...",
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    speedText = "",
                    error = null
                )

                val tmpFile = File(targetArchive.parentFile, "${targetArchive.name}.part")
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "ZXLinux/7.0")
                }
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("HTTP ${conn.responseCode} downloading $packId pack")
                }
                val total = conn.contentLengthLong
                var downloaded = 0L
                val startMs = System.currentTimeMillis()
                val buf = ByteArray(64 * 1024)
                conn.inputStream.use { inp ->
                    FileOutputStream(tmpFile).use { out ->
                        var r = inp.read(buf)
                        while (r != -1) {
                            out.write(buf, 0, r)
                            downloaded += r
                            val elapsed = ((System.currentTimeMillis() - startMs) / 1000.0).coerceAtLeast(0.2)
                            val speed = downloaded / elapsed
                            val pct = if (total > 0) (downloaded.toFloat() / total.toFloat()) * 0.6f else 0.3f
                            _status.value = _status.value.copy(
                                progress = pct.coerceIn(0.05f, 0.6f),
                                downloadedBytes = downloaded,
                                totalBytes = if (total > 0) total else downloaded,
                                speedText = "${formatMb(speed)}/s",
                                message = "Downloading $packId (${formatMb(downloaded.toDouble())}${if (total > 0) " / ${formatMb(total.toDouble())}" else ""})"
                            )
                            r = inp.read(buf)
                        }
                    }
                }
                conn.disconnect()
                if (targetArchive.exists()) targetArchive.delete()
                tmpFile.renameTo(targetArchive)
            }

            // 2. Extract pack into Termux tmp stage & run install.sh inside Termux prefix
            _status.value = _status.value.copy(
                progress = 0.68f,
                message = "Extracting zx-$packId.tar.xz...",
                speedText = ""
            )

            val stageDir = File(engine.bootstrap.rootfsDir, "tmp/zxpack_$packId")
            if (stageDir.exists()) stageDir.deleteRecursively()
            stageDir.mkdirs()

            FileInputStream(targetArchive).use { fis ->
                XZCompressorInputStream(BufferedInputStream(fis, 64 * 1024)).use { xz ->
                    TarArchiveInputStream(xz).use { tar ->
                        var entry: TarArchiveEntry? = tar.nextEntry
                        val buf = ByteArray(64 * 1024)
                        while (entry != null) {
                            val rel = entry.name.removePrefix("./").trimStart('/')
                            if (rel.isNotEmpty() && !rel.contains("..")) {
                                val outFile = File(stageDir, rel)
                                when {
                                    entry.isDirectory -> outFile.mkdirs()
                                    entry.isSymbolicLink -> {
                                        outFile.parentFile?.mkdirs()
                                        try {
                                            if (outFile.exists() || isSymlink(outFile)) outFile.delete()
                                            Os.symlink(entry.linkName, outFile.absolutePath)
                                        } catch (_: Exception) {
                                        }
                                    }
                                    else -> {
                                        outFile.parentFile?.mkdirs()
                                        FileOutputStream(outFile).use { fos ->
                                            var n = tar.read(buf)
                                            while (n != -1) {
                                                fos.write(buf, 0, n)
                                                n = tar.read(buf)
                                            }
                                        }
                                        if ((entry.mode and 0x49) != 0 || rel.endsWith(".sh") || rel.startsWith("bin/")) {
                                            try { Os.chmod(outFile.absolutePath, 493) } catch (_: Exception) { outFile.setExecutable(true, false) }
                                        }
                                    }
                                }
                            }
                            entry = tar.nextEntry
                        }
                    }
                }
            }

            _status.value = _status.value.copy(
                progress = 0.85f,
                message = "Installing $packId Termux packages..."
            )
            val installOut = engine.runCommandOnce(
                "bash /data/data/com.termux/files/usr/tmp/zxpack_$packId/install.sh 2>&1",
                UbuntuBootstrap.TERMUX_HOME,
                180
            )
            try { stageDir.deleteRecursively() } catch (_: Exception) {}

            // Write local marker even if dpkg emitted non-fatal warnings
            packMarker(packId).apply { parentFile?.mkdirs() }.writeText("$packId=7.0.0\n")

            refreshInstalledState()
            _status.value = _status.value.copy(
                isInstalling = false,
                progress = 1f,
                installed = true,
                installedVersion = "7.0.0",
                message = "$packId Pack installed! (Cached on /sdcard/ZXLinux/packs/)",
                error = if (installOut.contains("FATAL", ignoreCase = true)) installOut.take(200) else null
            )
            true
        } catch (e: Exception) {
            ErrorLogManager.log("ZxPackManager", "Install $packId failed", e.stackTraceToString())
            _status.value = _status.value.copy(
                isInstalling = false,
                progress = 0f,
                message = "Failed to install $packId pack",
                error = e.message ?: "Unknown error"
            )
            false
        }
    }

    suspend fun uninstallPack(): Boolean = withContext(Dispatchers.IO) {
        try {
            packMarker("media").delete()
            packMarker("deploy").delete()
            refreshInstalledState()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun isSymlink(file: File): Boolean {
        return try {
            OsConstants.S_ISLNK(Os.lstat(file.absolutePath).st_mode)
        } catch (_: Exception) {
            false
        }
    }

    private fun formatMb(bytes: Double): String = String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}
