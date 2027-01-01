package com.zxlinux.app.core

import android.content.Context
import android.system.ErrnoException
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
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Application-scoped downloader & installer for the `zx1.tar` v5.0.0 Mega Pack.
 * Supports XZ (FD 37 7A 58 5A 00), GZIP (1F 8B), and raw TAR with full symlink,
 * hardlink, and Unix executable permission preservation (essential for Real VS Code / code-server!).
 */
class ZxPackManager(
    private val context: Context,
    private val engine: UbuntuEngine,
    private val prefs: AppPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    private val markerFile: File
        get() = File(engine.bootstrap.rootfsDir, "etc/zx1_installed")

    private val _status = MutableStateFlow(
        ZxPackStatus(installed = isAlreadyInstalled())
    )
    val status: StateFlow<ZxPackStatus> = _status.asStateFlow()

    val packUrl: String =
        "https://github.com/treeklyz-afk/zx-linux/releases/latest/download/zx1.tar"

    fun isRealVSCodeInstalled(): Boolean {
        val bin1 = File(engine.bootstrap.rootfsDir, "usr/local/lib/code-server/bin/code-server")
        val bin2 = File(engine.bootstrap.rootfsDir, "usr/bin/code-server")
        return bin1.exists() || bin2.exists()
    }

    fun isAlreadyInstalled(): Boolean {
        if (markerFile.exists()) {
            val txt = try { markerFile.readText() } catch (_: Exception) { "" }
            if (txt.contains("v5.0.0")) return true
        }
        return prefs.zxPackInstalled.value && isRealVSCodeInstalled()
    }

    fun refreshInstalledState() {
        val inst = isAlreadyInstalled()
        if (inst != prefs.zxPackInstalled.value) {
            prefs.setZxPackInstalled(inst)
        }
        if (!_status.value.isInstalling) {
            _status.value = _status.value.copy(
                installed = inst,
                progress = if (inst) 1f else 0f,
                message = if (inst) "zx1.tar v5.0 ready offline (VS Code + gh + CF + 85 PKGs)" else ""
            )
        }
    }

    fun startDownloadAndInstall(customUrl: String = packUrl, forceReinstall: Boolean = false) {
        if (_status.value.isInstalling) return
        if (!forceReinstall && isAlreadyInstalled()) {
            refreshInstalledState()
            return
        }
        activeJob = scope.launch {
            runInstall(customUrl)
        }
    }

    fun cancelDownload() {
        activeJob?.cancel()
        activeJob = null
        _status.value = ZxPackStatus(
            isInstalling = false,
            progress = 0f,
            message = "Download cancelled",
            installed = isAlreadyInstalled()
        )
    }

    private suspend fun runInstall(customUrl: String): Boolean {
        if (!engine.canExecuteProot()) {
            val msg = "Extract Ubuntu ARM64 first before installing zx1.tar."
            _status.value = ZxPackStatus(isInstalling = false, error = msg, message = msg, installed = false)
            ErrorLogManager.log("zx1.tar", msg)
            return false
        }

        try {
            ZXLinuxService.start(context)
        } catch (_: Exception) {
        }

        val tempTar = File(engine.bootstrap.prootTmpDir.parentFile ?: engine.bootstrap.ubuntuRoot, "zx1.tar")
        val stageDir = File(engine.bootstrap.rootfsDir, "var/cache/zx1")
        try {
            _status.value = ZxPackStatus(isInstalling = true, progress = 0.02f, message = "Connecting to GitHub Release...")
            tempTar.parentFile?.mkdirs()

            var urlStr = customUrl
            var conn: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 8) {
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 25_000
                    readTimeout = 120_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "ZXLinux-Android/5.0")
                }
                val code = conn.responseCode
                if (code in 301..308) {
                    val loc = conn.getHeaderField("Location") ?: break
                    conn.disconnect()
                    urlStr = loc
                    redirects++
                } else {
                    break
                }
            }

            if (conn == null || conn.responseCode !in 200..299) {
                val code = conn?.responseCode ?: -1
                throw IllegalStateException("Download failed (HTTP $code). Check internet connection.")
            }

            val total = conn.contentLengthLong.takeIf { it > 0 } ?: 135L * 1024L * 1024L
            var downloaded = 0L
            val startMs = System.currentTimeMillis()
            var lastUiMs = 0L

            conn.inputStream.use { input ->
                FileOutputStream(tempTar).use { out ->
                    val buf = ByteArray(64 * 1024)
                    var n: Int
                    while (input.read(buf).also { n = it } != -1) {
                        out.write(buf, 0, n)
                        downloaded += n
                        val now = System.currentTimeMillis()
                        if (now - lastUiMs > 120L) {
                            lastUiMs = now
                            val elapsedSec = ((now - startMs) / 1000.0).coerceAtLeast(0.2)
                            val speedTxt = "${ProjectRepository.formatSize((downloaded / elapsedSec).toLong())}/s"
                            val pct = ((downloaded.toFloat() / total.toFloat()) * 100f).toInt().coerceIn(0, 99)
                            val frac = (downloaded.toFloat() / total.toFloat()).coerceIn(0.02f, 0.99f) * 0.60f
                            _status.value = ZxPackStatus(
                                isInstalling = true,
                                progress = frac,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                speedText = speedTxt,
                                message = "${ProjectRepository.formatSize(downloaded)} / ${ProjectRepository.formatSize(total)} ($pct%) • $speedTxt"
                            )
                        }
                    }
                }
            }
            conn.disconnect()

            _status.value = ZxPackStatus(
                isInstalling = true,
                progress = 0.64f,
                downloadedBytes = downloaded,
                totalBytes = downloaded,
                message = "Extracting Real VS Code, gh, CF & ARM64 debs..."
            )
            stageDir.mkdirs()

            val buffered = BufferedInputStream(FileInputStream(tempTar), 64 * 1024)
            buffered.mark(8)
            val magic = ByteArray(6)
            val readM = buffered.read(magic)
            buffered.reset()

            val isXz = readM >= 6 &&
                (magic[0].toInt() and 0xFF) == 0xFD &&
                magic[1].toInt().toChar() == '7' &&
                magic[2].toInt().toChar() == 'z' &&
                magic[3].toInt().toChar() == 'X' &&
                magic[4].toInt().toChar() == 'Z' &&
                magic[5].toInt() == 0x00

            val isGzip = readM >= 2 &&
                (magic[0].toInt() and 0xFF) == 0x1F &&
                (magic[1].toInt() and 0xFF) == 0x8B

            val sourceStream = when {
                isXz -> XZCompressorInputStream(buffered)
                isGzip -> GzipCompressorInputStream(buffered, true)
                else -> buffered
            }

            val deferredHardLinks = mutableListOf<Pair<File, File>>()
            var extractedCount = 0
            var lastUiExtract = 0L

            sourceStream.use { rawIn ->
                TarArchiveInputStream(rawIn).use { tarIn ->
                    var entry: TarArchiveEntry? = tarIn.nextEntry
                    while (entry != null) {
                        val name = entry.name.removePrefix("./").removePrefix("/")
                        if (name.isNotEmpty() && !name.contains("..")) {
                            val dest = if (name.startsWith("usr/")) {
                                File(engine.bootstrap.rootfsDir, name)
                            } else {
                                File(stageDir, name)
                            }
                            val mode = entry.mode and 0b111111111111
                            when {
                                entry.isDirectory -> {
                                    dest.mkdirs()
                                }
                                entry.isSymbolicLink -> {
                                    dest.parentFile?.mkdirs()
                                    if (dest.exists() || isSymlink(dest)) dest.delete()
                                    try {
                                        Os.symlink(entry.linkName, dest.absolutePath)
                                    } catch (_: ErrnoException) {
                                    }
                                }
                                entry.isLink -> {
                                    val targetRel = entry.linkName.removePrefix("./").removePrefix("/")
                                    val target = if (targetRel.startsWith("usr/")) {
                                        File(engine.bootstrap.rootfsDir, targetRel)
                                    } else {
                                        File(stageDir, targetRel)
                                    }
                                    deferredHardLinks.add(target to dest)
                                }
                                entry.isFile -> {
                                    dest.parentFile?.mkdirs()
                                    if (dest.exists() || isSymlink(dest)) dest.delete()
                                    FileOutputStream(dest).use { fos ->
                                        val buf = ByteArray(32 * 1024)
                                        var len: Int
                                        while (tarIn.read(buf).also { len = it } != -1) {
                                            fos.write(buf, 0, len)
                                        }
                                    }
                                    if (mode != 0) {
                                        try {
                                            Os.chmod(dest.absolutePath, mode or 0b110000000)
                                        } catch (_: ErrnoException) {
                                        }
                                    } else if (name.contains("bin/") || name.endsWith(".sh") || name.endsWith("cloudflared") || name.endsWith("/node")) {
                                        try { Os.chmod(dest.absolutePath, 493) } catch (_: ErrnoException) { dest.setExecutable(true, false) }
                                    }
                                }
                            }
                            extractedCount++
                            val now = System.currentTimeMillis()
                            if (now - lastUiExtract > 250L) {
                                lastUiExtract = now
                                val pct = (0.64f + (extractedCount.toFloat() / 6000f) * 0.22f).coerceIn(0.64f, 0.86f)
                                _status.value = ZxPackStatus(
                                    isInstalling = true,
                                    progress = pct,
                                    message = "Unpacking $extractedCount files (VS Code + tools)..."
                                )
                            }
                        }
                        entry = tarIn.nextEntry
                    }
                }
            }

            for ((target, link) in deferredHardLinks) {
                try {
                    link.parentFile?.mkdirs()
                    if (link.exists() || isSymlink(link)) link.delete()
                    if (target.exists()) {
                        try { Os.link(target.absolutePath, link.absolutePath) }
                        catch (_: ErrnoException) { target.copyTo(link, overwrite = true) }
                    }
                } catch (_: Exception) {
                }
            }

            // Immediately delete downloaded tar archive to save phone storage
            tempTar.delete()

            _status.value = ZxPackStatus(
                isInstalling = true,
                progress = 0.89f,
                message = "Configuring VS Code, gh, CF & Termux PKGs..."
            )
            val installScript = File(stageDir, "install-zx1.sh")
            val output = if (installScript.exists()) {
                engine.runCommandOnce("bash /var/cache/zx1/install-zx1.sh 2>&1")
            } else {
                engine.runCommandOnce(
                    "dpkg --configure -a 2>/dev/null || true; " +
                        "if [ -d /var/cache/zx1/debs ]; then dpkg -i --force-depends --force-overwrite /var/cache/zx1/debs/*.deb 2>&1 || true; fi; " +
                        "dpkg --configure -a 2>&1 || true; rm -rf /var/cache/zx1/debs"
                )
            }

            engine.bootstrap.deleteRecursively(stageDir)

            markerFile.parentFile?.mkdirs()
            markerFile.writeText("zx1=v5.0.0\ninstalled=${System.currentTimeMillis()}\nfiles=$extractedCount\n")
            prefs.setZxPackInstalled(true)

            engine.probeAllTools()

            _status.value = ZxPackStatus(
                isInstalling = false,
                progress = 1f,
                message = "zx1.tar v5.0 ready! ($extractedCount files • cache cleaned)",
                installed = true
            )
            if (output.contains("dpkg: error", ignoreCase = true)) {
                ErrorLogManager.log("zx1.tar/dpkg", "Completed with dpkg warnings", output.takeLast(1400))
            }
            return true
        } catch (e: kotlinx.coroutines.CancellationException) {
            tempTar.delete()
            return false
        } catch (e: Exception) {
            tempTar.delete()
            val errMsg = e.localizedMessage ?: "zx1.tar install failed"
            ErrorLogManager.logThrowable("zx1.tar", e)
            _status.value = ZxPackStatus(
                isInstalling = false,
                progress = 0f,
                message = errMsg,
                error = errMsg,
                installed = isAlreadyInstalled()
            )
            return false
        }
    }

    private fun isSymlink(file: File): Boolean {
        return try {
            val lstat = Os.lstat(file.absolutePath)
            (lstat.st_mode and OsConstants.S_IFMT) == OsConstants.S_IFLNK
        } catch (_: Exception) {
            false
        }
    }
}
