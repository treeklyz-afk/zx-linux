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
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Application-scoped downloader, installer & HOT-UPDATE engine for `zx1.tar`.
 * Lets new features, modules, VS Code configs, scripts, and dependencies ship purely
 * through updated `zx1.tar` releases — without forcing users to reinstall the APK!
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

    private val manifestFile: File
        get() = File(engine.bootstrap.rootfsDir, "etc/zx1_manifest.json")

    private val _status = MutableStateFlow(
        ZxPackStatus(
            installed = isAlreadyInstalled(),
            installedVersion = readInstalledVersion(),
            modules = readInstalledModules()
        )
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
        return markerFile.exists() || (prefs.zxPackInstalled.value && isRealVSCodeInstalled())
    }

    private fun readInstalledVersion(): String {
        if (manifestFile.exists()) {
            try {
                val obj = JSONObject(manifestFile.readText())
                val v = obj.optString("version")
                if (v.isNotBlank()) return v
            } catch (_: Exception) {
            }
        }
        if (markerFile.exists()) {
            val txt = try { markerFile.readText() } catch (_: Exception) { "" }
            val m = Regex("""zx1=v?([0-9.]+)""").find(txt)
            if (m != null) return m.groupValues[1]
        }
        return ""
    }

    private fun readInstalledModules(): List<ZxPackModule> {
        if (manifestFile.exists()) {
            try {
                val obj = JSONObject(manifestFile.readText())
                val arr: JSONArray = obj.optJSONArray("modules") ?: return defaultFallbackModules()
                val out = mutableListOf<ZxPackModule>()
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    out.add(
                        ZxPackModule(
                            id = m.optString("id"),
                            name = m.optString("name"),
                            description = m.optString("description"),
                            command = m.optString("command"),
                            category = m.optString("category", "Tool")
                        )
                    )
                }
                if (out.isNotEmpty()) return out
            } catch (_: Exception) {
            }
        }
        return if (isAlreadyInstalled()) defaultFallbackModules() else emptyList()
    }

    private fun defaultFallbackModules(): List<ZxPackModule> = listOf(
        ZxPackModule("vscode", "Real VS Code", "Launch code-server Dark Mobile IDE", "zx-vscode 8443 /home/zx", "IDE"),
        ZxPackModule("python", "Python 3.12", "Check Python runtime version", "python3 --version", "Runtime"),
        ZxPackModule("git", "Git & GitHub CLI", "Check git & gh automation tools", "git --version && gh --version", "Git"),
        ZxPackModule("cloudflared", "Cloudflared Tunnel", "Check Cloudflare tunnel binary", "cloudflared --version", "Deploy"),
        ZxPackModule("apk_build", "APK Builder", "Run ZX Linux Android APK builder", "zx-apk-build /home/zx/Projects/MyAndroidApp", "Build"),
        ZxPackModule("gh_sync", "GitHub Sync", "Pull updates across /home/zx/Projects", "zx-gh-sync", "Automation")
    )

    fun refreshInstalledState() {
        val inst = isAlreadyInstalled()
        if (inst != prefs.zxPackInstalled.value) {
            prefs.setZxPackInstalled(inst)
        }
        if (inst) {
            ensureMobileDarkVSCodeConfig()
        }
        if (!_status.value.isInstalling) {
            val ver = readInstalledVersion()
            _status.value = _status.value.copy(
                installed = inst,
                installedVersion = ver,
                progress = if (inst) 1f else 0f,
                modules = if (inst) readInstalledModules() else emptyList(),
                message = if (inst) {
                    "zx1.tar ${if (ver.isNotBlank()) "v$ver" else ""} ready offline"
                } else {
                    "Required to unlock Python, Real VS Code, Bots & Deploy"
                }
            )
        }
    }

    /**
     * Checks latest GitHub Release tag so users can hot-update `zx1.tar`
     * with new features & dependencies WITHOUT reinstalling the APK!
     */
    fun checkForPackUpdate() {
        if (_status.value.checkingUpdate || _status.value.isInstalling) return
        scope.launch {
            _status.value = _status.value.copy(checkingUpdate = true, error = null)
            try {
                val conn = (URL("https://api.github.com/repos/treeklyz-afk/zx-linux/releases/latest").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "ZXLinux-Android/6.0")
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() ?: ""
                conn.disconnect()
                if (code !in 200..299) {
                    throw IllegalStateException("GitHub API HTTP $code")
                }
                val obj = JSONObject(body)
                val latestTag = obj.optString("tag_name")
                val latestVer = Regex("""v?([0-9]+\.[0-9]+\.[0-9]+)""").find(latestTag)?.groupValues?.get(1) ?: latestTag
                val currentVer = readInstalledVersion()
                val updateReady = isAlreadyInstalled() && latestVer.isNotBlank() && latestVer != currentVer
                _status.value = _status.value.copy(
                    checkingUpdate = false,
                    latestTag = latestTag,
                    updateAvailable = updateReady,
                    message = when {
                        !isAlreadyInstalled() -> "Latest available: $latestTag — tap Install"
                        updateReady -> "New zx1.tar update available ($latestTag)!"
                        else -> "zx1.tar is up to date (v$currentVer)"
                    }
                )
            } catch (e: Exception) {
                ErrorLogManager.logThrowable("zx1.tar/checkUpdate", e)
                _status.value = _status.value.copy(
                    checkingUpdate = false,
                    message = "Update check failed: ${e.localizedMessage}"
                )
            }
        }
    }

    /**
     * Automatically writes pure OLED Dark & Mobile-friendly settings.json for code-server:
     * - Dark Modern theme + pure black/orange OLED workbench customizations
     * - Hides right Copilot/Chat secondary sidebar & minimap & Restricted Mode banner
     * - Enables readable mobile font size (14px), word wrap, auto-save, touch-friendly terminal
     */
    fun ensureMobileDarkVSCodeConfig() {
        try {
            val userDir = File(engine.bootstrap.homeDir, ".local/share/code-server/User")
            userDir.mkdirs()
            val settingsFile = File(userDir, "settings.json")
            val json = JSONObject().apply {
                put("workbench.colorTheme", "Default Dark Modern")
                put("workbench.preferredDarkColorTheme", "Default Dark Modern")
                put("window.autoDetectColorScheme", false)
                put("window.zoomLevel", 0)
                put("editor.fontSize", 14)
                put("editor.lineHeight", 21)
                put("editor.wordWrap", "on")
                put("editor.minimap.enabled", false)
                put("editor.tabSize", 4)
                put("editor.lineNumbers", "on")
                put("editor.smoothScrolling", true)
                put("editor.cursorBlinking", "smooth")
                put("editor.bracketPairColorization.enabled", true)
                put("files.autoSave", "afterDelay")
                put("files.autoSaveDelay", 800)
                put("security.workspace.trust.enabled", false)
                put("security.workspace.trust.startupPrompt", "never")
                put("security.workspace.trust.banner", "never")
                put("workbench.secondarySideBar.defaultVisibility", "hidden")
                put("workbench.startupEditor", "none")
                put("workbench.layoutControl.enabled", false)
                put("workbench.tips.enabled", false)
                put("workbench.welcomePage.walkthroughs.openOnInstall", false)
                put("chat.disableAIFeatures", true)
                put("breadcrumbs.enabled", false)
                put("terminal.integrated.fontSize", 13)
                put("terminal.integrated.defaultProfile.linux", "bash")
                put("git.enableSmartCommit", true)
                put("git.autofetch", false)
                put("workbench.colorCustomizations", JSONObject().apply {
                    put("editor.background", "#0A0A0E")
                    put("sideBar.background", "#0D0D12")
                    put("activityBar.background", "#08080C")
                    put("activityBar.activeBorder", "#F97316")
                    put("activityBarBadge.background", "#F97316")
                    put("statusBar.background", "#101016")
                    put("statusBar.foreground", "#FAFAFA")
                    put("titleBar.activeBackground", "#0B0B10")
                    put("tab.activeBorderTop", "#F97316")
                    put("panel.background", "#08080B")
                    put("button.background", "#F97316")
                    put("focusBorder", "#F97316")
                })
            }
            settingsFile.writeText(json.toString(2) + "\n")

            // Ensure default dark coder config exists too
            val rootConfig = File(engine.bootstrap.homeDir, ".config/code-server")
            rootConfig.mkdirs()
            val configYaml = File(rootConfig, "config.yaml")
            if (!configYaml.exists()) {
                configYaml.writeText(
                    """
                    bind-addr: 127.0.0.1:8443
                    auth: none
                    cert: false
                    disable-telemetry: true
                    disable-update-check: true
                    """.trimIndent() + "\n"
                )
            }
        } catch (e: Exception) {
            ErrorLogManager.logThrowable("VSCodeConfig", e)
        }
    }

    fun startDownloadAndInstall(customUrl: String = packUrl, forceReinstall: Boolean = false) {
        if (_status.value.isInstalling) return
        if (!forceReinstall && isAlreadyInstalled() && !_status.value.updateAvailable) {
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
        _status.value = _status.value.copy(
            isInstalling = false,
            progress = 0f,
            message = "Download cancelled",
            installed = isAlreadyInstalled()
        )
    }

    private suspend fun runInstall(customUrl: String): Boolean {
        if (!engine.canExecuteProot()) {
            val msg = "Extract ZX Linux ARM64 first before installing zx1.tar."
            _status.value = _status.value.copy(isInstalling = false, error = msg, message = msg, installed = false)
            ErrorLogManager.log("zx1.tar", msg)
            return false
        }

        try { ZXLinuxService.start(context) } catch (_: Exception) {}

        val tempTar = File(engine.bootstrap.prootTmpDir.parentFile ?: engine.bootstrap.ubuntuRoot, "zx1.tar")
        val stageDir = File(engine.bootstrap.rootfsDir, "var/cache/zx1")
        try {
            _status.value = _status.value.copy(
                isInstalling = true,
                progress = 0.02f,
                error = null,
                message = "Connecting to GitHub Release..."
            )
            tempTar.parentFile?.mkdirs()

            var urlStr = customUrl
            var conn: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 8) {
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 25_000
                    readTimeout = 120_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "ZXLinux-Android/6.0")
                }
                val code = conn.responseCode
                if (code in 301..308) {
                    val loc = conn.getHeaderField("Location") ?: break
                    conn.disconnect()
                    urlStr = loc
                    redirects++
                } else break
            }

            if (conn == null || conn.responseCode !in 200..299) {
                throw IllegalStateException("Download failed (HTTP ${conn?.responseCode ?: -1}). Check internet.")
            }

            val total = conn.contentLengthLong.takeIf { it > 0 } ?: 200L * 1024L * 1024L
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
                            _status.value = _status.value.copy(
                                isInstalling = true,
                                progress = frac,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                speedText = speedTxt,
                                message = "${ProjectRepository.formatSize(downloaded)} / ${ProjectRepository.formatSize(total)} ($pct%) • $speedTxt"
                            )
                            ZXLinuxService.updateDownloadNotification(
                                context,
                                "Downloading zx1.tar Pack",
                                "${ProjectRepository.formatSize(downloaded)} / ${ProjectRepository.formatSize(total)} • $speedTxt",
                                (frac * 100f).toInt()
                            )
                        }
                    }
                }
            }
            conn.disconnect()

            _status.value = _status.value.copy(
                isInstalling = true,
                progress = 0.64f,
                downloadedBytes = downloaded,
                totalBytes = downloaded,
                message = "Extracting Real VS Code, Modules & DEBs..."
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
                            val dest = when {
                                name.startsWith("usr/") || name.startsWith("etc/") ->
                                    File(engine.bootstrap.rootfsDir, name)
                                else -> File(stageDir, name)
                            }
                            val mode = entry.mode and 0b111111111111
                            when {
                                entry.isDirectory -> dest.mkdirs()
                                entry.isSymbolicLink -> {
                                    dest.parentFile?.mkdirs()
                                    if (dest.exists() || isSymlink(dest)) dest.delete()
                                    try { Os.symlink(entry.linkName, dest.absolutePath) } catch (_: ErrnoException) {}
                                }
                                entry.isLink -> {
                                    val targetRel = entry.linkName.removePrefix("./").removePrefix("/")
                                    val target = if (targetRel.startsWith("usr/") || targetRel.startsWith("etc/")) {
                                        File(engine.bootstrap.rootfsDir, targetRel)
                                    } else File(stageDir, targetRel)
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
                                        try { Os.chmod(dest.absolutePath, mode or 0b110000000) } catch (_: ErrnoException) {}
                                    } else if (name.contains("bin/") || name.endsWith(".sh") || name.endsWith("cloudflared") || name.endsWith("/node")) {
                                        try { Os.chmod(dest.absolutePath, 493) } catch (_: ErrnoException) { dest.setExecutable(true, false) }
                                    }
                                }
                            }
                            extractedCount++
                            val now = System.currentTimeMillis()
                            if (now - lastUiExtract > 250L) {
                                lastUiExtract = now
                                val pct = (0.64f + (extractedCount.toFloat() / 6500f) * 0.22f).coerceIn(0.64f, 0.86f)
                                _status.value = _status.value.copy(
                                    isInstalling = true,
                                    progress = pct,
                                    message = "Unpacking $extractedCount files & modules..."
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
                } catch (_: Exception) {}
            }

            tempTar.delete()

            // Persist hot-update manifest.json into /etc/zx1_manifest.json
            val stagedManifest = File(stageDir, "manifest.json")
            if (stagedManifest.exists()) {
                manifestFile.parentFile?.mkdirs()
                stagedManifest.copyTo(manifestFile, overwrite = true)
            }

            _status.value = _status.value.copy(
                isInstalling = true,
                progress = 0.89f,
                message = "Configuring Dark Mobile VS Code & packages..."
            )
            ensureMobileDarkVSCodeConfig()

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

            val newVer = readInstalledVersion().ifBlank { "6.0.0" }
            markerFile.parentFile?.mkdirs()
            markerFile.writeText("zx1=v$newVer\ninstalled=${System.currentTimeMillis()}\nfiles=$extractedCount\n")
            prefs.setZxPackInstalled(true)

            engine.probeAllTools()

            _status.value = ZxPackStatus(
                isInstalling = false,
                progress = 1f,
                message = "zx1.tar v$newVer unlocked all features! ($extractedCount files)",
                installed = true,
                installedVersion = newVer,
                updateAvailable = false,
                modules = readInstalledModules()
            )
            ZXLinuxService.clearDownloadNotification(context)
            if (output.contains("dpkg: error", ignoreCase = true)) {
                ErrorLogManager.log("zx1.tar/dpkg", "Completed with dpkg warnings", output.takeLast(1400))
            }
            return true
        } catch (e: kotlinx.coroutines.CancellationException) {
            tempTar.delete()
            ZXLinuxService.clearDownloadNotification(context)
            return false
        } catch (e: Exception) {
            tempTar.delete()
            ZXLinuxService.clearDownloadNotification(context)
            val errMsg = e.localizedMessage ?: "zx1.tar install failed"
            ErrorLogManager.logThrowable("zx1.tar", e)
            _status.value = _status.value.copy(
                isInstalling = false,
                progress = 0f,
                message = errMsg,
                error = errMsg,
                installed = isAlreadyInstalled()
            )
            return false
        }
    }

    suspend fun uninstallPack(): Boolean = kotlinx.coroutines.withContext(Dispatchers.IO) {
        try {
            val root = engine.bootstrap.rootfsDir
            listOf(
                "usr/local/lib/code-server",
                "usr/local/bin/code-server",
                "usr/local/bin/zx-vscode",
                "usr/local/bin/cloudflared",
                "usr/local/bin/gh",
                "usr/local/bin/zx-gh-push",
                "usr/local/bin/zx-gh-sync",
                "usr/local/bin/zx-apk-build",
                "etc/zx1_installed",
                "etc/zx1_manifest.json"
            ).forEach { rel ->
                val f = File(root, rel)
                if (f.exists() || isSymlink(f)) engine.bootstrap.deleteRecursively(f)
            }
            prefs.setZxPackInstalled(false)
            _status.value = ZxPackStatus(
                installed = false,
                installedVersion = "",
                progress = 0f,
                message = "zx1.tar removed from File Manager",
                modules = emptyList()
            )
            engine.probeAllTools()
            true
        } catch (e: Exception) {
            ErrorLogManager.logThrowable("zx1.tar/uninstall", e)
            false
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
