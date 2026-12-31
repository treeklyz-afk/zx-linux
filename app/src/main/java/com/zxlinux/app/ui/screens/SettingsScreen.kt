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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
    onOpenDesktop: () -> Unit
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
    val botTokenPref by engine.prefs.telegramBotToken.collectAsState()
    val botScriptPref by engine.prefs.telegramBotScript.collectAsState()
    val botAutoRestart by engine.prefs.telegramBotAutoRestart.collectAsState()

    var showEditName by remember { mutableStateOf(false) }
    var tempName by remember { mutableStateOf(userName) }
    var ubuntuInfo by remember { mutableStateOf<UbuntuSystemInfo?>(null) }
    var showEditorSettings by remember { mutableStateOf(false) }
    var showTerminalSettings by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showErrorLogs by remember { mutableStateOf(false) }
    var showBotDialog by remember { mutableStateOf(false) }
    var showTunnelDialog by remember { mutableStateOf(false) }

    var botTokenInput by remember(botTokenPref) { mutableStateOf(botTokenPref) }
    var botScriptInput by remember(botScriptPref) { mutableStateOf(botScriptPref) }
    var tunnelPortInput by remember { mutableStateOf(tunnelStatus.port.toString()) }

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
                        text = if (ghLogin.isNotBlank()) "GitHub @$ghLogin • Local Pro" else "Offline Embedded Ubuntu",
                        color = ZXColors.Green, fontSize = 11.sp, fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        SectionLabel("SYSTEM & PACKAGES")

        SettingsMenuRow("Ubuntu Info", "24.04 LTS • ARM64 • PRoot status", leadingContent = { UbuntuCircleBadge(32.dp) }) {
            scope.launch { ubuntuInfo = engine.gatherSystemInfo() }
        }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "zx1.tar Tool Pack",
            subtitle = when {
                packStatus.isInstalling -> packStatus.message
                packStatus.installed -> "Installed once • Python3, Git, Curl, SSH, Nano, jq, CF"
                else -> "Python3 • Git • Curl • SSH • Nano • jq • Cloudflared"
            },
            icon = Icons.Rounded.CloudDownload,
            iconTint = ZXColors.Primary,
            trailingBadge = when {
                packStatus.isInstalling -> "${(packStatus.progress * 100).toInt()}%"
                packStatus.installed -> "Installed"
                else -> "Install"
            }
        ) {
            if (packStatus.isInstalling) {
                zxPackManager.cancelDownload()
            } else if (!packStatus.installed) {
                zxPackManager.startDownloadAndInstall()
            } else {
                Toast.makeText(context, "zx1.tar already installed offline!", Toast.LENGTH_SHORT).show()
            }
        }
        if (packStatus.isInstalling) {
            LinearProgressIndicator(
                progress = { packStatus.progress.coerceIn(0.02f, 1f) },
                color = ZXColors.Primary,
                trackColor = ZXColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(6.dp).clip(RoundedCornerShape(50))
            )
            Text(
                text = "Tap row to cancel • Runs in background across tabs",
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
        SectionLabel("AUTOMATION, TUNNEL & GITHUB")

        SettingsMenuRow(
            title = "Telegram Bot Polling",
            subtitle = "Run Python bot.py with auto-restart",
            icon = Icons.Rounded.SmartToy,
            iconTint = Color(0xFF229ED9),
            trailingBadge = if (botStatus.isRunning) "Polling" else "Idle"
        ) { showBotDialog = true }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "Cloudflared Tunnel",
            subtitle = if (tunnelStatus.publicUrl.isNotBlank()) tunnelStatus.publicUrl else "Expose local port with public URL",
            icon = Icons.Rounded.Public,
            iconTint = ZXColors.PrimaryLight,
            trailingBadge = if (tunnelStatus.isRunning) "Live" else "Off"
        ) { showTunnelDialog = true }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow(
            title = "GitHub Account",
            subtitle = if (ghLogin.isNotBlank()) "Connected as @$ghLogin" else "Open Desktop connector to link repos",
            icon = Icons.Rounded.Hub,
            iconTint = Color.White,
            trailingBadge = if (ghLogin.isNotBlank()) "Linked" else "Link"
        ) { onOpenDesktop() }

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
        SettingsMenuRow("Re-extract Ubuntu", "Fresh unpack bundled rootfs archive", icon = Icons.Rounded.Refresh, iconTint = ZXColors.PrimaryLight) {
            onReextractUbuntu()
        }
        Spacer(modifier = Modifier.height(7.dp))
        SettingsMenuRow("About ZX Linux", "v3.0.0 • Pure Dark Orange-Red", icon = Icons.Rounded.Info, iconTint = ZXColors.Amber) {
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

    if (showBotDialog) {
        AlertDialog(
            onDismissRequest = { showBotDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Telegram Bot Polling", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = botTokenInput,
                        onValueChange = { botTokenInput = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text("BOT_TOKEN", color = ZXColors.TextSecondary) },
                        placeholder = { Text("123456:ABC-DEF...", color = ZXColors.TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZXColors.Primary,
                            unfocusedBorderColor = ZXColors.CardBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = botScriptInput,
                        onValueChange = { botScriptInput = it },
                        singleLine = true,
                        label = { Text("Python Script Path", color = ZXColors.TextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZXColors.Primary,
                            unfocusedBorderColor = ZXColors.CardBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Auto-restart on crash", color = ZXColors.TextPrimary, fontSize = 12.sp)
                        Switch(
                            checked = botAutoRestart,
                            onCheckedChange = { engine.prefs.setTelegramBotAutoRestart(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = ZXColors.Primary)
                        )
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(8.dp))
                            .background(ZXColors.BackgroundDeep).border(1.dp, ZXColors.CardBorder, RoundedCornerShape(8.dp)).padding(8.dp)
                    ) {
                        LazyColumn {
                            items(botStatus.logs.ifEmpty { listOf("Status: ${botStatus.statusText}") }) { line ->
                                Text(line, color = Color(0xFFE4E4E7), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ZXPrimaryButton(
                            text = if (botStatus.isRunning) "Stop Bot" else "Start Polling",
                            height = 38.dp,
                            leadingIcon = {
                                Icon(if (botStatus.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            },
                            onClick = {
                                if (botStatus.isRunning) botTunnelManager.stopBotPolling()
                                else botTunnelManager.startBotPolling(botScriptInput, botTokenInput)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Bot Logs", botStatus.logs.joinToString("\n")))
                    Toast.makeText(context, "Bot logs copied", Toast.LENGTH_SHORT).show()
                }) { Text("Copy Logs", color = ZXColors.PrimaryLight) }
            },
            dismissButton = {
                TextButton(onClick = { showBotDialog = false }) { Text("Close", color = ZXColors.TextSecondary) }
            }
        )
    }

    if (showTunnelDialog) {
        AlertDialog(
            onDismissRequest = { showTunnelDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Cloudflared Local Tunnel", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Expose any localhost server port with a free public HTTPS URL (requires zx1.tar pack).",
                        color = ZXColors.TextSecondary, fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = tunnelPortInput,
                        onValueChange = { tunnelPortInput = it.filter { ch -> ch.isDigit() }.take(5) },
                        singleLine = true,
                        label = { Text("Local Port", color = ZXColors.TextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZXColors.Primary,
                            unfocusedBorderColor = ZXColors.CardBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Status: ${tunnelStatus.statusText}", color = if (tunnelStatus.publicUrl.isNotBlank()) ZXColors.Green else ZXColors.Amber, fontSize = 11.sp)
                    if (tunnelStatus.publicUrl.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .background(ZXColors.GreenBg).padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(tunnelStatus.publicUrl, color = ZXColors.Green, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.ContentCopy, "Copy URL", tint = ZXColors.Green,
                                modifier = Modifier.size(18.dp).clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Tunnel URL", tunnelStatus.publicUrl))
                                    Toast.makeText(context, "Tunnel URL copied", Toast.LENGTH_SHORT).show()
                                })
                        }
                    }
                    ZXPrimaryButton(
                        text = if (tunnelStatus.isRunning) "Stop Tunnel" else "Start Tunnel",
                        height = 40.dp,
                        onClick = {
                            if (tunnelStatus.isRunning) botTunnelManager.stopTunnel()
                            else botTunnelManager.startTunnel(tunnelPortInput.toIntOrNull() ?: 8080)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showTunnelDialog = false }) { Text("Close", color = ZXColors.PrimaryLight) }
            }
        )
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
            title = { Text("Ubuntu System Info", color = Color.White, fontWeight = FontWeight.Bold) },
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
                    InfoLine("zx1.tar Pack", if (packStatus.installed) "Installed" else "Not yet")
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
                    "ZX Linux v3.0.0\nPure Dark • Orange-Red Edition\n\n" +
                        "Embedded Ubuntu 24.04 LTS ARM64 with Android-safe Termux PRoot, VS Code-style Editor, zx1.tar release pack (Python3, Git, Cloudflared), GitHub Connector, Telegram Bot Polling, Background Service, and copyable Error Logs.",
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
                    "• zx1.tar Pack: Downloads Python3, Git & Cloudflared from GitHub Release and deletes temp files to save storage.\n\n" +
                        "• Telegram Bot: Set BOT_TOKEN in Settings → Telegram Bot Polling and tap Start Polling. Background Service keeps it alive.\n\n" +
                        "• Cloudflared: Exposes any local port (e.g. 8080) to a public trycloudflare.com URL.\n\n" +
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
