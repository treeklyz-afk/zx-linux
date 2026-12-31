package com.zxlinux.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.core.UbuntuSystemInfo
import com.zxlinux.app.ui.components.UbuntuCircleBadge
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    engine: UbuntuEngine,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onReextractUbuntu: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val userName by engine.prefs.userName.collectAsState()
    val cloudSync by engine.prefs.cloudSyncEnabled.collectAsState()
    val fontSize by engine.prefs.terminalFontSize.collectAsState()
    val keepAwake by engine.prefs.keepScreenAwake.collectAsState()
    val autoStart by engine.prefs.autoStartShell.collectAsState()

    var showEditName by remember { mutableStateOf(false) }
    var tempName by remember { mutableStateOf(userName) }
    var ubuntuInfo by remember { mutableStateOf<UbuntuSystemInfo?>(null) }
    var showAppSettings by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Settings, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ZXColors.TextPrimary)
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Profile Card
        ZXCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                tempName = userName
                showEditName = true
            }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(ZXColors.Primary.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Person, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(34.dp))
                }
                Column {
                    Text(userName, color = ZXColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ZXColors.GreenBg)
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "Offline Local Plan",
                            color = ZXColors.Green,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Ubuntu Info
        SettingsMenuRow(
            title = "Ubuntu Info",
            subtitle = "24.04 LTS • ARM64",
            leadingContent = { UbuntuCircleBadge(size = 34.dp) },
            onClick = {
                scope.launch {
                    ubuntuInfo = engine.gatherSystemInfo()
                }
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        SettingsMenuRow(
            title = "App Settings",
            subtitle = "Terminal font, awake lock, auto-start",
            icon = Icons.Rounded.Tune,
            iconTint = ZXColors.Blue,
            onClick = { showAppSettings = true }
        )

        Spacer(modifier = Modifier.height(8.dp))

        SettingsMenuRow(
            title = "Cloud Sync",
            subtitle = "Backup & restore /home/zx zip",
            icon = Icons.Rounded.Cloud,
            iconTint = ZXColors.RoyalBlue,
            trailingBadge = if (cloudSync) "Enabled" else "Off",
            onClick = { showBackupDialog = true }
        )

        Spacer(modifier = Modifier.height(8.dp))

        SettingsMenuRow(
            title = "Background Service",
            subtitle = "Keep deployed servers & desktop active",
            icon = androidx.compose.material.icons.Icons.Rounded.Dns,
            iconTint = ZXColors.Green,
            trailingBadge = if (com.zxlinux.app.core.ZXLinuxService.isRunning.collectAsState().value) "Enabled" else "Off",
            onClick = { com.zxlinux.app.core.ZXLinuxService.toggle(context) }
        )

        Spacer(modifier = Modifier.height(8.dp))

        SettingsMenuRow(
            title = "About ZX Linux",
            subtitle = "Version 2.0.0 • Open Source Credits",
            icon = Icons.Rounded.Info,
            iconTint = ZXColors.Amber,
            onClick = { showAboutDialog = true }
        )

        Spacer(modifier = Modifier.height(8.dp))

        SettingsMenuRow(
            title = "Help & Support",
            subtitle = "Offline guide & troubleshooting",
            icon = Icons.Rounded.HelpOutline,
            iconTint = ZXColors.Yellow,
            onClick = { showHelpDialog = true }
        )

        Spacer(modifier = Modifier.height(18.dp))

        ZXPrimaryButton(
            text = "Reset Session",
            leadingIcon = {
                Icon(Icons.Rounded.Logout, null, tint = Color.White, modifier = Modifier.size(18.dp))
            },
            onClick = { showResetConfirm = true },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showEditName) {
        AlertDialog(
            onDismissRequest = { showEditName = false },
            containerColor = ZXColors.Surface,
            title = { Text("Edit Profile Name", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = tempName,
                    onValueChange = { tempName = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZXColors.PrimaryLight,
                        unfocusedBorderColor = ZXColors.CardBorder,
                        focusedTextColor = ZXColors.TextPrimary,
                        unfocusedTextColor = ZXColors.TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    engine.prefs.setUserName(tempName)
                    showEditName = false
                }) { Text("Save", color = ZXColors.PrimaryLight) }
            },
            dismissButton = {
                TextButton(onClick = { showEditName = false }) {
                    Text("Cancel", color = ZXColors.TextSecondary)
                }
            }
        )
    }

    ubuntuInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { ubuntuInfo = null },
            containerColor = ZXColors.Surface,
            title = { Text("Ubuntu System Info", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoLine("OS", info.osPrettyName)
                    InfoLine("Arch", info.arch)
                    InfoLine("Host ABI", info.hostAbi)
                    InfoLine("Kernel", info.kernel)
                    InfoLine("Device", info.deviceModel)
                    InfoLine("Android", info.androidVersion)
                    InfoLine("Rootfs Size", info.rootfsSize)
                    InfoLine("PRoot", if (info.prootReady) "Ready (ARM64)" else "Unavailable")
                    InfoLine("X11 XFCE4", if (info.x11Installed) "Installed" else "Not installed yet")
                }
            },
            confirmButton = {
                TextButton(onClick = { ubuntuInfo = null }) {
                    Text("Close", color = ZXColors.PrimaryLight)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    ubuntuInfo = null
                    onReextractUbuntu()
                }) {
                    Text("Re-extract", color = ZXColors.Amber)
                }
            }
        )
    }

    if (showAppSettings) {
        AlertDialog(
            onDismissRequest = { showAppSettings = false },
            containerColor = ZXColors.Surface,
            title = { Text("App Settings", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Terminal Font (${fontSize}sp)", color = ZXColors.TextPrimary, fontSize = 14.sp)
                        Row {
                            TextButton(onClick = { engine.prefs.setTerminalFontSize(fontSize - 1) }) {
                                Text("−", color = ZXColors.PrimaryLight, fontSize = 18.sp)
                            }
                            TextButton(onClick = { engine.prefs.setTerminalFontSize(fontSize + 1) }) {
                                Text("+", color = ZXColors.PrimaryLight, fontSize = 18.sp)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Keep Screen Awake", color = ZXColors.TextPrimary, fontSize = 14.sp)
                        Switch(
                            checked = keepAwake,
                            onCheckedChange = { engine.prefs.setKeepScreenAwake(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = ZXColors.Primary)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Auto-start Ubuntu Shell", color = ZXColors.TextPrimary, fontSize = 14.sp)
                        Switch(
                            checked = autoStart,
                            onCheckedChange = { engine.prefs.setAutoStartShell(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = ZXColors.Primary)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppSettings = false }) {
                    Text("Done", color = ZXColors.PrimaryLight)
                }
            }
        )
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Backup & Sync", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Export your entire /home/zx workspace (Projects, Documents, scripts) as a portable ZIP file, or restore a previous backup offline.",
                        color = ZXColors.TextSecondary,
                        fontSize = 13.sp
                    )
                    ZXPrimaryButton(
                        text = "Export Backup (.zip)",
                        onClick = { showBackupDialog = false; onExportBackup() },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ZXColors.SurfaceVariant,
                        border = BorderStroke(1.dp, ZXColors.CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showBackupDialog = false; onRestoreBackup() }
                    ) {
                        Box(modifier = Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                            Text("Restore Backup (.zip)", color = ZXColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text("Close", color = ZXColors.TextSecondary)
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("About ZX Linux", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "ZX Linux v2.0.0\nCloud • Code • Create\n\n" +
                        "Bundles Ubuntu 24.04 LTS ARM64 base rootfs and Termux PRoot inside the APK for offline extraction and direct execution on Android ARM64 devices.\n\n" +
                        "Credits:\n• Ubuntu Base (Canonical)\n• PRoot (Termux packaging)\n• Apache Commons Compress\n• Jetpack Compose & Material 3",
                    color = ZXColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("OK", color = ZXColors.PrimaryLight)
                }
            }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Help & Troubleshooting", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "• Offline Usage: Extracting Ubuntu, Terminal shell, neofetch, Files, Projects & built-in Desktop all work 100% offline.\n\n" +
                        "• Installing Packages: Connect to internet and use Toolchain Manager or run 'apt update && apt install <pkg>' in Terminal.\n\n" +
                        "• Full X11 XFCE4 Desktop: Install 'XFCE4 Desktop' from Toolchain Manager, then open Desktop.\n\n" +
                        "• ARM64 Requirement: Native PRoot execution runs on arm64-v8a Android devices (Android 8+).",
                    color = ZXColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("Got it", color = ZXColors.PrimaryLight)
                }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = ZXColors.Surface,
            title = { Text("Reset Session?", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This stops active terminal & desktop sessions cleanly without deleting your files.",
                    color = ZXColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    engine.stopShell()
                    scope.launch { engine.disconnectDesktop() }
                    Toast.makeText(context, "Session reset", Toast.LENGTH_SHORT).show()
                }) {
                    Text("Reset", color = ZXColors.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel", color = ZXColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector? = null,
    iconTint: Color = ZXColors.PrimaryLight,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingBadge: String? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ZXColors.Surface,
        border = BorderStroke(1.dp, ZXColors.CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingContent != null) {
                leadingContent()
            } else if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconTint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = ZXColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = ZXColors.TextSecondary, fontSize = 11.sp)
            }

            if (trailingBadge != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (trailingBadge == "Enabled") ZXColors.Green else ZXColors.TextMuted)
                    )
                    Text(trailingBadge, color = ZXColors.TextSecondary, fontSize = 11.sp)
                }
            }

            Icon(Icons.Rounded.ChevronRight, null, tint = ZXColors.TextMuted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = ZXColors.TextSecondary, fontSize = 12.sp)
        Text(value, color = ZXColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
    }
}
