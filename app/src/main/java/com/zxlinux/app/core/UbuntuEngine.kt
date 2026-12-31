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
        ShellOption("ubuntu_bash", "Ubuntu Shell", "/bin/bash", asRoot = false),
        ShellOption("ubuntu_sh", "POSIX Shell (sh)", "/bin/sh", asRoot = false),
        ShellOption("ubuntu_root", "Root Shell (#)", "/bin/bash", asRoot = true)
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
        if (sdcard.exists() && sdcard.canRead()) {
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
        val promptPrefix = if (_selectedShell.value.asRoot) "\u001B[1;31mroot@ubuntu\u001B[0m" else "\u001B[1;32mzx@ubuntu\u001B[0m"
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
            _shellRunning.value = true
            appendLine("\u001B[1;35mZX Linux\u001B[0m — Offline Workspace Shell")
            if (!bootstrap.isExtracted()) {
                appendLine("\u001B[33m[Info]\u001B[0m Bundled Ubuntu rootfs not extracted yet (dev preview build).")
            } else if (!bootstrap.isProotAvailable()) {
                appendLine("\u001B[33m[Info]\u001B[0m PRoot binary requires an ARM64 (arm64-v8a) device.")
            }
            appendLine("\u001B[36mTip:\u001B[0m Type 'neofetch', 'ls', 'pwd', 'help', or 'zx-info'.")
            appendLine("\u001B[1;32mzx@ubuntu\u001B[0m:\u001B[1;34m~\u001B[0m\$ ")
            return
        }

        scope.launch {
            try {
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

                // Print live welcome banner + neofetch immediately for awesome first impression
                appendLine("\u001B[1;32mzx@ubuntu\u001B[0m:\u001B[1;34m~\u001B[0m\$ neofetch")
                activeWriter?.write("neofetch\n")
                activeWriter?.flush()

                val reader = BufferedReader(InputStreamReader(proc.inputStream))
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    appendLine(line ?: "")
                }

                val exitCode = proc.waitFor()
                appendLine("\u001B[90m[Process exited with code $exitCode]\u001B[0m")
            } catch (e: Exception) {
                appendLine("\u001B[31m[Shell error] ${e.localizedMessage}\u001B[0m", isError = true)
            } finally {
                _shellRunning.value = false
                activeProcess = null
                activeWriter = null
            }
        }
    }

    fun sendCommand(rawCommand: String) {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) {
            sendRawInput("\n")
            return
        }
        prefs.addHistoryCommand(cmd)

        val prompt = if (_selectedShell.value.asRoot) {
            "\u001B[1;31mroot@ubuntu\u001B[0m:\u001B[1;34m~\u001B[0m# "
        } else {
            "\u001B[1;32mzx@ubuntu\u001B[0m:\u001B[1;34m~\u001B[0m\$ "
        }
        appendLine("$prompt$cmd")

        if (cmd == "clear") {
            clearTerminal()
            return
        }

        if (canExecuteProot() && activeWriter != null && activeProcess?.isAlive == true) {
            sendRawInput("$cmd\n")
            return
        }

        if (canExecuteProot()) {
            ensureShellStarted()
            scope.launch {
                // Retry once after session spawns
                kotlinx.coroutines.delay(350)
                if (activeWriter != null && activeProcess?.isAlive == true) {
                    sendRawInput("$cmd\n")
                } else {
                    val out = runCommandOnce(cmd)
                    out.lines().forEach { appendLine(it) }
                }
            }
            return
        }

        // Built-in safe fallback commands when running on emulator/build without bundled rootfs
        scope.launch {
            handleFallbackCommand(cmd)
        }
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

    suspend fun runCommandOnce(command: String, workingDir: String = "/home/zx", timeoutSec: Long = 120): String =
        withContext(Dispatchers.IO) {
            if (!canExecuteProot()) {
                return@withContext "PRoot/Ubuntu rootfs unavailable on this build."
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

    suspend fun installTool(tool: ToolItem): Boolean = withContext(Dispatchers.IO) {
        if (!canExecuteProot()) {
            _toolBannerMessage.value = "Requires bundled Ubuntu ARM64 PRoot runtime"
            return@withContext false
        }
        _tools.value = _tools.value.map { if (it.id == tool.id) it.copy(installing = true) else it }
        _toolBannerMessage.value = "Installing ${tool.name}..."
        try {
            val output = runCommandOnce("${tool.installCmd} 2>&1")
            val check = runCommandOnce("command -v ${tool.binaryCheck} >/dev/null 2>&1 && (${tool.versionCmd} 2>&1 | head -n 1)")
            val ok = check.isNotBlank() && !check.startsWith("Error:")
            _tools.value = _tools.value.map {
                if (it.id == tool.id) {
                    it.copy(installed = ok, installedVersion = if (ok) check.take(42) else "", installing = false)
                } else it
            }
            _toolBannerMessage.value = if (ok) {
                "${tool.name} Installed Successfully!"
            } else {
                "Install failed — check internet connection (${output.lines().lastOrNull()?.take(60) ?: ""})"
            }
            ok
        } catch (e: Exception) {
            _tools.value = _tools.value.map { if (it.id == tool.id) it.copy(installing = false) else it }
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
            val out = runCommandOnce("grep '^PRETTY_NAME=' /etc/os-release | cut -d'\"' -f2")
            out.ifBlank { "Ubuntu 24.04 LTS" }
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

    private fun handleFallbackCommand(cmd: String) {
        when {
            cmd == "neofetch" -> {
                appendLine("\u001B[1;31m      .-/+oossssoo+/-.\u001B[0m       \u001B[1;37mOS:\u001B[0m Ubuntu 24.04 LTS (Preview)")
                appendLine("\u001B[1;31m  `:+ssssssssssssssssss+:`\u001B[0m   \u001B[1;37mArch:\u001B[0m ${Build.SUPPORTED_ABIS.firstOrNull() ?: "aarch64"}")
                appendLine("\u001B[1;31m-+ssssssssssssssssssyyssss+-\u001B[0m \u001B[1;37mKernel:\u001B[0m ${System.getProperty("os.version") ?: "Linux"}")
                appendLine("\u001B[1;31m.ossssssssssssssssssdMMMNyso\u001B[0m \u001B[1;37mShell:\u001B[0m ZX Workspace Shell")
                appendLine("\u001B[1;31m+sssssssssWdmNMMMMMMmhsssss+\u001B[0m \u001B[1;37mMode:\u001B[0m Offline Ready")
            }
            cmd == "pwd" -> appendLine("/home/zx")
            cmd == "whoami" -> appendLine("zx")
            cmd == "uname -a" -> appendLine("Linux ubuntu ${System.getProperty("os.version") ?: "6.x"} ${Build.SUPPORTED_ABIS.firstOrNull() ?: "aarch64"} GNU/Linux")
            cmd.startsWith("ls") -> {
                val names = bootstrap.homeDir.listFiles()?.map {
                    if (it.isDirectory) "\u001B[1;34m${it.name}/\u001B[0m" else it.name
                }?.sorted()?.joinToString("  ") ?: ""
                appendLine(names)
            }
            cmd == "help" || cmd == "zx-info" -> {
                appendLine("Built-in commands: neofetch, ls, pwd, whoami, uname -a, clear, zx-info")
                appendLine("Bundle Ubuntu ARM64 via GitHub Actions CI to unlock full apt, gcc, python, node & bash.")
            }
            cmd.startsWith("echo ") -> appendLine(cmd.removePrefix("echo "))
            else -> appendLine("\u001B[33m[Fallback]\u001B[0m '$cmd' needs the bundled Ubuntu ARM64 PRoot APK from GitHub Actions.")
        }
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
                shortBadge = "C++"
            ),
            ToolItem(
                id = "python3",
                name = "Python 3",
                subtitle = "Latest Python & pip",
                category = ToolCategory.LANGUAGES,
                binaryCheck = "python3",
                versionCmd = "python3 --version",
                installCmd = "apt-get update && apt-get install -y python3 python3-pip python3-venv",
                removeCmd = "apt-get remove -y python3 python3-pip",
                colorHex = 0xFFFACC15,
                shortBadge = "PY"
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
                shortBadge = "JS"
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
                shortBadge = "JVM"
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
                shortBadge = "GIT"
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
                shortBadge = "VS"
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
                shortBadge = "MK"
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
                shortBadge = "RS"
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
                shortBadge = "ED"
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
                shortBadge = "DE"
            )
        )
    }
}
