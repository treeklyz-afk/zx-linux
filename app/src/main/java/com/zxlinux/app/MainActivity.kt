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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
import com.zxlinux.app.ui.screens.DesktopScreen
import com.zxlinux.app.ui.screens.FilesScreen
import com.zxlinux.app.ui.screens.HomeScreen
import com.zxlinux.app.ui.screens.OnboardingScreen
import com.zxlinux.app.ui.screens.ProjectsScreen
import com.zxlinux.app.ui.screens.SettingsScreen
import com.zxlinux.app.ui.screens.StorageScreen
import com.zxlinux.app.ui.screens.TerminalScreen
import com.zxlinux.app.ui.screens.ToolchainScreen
import com.zxlinux.app.ui.theme.ZXColors
import com.zxlinux.app.ui.theme.ZXLinuxTheme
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
    val onboardingDone by app.prefs.onboardingCompleted.collectAsState()
    val extractionStatus by app.bootstrap.status.collectAsState()
    val tools by app.engine.tools.collectAsState()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var currentTab by remember { mutableStateOf(NavTab.HOME) }
    var activeSubScreen by remember { mutableStateOf(SubScreen.NONE) }
    var filesInitialPath by remember { mutableStateOf("/home/zx") }
    var editorFilePath by remember { mutableStateOf("/home/zx/Projects/PyScript/main.py") }
    var skipExtractionOverlay by remember { mutableStateOf(false) }
    var showProInfoDialog by remember { mutableStateOf(false) }

    fun triggerExtraction(force: Boolean) {
        skipExtractionOverlay = false
        scope.launch { app.bootstrap.extractIfNeeded(force = force) }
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

    // Menu Drawer now ONLY contains File Manager (as explicitly requested!)
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = ZXColors.Surface,
                modifier = Modifier.width(250.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("ZX Linux", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = ZXColors.TextPrimary)
                    Text("v3.0.0 • Pure Dark", fontSize = 11.sp, color = ZXColors.PrimaryLight)
                }
                HorizontalDivider(color = ZXColors.Divider)
                Spacer(modifier = Modifier.height(10.dp))

                NavigationDrawerItem(
                    label = {
                        Column {
                            Text("File Manager", color = ZXColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("/home/zx • Code Editor & Uploads", color = ZXColors.TextSecondary, fontSize = 10.sp)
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
                    .padding(innerPadding)
                    .then(if (activeSubScreen != SubScreen.NONE) Modifier.statusBarsPadding() else Modifier)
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
                        SubScreen.DESKTOP -> DesktopScreen(
                            engine = app.engine,
                            githubConnector = app.githubConnector,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onNavigateSub = { activeSubScreen = it },
                            onNavigateTab = {
                                activeSubScreen = SubScreen.NONE
                                currentTab = it
                            },
                            onOpenFileInEditor = { path ->
                                editorFilePath = path
                                activeSubScreen = SubScreen.CODE_EDITOR
                            }
                        )
                        SubScreen.FILES -> FilesScreen(
                            engine = app.engine,
                            fileRepo = app.fileRepo,
                            initialPath = filesInitialPath,
                            refreshSignal = fileRefreshSignal,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onRequestUpload = onRequestUpload,
                            onOpenInTerminal = { path ->
                                activeSubScreen = SubScreen.TERMINAL
                                app.engine.sendCommand("cd \"$path\" && ls -la")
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
                                app.engine.sendCommand(cmd)
                            }
                        )
                        SubScreen.REAL_VSCODE -> com.zxlinux.app.ui.screens.RealVSCodeScreen(
                            engine = app.engine,
                            workspacePath = "/home/zx",
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onSwitchToBuiltInEditor = { activeSubScreen = SubScreen.CODE_EDITOR }
                        )
                        SubScreen.TOOLCHAIN -> ToolchainScreen(
                            engine = app.engine,
                            zxPackManager = app.zxPackManager,
                            onBack = { activeSubScreen = SubScreen.NONE },
                            onOpenTerminalWithCmd = { cmd ->
                                activeSubScreen = SubScreen.TERMINAL
                                app.engine.sendCommand(cmd)
                            }
                        )
                        SubScreen.NONE -> {
                            when (tab) {
                                NavTab.HOME -> HomeScreen(
                                    status = extractionStatus,
                                    tools = tools,
                                    zxPackManager = app.zxPackManager,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onOpenProInfo = { showProInfoDialog = true },
                                    onExtractUbuntu = { triggerExtraction(force = true) },
                                    onNavigateSub = { target ->
                                        if (target == SubScreen.FILES) filesInitialPath = "/home/zx"
                                        activeSubScreen = target
                                    },
                                    onOpenCodeEditor = {
                                        if (app.zxPackManager.isRealVSCodeInstalled()) {
                                            activeSubScreen = SubScreen.REAL_VSCODE
                                        } else {
                                            editorFilePath = "/home/zx/Projects/PyScript/main.py"
                                            activeSubScreen = SubScreen.CODE_EDITOR
                                        }
                                    },
                                    onQuickToolClick = { tool ->
                                        if (tool.installed) {
                                            activeSubScreen = SubScreen.TERMINAL
                                            app.engine.sendCommand("${tool.binaryCheck} --version")
                                        } else {
                                            activeSubScreen = SubScreen.TOOLCHAIN
                                        }
                                    }
                                )
                                NavTab.PROJECTS -> ProjectsScreen(
                                    projectRepo = app.projectRepo,
                                    onRunProject = { proj ->
                                        if (proj.runCmd.contains("http.server") || proj.runCmd.contains("node ") || proj.runCmd.contains("bot.py")) {
                                            ZXLinuxService.start(app)
                                        }
                                        activeSubScreen = SubScreen.TERMINAL
                                        app.engine.sendCommand("cd \"/home/zx/Projects/${proj.name}\" && ${proj.runCmd}")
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
                                    onOpenDesktop = { activeSubScreen = SubScreen.DESKTOP }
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
            title = { Text("ZX Linux v3.0.0", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Pure Dark • Orange-Red Edition:\n\n" +
                        "• Onboarding → Embedded Ubuntu 24.04 ARM64\n" +
                        "• 2×2 Grid Tools with crisp vector icons\n" +
                        "• VS Code-style Code Editor with Run button\n" +
                        "• zx1.tar Release Pack (Python3, Git, Cloudflared)\n" +
                        "• GitHub Account Connector on Desktop\n" +
                        "• Telegram Bot Polling + Background Service\n" +
                        "• Copyable Error Log System",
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
