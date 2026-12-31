package com.zxlinux.app

import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.ViewInAr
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
import androidx.lifecycle.lifecycleScope
import com.zxlinux.app.core.NavTab
import com.zxlinux.app.core.SubScreen
import com.zxlinux.app.core.UbuntuState
import com.zxlinux.app.ui.components.ExtractionOverlay
import com.zxlinux.app.ui.components.ZXBottomBar
import com.zxlinux.app.ui.screens.DesktopScreen
import com.zxlinux.app.ui.screens.FilesScreen
import com.zxlinux.app.ui.screens.HomeScreen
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
                        Toast.makeText(this@MainActivity, "Restore failed: ${it.message}", Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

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
    val extractionStatus by app.bootstrap.status.collectAsState()
    val tools by app.engine.tools.collectAsState()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var currentTab by remember { mutableStateOf(NavTab.HOME) }
    var activeSubScreen by remember { mutableStateOf(SubScreen.NONE) }
    var filesInitialPath by remember { mutableStateOf("/home/zx") }
    var skipExtractionOverlay by remember { mutableStateOf(false) }
    var showProInfoDialog by remember { mutableStateOf(false) }

    // Auto-extract bundled offline Ubuntu rootfs on first launch
    LaunchedEffect(Unit) {
        if (extractionStatus.state == UbuntuState.NOT_EXTRACTED) {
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
            onRetry = {
                scope.launch { app.bootstrap.extractIfNeeded(force = true) }
            },
            onContinueAnyway = {
                skipExtractionOverlay = true
            }
        )
        return
    }

    BackHandler(enabled = activeSubScreen != SubScreen.NONE || currentTab != NavTab.HOME) {
        if (activeSubScreen != SubScreen.NONE) {
            activeSubScreen = SubScreen.NONE
        } else {
            currentTab = NavTab.HOME
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = ZXColors.Surface,
                modifier = Modifier.width(270.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("ZX Linux", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = ZXColors.TextPrimary)
                    Text("Ubuntu 24.04 LTS • ARM64", fontSize = 12.sp, color = ZXColors.PrimaryLight)
                }
                HorizontalDivider(color = ZXColors.Divider)
                Spacer(modifier = Modifier.height(8.dp))

                val drawerItems = listOf(
                    Triple("Home", Icons.Rounded.Home) { activeSubScreen = SubScreen.NONE; currentTab = NavTab.HOME },
                    Triple("Terminal", Icons.Rounded.Terminal) { activeSubScreen = SubScreen.TERMINAL },
                    Triple("Desktop", Icons.Rounded.Computer) { activeSubScreen = SubScreen.DESKTOP },
                    Triple("Files", Icons.Rounded.Folder) { filesInitialPath = "/home/zx"; activeSubScreen = SubScreen.FILES },
                    Triple("Toolchain", Icons.Rounded.Build) { activeSubScreen = SubScreen.TOOLCHAIN },
                    Triple("Projects", Icons.Rounded.ViewInAr) { activeSubScreen = SubScreen.NONE; currentTab = NavTab.PROJECTS },
                    Triple("Storage", Icons.Rounded.PieChart) { activeSubScreen = SubScreen.NONE; currentTab = NavTab.STORAGE },
                    Triple("Settings", Icons.Rounded.Settings) { activeSubScreen = SubScreen.NONE; currentTab = NavTab.SETTINGS }
                )

                drawerItems.forEach { (label, icon, action) ->
                    NavigationDrawerItem(
                        label = { Text(label, color = ZXColors.TextPrimary) },
                        icon = { Icon(icon, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(20.dp)) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            action()
                        },
                        colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = ZXColors.Divider)
                NavigationDrawerItem(
                    label = { Text("Re-extract Ubuntu", color = ZXColors.Amber) },
                    icon = { Icon(Icons.Rounded.Refresh, null, tint = ZXColors.Amber, modifier = Modifier.size(20.dp)) },
                    selected = false,
                    onClick = {
                        scope.launch {
                            drawerState.close()
                            skipExtractionOverlay = false
                            app.bootstrap.extractIfNeeded(force = true)
                        }
                    },
                    colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
                when (activeSubScreen) {
                    SubScreen.TERMINAL -> TerminalScreen(
                        engine = app.engine,
                        onBack = { activeSubScreen = SubScreen.NONE }
                    )
                    SubScreen.DESKTOP -> DesktopScreen(
                        engine = app.engine,
                        onBack = { activeSubScreen = SubScreen.NONE },
                        onNavigateSub = { activeSubScreen = it },
                        onNavigateTab = {
                            activeSubScreen = SubScreen.NONE
                            currentTab = it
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
                        }
                    )
                    SubScreen.TOOLCHAIN -> ToolchainScreen(
                        engine = app.engine,
                        onBack = { activeSubScreen = SubScreen.NONE },
                        onOpenTerminalWithCmd = { cmd ->
                            activeSubScreen = SubScreen.TERMINAL
                            app.engine.sendCommand(cmd)
                        }
                    )
                    SubScreen.NONE -> {
                        when (currentTab) {
                            NavTab.HOME -> HomeScreen(
                                status = extractionStatus,
                                tools = tools,
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onOpenProInfo = { showProInfoDialog = true },
                                onNavigateSub = { sub ->
                                    if (sub == SubScreen.FILES) filesInitialPath = "/home/zx"
                                    activeSubScreen = sub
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
                                onExportBackup = onExportBackup,
                                onRestoreBackup = onRestoreBackup,
                                onReextractUbuntu = {
                                    skipExtractionOverlay = false
                                    scope.launch { app.bootstrap.extractIfNeeded(force = true) }
                                }
                            )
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
            title = { Text("ZX Linux Edition", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "All core features are unlocked offline in this build:\n\n" +
                        "• Bundled Ubuntu 24.04 LTS ARM64 rootfs\n" +
                        "• PRoot native execution (no root needed)\n" +
                        "• Interactive ANSI Terminal & Shell switcher\n" +
                        "• Built-in Offline XFCE Desktop + X11 noVNC support\n" +
                        "• Full File Manager with code editor & SAF upload\n" +
                        "• Real Toolchain Manager & Project Templates\n" +
                        "• Storage Analyzer & ZIP Backup/Restore",
                    color = ZXColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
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
