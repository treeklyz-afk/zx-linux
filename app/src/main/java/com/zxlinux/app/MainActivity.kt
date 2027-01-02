package com.zxlinux.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.zxlinux.app.core.ErrorLogManager
import com.zxlinux.app.core.NavTab
import com.zxlinux.app.core.SubScreen
import com.zxlinux.app.core.UbuntuState
import com.zxlinux.app.core.ZXLinuxService
import com.zxlinux.app.ui.components.ExtractionOverlay
import com.zxlinux.app.ui.components.ZXBottomBar
import com.zxlinux.app.ui.screens.CodeEditorScreen
import com.zxlinux.app.ui.screens.DeployHubScreen
import com.zxlinux.app.ui.screens.FilesScreen
import com.zxlinux.app.ui.screens.HomeScreen
import com.zxlinux.app.ui.screens.OnboardingScreen
import com.zxlinux.app.ui.screens.PackHubScreen
import com.zxlinux.app.ui.screens.ProjectsScreen
import com.zxlinux.app.ui.screens.RealVSCodeScreen
import com.zxlinux.app.ui.screens.SettingsScreen
import com.zxlinux.app.ui.screens.StorageScreen
import com.zxlinux.app.ui.screens.TerminalScreen
import com.zxlinux.app.ui.screens.ToolchainScreen
import com.zxlinux.app.ui.screens.BackendHostScreen
import com.zxlinux.app.ui.screens.CloudStorageScreen
import com.zxlinux.app.ui.screens.CosocScreen
import com.zxlinux.app.ui.screens.HostingScreen
import com.zxlinux.app.ui.screens.VideoDownloadScreen
import com.zxlinux.app.ui.screens.VideoPlayerScreen
import com.zxlinux.app.ui.theme.ZXColors
import com.zxlinux.app.ui.theme.ZXLinuxTheme
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var pendingUploadTargetDir: String = "/home/zx/Downloads"
    private val fileRefreshTrigger = mutableIntStateOf(0)

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    private val uploadFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val app = application as ZXLinuxApp
            lifecycleScope.launch {
                app.fileRepo.importFromUri(uri, pendingUploadTargetDir)
                    .onSuccess { name ->
                        fileRefreshTrigger.intValue++
                        Toast.makeText(this@MainActivity, "Imported $name", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure {
                        ErrorLogManager.logThrowable("FileImport", it)
                        Toast.makeText(this@MainActivity, "Import failed: ${it.message}", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            val app = application as ZXLinuxApp
            lifecycleScope.launch {
                Toast.makeText(this@MainActivity, "Creating backup...", Toast.LENGTH_SHORT).show()
                app.fileRepo.exportHomeBackupZip(uri)
                    .onSuccess { count ->
                        Toast.makeText(this@MainActivity, "Backed up $count files", Toast.LENGTH_LONG).show()
                    }
                    .onFailure {
                        ErrorLogManager.logThrowable("BackupExport", it)
                        Toast.makeText(this@MainActivity, "Backup failed: ${it.message}", Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    private val restoreBackupLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val app = application as ZXLinuxApp
            lifecycleScope.launch {
                Toast.makeText(this@MainActivity, "Restoring backup...", Toast.LENGTH_SHORT).show()
                app.fileRepo.restoreHomeBackupZip(uri)
                    .onSuccess { count ->
                        fileRefreshTrigger.intValue++
                        Toast.makeText(this@MainActivity, "Restored $count files", Toast.LENGTH_LONG).show()
                    }
                    .onFailure {
                        ErrorLogManager.logThrowable("BackupRestore", it)
                        Toast.makeText(this@MainActivity, "Restore failed: ${it.message}", Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val app = application as ZXLinuxApp

        setContent {
            ZXLinuxTheme {
                val keepAwake by app.prefs.keepScreenAwake.collectAsState()
                LaunchedEffect(keepAwake) {
                    if (keepAwake) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                ZXLinuxRoot(
                    app = app,
                    fileRefreshSignal = fileRefreshTrigger.intValue,
                    onRequestUpload = { linuxDir ->
                        pendingUploadTargetDir = linuxDir
                        uploadFileLauncher.launch(arrayOf("*/*"))
                    },
                    onExportBackup = {
                        exportBackupLauncher.launch("zx-linux-backup.zip")
                    },
                    onRestoreBackup = {
                        restoreBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                    }
                )
            }
        }
    }
}

@Composable
private fun ZXLinuxRoot(
    app: ZXLinuxApp,
    fileRefreshSignal: Int,
    onRequestUpload: (String) -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val onboardingDone by app.prefs.onboardingCompleted.collectAsState()
    val extractionStatus by app.bootstrap.status.collectAsState()
    val tools by app.engine.tools.collectAsState()
    val packStatus by app.zxPackManager.status.collectAsState()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var currentTab by remember { mutableStateOf(NavTab.HOME) }
    var activeSubScreen by remember {
        val target = (context as? android.app.Activity)?.intent?.getStringExtra("open_sub_screen")
        mutableStateOf(if (target == "VIDEO_DOWNLOAD") SubScreen.VIDEO_DOWNLOAD else SubScreen.NONE)
    }
    var filesInitialPath by remember { mutableStateOf("/home/zx") }
    var editorFilePath by remember { mutableStateOf("/home/zx/Projects/PyScript/main.py") }
    var skipExtractionOverlay by remember { mutableStateOf(false) }
    var showProInfoDialog by remember { mutableStateOf(false) }

    fun triggerExtraction(force: Boolean) {
        skipExtractionOverlay = false
        scope.launch { app.bootstrap.extractIfNeeded(force = force) }
    }

    fun requirePackOrOpenHub(featureName: String): Boolean {
        if (app.zxPackManager.isAlreadyInstalled()) return true
        Toast.makeText(context, "Install zx1.tar first to unlock $featureName", Toast.LENGTH_SHORT).show()
        activeSubScreen = SubScreen.PACK_HUB
        return false
    }

    // 1. Onboarding FIRST on fresh install
    if (!onboardingDone) {
        OnboardingScreen(
            onFinish = {
                app.prefs.setOnboardingCompleted(true)
                triggerExtraction(force = false)
            }
        )
        return
    }

    // 2. Auto-extract Ubuntu rootfs right after onboarding
    LaunchedEffect(onboardingDone) {
        if (onboardingDone && extractionStatus.state == UbuntuState.NOT_EXTRACTED) {
            app.bootstrap.extractIfNeeded(force = false)
        }
        if (app.engine.canExecuteProot()) {
            app.engine.probeAllTools()
        }
    }

    val showExtraction = !skipExtractionOverlay && (
        extractionStatus.state == UbuntuState.EXTRACTING ||
            extractionStatus.state == UbuntuState.NOT_EXTRACTED ||
            extractionStatus.state == UbuntuState.ERROR
        )

    if (showExtraction) {
        ExtractionOverlay(
            status = extractionStatus,
            onRetry = { triggerExtraction(force = true) },
            onContinueAnyway = { skipExtractionOverlay = true }
        )
        return
    }

    BackHandler(enabled = activeSubScreen != SubScreen.NONE || currentTab != NavTab.HOME) {
        if (activeSubScreen == SubScreen.CODE_EDITOR) {
            activeSubScreen = SubScreen.FILES
        } else if (activeSubScreen != SubScreen.NONE) {
            activeSubScreen = SubScreen.NONE
        } else {
            currentTab = NavTab.HOME
        }
    }

    val remoteConfig by app.remoteConfigManager.config.collectAsState()
    var bypassMaintenanceForTerminal by remember { mutableStateOf(false) }

    if (remoteConfig.maintenance.enabled && !bypassMaintenanceForTerminal) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ZXColors.Background)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Folder, null, tint = ZXColors.Primary, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(14.dp))
            Text(remoteConfig.maintenance.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                remoteConfig.maintenance.message,
                color = ZXColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            if (remoteConfig.maintenance.eta.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("ETA: ${remoteConfig.maintenance.eta}", color = ZXColors.PrimaryLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(18.dp))
            TextButton(onClick = { app.remoteConfigManager.refresh() }) {
                Text("Retry Status", color = ZXColors.Primary, fontWeight = FontWeight.Bold)
            }
            if (remoteConfig.maintenance.allowTerminal) {
                TextButton(onClick = {
                    bypassMaintenanceForTerminal = true
                    activeSubScreen = SubScreen.TERMINAL
                }) {
                    Text("Open Termux Terminal Anyway", color = ZXColors.TextSecondary)
                }
            }
        }
        return
    }

    // Menu Drawer opens STRICTLY on Menu button tap (gesturesEnabled = false!)
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = ZXColors.Surface,
                modifier = Modifier.width(250.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("ZX Linux", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = ZXColors.TextPrimary)
                    Text("v8.3.0 • Owner: Raja-Dev", fontSize = 11.sp, color = ZXColors.Green)
                }
                HorizontalDivider(color = ZXColors.Divider)
                Spacer(modifier = Modifier.height(10.dp))

                NavigationDrawerItem(
                    label = {
                        Column {
                            Text("File Manager", color = ZXColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("/home/zx • Code & Package Uninstall", color = ZXColors.TextSecondary, fontSize = 10.sp)
                        }
                    },
                    icon = { Icon(Icons.Rounded.Folder, null, tint = ZXColors.Primary, modifier = Modifier.size(22.dp)) },
                    selected = activeSubScreen == SubScreen.FILES,
                    onClick = {
                        scope.launch { drawerState.close() }
                        filesInitialPath = "/home/zx"
                        activeSubScreen = SubScreen.FILES
                    },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = ZXColors.Primary.copy(alpha = 0.16f),
                        unselectedContainerColor = Color.Transparent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
            }
        }
    ) {
        Scaffold(
            containerColor = ZXColors.Background,
            bottomBar = {
                if (activeSubScreen == SubScreen.NONE) {
                    ZXBottomBar(
                        currentTab = currentTab,
                        onSelectTab = { tab ->
                            activeSubScreen = SubScreen.NONE
                            currentTab = tab
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ZXColors.Background)
                    .then(
                        if (activeSubScreen == SubScreen.NONE) {
                            Modifier.padding(innerPadding)
                        } else {
                            // True crisp edge-to-edge full screen with single status + nav bar inset
                            Modifier.statusBarsPadding().navigationBarsPadding()
                        }
                    )
            ) {
                AnimatedContent(
                    targetState = activeSubScreen to currentTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "screenFade"
                ) { (sub, tab) ->
                    when (sub) {
                        SubScreen.TERMINAL -> TerminalScreen(
                            engine = app.engine,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onExtractUbuntu = { triggerExtraction(force = true) }
                        )
                        SubScreen.DESKTOP -> {
                            activeSubScreen = SubScreen.NONE
                        }
                        SubScreen.FILES -> FilesScreen(
                            engine = app.engine,
                            fileRepo = app.fileRepo,
                            zxPackManager = app.zxPackManager,
                            initialPath = filesInitialPath,
                            refreshSignal = fileRefreshSignal,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onRequestUpload = onRequestUpload,
                            onOpenInTerminal = { path ->
                                activeSubScreen = SubScreen.TERMINAL
                                app.termuxSessionManager.sendCommand("cd \"$path\" && ls -la")
                            },
                            onOpenFileInEditor = { path ->
                                editorFilePath = path
                                activeSubScreen = SubScreen.CODE_EDITOR
                            }
                        )
                        SubScreen.CODE_EDITOR -> CodeEditorScreen(
                            linuxFilePath = editorFilePath,
                            fileRepo = app.fileRepo,
                            prefs = app.prefs,
                            onBack = { activeSubScreen = SubScreen.FILES },
                            onRunCommand = { cmd ->
                                activeSubScreen = SubScreen.TERMINAL
                                app.termuxSessionManager.sendCommand(cmd)
                            }
                        )
                        SubScreen.REAL_VSCODE -> RealVSCodeScreen(
                            engine = app.engine,
                            zxPackManager = app.zxPackManager,
                            workspacePath = "/home/zx",
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onOpenPackHub = { activeSubScreen = SubScreen.PACK_HUB },
                            onSwitchToBuiltInEditor = { activeSubScreen = SubScreen.CODE_EDITOR }
                        )
                        SubScreen.VIDEO_DOWNLOAD -> VideoDownloadScreen(
                            videoDownloaderManager = app.videoDownloaderManager,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onOpenPackHub = { activeSubScreen = SubScreen.PACK_HUB }
                        )
                        SubScreen.ZX_STUDIO -> VideoDownloadScreen(
                            videoDownloaderManager = app.videoDownloaderManager,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onOpenPackHub = { activeSubScreen = SubScreen.PACK_HUB }
                        )
                        SubScreen.AIRGORAH -> { activeSubScreen = SubScreen.NONE }
                        SubScreen.PACK_HUB -> PackHubScreen(
                            zxPackManager = app.zxPackManager,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onRunModuleCommand = { mod ->
                                when (mod.id) {
                                    "vscode" -> activeSubScreen = SubScreen.REAL_VSCODE
                                    "media" -> activeSubScreen = SubScreen.PACK_HUB
                                    "linux" -> activeSubScreen = SubScreen.TERMINAL
                                    else -> {
                                        activeSubScreen = SubScreen.TERMINAL
                                        app.termuxSessionManager.sendCommand(mod.command)
                                    }
                                }
                            }
                        )
                        SubScreen.DEPLOY_HUB -> DeployHubScreen(
                            prefs = app.prefs,
                            zxPackManager = app.zxPackManager,
                            botTunnelManager = app.botTunnelManager,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onOpenPackHub = { activeSubScreen = SubScreen.PACK_HUB }
                        )
                        SubScreen.TOOLCHAIN -> ToolchainScreen(
                            engine = app.engine,
                            zxPackManager = app.zxPackManager,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onOpenTerminalWithCmd = { cmd ->
                                activeSubScreen = SubScreen.TERMINAL
                                app.termuxSessionManager.sendCommand(cmd)
                            }
                        )
                        SubScreen.VIDEO_PLAYER -> VideoPlayerScreen(
                            cloudHub = app.cloudHubManager,
                            engine = app.engine,
                            zxPackManager = app.zxPackManager,
                            onBack = { activeSubScreen = SubScreen.NONE }
                        )
                        SubScreen.BACKEND_HOST -> BackendHostScreen(
                            cloudHub = app.cloudHubManager,
                            githubConnector = app.githubConnector,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onOpenCosoc = { activeSubScreen = SubScreen.COSOC }
                        )
                        SubScreen.HOSTING -> HostingScreen(
                            cloudHub = app.cloudHubManager,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onOpenCosoc = { activeSubScreen = SubScreen.COSOC }
                        )
                        SubScreen.CLOUD_STORAGE -> CloudStorageScreen(
                            cloudHub = app.cloudHubManager,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onOpenCosoc = { activeSubScreen = SubScreen.COSOC }
                        )
                        SubScreen.COSOC -> CosocScreen(
                            cloudHub = app.cloudHubManager,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onOpenVideoPlayer = { activeSubScreen = SubScreen.VIDEO_PLAYER },
                            onOpenBackendHost = { activeSubScreen = SubScreen.BACKEND_HOST },
                            onOpenHosting = { activeSubScreen = SubScreen.HOSTING },
                            onOpenStorage = { activeSubScreen = SubScreen.CLOUD_STORAGE }
                        )
                        SubScreen.NONE -> {
                            when (tab) {
                                NavTab.HOME -> HomeScreen(
                                    status = extractionStatus,
                                    tools = tools,
                                    zxPackManager = app.zxPackManager,
                                    cloudHub = app.cloudHubManager,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onOpenProInfo = { showProInfoDialog = true },
                                    onExtractUbuntu = { triggerExtraction(force = true) },
                                    onNavigateSub = { target ->
                                        if (target == SubScreen.FILES) filesInitialPath = "/home/zx"
                                        activeSubScreen = target
                                    },
                                    onOpenPackHub = { activeSubScreen = SubScreen.PACK_HUB },
                                    onOpenDeployHub = { activeSubScreen = SubScreen.DEPLOY_HUB },
                                    onOpenCodeEditor = {
                                        activeSubScreen = SubScreen.CODE_EDITOR
                                    },
                                    announcementText = if (remoteConfig.announcement.enabled) remoteConfig.announcement.text else "",
                                    announcementUrl = remoteConfig.announcement.actionUrl,
                                    showVideoDownloader = remoteConfig.features.videoDownloader,
                                    showAirgorah = false,
                                    showCodeEditor = remoteConfig.features.codeEditor,
                                    showMediaPack = remoteConfig.features.mediaPack,
                                    showDeployPack = remoteConfig.features.deployPack,
                                    onOpenSettings = { currentTab = NavTab.SETTINGS },
                                    onQuickToolClick = { tool ->
                                        val gated = tool.id in setOf("vscode", "python3", "cloudflared", "git")
                                        if (gated && !requirePackOrOpenHub(tool.name)) {
                                            return@HomeScreen
                                        }
                                        if (tool.installed) {
                                            activeSubScreen = SubScreen.TERMINAL
                                            app.termuxSessionManager.sendCommand("${tool.binaryCheck} --version")
                                        } else {
                                            activeSubScreen = SubScreen.TOOLCHAIN
                                        }
                                    }
                                )
                                NavTab.PROJECTS -> ProjectsScreen(
                                    projectRepo = app.projectRepo,
                                    packInstalled = packStatus.installed,
                                    onRunProject = { proj ->
                                        val needsPack = proj.iconKey != "bash" ||
                                            proj.runCmd.contains("python") ||
                                            proj.runCmd.contains("node ") ||
                                            proj.runCmd.contains("bot.py") ||
                                            proj.runCmd.contains("http.server") ||
                                            proj.runCmd.contains("gradle") ||
                                            proj.runCmd.contains("zx-apk-build")
                                        if (needsPack && !requirePackOrOpenHub(proj.name)) {
                                            return@ProjectsScreen
                                        }
                                        if (proj.runCmd.contains("http.server") || proj.runCmd.contains("node ") || proj.runCmd.contains("bot.py")) {
                                            ZXLinuxService.start(app)
                                        }
                                        app.bootstrap.syncEnvSecrets(app.prefs.telegramBotToken.value, app.prefs.githubToken.value)
                                        val tok = app.prefs.telegramBotToken.value.trim().replace("\"", "")
                                        val envPfx = if (tok.isNotBlank() && proj.runCmd.contains("bot.py")) "BOT_TOKEN=\"$tok\" TELEGRAM_BOT_TOKEN=\"$tok\" " else ""
                                        activeSubScreen = SubScreen.TERMINAL
                                        app.termuxSessionManager.sendCommand("cd \"/home/zx/Projects/${proj.name}\" && ${envPfx}${proj.runCmd}")
                                    },
                                    onBrowseProject = { path ->
                                        filesInitialPath = path
                                        activeSubScreen = SubScreen.FILES
                                    }
                                )
                                NavTab.STORAGE -> StorageScreen(
                                    analyzer = app.storageAnalyzer,
                                    prefs = app.prefs,
                                    onExportBackup = onExportBackup
                                )
                                NavTab.SETTINGS -> SettingsScreen(
                                    engine = app.engine,
                                    zxPackManager = app.zxPackManager,
                                    githubConnector = app.githubConnector,
                                    botTunnelManager = app.botTunnelManager,
                                    onExportBackup = onExportBackup,
                                    onRestoreBackup = onRestoreBackup,
                                    onReextractUbuntu = { triggerExtraction(force = true) },
                                    onReplayOnboarding = { app.prefs.setOnboardingCompleted(false) },
                                    onOpenDesktop = { Toast.makeText(context, "Desktop removed (Pure Termux Edition)", Toast.LENGTH_SHORT).show() },
                                    onOpenPackHub = { activeSubScreen = SubScreen.PACK_HUB },
                                    onOpenDeployHub = { activeSubScreen = SubScreen.DEPLOY_HUB },
                                    onOpenVideoDownloader = { activeSubScreen = SubScreen.VIDEO_DOWNLOAD },
                                    onOpenTerminal = { activeSubScreen = SubScreen.TERMINAL },
                                    onOpenFiles = { filesInitialPath = "/home/zx"; activeSubScreen = SubScreen.FILES },
                                    onOpenCodeEditor = { activeSubScreen = SubScreen.CODE_EDITOR },
                                    onOpenToolchain = { activeSubScreen = SubScreen.TOOLCHAIN },
                                    onOpenCosoc = { activeSubScreen = SubScreen.COSOC }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProInfoDialog) {
        AlertDialog(
            onDismissRequest = { showProInfoDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("ZX Linux v8.3.0", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Owner: Raja-Dev\n\n" +
                        "• Fixed Native Termux Terminal (typing, working CTRL, ^C, Copy, Paste, Select & Multi-Session)\n" +
                        "• Cosoc All-in-One Hub: Video Player, Render Host (Token), Host & phpMyAdmin, Storage (B2 / Cloudinary / Supabase), Unified Server\n" +
                        "• Pure Terminal SDK (.aar, .jar, .tar) ready for ANY Android app\n" +
                        "• Cloud Maintenance & Update Patch Sync Active",
                    color = ZXColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showProInfoDialog = false }) {
                    Text("Awesome", color = ZXColors.PrimaryLight, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
