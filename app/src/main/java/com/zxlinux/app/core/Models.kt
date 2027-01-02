package com.zxlinux.app.core

enum class NavTab(val route: String, val label: String) {
    HOME("home", "Home"),
    PROJECTS("projects", "Projects"),
    STORAGE("storage", "Storage"),
    SETTINGS("settings", "Settings")
}

enum class SubScreen {
    NONE,
    TERMINAL,
    DESKTOP,
    FILES,
    TOOLCHAIN,
    CODE_EDITOR,
    REAL_VSCODE,
    PACK_HUB,
    DEPLOY_HUB,
    ZX_STUDIO,
    AIRGORAH,
    VIDEO_DOWNLOAD,
    VIDEO_PLAYER,
    BACKEND_HOST,
    HOSTING,
    CLOUD_STORAGE,
    COSOC
}

enum class UbuntuState {
    CHECKING,
    NOT_EXTRACTED,
    EXTRACTING,
    READY,
    MISSING_BUNDLE,
    ERROR
}

data class ExtractionStatus(
    val state: UbuntuState = UbuntuState.CHECKING,
    val progress: Float = 0f,
    val statusText: String = "Checking Ubuntu environment...",
    val detailText: String = "",
    val errorMessage: String? = null,
    val rootfsVersion: String = "Ubuntu 24.04 LTS",
    val arch: String = "ARM64 (aarch64)",
    val prootAvailable: Boolean = false
)

enum class ToolCategory(val label: String) {
    ALL("All"),
    DEV_TOOLS("Dev Tools"),
    LANGUAGES("Languages")
}

data class ToolItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: ToolCategory,
    val binaryCheck: String,
    val versionCmd: String,
    val installCmd: String,
    val removeCmd: String,
    val colorHex: Long,
    val shortBadge: String,
    val sizeHint: String = "",
    val installed: Boolean = false,
    val installedVersion: String = "",
    val installing: Boolean = false,
    val installProgress: Float = 0f,
    val installStatusText: String = "",
    val installLogs: List<String> = emptyList()
)

enum class ProjectTemplate(
    val id: String,
    val label: String,
    val subtitle: String,
    val folderHint: String,
    val runCmd: String,
    val colorHex: Long
) {
    ANDROID_APP("android", "Android App", "Gradle Java APK", "MyAndroidApp", "bash build.sh", 0xFF22C55E),
    CPP("cpp", "C++ Project", "C++ Console App", "MyCppProject", "g++ -O2 main.cpp -o app && ./app", 0xFF3B82F6),
    PYTHON("python", "Python", "Python Script", "PyScript", "python3 main.py", 0xFFFACC15),
    TELEGRAM_BOT("tg_bot", "Telegram Bot", "Python Polling Bot", "TelegramBot", "python3 bot.py", 0xFF229ED9),
    GAME("game", "Game Project", "HTML5 / Canvas Game", "ZXGame", "python3 -m http.server 8081 || sh run.sh", 0xFFF97316),
    WEB("web", "WebApp", "HTML / CSS / JS App", "WebApp", "python3 -m http.server 8080 || ls -la", 0xFFEF4444),
    NODE("node", "Node.js", "JavaScript Server", "NodeApp", "node index.js", 0xFF22C55E),
    BASH("bash", "Shell Script", "Bash Automation", "BashTool", "bash run.sh", 0xFFFB923C)
}

data class ProjectItem(
    val name: String,
    val path: String,
    val templateType: String,
    val sizeLabel: String,
    val sizeBytes: Long,
    val runCmd: String,
    val mainFile: String,
    val colorHex: Long,
    val iconKey: String
)

data class FileNode(
    val name: String,
    val path: String,
    val relativeToRootfs: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val itemCount: Int,
    val lastModified: Long,
    val isHidden: Boolean
)

data class StorageCategoryStat(
    val label: String,
    val bytes: Long,
    val colorHex: Long
)

data class StorageStats(
    val totalUsedBytes: Long = 0L,
    val quotaBytes: Long = 20L * 1024L * 1024L * 1024L,
    val deviceFreeBytes: Long = 0L,
    val deviceTotalBytes: Long = 0L,
    val categories: List<StorageCategoryStat> = emptyList(),
    val aptCacheBytes: Long = 0L,
    val tmpBytes: Long = 0L,
    val downloadsBytes: Long = 0L
)

data class ShellOption(
    val id: String,
    val label: String,
    val shellPath: String,
    val asRoot: Boolean
)

data class TerminalLine(
    val id: Long,
    val rawText: String,
    val isError: Boolean = false
)

data class UbuntuSystemInfo(
    val osPrettyName: String = "Ubuntu 24.04 LTS",
    val arch: String = "aarch64",
    val kernel: String = "Android Linux",
    val hostAbi: String = "",
    val rootfsPath: String = "",
    val rootfsSize: String = "0 MB",
    val prootPath: String = "",
    val prootReady: Boolean = false,
    val x11Installed: Boolean = false,
    val zxPackInstalled: Boolean = false,
    val offlineReady: Boolean = true,
    val deviceModel: String = "",
    val androidVersion: String = ""
)

data class GitHubUser(
    val login: String,
    val name: String,
    val email: String,
    val publicRepos: Int,
    val privateRepos: Int,
    val followers: Int,
    val avatarUrl: String
)

data class GitHubRepo(
    val name: String,
    val fullName: String,
    val cloneUrl: String,
    val isPrivate: Boolean,
    val language: String,
    val description: String,
    val updatedAt: String
)

data class ZxPackModule(
    val id: String,
    val name: String,
    val description: String,
    val command: String,
    val category: String = "Tool"
)

data class ZxPackStatus(
    val isInstalling: Boolean = false,
    val progress: Float = 0f,
    val message: String = "",
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedText: String = "",
    val error: String? = null,
    val installed: Boolean = false,
    val installedVersion: String = "",
    val latestTag: String = "",
    val updateAvailable: Boolean = false,
    val checkingUpdate: Boolean = false,
    val modules: List<ZxPackModule> = emptyList()
)

data class TunnelStatus(
    val isRunning: Boolean = false,
    val port: Int = 8080,
    val publicUrl: String = "",
    val statusText: String = "Stopped"
)

data class BotPollingStatus(
    val isRunning: Boolean = false,
    val scriptPath: String = "/home/zx/Projects/TelegramBot/bot.py",
    val statusText: String = "Idle",
    val logs: List<String> = emptyList(),
    val restartCount: Int = 0
)
