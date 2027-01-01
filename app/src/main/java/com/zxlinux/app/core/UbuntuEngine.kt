package com.zxlinux.app.core

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.atomic.AtomicLong

/**
 * Core execution engine for ZX Linux.
 * Runs real Ubuntu 24.04 LTS ARM64 commands and interactive shells via bundled Termux PRoot.
 * Gracefully supports offline diagnostics/filesystem commands if rootfs is absent in dev builds.
 */
class UbuntuEngine(
    private val context: Context,
    val bootstrap: UbuntuBootstrap,
    val prefs: AppPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lineIdGen = AtomicLong(1L)

    val shellOptions = listOf(
        ShellOption("ubuntu_bash", "ZX Shell (bash)", "/bin/bash", asRoot = false),
        ShellOption("ubuntu_sh", "POSIX Shell (sh)", "/bin/sh", asRoot = false),
        ShellOption("ubuntu_root", "ZX Root Shell (#)", "/bin/bash", asRoot = true)
    )

    private val _selectedShell = MutableStateFlow(
        shellOptions.firstOrNull { it.id == prefs.defaultShellId.value } ?: shellOptions.first()
    )
    val selectedShell: StateFlow<ShellOption> = _selectedShell.asStateFlow()

    private val _terminalLines = MutableStateFlow<List<TerminalLine>>(emptyList())
    val terminalLines: StateFlow<List<TerminalLine>> = _terminalLines.asStateFlow()

    private val _shellRunning = MutableStateFlow(false)
    val shellRunning: StateFlow<Boolean> = _shellRunning.asStateFlow()

    private val _desktopOnline = MutableStateFlow(false)
    val desktopOnline: StateFlow<Boolean> = _desktopOnline.asStateFlow()

    private val _desktopUrl = MutableStateFlow("file:///android_asset/desktop/index.html")
    val desktopUrl: StateFlow<String> = _desktopUrl.asStateFlow()

    private val _x11Installed = MutableStateFlow(false)
    val x11Installed: StateFlow<Boolean> = _x11Installed.asStateFlow()

    private val _tools = MutableStateFlow(defaultToolCatalog())
    val tools: StateFlow<List<ToolItem>> = _tools.asStateFlow()

    private val _toolBannerMessage = MutableStateFlow<String?>(null)
    val toolBannerMessage: StateFlow<String?> = _toolBannerMessage.asStateFlow()

    private val _isProbingTools = MutableStateFlow(false)
    val isProbingTools: StateFlow<Boolean> = _isProbingTools.asStateFlow()

    @Volatile
    private var activeProcess: Process? = null

    @Volatile
    private var activeWriter: BufferedWriter? = null

    private fun buildProotCommand(
        shellPath: String = "/bin/bash",
        command: String? = null,
        workingDir: String = "/home/zx",
        asRoot: Boolean = true
    ): ProcessBuilder {
        bootstrap.prootTmpDir.mkdirs()
        val effectiveHome = if (asRoot) "/root" else "/home/zx"
        val effectiveUser = if (asRoot) "root" else "zx"

        val cmd = mutableListOf(
            bootstrap.prootBinary.absolutePath,
            "--link2symlink",
            "-0",
            "-r", bootstrap.rootfsDir.absolutePath,
            "-b", "/dev",
            "-b", "/proc",
            "-b", "/sys",
            "-b", "${File(bootstrap.rootfsDir, "tmp").absolutePath}:/dev/shm",
            "-w", workingDir
        )

        val sdcard = File("/sdcard")
        if (sdcard.exists() && sdcard.isDirectory && sdcard.listFiles() != null) {
            cmd.addAll(listOf("-b", "/sdcard:/sdcard"))
        }

        val envArgs = listOf(
            "/usr/bin/env", "-i",
            "HOME=$effectiveHome",
            "USER=$effectiveUser",
            "LOGNAME=$effectiveUser",
            "SHELL=$shellPath",
            "TERM=xterm-256color",
            "LANG=C.UTF-8",
            "LC_ALL=C.UTF-8",
            "TMPDIR=/tmp",
            "XDG_RUNTIME_DIR=/tmp",
            "DISPLAY=:1",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "DEBIAN_FRONTEND=noninteractive"
        )
        cmd.addAll(envArgs)

        if (command != null) {
            cmd.addAll(listOf(shellPath, "-c", command))
        } else {
            cmd.addAll(listOf(shellPath, "-i"))
        }

        return ProcessBuilder(cmd).apply {
            redirectErrorStream(true)
            directory(bootstrap.rootfsDir)
            environment().apply {
                put("LD_LIBRARY_PATH", bootstrap.nativeLibDir.absolutePath)
                put("PROOT_LOADER", bootstrap.prootLoader.absolutePath)
                if (bootstrap.prootLoader32.exists()) {
                    put("PROOT_LOADER_32", bootstrap.prootLoader32.absolutePath)
                }
                put("PROOT_TMP_DIR", bootstrap.prootTmpDir.absolutePath)
                put("PROOT_NO_SECCOMP", "1")
            }
        }
    }

    fun canExecuteProot(): Boolean {
        return bootstrap.isExtracted() && bootstrap.isProotAvailable()
    }

    fun selectShell(option: ShellOption) {
        _selectedShell.value = option
        prefs.setDefaultShellId(option.id)
        restartShell()
    }

    fun appendLine(text: String, isError: Boolean = false) {
        val current = _terminalLines.value
        val next = (current + TerminalLine(lineIdGen.getAndIncrement(), text, isError))
            .takeLast(800)
        _terminalLines.value = next
    }

    fun clearTerminal() {
        _terminalLines.value = emptyList()
        val promptPrefix = if (_selectedShell.value.asRoot) "\u001B[1;31mroot@zx-linux\u001B[0m" else "\u001B[1;32mzx@zx-linux\u001B[0m"
        appendLine("$promptPrefix:\u001B[1;34m~\u001B[0m\$ ")
    }

    fun ensureShellStarted() {
        if (_shellRunning.value && activeProcess?.isAlive == true) return
        startShell(_selectedShell.value)
    }

    fun restartShell() {
        stopShell()
        startShell(_selectedShell.value)
    }

    fun stopShell() {
        try {
            activeWriter?.close()
        } catch (_: Exception) {
        }
        try {
            activeProcess?.destroyForcibly()
        } catch (_: Exception) {
        }
        activeWriter = null
        activeProcess = null
        _shellRunning.value = false
    }

    private fun startShell(option: ShellOption) {
        if (_shellRunning.value) return
        _terminalLines.value = emptyList()

        if (!canExecuteProot()) {
            _shellRunning.value = false
            appendLine("\u001B[1;38;5;208mZX Linux v6.1.0\u001B[0m — ARM64 Core Runtime")
            if (!bootstrap.isExtracted()) {
                appendLine("\u001B[33m[!]\u001B[0m ZX Linux core is not extracted yet.")
                if (bootstrap.hasBundledRootfs()) {
                    appendLine("\u001B[36mTap 'Extract ZX Linux Now' below to unpack offline.\u001B[0m")
                } else {
                    appendLine("\u001B[31m[Error]\u001B[0m Bundled core archive missing in this APK.")
                    appendLine("\u001B[90mInstall latest ZX Linux release from GitHub.\u001B[0m")
                }
            } else if (!bootstrap.isProotAvailable()) {
                appendLine("\u001B[31m[Error]\u001B[0m PRoot binary missing or CPU is not arm64-v8a.")
                appendLine("\u001B[90mDetected ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}\u001B[0m")
            }
            return
        }

        scope.launch {
            try {
                // Keep DNS & Termux++ pkg wrappers fresh on every shell boot (for existing upgrades too!)
                bootstrap.ensureRuntimeHelpers()
                val workDir = if (option.asRoot) "/root" else "/home/zx"
                val proc = buildProotCommand(
                    shellPath = option.shellPath,
                    command = null,
                    workingDir = workDir,
                    asRoot = option.asRoot
                ).start()

                activeProcess = proc
                activeWriter = BufferedWriter(OutputStreamWriter(proc.outputStream))
                _shellRunning.value = true

                val bannerPrompt = if (option.asRoot) {
                    "\u001B[1;31m┌──(\u001B[1;37mroot@zx-linux\u001B[1;31m)-[\u001B[1;33m/root\u001B[1;31m]\u001B[0m\n\u001B[1;31m└─#\u001B[0m neofetch"
                } else {
                    "\u001B[1;32m┌──(\u001B[1;37mzx@zx-linux\u001B[1;32m)-[\u001B[1;36m/home/zx\u001B[1;32m]\u001B[0m\n\u001B[1;32m└─$\u001B[0m neofetch"
                }
                appendLine(bannerPrompt)
                activeWriter?.write("neofetch\n")
                activeWriter?.flush()

                // Chunked reader handles BOTH '\n' new lines AND '\r' live progress bars (apt, curl, wget, pip, git!)
                val reader = InputStreamReader(proc.inputStream, Charsets.UTF_8)
                val buf = CharArray(2048)
                val lineBuf = StringBuilder()
                var overwriteLast = false

                fun flushLine(isCarriageReturn: Boolean) {
                    val content = lineBuf.toString()
                    lineBuf.clear()
                    if (content.isEmpty() && !isCarriageReturn) {
                        appendLine("")
                        return
                    }
                    if (overwriteLast) {
                        replaceLastLine(content)
                    } else {
                        appendLine(content)
                    }
                    overwriteLast = isCarriageReturn
                }

                var n: Int
                while (reader.read(buf).also { n = it } != -1) {
                    for (i in 0 until n) {
                        when (val ch = buf[i]) {
                            '\r' -> {
                                if (lineBuf.isNotEmpty()) flushLine(isCarriageReturn = true)
                                else overwriteLast = true
                            }
                            '\n' -> {
                                flushLine(isCarriageReturn = false)
                            }
                            else -> lineBuf.append(ch)
                        }
                    }
                    // Flush partial interactive prompts immediately (no trailing newline!)
                    if (lineBuf.isNotEmpty() && (lineBuf.endsWith("$ ") || lineBuf.endsWith("# ") || lineBuf.endsWith(": ") || lineBuf.endsWith("] "))) {
                        flushLine(isCarriageReturn = false)
                    }
                }
                if (lineBuf.isNotEmpty()) flushLine(isCarriageReturn = false)

                val exitCode = proc.waitFor()
                appendLine("\u001B[90m[ZX Linux session exited with code $exitCode]\u001B[0m")
                if (exitCode != 0) {
                    ErrorLogManager.log("Terminal/PRoot", "Shell exited with code $exitCode")
                }
            } catch (e: Exception) {
                ErrorLogManager.logThrowable("Terminal/PRoot", e)
                appendLine("\u001B[31m[PRoot error] ${e.localizedMessage}\u001B[0m", isError = true)
            } finally {
                _shellRunning.value = false
                activeProcess = null
                activeWriter = null
            }
        }
    }

    private fun replaceLastLine(text: String) {
        val current = _terminalLines.value
        if (current.isEmpty()) {
            appendLine(text)
            return
        }
        val last = current.last()
        _terminalLines.value = current.dropLast(1) + last.copy(rawText = text)
    }

    private fun looksLikeServerCommand(cmd: String): Boolean {
        val lower = cmd.lowercase()
        return listOf(
            "http.server", "npm start", "npm run dev", "node ", "flask",
            "uvicorn", "code-server", "zx-vscode", "vncserver", "zx-desktop start",
            "vite", "gunicorn", "cloudflared", "yt-dlp", "zx-video", "zx-bg-dl", "aria2c", "pkg install", "pkg upgrade"
        ).any { lower.contains(it) }
    }

    private fun normalizeSmartCommand(raw: String): String {
        val parts = raw.trim().split(Regex("\\s+"), limit = 2)
        if (parts.isEmpty()) return raw
        val head = parts[0]
        val tail = parts.getOrNull(1) ?: ""
        val mapped = when (head.lowercase()) {
            "pkg" -> "pkg"
            "apt" -> if (head != "apt") "apt" else return raw
            "pip" -> "pip3"
            "python" -> "python3"
            else -> return raw
        }
        return if (tail.isEmpty()) mapped else "$mapped $tail"
    }

    fun sendCommand(rawCommand: String) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) {
            sendRawInput("\n")
            return
        }
        val cmd = normalizeSmartCommand(trimmed)
        prefs.addHistoryCommand(trimmed)

        val prompt = if (_selectedShell.value.asRoot) {
            "\u001B[1;31m┌──(\u001B[1;37mroot@zx-linux\u001B[1;31m)\u001B[0m\n\u001B[1;31m└─#\u001B[0m "
        } else {
            "\u001B[1;32m┌──(\u001B[1;37mzx@zx-linux\u001B[1;32m)\u001B[0m\n\u001B[1;32m└─$\u001B[0m "
        }
        appendLine("$prompt$trimmed")

        if (cmd == "clear") {
            clearTerminal()
            return
        }

        if (looksLikeServerCommand(cmd) && !ZXLinuxService.isRunning.value) {
            try {
                ZXLinuxService.start(context)
                appendLine("\u001B[36m[Service]\u001B[0m Background download/server keep-alive activated.")
            } catch (_: Exception) {
            }
        }

        if (canExecuteProot() && activeWriter != null && activeProcess?.isAlive == true) {
            sendRawInput("$cmd\n")
            return
        }

        if (canExecuteProot()) {
            ensureShellStarted()
            scope.launch {
                kotlinx.coroutines.delay(450)
                if (activeWriter != null && activeProcess?.isAlive == true) {
                    sendRawInput("$cmd\n")
                } else {
                    val out = runCommandOnce(cmd)
                    out.lines().forEach { appendLine(it) }
                }
            }
            return
        }

        appendLine("\u001B[31m[Unavailable]\u001B[0m ZX Linux ARM64 PRoot is not active yet. Tap 'Extract ZX Linux Now'.", isError = true)
    }

    fun sendRawInput(data: String) {
        scope.launch {
            try {
                activeWriter?.write(data)
                activeWriter?.flush()
            } catch (e: Exception) {
                appendLine("\u001B[31m[Input error] ${e.localizedMessage}\u001B[0m", isError = true)
            }
        }
    }

    fun sendCtrlC() {
        if (activeWriter != null && activeProcess?.isAlive == true) {
            sendRawInput("\u0003")
            appendLine("^C")
        }
    }

    fun startRawProotProcess(command: String, workingDir: String = "/home/zx"): Process {
        return buildProotCommand(
            shellPath = "/bin/bash",
            command = command,
            workingDir = workingDir,
            asRoot = true
        ).start()
    }

    suspend fun runCommandOnce(command: String, workingDir: String = "/home/zx", timeoutSec: Long = 120): String =
        withContext(Dispatchers.IO) {
            if (!canExecuteProot()) {
                return@withContext "ZX Linux core unavailable on this build."
            }
            try {
                val proc = buildProotCommand(
                    shellPath = "/bin/bash",
                    command = command,
                    workingDir = workingDir,
                    asRoot = true
                ).start()
                val output = proc.inputStream.bufferedReader().readText()
                proc.waitFor()
                output.trimEnd()
            } catch (e: Exception) {
                "Error: ${e.localizedMessage}"
            }
        }

    suspend fun probeAllTools(): List<ToolItem> = withContext(Dispatchers.IO) {
        _isProbingTools.value = true
        try {
            val current = _tools.value
            val updated = if (!canExecuteProot()) {
                current.map { it.copy(installed = false, installedVersion = "") }
            } else {
                val probeScript = buildString {
                    current.forEach { t ->
                        append("if command -v ${t.binaryCheck} >/dev/null 2>&1; then ")
                        append("VER=$(${t.versionCmd} 2>&1 | head -n 1 | tr -d '\\r'); ")
                        append("echo \"ZXTOOL:${t.id}:1:\$VER\"; ")
                        append("else echo \"ZXTOOL:${t.id}:0:\"; fi\n")
                    }
                    append("if command -v xfce4-session >/dev/null 2>&1 && command -v vncserver >/dev/null 2>&1; then echo \"ZXDESKTOP:1\"; else echo \"ZXDESKTOP:0\"; fi\n")
                }
                val output = runCommandOnce(probeScript)
                val map = mutableMapOf<String, Pair<Boolean, String>>()
                for (line in output.lines()) {
                    if (line.startsWith("ZXTOOL:")) {
                        val parts = line.split(":", limit = 4)
                        if (parts.size >= 4) {
                            map[parts[1]] = (parts[2] == "1") to parts[3].take(42)
                        }
                    } else if (line.startsWith("ZXDESKTOP:")) {
                        _x11Installed.value = line.endsWith(":1")
                    }
                }
                current.map { t ->
                    val status = map[t.id]
                    if (status != null) t.copy(installed = status.first, installedVersion = status.second)
                    else t
                }
            }
            _tools.value = updated
            updated
        } finally {
            _isProbingTools.value = false
        }
    }

    fun installToolAsync(tool: ToolItem) {
        scope.launch {
            installTool(tool)
        }
    }

    suspend fun installTool(tool: ToolItem): Boolean = withContext(Dispatchers.IO) {
        if (!canExecuteProot()) {
            _toolBannerMessage.value = "Extract ZX Linux ARM64 first"
            return@withContext false
        }
        try {
            ZXLinuxService.start(context)
        } catch (_: Exception) {
        }
        val logs = mutableListOf<String>()
        fun updateTool(progress: Float, statusText: String, done: Boolean = false, installed: Boolean? = null, version: String? = null) {
            _tools.value = _tools.value.map { cur ->
                if (cur.id == tool.id) {
                    cur.copy(
                        installing = !done,
                        installProgress = progress.coerceIn(0f, 1f),
                        installStatusText = statusText,
                        installLogs = logs.takeLast(14),
                        installed = installed ?: cur.installed,
                        installedVersion = version ?: cur.installedVersion
                    )
                } else cur
            }
            if (!done) {
                ZXLinuxService.updateDownloadNotification(
                    context,
                    "Installing ${tool.name}",
                    statusText,
                    (progress * 100f).toInt()
                )
            }
        }

        bootstrap.ensureRuntimeHelpers()
        updateTool(0.05f, "Preparing package manager...")
        _toolBannerMessage.value = "Installing ${tool.name} (${tool.sizeHint.ifEmpty { "fetching" }})..."

        val sizeRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(kB|MB|GB|B)""", RegexOption.IGNORE_CASE)
        val pctRegex = Regex("""(\d{1,3})%""")
        var fetchedTotalKb = 0.0
        var getCount = 0

        try {
            val safeCmd = "rm -f /var/lib/dpkg/lock-frontend /var/lib/dpkg/lock /var/lib/apt/lists/lock /var/cache/apt/archives/lock 2>/dev/null || true; " +
                "dpkg --configure -a 2>/dev/null || true; " +
                "if [ ! -s /etc/resolv.conf ]; then printf 'nameserver 8.8.8.8\\nnameserver 1.1.1.1\\n' > /etc/resolv.conf; fi; " +
                "(${tool.installCmd}) 2>&1 || (apt-get update -o Acquire::Retries=5 && (${tool.installCmd})) 2>&1"
            val proc = buildProotCommand(
                shellPath = "/bin/bash",
                command = safeCmd,
                workingDir = "/home/zx",
                asRoot = true
            ).start()

            val reader = BufferedReader(InputStreamReader(proc.inputStream))
            var line: String?
            var currentProgress = 0.08f
            while (reader.readLine().also { line = it } != null) {
                val raw = (line ?: continue).trim()
                if (raw.isEmpty()) continue
                logs.add(raw.take(120))

                val lower = raw.lowercase()
                when {
                    lower.startsWith("get:") || lower.startsWith("hit:") -> {
                        getCount++
                        val m = sizeRegex.find(raw)
                        val sizeStr = m?.value ?: ""
                        if (m != null) {
                            val num = m.groupValues[1].replace(",", ".").toDoubleOrNull() ?: 0.0
                            val unit = m.groupValues[2].lowercase()
                            fetchedTotalKb += when (unit) {
                                "gb" -> num * 1024 * 1024
                                "mb" -> num * 1024
                                "kb" -> num
                                else -> num / 1024.0
                            }
                        }
                        currentProgress = (0.10f + (getCount * 0.025f)).coerceAtMost(0.66f)
                        val fetchedLabel = if (fetchedTotalKb >= 1024.0) {
                            String.format("%.1f MB", fetchedTotalKb / 1024.0)
                        } else if (fetchedTotalKb > 0) {
                            String.format("%.0f KB", fetchedTotalKb)
                        } else sizeStr
                        updateTool(
                            currentProgress,
                            "Downloading #$getCount • ${fetchedLabel.ifEmpty { tool.sizeHint }}"
                        )
                    }
                    lower.startsWith("fetched ") -> {
                        currentProgress = 0.70f
                        updateTool(currentProgress, raw.take(64))
                    }
                    lower.startsWith("unpacking ") -> {
                        currentProgress = (currentProgress + 0.03f).coerceIn(0.72f, 0.88f)
                        updateTool(currentProgress, raw.take(54))
                    }
                    lower.startsWith("setting up ") -> {
                        currentProgress = (currentProgress + 0.02f).coerceIn(0.88f, 0.96f)
                        updateTool(currentProgress, raw.take(54))
                    }
                    pctRegex.containsMatchIn(raw) -> {
                        val p = pctRegex.find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 50
                        currentProgress = (p / 100f).coerceIn(0.10f, 0.95f)
                        updateTool(currentProgress, "Progress $p% • ${tool.sizeHint}")
                    }
                    else -> {
                        updateTool(currentProgress, raw.take(54))
                    }
                }
            }
            proc.waitFor()

            updateTool(0.98f, "Verifying installation...")
            val check = runCommandOnce("command -v ${tool.binaryCheck} >/dev/null 2>&1 && (${tool.versionCmd} 2>&1 | head -n 1)")
            val ok = check.isNotBlank() && !check.startsWith("Error:")
            ZXLinuxService.clearDownloadNotification(context)
            updateTool(
                progress = if (ok) 1f else 0f,
                statusText = if (ok) "Installed successfully!" else "Failed — tap Copy Log",
                done = true,
                installed = ok,
                version = if (ok) check.take(42) else ""
            )
            if (ok) {
                _toolBannerMessage.value = "${tool.name} Installed Successfully!"
            } else {
                val tail = logs.takeLast(6).joinToString("\n")
                ErrorLogManager.log("Toolchain/${tool.id}", "Install failed for ${tool.name}", tail)
                _toolBannerMessage.value = "${tool.name} failed — check Settings → Error Logs"
            }
            ok
        } catch (e: Exception) {
            ZXLinuxService.clearDownloadNotification(context)
            ErrorLogManager.logThrowable("Toolchain/${tool.id}", e)
            updateTool(0f, "Error: ${e.localizedMessage}", done = true)
            _toolBannerMessage.value = "Install error: ${e.localizedMessage}"
            false
        }
    }

    suspend fun removeTool(tool: ToolItem): Boolean = withContext(Dispatchers.IO) {
        if (!canExecuteProot()) return@withContext false
        _tools.value = _tools.value.map { if (it.id == tool.id) it.copy(installing = true) else it }
        runCommandOnce("${tool.removeCmd} 2>&1")
        val probed = probeAllTools()
        val stillThere = probed.firstOrNull { it.id == tool.id }?.installed == true
        _toolBannerMessage.value = if (!stillThere) "${tool.name} Removed" else "Could not remove ${tool.name}"
        !stillThere
    }

    fun clearToolBanner() {
        _toolBannerMessage.value = null
    }

    suspend fun connectDesktop(preferX11: Boolean = false): String = withContext(Dispatchers.IO) {
        if (preferX11 && canExecuteProot()) {
            val res = prefs.desktopResolution.value
            val out = runCommandOnce("zx-desktop start $res")
            if (out.contains("DESKTOP_STARTED:")) {
                val url = out.substringAfter("DESKTOP_STARTED:").lineSequence().first().trim()
                _x11Installed.value = true
                _desktopUrl.value = url
                _desktopOnline.value = true
                return@withContext url
            }
        }
        // Offline Built-in XFCE-style Desktop (always works smoothly offline!)
        val builtIn = "file:///android_asset/desktop/index.html"
        _desktopUrl.value = builtIn
        _desktopOnline.value = true
        builtIn
    }

    suspend fun disconnectDesktop() = withContext(Dispatchers.IO) {
        if (canExecuteProot() && _desktopUrl.value.startsWith("http://127.0.0.1")) {
            runCommandOnce("zx-desktop stop")
        }
        _desktopOnline.value = false
    }

    suspend fun gatherSystemInfo(): UbuntuSystemInfo = withContext(Dispatchers.IO) {
        val prootReady = canExecuteProot()
        val prettyName = if (prootReady) {
            "ZX Linux 24.04 ARM64"
        } else {
            bootstrap.readBundledVersion()
        }
        val kernel = try {
            System.getProperty("os.version") ?: "Android Linux"
        } catch (_: Exception) {
            "Android Linux"
        }
        val arch = if (prootReady) {
            runCommandOnce("uname -m").ifBlank { Build.SUPPORTED_ABIS.firstOrNull() ?: "aarch64" }
        } else {
            Build.SUPPORTED_ABIS.firstOrNull() ?: "aarch64"
        }
        val sizeBytes = try {
            var s = 0L
            bootstrap.rootfsDir.walkTopDown().maxDepth(4).forEach { if (it.isFile) s += it.length() }
            s
        } catch (_: Exception) { 0L }

        UbuntuSystemInfo(
            osPrettyName = prettyName,
            arch = arch,
            kernel = kernel,
            hostAbi = Build.SUPPORTED_ABIS.joinToString(", "),
            rootfsPath = bootstrap.rootfsDir.absolutePath,
            rootfsSize = ProjectRepository.formatSize(sizeBytes),
            prootPath = bootstrap.prootBinary.absolutePath,
            prootReady = prootReady,
            x11Installed = _x11Installed.value,
            offlineReady = true,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        )
    }

    companion object {
        fun defaultToolCatalog(): List<ToolItem> = listOf(
            ToolItem(
                id = "gcc",
                name = "GCC / G++",
                subtitle = "C / C++ Compiler",
                category = ToolCategory.LANGUAGES,
                binaryCheck = "gcc",
                versionCmd = "gcc --version",
                installCmd = "apt-get update && apt-get install -y build-essential gcc g++",
                removeCmd = "apt-get remove -y gcc g++",
                colorHex = 0xFF3B82F6,
                shortBadge = "C++",
                sizeHint = "~180 MB"
            ),
            ToolItem(
                id = "python3",
                name = "Python 3",
                subtitle = "Python 3.12, pip & venv",
                category = ToolCategory.LANGUAGES,
                binaryCheck = "python3",
                versionCmd = "python3 --version",
                installCmd = "apt-get update && apt-get install -y python3 python3-pip python3-venv",
                removeCmd = "apt-get remove -y python3 python3-pip",
                colorHex = 0xFFFACC15,
                shortBadge = "PY",
                sizeHint = "~45 MB"
            ),
            ToolItem(
                id = "node",
                name = "Node.js",
                subtitle = "JavaScript Runtime & npm",
                category = ToolCategory.LANGUAGES,
                binaryCheck = "node",
                versionCmd = "node --version",
                installCmd = "apt-get update && apt-get install -y nodejs npm",
                removeCmd = "apt-get remove -y nodejs npm",
                colorHex = 0xFF22C55E,
                shortBadge = "JS",
                sizeHint = "~55 MB"
            ),
            ToolItem(
                id = "java",
                name = "Java 21",
                subtitle = "OpenJDK Development Kit",
                category = ToolCategory.LANGUAGES,
                binaryCheck = "java",
                versionCmd = "java -version",
                installCmd = "apt-get update && apt-get install -y openjdk-21-jdk",
                removeCmd = "apt-get remove -y openjdk-21-jdk",
                colorHex = 0xFFF97316,
                shortBadge = "JVM",
                sizeHint = "~320 MB"
            ),
            ToolItem(
                id = "golang",
                name = "Go (Golang)",
                subtitle = "Fast Compiled Language",
                category = ToolCategory.LANGUAGES,
                binaryCheck = "go",
                versionCmd = "go version",
                installCmd = "apt-get update && apt-get install -y golang-go",
                removeCmd = "apt-get remove -y golang-go",
                colorHex = 0xFF06B6D4,
                shortBadge = "GO",
                sizeHint = "~240 MB"
            ),
            ToolItem(
                id = "php",
                name = "PHP CLI",
                subtitle = "PHP Server & Extensions",
                category = ToolCategory.LANGUAGES,
                binaryCheck = "php",
                versionCmd = "php -v",
                installCmd = "apt-get update && apt-get install -y php-cli php-curl php-mbstring",
                removeCmd = "apt-get remove -y php-cli",
                colorHex = 0xFF818CF8,
                shortBadge = "PHP",
                sizeHint = "~35 MB"
            ),
            ToolItem(
                id = "android_kit",
                name = "Android Build Kit",
                subtitle = "OpenJDK, aapt, apksigner & gradle",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "apksigner",
                versionCmd = "apksigner --version",
                installCmd = "apt-get update && apt-get install -y openjdk-21-jdk aapt apksigner gradle zipalign",
                removeCmd = "apt-get remove -y aapt apksigner gradle zipalign",
                colorHex = 0xFF10B981,
                shortBadge = "APK",
                sizeHint = "~380 MB"
            ),
            ToolItem(
                id = "termux_core",
                name = "Termux Core Utils",
                subtitle = "curl, wget, jq, zip, unzip, ssh",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "jq",
                versionCmd = "jq --version",
                installCmd = "apt-get update && apt-get install -y curl wget jq zip unzip openssh-client nano vim-tiny htop tmux",
                removeCmd = "apt-get remove -y jq htop tmux",
                colorHex = 0xFFEF4444,
                shortBadge = "TX",
                sizeHint = "~28 MB"
            ),
            ToolItem(
                id = "ytdlp",
                name = "yt-dlp",
                subtitle = "YouTube, IG, TikTok Video Downloader",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "yt-dlp",
                versionCmd = "yt-dlp --version",
                installCmd = "mkdir -p /usr/local/bin && curl -fSL --retry 5 https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp -o /usr/local/bin/yt-dlp && chmod 0755 /usr/local/bin/yt-dlp",
                removeCmd = "rm -f /usr/local/bin/yt-dlp",
                colorHex = 0xFFEF4444,
                shortBadge = "YT",
                sizeHint = "~3 MB"
            ),
            ToolItem(
                id = "aria2",
                name = "aria2c",
                subtitle = "Fast Multi-Thread Downloader",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "aria2c",
                versionCmd = "aria2c --version",
                installCmd = "apt-get update -o Acquire::Retries=5 && apt-get install -y --fix-missing aria2",
                removeCmd = "apt-get remove -y aria2",
                colorHex = 0xFF06B6D4,
                shortBadge = "DL",
                sizeHint = "~4 MB"
            ),
            ToolItem(
                id = "ffmpeg",
                name = "FFmpeg",
                subtitle = "Video / Audio Processing",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "ffmpeg",
                versionCmd = "ffmpeg -version",
                installCmd = "apt-get update -o Acquire::Retries=5 && apt-get install -y --fix-missing ffmpeg",
                removeCmd = "apt-get remove -y ffmpeg",
                colorHex = 0xFF22C55E,
                shortBadge = "FF",
                sizeHint = "~120 MB"
            ),
            ToolItem(
                id = "blender",
                name = "Blender 3D",
                subtitle = "3D Characters, Scenes & Rendering",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "blender",
                versionCmd = "blender --version",
                installCmd = "apt-get update -o Acquire::Retries=5 && apt-get install -y --fix-missing blender python3-pil",
                removeCmd = "apt-get remove -y blender blender-data",
                colorHex = 0xFFF97316,
                shortBadge = "3D",
                sizeHint = "~248 MB"
            ),
            ToolItem(
                id = "whisper",
                name = "Whisper AI",
                subtitle = "Voice-to-Text SRT Captions",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "whisper",
                versionCmd = "whisper --help",
                installCmd = "apt-get update -o Acquire::Retries=5 && apt-get install -y --fix-missing python3-pip ffmpeg && pip3 install --break-system-packages -U openai-whisper",
                removeCmd = "pip3 uninstall -y --break-system-packages openai-whisper",
                colorHex = 0xFF8B5CF6,
                shortBadge = "AI",
                sizeHint = "~160 MB"
            ),
            ToolItem(
                id = "wifi_audit",
                name = "WiFi Audit Tools",
                subtitle = "Airgorah deps: iw, ip, macchanger, crunch",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "iw",
                versionCmd = "iw --version",
                installCmd = "apt-get update -o Acquire::Retries=5 && apt-get install -y --fix-missing iw iproute2 macchanger crunch wireless-tools",
                removeCmd = "apt-get remove -y iw macchanger crunch wireless-tools",
                colorHex = 0xFF06B6D4,
                shortBadge = "WF",
                sizeHint = "~3 MB"
            ),
            ToolItem(
                id = "sqlite",
                name = "SQLite3",
                subtitle = "Embedded SQL Database",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "sqlite3",
                versionCmd = "sqlite3 --version",
                installCmd = "apt-get update && apt-get install -y sqlite3",
                removeCmd = "apt-get remove -y sqlite3",
                colorHex = 0xFF38BDF8,
                shortBadge = "SQL",
                sizeHint = "~6 MB"
            ),
            ToolItem(
                id = "cloudflared",
                name = "Cloudflared",
                subtitle = "Localhost Public Tunnel",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "cloudflared",
                versionCmd = "cloudflared --version",
                installCmd = "curl -fsSL https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-arm64 -o /usr/local/bin/cloudflared && chmod +x /usr/local/bin/cloudflared",
                removeCmd = "rm -f /usr/local/bin/cloudflared",
                colorHex = 0xFFF97316,
                shortBadge = "CF",
                sizeHint = "~38 MB"
            ),
            ToolItem(
                id = "git",
                name = "Git",
                subtitle = "Version Control System",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "git",
                versionCmd = "git --version",
                installCmd = "apt-get update && apt-get install -y git",
                removeCmd = "apt-get remove -y git",
                colorHex = 0xFFEF4444,
                shortBadge = "GIT",
                sizeHint = "~18 MB"
            ),
            ToolItem(
                id = "vscode",
                name = "VS Code",
                subtitle = "code-server Web IDE",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "code-server",
                versionCmd = "code-server --version",
                installCmd = "apt-get update && apt-get install -y curl && curl -fsSL https://code-server.dev/install.sh | sh",
                removeCmd = "apt-get remove -y code-server || rm -f /usr/bin/code-server",
                colorHex = 0xFF0EA5E9,
                shortBadge = "VS",
                sizeHint = "~95 MB"
            ),
            ToolItem(
                id = "cmake",
                name = "CMake & Make",
                subtitle = "Native Build System",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "cmake",
                versionCmd = "cmake --version",
                installCmd = "apt-get update && apt-get install -y cmake make ninja-build",
                removeCmd = "apt-get remove -y cmake ninja-build",
                colorHex = 0xFFA855F7,
                shortBadge = "MK",
                sizeHint = "~40 MB"
            ),
            ToolItem(
                id = "rust",
                name = "Rust",
                subtitle = "rustc & cargo toolchain",
                category = ToolCategory.LANGUAGES,
                binaryCheck = "rustc",
                versionCmd = "rustc --version",
                installCmd = "apt-get update && apt-get install -y rustc cargo",
                removeCmd = "apt-get remove -y rustc cargo",
                colorHex = 0xFFFB923C,
                shortBadge = "RS",
                sizeHint = "~450 MB"
            ),
            ToolItem(
                id = "nano",
                name = "Nano & Vim",
                subtitle = "Terminal Code Editors",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "vim",
                versionCmd = "vim --version",
                installCmd = "apt-get update && apt-get install -y nano vim",
                removeCmd = "apt-get remove -y nano vim",
                colorHex = 0xFF14B8A6,
                shortBadge = "ED",
                sizeHint = "~15 MB"
            ),
            ToolItem(
                id = "xfce",
                name = "XFCE4 Desktop",
                subtitle = "Full X11 + TigerVNC + noVNC",
                category = ToolCategory.DEV_TOOLS,
                binaryCheck = "xfce4-session",
                versionCmd = "xfce4-session --version",
                installCmd = "apt-get update && apt-get install -y xfce4 xfce4-terminal tigervnc-standalone-server novnc websockify dbus-x11",
                removeCmd = "apt-get remove -y xfce4 tigervnc-standalone-server novnc",
                colorHex = 0xFF6366F1,
                shortBadge = "DE",
                sizeHint = "~380 MB"
            )
        )
    }
}
