package com.zxlinux.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.BotAndTunnelManager
import com.zxlinux.app.core.ErrorLogManager
import com.zxlinux.app.core.GitHubConnector
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.core.UbuntuSystemInfo
import com.zxlinux.app.core.ZXLinuxService
import com.zxlinux.app.core.ZxPackManager
import com.zxlinux.app.ui.components.ErrorLogDialog
import com.zxlinux.app.ui.components.UbuntuCircleBadge
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    engine: UbuntuEngine,
    zxPackManager: ZxPackManager,
    githubConnector: GitHubConnector,
    botTunnelManager: BotAndTunnelManager,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onReextractUbuntu: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenDesktop: () -> Unit,
    onOpenPackHub: () -> Unit,
    onOpenDeployHub: () -> Unit,
    onOpenVideoDownloader: () -> Unit = {},
    onOpenTerminal: () -> Unit = {},
    onOpenFiles: () -> Unit = {},
    onOpenCodeEditor: () -> Unit = {},
    onOpenToolchain: () -> Unit = {},
    onOpenCosoc: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val userName by engine.prefs.userName.collectAsState()
    val fontSize by engine.prefs.terminalFontSize.collectAsState()
    val editorFontSize by engine.prefs.editorFontSize.collectAsState()
    val editorLines by engine.prefs.editorLineNumbers.collectAsState()
    val editorTabSize by engine.prefs.editorTabSize.collectAsState()
    val keepAwake by engine.prefs.keepScreenAwake.collectAsState()
    val autoStart by engine.prefs.autoStartShell.collectAsState()
    val autoBg by engine.prefs.autoStartBgService.collectAsState()
    val serviceRunning by ZXLinuxService.isRunning.collectAsState()
    val errorEntries by ErrorLogManager.entries.collectAsState()
    val packStatus by zxPackManager.status.collectAsState()
    val ghLogin by engine.prefs.githubLogin.collectAsState()
    val botStatus by botTunnelManager.botStatus.collectAsState()
    val tunnelStatus by botTunnelManager.tunnelStatus.collectAsState()

    var showEditName by remember { mutableStateOf(false) }
    var tempName by remember { mutableStateOf(userName) }
    var ubuntuInfo by remember { mutableStateOf<UbuntuSystemInfo?>(null) }
    var showEditorSettings by remember { mutableStateOf(false) }
    var showTerminalSettings by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showGitHubDialog by remember { mutableStateOf(false) }
    var ghTokenInput by remember { mutableStateOf("") }
    var ghBusy by remember { mutableStateOf(false) }
    val ghRepos by githubConnector.repos.collectAsState()
    var showHelpDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showErrorLogs by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Settings, null, tint = ZXColors.Primary, modifier = Modifier.size(25.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Settings", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = ZXColors.TextPrimary)
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Profile Card
        ZXCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ZXColors.CardBorderGlow.copy(alpha = 0.5f),
            onClick = { tempName = userName; showEditName = true }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(50.dp).clip(CircleShape).background(ZXColors.Primary.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Person, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(30.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(userName, color = ZXColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (ghLogin.isNotBlank()) "GitHub @$ghLogin • Local Pro" else "Offline ZX Linux Core",
                        color = ZXColors.Green, fontSize = 11.sp, fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        SectionLabel("TERMUX & WORKSPACE TOOLS")

        SettingsMenuRow(
            title = "Termux Terminal",
            subtitle = "Multi-session bash • Select, Copy & Paste enabled",
            icon = Icons.Rounded.Terminal,
            iconTint = ZXColors.Green,
            trailingBadge = "Open"
        ) { onOpenTerminal() }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "File Manager",
            subtitle = "Browse /home/zx, SDCard & uninstall PKGs",
            icon = Icons.Rounded.Cloud,
            iconTint = ZXColors.Amber,
            trailingBadge = "Open"
        ) { onOpenFiles() }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "Code Editor",
            subtitle = "Fast offline mobile code editor",
            icon = Icons.Rounded.Code,
            iconTint = ZXColors.Blue,
            trailingBadge = "Open"
        ) { onOpenCodeEditor() }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "Toolchain Packages",
            subtitle = "Install Termux ARM64 languages & tools",
            icon = Icons.Rounded.Tune,
            iconTint = ZXColors.PrimaryLight,
            trailingBadge = "Open"
        ) { onOpenToolchain() }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "Cosoc Cloudflare Gateway",
            subtitle = "zx-cosoc-gateway.treeklyz.workers.dev • SDK v8.1.0",
            icon = Icons.Rounded.Public,
            iconTint = Color(0xFF06B6D4),
            trailingBadge = "Live"
        ) { onOpenCosoc() }

        Spacer(modifier = Modifier.height(14.dp))
        SectionLabel("SYSTEM & PACKAGES")

        SettingsMenuRow("ZX Linux Info", "ARM64 Core • PRoot & package status", leadingContent = { UbuntuCircleBadge(32.dp) }) {
            scope.launch { ubuntuInfo = engine.gatherSystemInfo() }
        }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "zx-linux.tar Pack Hub",
            subtitle = when {
                packStatus.isInstalling -> packStatus.message
                packStatus.updateAvailable -> "Hot-update available (${packStatus.latestTag}) • No APK update!"
                packStatus.installed -> "Installed v${packStatus.installedVersion.ifBlank { "6.0" }} • ${packStatus.modules.size} modules ready"
                else -> "Install once to unlock VS Code, Python, Bots & Deploy"
            },
            icon = Icons.Rounded.CloudDownload,
            iconTint = ZXColors.Primary,
            trailingBadge = when {
                packStatus.isInstalling -> "${(packStatus.progress * 100).toInt()}%"
                packStatus.updateAvailable -> "Update!"
                packStatus.installed -> "Installed"
                else -> "Locked"
            }
        ) { onOpenPackHub() }
        if (packStatus.isInstalling) {
            LinearProgressIndicator(
                progress = { packStatus.progress.coerceIn(0.02f, 1f) },
                color = ZXColors.Primary,
                trackColor = ZXColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(6.dp).clip(RoundedCornerShape(50))
            )
            Text(
                text = "Tap row to manage in Pack Hub • Runs across tabs",
                color = ZXColors.TextMuted,
                fontSize = 9.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            )
        }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "Background Service",
            subtitle = "Keep servers & Telegram bots alive",
            icon = Icons.Rounded.Dns,
            iconTint = ZXColors.Green,
            trailingBadge = if (serviceRunning) "Active" else "Off"
        ) { ZXLinuxService.toggle(context) }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "Battery Exemption",
            subtitle = "Allow 24/7 bots & servers without sleep kill",
            icon = Icons.Rounded.Info,
            iconTint = ZXColors.Amber,
            trailingBadge = "Allow"
        ) {
            try {
                val i = android.content.Intent(
                    android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    android.net.Uri.parse("package:${context.packageName}")
                )
                context.startActivity(i)
            } catch (_: Exception) {
                Toast.makeText(context, "Open phone Battery settings to allow ZX Linux", Toast.LENGTH_SHORT).show()
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        SectionLabel("VIDEO DL, TUNNEL, BOT & GITHUB")

        SettingsMenuRow(
            title = "Floating Video Downloader",
            subtitle = "1-click ON/OFF • YouTube, IG, IG Lite, TikTok & Browsers",
            icon = Icons.Rounded.Download,
            iconTint = ZXColors.Primary,
            trailingBadge = "Open"
        ) { onOpenVideoDownloader() }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "Telegram Bot Polling",
            subtitle = if (packStatus.installed) "Token + choose or create bot.py" else "Install zx-linux.tar to unlock",
            icon = if (packStatus.installed) Icons.Rounded.SmartToy else Icons.Rounded.Lock,
            iconTint = if (packStatus.installed) Color(0xFF229ED9) else ZXColors.Amber,
            trailingBadge = when {
                !packStatus.installed -> "Locked"
                botStatus.isRunning -> "Polling"
                else -> "Open"
            }
        ) { onOpenDeployHub() }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "Cloudflared Tunnel",
            subtitle = when {
                !packStatus.installed -> "Install zx-linux.tar to unlock"
                tunnelStatus.publicUrl.isNotBlank() -> tunnelStatus.publicUrl
                else -> "Expose local port with public URL in Deploy Hub"
            },
            icon = if (packStatus.installed) Icons.Rounded.Public else Icons.Rounded.Lock,
            iconTint = if (packStatus.installed) ZXColors.PrimaryLight else ZXColors.Amber,
            trailingBadge = when {
                !packStatus.installed -> "Locked"
                tunnelStatus.isRunning -> "Live"
                else -> "Open"
            }
        ) { onOpenDeployHub() }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "GitHub Account",
            subtitle = if (ghLogin.isNotBlank()) "Connected as @$ghLogin • ${ghRepos.size} repos" else "Connect GitHub token to manage repos & releases",
            icon = Icons.Rounded.Hub,
            iconTint = Color.White,
            trailingBadge = if (ghLogin.isNotBlank()) "Linked" else "Link"
        ) { showGitHubDialog = true; if (ghLogin.isNotBlank()) scope.launch { githubConnector.fetchRepositories() } }

        Spacer(modifier = Modifier.height(14.dp))
        SectionLabel("EDITOR, TERMINAL & POWER")

        SettingsMenuRow("Code Editor Settings", "Font ${editorFontSize}sp • Tab $editorTabSize • Lines ${if (editorLines) "On" else "Off"}", icon = Icons.Rounded.Code, iconTint = ZXColors.Blue) {
            showEditorSettings = true
        }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow("Terminal Settings", "Font ${fontSize}sp • Auto-start & WakeLock", icon = Icons.Rounded.Terminal, iconTint = Color(0xFF4ADE80)) {
            showTerminalSettings = true
        }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow("Backup & Restore", "Export / import /home/zx ZIP", icon = Icons.Rounded.Cloud, iconTint = ZXColors.RoyalBlue) {
            showBackupDialog = true
        }

        Spacer(modifier = Modifier.height(14.dp))
        SectionLabel("DIAGNOSTICS & SUPPORT")

        SettingsMenuRow(
            title = "Error Logs (Copyable)",
            subtitle = if (errorEntries.isEmpty()) "No errors recorded" else "${errorEntries.size} log(s) saved — tap to copy",
            icon = Icons.Rounded.BugReport,
            iconTint = ZXColors.Red,
            trailingBadge = if (errorEntries.isNotEmpty()) "${errorEntries.size}" else null
        ) { showErrorLogs = true }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow("Replay Onboarding", "View ZX Linux setup walkthrough", icon = Icons.Rounded.Tune, iconTint = ZXColors.Amber) {
            onReplayOnboarding()
        }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow("Re-extract ZX Linux", "Fresh unpack bundled core archive", icon = Icons.Rounded.Refresh, iconTint = ZXColors.PrimaryLight) {
            onReextractUbuntu()
        }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow("About ZX Linux", "v8.1.0 • Cosoc Cloudflare, Cloud Suite & Termux SDK", icon = Icons.Rounded.Info, iconTint = ZXColors.Amber) {
            showAboutDialog = true
        }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow("Help & Support", "Offline guide & troubleshooting", icon = Icons.Rounded.HelpOutline, iconTint = ZXColors.Yellow) {
            showHelpDialog = true
        }

        Spacer(modifier = Modifier.height(16.dp))

        ZXPrimaryButton(
            text = "Reset Session",
            leadingIcon = { Icon(Icons.Rounded.Logout, null, tint = Color.White, modifier = Modifier.size(18.dp)) },
            onClick = { showResetConfirm = true },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(22.dp))
    }

    if (showErrorLogs) {
        ErrorLogDialog(onDismiss = { showErrorLogs = false })
    }

    if (showEditorSettings) {
        AlertDialog(
            onDismissRequest = { showEditorSettings = false },
            containerColor = ZXColors.Surface,
            title = { Text("Code Editor Settings", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Font Size (${editorFontSize}sp)", color = Color.White, fontSize = 13.sp)
                        Row {
                            TextButton(onClick = { engine.prefs.setEditorFontSize(editorFontSize - 1) }) { Text("−", color = ZXColors.Primary, fontSize = 18.sp) }
                            TextButton(onClick = { engine.prefs.setEditorFontSize(editorFontSize + 1) }) { Text("+", color = ZXColors.Primary, fontSize = 18.sp) }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Line Numbers", color = Color.White, fontSize = 13.sp)
                        Switch(checked = editorLines, onCheckedChange = { engine.prefs.setEditorLineNumbers(it) }, colors = SwitchDefaults.colors(checkedTrackColor = ZXColors.Primary))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tab Size ($editorTabSize spaces)", color = Color.White, fontSize = 13.sp)
                        TextButton(onClick = { engine.prefs.setEditorTabSize(if (editorTabSize == 4) 2 else 4) }) {
                            Text("Switch", color = ZXColors.PrimaryLight)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showEditorSettings = false }) { Text("Done", color = ZXColors.PrimaryLight) } }
        )
    }

    if (showTerminalSettings) {
        AlertDialog(
            onDismissRequest = { showTerminalSettings = false },
            containerColor = ZXColors.Surface,
            title = { Text("Terminal & Power", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Terminal Font (${fontSize}sp)", color = Color.White, fontSize = 13.sp)
                        Row {
                            TextButton(onClick = { engine.prefs.setTerminalFontSize(fontSize - 1) }) { Text("−", color = ZXColors.Primary, fontSize = 18.sp) }
                            TextButton(onClick = { engine.prefs.setTerminalFontSize(fontSize + 1) }) { Text("+", color = ZXColors.Primary, fontSize = 18.sp) }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Keep Screen Awake", color = Color.White, fontSize = 13.sp)
                        Switch(checked = keepAwake, onCheckedChange = { engine.prefs.setKeepScreenAwake(it) }, colors = SwitchDefaults.colors(checkedTrackColor = ZXColors.Primary))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Auto-start Shell", color = Color.White, fontSize = 13.sp)
                        Switch(checked = autoStart, onCheckedChange = { engine.prefs.setAutoStartShell(it) }, colors = SwitchDefaults.colors(checkedTrackColor = ZXColors.Primary))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Auto-start BG Service", color = Color.White, fontSize = 13.sp)
                        Switch(checked = autoBg, onCheckedChange = { engine.prefs.setAutoStartBgService(it) }, colors = SwitchDefaults.colors(checkedTrackColor = ZXColors.Primary))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTerminalSettings = false }) { Text("Done", color = ZXColors.PrimaryLight) } }
        )
    }

    if (showEditName) {
        AlertDialog(
            onDismissRequest = { showEditName = false },
            containerColor = ZXColors.Surface,
            title = { Text("Edit Profile Name", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = tempName,
                    onValueChange = { tempName = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ZXColors.Primary, unfocusedBorderColor = ZXColors.CardBorder, focusedTextColor = Color.White, unfocusedTextColor = Color.White)
                )
            },
            confirmButton = { TextButton(onClick = { engine.prefs.setUserName(tempName); showEditName = false }) { Text("Save", color = ZXColors.PrimaryLight) } },
            dismissButton = { TextButton(onClick = { showEditName = false }) { Text("Cancel", color = ZXColors.TextSecondary) } }
        )
    }

    ubuntuInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { ubuntuInfo = null },
            containerColor = ZXColors.Surface,
            title = { Text("ZX Linux System Info", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    InfoLine("OS", info.osPrettyName)
                    InfoLine("Arch", info.arch)
                    InfoLine("Host ABI", info.hostAbi)
                    InfoLine("Kernel", info.kernel)
                    InfoLine("Device", info.deviceModel)
                    InfoLine("Android", info.androidVersion)
                    InfoLine("Rootfs Size", info.rootfsSize)
                    InfoLine("PRoot", if (info.prootReady) "Ready (ARM64)" else "Unavailable")
                    InfoLine("zx-linux.tar Pack", if (packStatus.installed) "v${packStatus.installedVersion.ifBlank { "6.0" }}" else "Locked")
                }
            },
            confirmButton = { TextButton(onClick = { ubuntuInfo = null }) { Text("Close", color = ZXColors.PrimaryLight) } }
        )
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Backup & Restore", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Export or restore your /home/zx workspace offline as a portable ZIP file.", color = ZXColors.TextSecondary, fontSize = 12.sp)
                    ZXPrimaryButton("Export Backup (.zip)", { showBackupDialog = false; onExportBackup() }, Modifier.fillMaxWidth())
                    Surface(
                        shape = RoundedCornerShape(12.dp), color = ZXColors.SurfaceVariant, border = BorderStroke(1.dp, ZXColors.CardBorder),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showBackupDialog = false; onRestoreBackup() }
                    ) {
                        Box(modifier = Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                            Text("Restore Backup (.zip)", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBackupDialog = false }) { Text("Close", color = ZXColors.TextSecondary) } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("About ZX Linux", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "ZX Linux v8.1.0\nCloud Suite • Cosoc Cloudflare Gateway • Termux SDK\n\n" +
                        "New Home Suite: Any Video Player, Backend Host (Render/GitHub/API), Web Hosting (Cloudflare/InfinityFree/Google/Netlify/Vercel), Cloud Storage (B2/Cloudinary/Supabase/R2), and Cosoc All-in-One Unified Server.\n\n" +
                        "All Termux & Dev Tools (Terminal with Select/Copy/Paste, Pack Hub, File Manager, Code Editor, Toolchain) live cleanly inside Settings.\n\n" +
                        "Reusable SDK published as .aar, .jar & .tar on GitHub Releases.",
                    color = ZXColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp
                )
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("OK", color = ZXColors.PrimaryLight) } }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Help & Troubleshooting", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "• Pack Hub (zx-linux.tar): Install once to unlock Real VS Code, Python, Telegram Bots, Cloudflared & Git automation. Future updates ship via zx-linux.tar without reinstalling the APK!\n\n" +
                        "• Mobile Dark VS Code: Automatically configured with Default Dark Modern, OLED black/orange colors, no Restricted Mode banner, no Copilot right panel, and touch shortcut bar.\n\n" +
                        "• Deploy Hub: Dedicated screen for Background Service, Live Ports, Telegram Bot Polling & Cloudflared public URLs.\n\n" +
                        "• Error Logs: Open Settings → Error Logs to copy exact crash or PRoot messages.",
                    color = ZXColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp
                )
            },
            confirmButton = { TextButton(onClick = { showHelpDialog = false }) { Text("Got it", color = ZXColors.PrimaryLight) } }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = ZXColors.Surface,
            title = { Text("Reset Session?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("Stops active shell, desktop, bot, and tunnel sessions without deleting files.", color = ZXColors.TextSecondary, fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    engine.stopShell()
                    botTunnelManager.stopBotPolling()
                    botTunnelManager.stopTunnel()
                    scope.launch { engine.disconnectDesktop() }
                    Toast.makeText(context, "Session reset", Toast.LENGTH_SHORT).show()
                }) { Text("Reset", color = ZXColors.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel", color = ZXColors.TextSecondary) } }
        )
    }

    if (showGitHubDialog) {
        AlertDialog(
            onDismissRequest = { showGitHubDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("GitHub Connector", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ghLogin.isNotBlank()) {
                        Text("Connected as @$ghLogin", color = ZXColors.Green, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        if (ghRepos.isNotEmpty()) {
                            Text("Recent Repos (${ghRepos.size}):", color = ZXColors.TextMuted, fontSize = 10.sp)
                            ghRepos.take(6).forEach { r ->
                                Text("• ${r.fullName}", color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                        TextButton(onClick = {
                            engine.prefs.clearGitHubAccount()
                            Toast.makeText(context, "GitHub disconnected", Toast.LENGTH_SHORT).show()
                        }) { Text("Disconnect", color = ZXColors.Red, fontWeight = FontWeight.Bold) }
                    } else {
                        Text("Paste a GitHub Personal Access Token (repo scope) to connect, clone, push & manage releases.", color = ZXColors.TextSecondary, fontSize = 11.sp)
                        androidx.compose.material3.OutlinedTextField(
                            value = ghTokenInput,
                            onValueChange = { ghTokenInput = it },
                            placeholder = { Text("ghp_...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                if (ghLogin.isBlank()) {
                    TextButton(
                        enabled = !ghBusy && ghTokenInput.isNotBlank(),
                        onClick = {
                            ghBusy = true
                            scope.launch {
                                val res = githubConnector.connectWithToken(ghTokenInput)
                                ghBusy = false
                                res.onSuccess { u ->
                                    Toast.makeText(context, "Connected @${u.login}!", Toast.LENGTH_SHORT).show()
                                    ghTokenInput = ""
                                    githubConnector.fetchRepositories()
                                }.onFailure { err ->
                                    Toast.makeText(context, "Failed: ${err.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    ) { Text(if (ghBusy) "Connecting..." else "Connect", color = ZXColors.Primary, fontWeight = FontWeight.Bold) }
                } else {
                    TextButton(onClick = { scope.launch { githubConnector.fetchRepositories() } }) {
                        Text("Refresh", color = ZXColors.PrimaryLight, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showGitHubDialog = false }) { Text("Close", color = ZXColors.TextSecondary) }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = ZXColors.PrimaryLight,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector? = null,
    iconTint: Color = ZXColors.Primary,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingBadge: String? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = ZXColors.Surface,
        border = BorderStroke(1.dp, ZXColors.CardBorder),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingContent != null) {
                leadingContent()
            } else if (icon != null) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(iconTint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = iconTint, modifier = Modifier.size(19.dp))
                }
            }
            Spacer(modifier = Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = ZXColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(subtitle, color = ZXColors.TextSecondary, fontSize = 10.sp, maxLines = 1)
            }
            if (trailingBadge != null) {
                Text(
                    text = trailingBadge,
                    color = if (trailingBadge in setOf("Active", "Installed", "Live", "Linked", "Polling")) ZXColors.Green else ZXColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = ZXColors.TextMuted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = ZXColors.TextSecondary, fontSize = 11.sp)
        Text(value, color = ZXColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
    }
}
