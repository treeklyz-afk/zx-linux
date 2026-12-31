package com.zxlinux.app.core

import android.system.ErrnoException
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Downloads and installs the pre-packaged `zx1.tar` tool bundle directly from
 * the GitHub Release (contains Python3 debs, Git debs, and official Cloudflared ARM64 tunnel binary).
 * Automatically removes temporary downloaded archives after install to minimize device storage!
 */
class ZxPackManager(
    private val engine: UbuntuEngine,
    private val prefs: AppPreferences
) {
    private val _status = MutableStateFlow(
        ZxPackStatus(installed = prefs.zxPackInstalled.value)
    )
    val status: StateFlow<ZxPackStatus> = _status.asStateFlow()

    val packUrl: String =
        "https://github.com/treeklyz-afk/zx-linux/releases/latest/download/zx1.tar"

    suspend fun downloadAndInstall(customUrl: String = packUrl): Boolean = withContext(Dispatchers.IO) {
        if (_status.value.isInstalling) return@withContext false
        if (!engine.canExecuteProot()) {
            val msg = "Extract Ubuntu ARM64 first before installing zx1.tar."
            _status.value = ZxPackStatus(isInstalling = false, error = msg, message = msg)
            ErrorLogManager.log("zx1.tar", msg)
            return@withContext false
        }

        val tempTar = File(engine.bootstrap.prootTmpDir.parentFile ?: engine.bootstrap.ubuntuRoot, "zx1.tar")
        val stageDir = File(engine.bootstrap.rootfsDir, "var/cache/zx1")
        try {
            _status.value = ZxPackStatus(isInstalling = true, progress = 0.05f, message = "Connecting to GitHub Release...")
            tempTar.parentFile?.mkdirs()

            // Download with redirect support
            var urlStr = customUrl
            var conn: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 6) {
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "ZXLinux-Android/3.0")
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
                throw IllegalStateException("Download failed (HTTP $code). Check internet or release URL.")
            }

            val total = conn.contentLengthLong.takeIf { it > 0 } ?: 45L * 1024L * 1024L
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(tempTar).use { out ->
                    val buf = ByteArray(32 * 1024)
                    var n: Int
                    while (input.read(buf).also { n = it } != -1) {
                        out.write(buf, 0, n)
                        downloaded += n
                        val frac = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) * 0.65f
                        _status.value = ZxPackStatus(
                            isInstalling = true,
                            progress = frac,
                            message = "Downloading zx1.tar • ${ProjectRepository.formatSize(downloaded)}"
                        )
                    }
                }
            }
            conn.disconnect()

            _status.value = ZxPackStatus(isInstalling = true, progress = 0.70f, message = "Extracting cloudflared & packages...")
            stageDir.mkdirs()

            var extractedCount = 0
            TarArchiveInputStream(BufferedInputStream(FileInputStream(tempTar), 64 * 1024)).use { tarIn ->
                var entry: TarArchiveEntry? = tarIn.nextEntry
                while (entry != null) {
                    val name = entry.name.removePrefix("./").removePrefix("/")
                    if (name.isNotEmpty() && !name.contains("..")) {
                        val dest = if (name.startsWith("usr/")) {
                            File(engine.bootstrap.rootfsDir, name)
                        } else {
                            File(stageDir, name)
                        }
                        if (entry.isDirectory) {
                            dest.mkdirs()
                        } else if (entry.isFile) {
                            dest.parentFile?.mkdirs()
                            FileOutputStream(dest).use { fos ->
                                val buf = ByteArray(32 * 1024)
                                var len: Int
                                while (tarIn.read(buf).also { len = it } != -1) {
                                    fos.write(buf, 0, len)
                                }
                            }
                            if (name.contains("bin/") || name.endsWith(".sh") || name.endsWith("cloudflared")) {
                                try {
                                    Os.chmod(dest.absolutePath, 493) // 0755
                                } catch (_: ErrnoException) {
                                    dest.setExecutable(true, false)
                                }
                            }
                            extractedCount++
                        }
                    }
                    entry = tarIn.nextEntry
                }
            }

            // Delete downloaded tar immediately to save phone storage
            tempTar.delete()

            _status.value = ZxPackStatus(isInstalling = true, progress = 0.84f, message = "Installing Python3, Git & Cloudflared...")
            val installScript = File(stageDir, "install-zx1.sh")
            val output = if (installScript.exists()) {
                engine.runCommandOnce("bash /var/cache/zx1/install-zx1.sh 2>&1")
            } else {
                engine.runCommandOnce(
                    "if [ -d /var/cache/zx1/debs ]; then dpkg -i --force-depends /var/cache/zx1/debs/*.deb 2>&1 || true; dpkg --configure -a 2>&1 || true; fi; rm -rf /var/cache/zx1/debs"
                )
            }

            // Ensure debs cleanup so storage stays tiny
            engine.bootstrap.deleteRecursively(stageDir)

            // Refresh toolchain detection
            engine.probeAllTools()
            prefs.setZxPackInstalled(true)

            val doneMsg = "zx1.tar installed ($extractedCount files) • Space cleaned!"
            _status.value = ZxPackStatus(
                isInstalling = false,
                progress = 1f,
                message = doneMsg,
                installed = true
            )
            if (output.contains("error", ignoreCase = true) && !output.contains("cloudflared", ignoreCase = true)) {
                ErrorLogManager.log("zx1.tar/install", "Install completed with warnings", output.takeLast(1200))
            }
            true
        } catch (e: Exception) {
            tempTar.delete()
            val errMsg = e.localizedMessage ?: "zx1.tar install failed"
            ErrorLogManager.logThrowable("zx1.tar", e)
            _status.value = ZxPackStatus(
                isInstalling = false,
                progress = 0f,
                message = errMsg,
                error = errMsg,
                installed = prefs.zxPackInstalled.value
            )
            false
        }
    }
}
