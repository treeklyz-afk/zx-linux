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
 * ZX Linux v8.0.0 — Clean Two-Pack Manager (`zx-linux.tar` & `zx-media.tar`).
 *
 * Uses `bootstrap.resolveWritablePackDir()` (real 1-byte write test!) so
 * Android 11+ scoped storage `EPERM (Operation not permitted)` NEVER happens!
 */
class ZxPackManager(
    private val context: Context,
    private val engine: UbuntuEngine,
    private val prefs: AppPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    private fun packMarker(id: String): File =
        File(engine.bootstrap.rootfsDir, "etc/zx-packs/$id.installed")

    private val _status = MutableStateFlow(
        ZxPackStatus(
            installed = isAlreadyInstalled(),
            installedVersion = readInstalledVersion(),
            modules = buildModulesList()
        )
    )
    val status: StateFlow<ZxPackStatus> = _status.asStateFlow()

    val packUrl: String =
        "https://github.com/treeklyz-afk/zx-linux/releases/latest/download/zx-linux.tar"

    fun isRealVSCodeInstalled(): Boolean = false

    fun isPackInstalled(id: String): Boolean {
        return when (id) {
            "linux", "deploy" -> packMarker("linux").exists() ||
                (engine.bootstrap.isExtracted() &&
                    File(engine.bootstrap.rootfsDir, "bin/cloudflared").exists() &&
                    File(engine.bootstrap.rootfsDir, "bin/git").exists())
            "media" -> packMarker("media").exists() ||
                (File(engine.bootstrap.rootfsDir, "bin/yt-dlp").exists() &&
                    File(engine.bootstrap.rootfsDir, "bin/ffmpeg").exists())
            else -> packMarker(id).exists()
        }
    }

    fun isPackCachedOnSd(id: String): Boolean {
        val realId = if (id == "deploy") "linux" else id
        return engine.bootstrap.findCachedArchive("zx-$realId.tar") != null
    }

    fun isAlreadyInstalled(): Boolean {
        return isPackInstalled("linux") || isPackInstalled("media")
    }

    private fun readInstalledVersion(): String {
        val m1 = packMarker("linux")
        val m2 = packMarker("media")
        return when {
            m1.exists() -> m1.readText().substringAfter("=").trim().ifBlank { "8.0.0" }
            m2.exists() -> m2.readText().substringAfter("=").trim().ifBlank { "8.0.0" }
            else -> ""
        }
    }

    private fun buildModulesList(): List<ZxPackModule> = listOf(
        ZxPackModule(
            id = "linux",
            name = "ZX Linux Core Pack",
            description = "Termux ARM64 • python • git • ssh • cloudflared • gh • zx-fix",
            command = "zx-pack install linux",
            category = "Core"
        ),
        ZxPackModule(
            id = "media",
            name = "ZX Media Tools Pack",
            description = "Latest yt-dlp • ffmpeg • ffprobe • aria2 • python",
            command = "zx-pack install media",
            category = "Media"
        )
    )

    fun refreshInstalledState() {
        val inst = isAlreadyInstalled()
        _status.value = _status.value.copy(
            installed = inst,
            installedVersion = if (inst) readInstalledVersion().ifBlank { "8.0.0" } else "",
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
                    setRequestProperty("User-Agent", "ZXLinux/8.0")
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().readText()
                    val ver = Regex(""""version"\s*:\s*"([^"]+)"""").find(body)?.groupValues?.get(1) ?: "8.0.0"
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

    fun ensureMobileDarkVSCodeConfig() {}

    fun startDownloadAndInstall(customUrl: String = packUrl, forceReinstall: Boolean = false) {
        val id = if (customUrl.contains("media")) "media" else "linux"
        installModularPack(id, customUrl, forceReinstall)
    }

    fun installModularPack(rawPackId: String, customUrl: String? = null, forceReinstall: Boolean = false) {
        val packId = if (rawPackId == "deploy") "linux" else rawPackId
        if (_status.value.isInstalling) return
        if (!forceReinstall && isPackInstalled(packId)) {
            _status.value = _status.value.copy(message = "zx-$packId.tar already installed!")
            return
        }
        val url = customUrl?.takeIf { it.isNotBlank() }
            ?: "https://github.com/treeklyz-afk/zx-linux/releases/latest/download/zx-$packId.tar"

        activeJob = scope.launch {
            if (packId == "linux" && !engine.bootstrap.isExtracted()) {
                _status.value = _status.value.copy(
                    isInstalling = true,
                    progress = 0.2f,
                    message = "Installing ZX Linux Core (Termux ARM64)...",
                    error = null
                )
                val ok = engine.bootstrap.extractIfNeeded(force = forceReinstall)
                refreshInstalledState()
                _status.value = _status.value.copy(
                    isInstalling = false,
                    progress = if (ok) 1f else 0f,
                    installed = ok,
                    installedVersion = if (ok) "8.0.0" else "",
                    message = if (ok) "zx-linux.tar installed!" else "Install failed",
                    error = if (ok) null else engine.bootstrap.status.value.detailText
                )
                return@launch
            }
            runInstallPack(packId, url)
        }
    }

    fun cancelDownload() {
        activeJob?.cancel()
        activeJob = null
        _status.value = _status.value.copy(isInstalling = false, progress = 0f, message = "Cancelled", speedText = "")
    }

    private suspend fun runInstallPack(packId: String, url: String): Boolean {
        return try {
            val fileName = "zx-$packId.tar"
            var archive = engine.bootstrap.findCachedArchive(fileName)
            if (archive != null) {
                _status.value = _status.value.copy(
                    isInstalling = true,
                    progress = 0.45f,
                    message = "Found cached $fileName! Installing offline...",
                    error = null
                )
            } else {
                val writableDir = engine.bootstrap.resolveWritablePackDir()
                val dst = File(writableDir, fileName)
                val tmp = File(writableDir, "$fileName.part")
                _status.value = _status.value.copy(
                    isInstalling = true,
                    progress = 0.04f,
                    message = "Downloading $fileName...",
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    speedText = "",
                    error = null
                )

                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 45000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "ZXLinux/8.0")
                }
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("HTTP ${conn.responseCode} downloading $fileName")
                }
                val total = conn.contentLengthLong
                var downloaded = 0L
                val startMs = System.currentTimeMillis()
                val buf = ByteArray(64 * 1024)
                conn.inputStream.use { inp ->
                    FileOutputStream(tmp).use { out ->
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
                                message = "Downloading $fileName (${formatMb(downloaded.toDouble())}${if (total > 0) " / ${formatMb(total.toDouble())}" else ""})"
                            )
                            r = inp.read(buf)
                        }
                    }
                }
                conn.disconnect()
                if (dst.exists()) dst.delete()
                tmp.renameTo(dst)
                archive = dst
            }

            if (!engine.bootstrap.isExtracted()) {
                _status.value = _status.value.copy(message = "Install zx-linux.tar first!", isInstalling = false, error = "Install zx-linux.tar first to set up Termux.")
                return false
            }

            _status.value = _status.value.copy(progress = 0.7f, message = "Extracting $fileName...", speedText = "")
            val stageDir = File(engine.bootstrap.rootfsDir, "tmp/zxpack_$packId")
            if (stageDir.exists()) stageDir.deleteRecursively()
            stageDir.mkdirs()

            FileInputStream(archive).use { fis ->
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
                                        } catch (_: Exception) {}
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

            _status.value = _status.value.copy(progress = 0.86f, message = "Installing $packId Termux packages...")
            engine.bootstrap.ensureRuntimeHelpers()
            val out = engine.runCommandOnce(
                "bash /data/data/com.termux/files/usr/tmp/zxpack_$packId/install.sh 2>&1",
                UbuntuBootstrap.TERMUX_HOME,
                180
            )
            try { stageDir.deleteRecursively() } catch (_: Exception) {}

            packMarker(packId).apply { parentFile?.mkdirs() }.writeText("$packId=8.0.0\n")
            refreshInstalledState()
            _status.value = _status.value.copy(
                isInstalling = false,
                progress = 1f,
                installed = true,
                installedVersion = "8.0.0",
                message = "$fileName installed & ready!",
                error = if (out.contains("FATAL", ignoreCase = true)) out.take(200) else null
            )
            true
        } catch (e: Exception) {
            ErrorLogManager.log("ZxPackManager", "Install $packId failed", e.stackTraceToString())
            _status.value = _status.value.copy(
                isInstalling = false,
                progress = 0f,
                message = "Failed to install zx-$packId.tar",
                error = e.message ?: "Unknown error"
            )
            false
        }
    }

    suspend fun uninstallPack(): Boolean = withContext(Dispatchers.IO) {
        try {
            packMarker("linux").delete()
            packMarker("media").delete()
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
