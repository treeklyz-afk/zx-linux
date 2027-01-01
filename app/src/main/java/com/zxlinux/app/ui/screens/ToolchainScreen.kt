package com.zxlinux.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.ToolCategory
import com.zxlinux.app.core.ToolItem
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.core.ZxPackManager
import com.zxlinux.app.ui.components.BrandToolIcon
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@Composable
fun ToolchainScreen(
    engine: UbuntuEngine,
    zxPackManager: ZxPackManager,
    onBack: () -> Unit,
    onOpenTerminalWithCmd: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tools by engine.tools.collectAsState()
    val bannerMessage by engine.toolBannerMessage.collectAsState()
    val isProbing by engine.isProbingTools.collectAsState()
    val packStatus by zxPackManager.status.collectAsState()

    var selectedCategory by remember { mutableStateOf(ToolCategory.ALL) }
    var showVersionDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        zxPackManager.refreshInstalledState()
        engine.probeAllTools()
    }

    val filtered = remember(tools, selectedCategory) {
        if (selectedCategory == ToolCategory.ALL) tools
        else tools.filter { it.category == selectedCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = ZXColors.TextPrimary, modifier = Modifier.size(18.dp))
            }
            Icon(Icons.Rounded.Build, null, tint = ZXColors.Primary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Toolchain Manager", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = ZXColors.TextPrimary)
        }

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ToolCategory.entries.forEach { cat ->
                val selected = cat == selectedCategory
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) ZXColors.Primary else ZXColors.Surface,
                    border = BorderStroke(1.dp, if (selected) ZXColors.PrimaryLight else ZXColors.CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .clickable { selectedCategory = cat }
                ) {
                    Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = cat.label,
                            color = if (selected) Color.White else ZXColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Tool List with top zx1.tar pack card & live streaming progress bars
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Prominent zx1.tar Termux-Power Pack Card
            item(key = "zx1_pack_card") {
                ZXCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (packStatus.installed) ZXColors.GreenBorder.copy(alpha = 0.65f) else ZXColors.Primary.copy(alpha = 0.7f),
                    backgroundColor = if (packStatus.installed) Color(0xFF071B16) else Color(0xFF190C08),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(11.dp))
                                .background((if (packStatus.installed) ZXColors.Green else ZXColors.Primary).copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (packStatus.installed) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload,
                                null,
                                tint = if (packStatus.installed) ZXColors.Green else ZXColors.PrimaryLight,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("zx1.tar Termux Pack", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = when {
                                    packStatus.isInstalling -> packStatus.message
                                    packStatus.installed -> "Installed once • Ready offline"
                                    else -> "Python3 • Git • Curl • SSH • Nano • jq • Cloudflared"
                                },
                                color = if (packStatus.installed) ZXColors.Green else ZXColors.PrimaryLight,
                                fontSize = 10.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        when {
                            packStatus.isInstalling -> {
                                Text(
                                    text = "Cancel",
                                    color = ZXColors.Red,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, ZXColors.Red.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                        .clickable { zxPackManager.cancelDownload() }
                                        .padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                            packStatus.installed && !packStatus.updateAvailable -> {
                                Text(
                                    text = "Installed",
                                    color = ZXColors.Green,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ZXColors.GreenBg)
                                        .border(1.dp, ZXColors.GreenBorder, RoundedCornerShape(8.dp))
                                        .clickable {
                                            Toast.makeText(
                                                context,
                                                "zx1.tar already installed! Uninstall from File Manager → Packages.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            packStatus.updateAvailable -> {
                                Text(
                                    text = "Update",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ZXColors.Green)
                                        .clickable { zxPackManager.startDownloadAndInstall(forceReinstall = true) }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                            else -> {
                                Text(
                                    text = "Install",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ZXColors.Primary)
                                        .clickable { zxPackManager.startDownloadAndInstall() }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    if (packStatus.isInstalling) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { packStatus.progress.coerceIn(0f, 1f) },
                            color = ZXColors.Primary,
                            trackColor = ZXColors.SurfaceElevated,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${(packStatus.progress * 100).toInt()}% • Continues even if you switch tabs",
                            color = ZXColors.TextMuted,
                            fontSize = 9.sp
                        )
                    }
                }
            }

            items(filtered, key = { it.id }) { tool ->
                ToolCardRow(
                    tool = tool,
                    onInstall = { engine.installToolAsync(tool) },
                    onAlreadyInstalled = {
                        Toast.makeText(
                            context,
                            "${tool.name} is already installed! Uninstall from File Manager → Packages.",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    onCopyLog = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("${tool.name} Log", tool.installLogs.joinToString("\n")))
                        Toast.makeText(context, "Copied ${tool.name} log", Toast.LENGTH_SHORT).show()
                    },
                    onRunInTerminal = { onOpenTerminalWithCmd(tool.installCmd) }
                )
            }
        }

        // Status Banner
        bannerMessage?.let { msg ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ZXColors.GreenBg)
                    .border(1.dp, ZXColors.GreenBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, null, tint = ZXColors.Green, modifier = Modifier.size(18.dp))
                Text(msg, color = ZXColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 2)
                Icon(Icons.Rounded.Close, "Dismiss", tint = ZXColors.TextSecondary, modifier = Modifier.size(16.dp).clickable { engine.clearToolBanner() })
            }
        }

        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            ZXPrimaryButton(
                text = if (isProbing) "Checking Versions..." else "Check Version",
                enabled = !isProbing,
                onClick = {
                    scope.launch {
                        engine.probeAllTools()
                        showVersionDialog = true
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showVersionDialog) {
        AlertDialog(
            onDismissRequest = { showVersionDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Installed Tool Versions", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tools) { t ->
                        Column {
                            Text(t.name, color = ZXColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                text = if (t.installed) t.installedVersion.ifEmpty { "Installed" } else "Not installed (${t.sizeHint})",
                                color = if (t.installed) ZXColors.Green else ZXColors.TextMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVersionDialog = false }) {
                    Text("Done", color = ZXColors.PrimaryLight)
                }
            }
        )
    }
}

@Composable
private fun ToolCardRow(
    tool: ToolItem,
    onInstall: () -> Unit,
    onAlreadyInstalled: () -> Unit,
    onCopyLog: () -> Unit,
    onRunInTerminal: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = ZXColors.Surface,
        border = BorderStroke(
            1.dp,
            when {
                tool.installing -> ZXColors.Primary.copy(alpha = 0.7f)
                tool.installed -> ZXColors.GreenBorder.copy(alpha = 0.5f)
                else -> ZXColors.CardBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .clickable {
                when {
                    tool.installed -> onAlreadyInstalled()
                    !tool.installing -> onRunInTerminal()
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BrandToolIcon(toolId = tool.id, accentColor = Color(tool.colorHex), size = 40.dp)
                Spacer(modifier = Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(tool.name, color = ZXColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(
                        text = when {
                            tool.installed && tool.installedVersion.isNotEmpty() -> tool.installedVersion
                            tool.sizeHint.isNotEmpty() -> "${tool.subtitle} • ${tool.sizeHint}"
                            else -> tool.subtitle
                        },
                        color = if (tool.installed) ZXColors.Green else ZXColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))

                when {
                    tool.installing -> {
                        Text(
                            text = "${(tool.installProgress * 100).toInt()}%",
                            color = ZXColors.PrimaryLight,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    tool.installed -> {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = ZXColors.GreenBg,
                            border = BorderStroke(1.dp, ZXColors.GreenBorder),
                            modifier = Modifier.clip(RoundedCornerShape(9.dp)).clickable(onClick = onAlreadyInstalled)
                        ) {
                            Text("Installed", color = ZXColors.Green, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp))
                        }
                    }
                    else -> {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = ZXColors.Primary,
                            modifier = Modifier.clip(RoundedCornerShape(9.dp)).clickable(onClick = onInstall)
                        ) {
                            Text("Install", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 15.dp, vertical = 7.dp))
                        }
                    }
                }
            }

            // Live Streaming Progress Bar + Size + Console Log while installing!
            AnimatedVisibility(visible = tool.installing) {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    LinearProgressIndicator(
                        progress = { tool.installProgress.coerceIn(0.03f, 1f) },
                        color = ZXColors.Primary,
                        trackColor = ZXColors.SurfaceElevated,
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50))
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = tool.installStatusText.ifEmpty { "Downloading..." },
                            color = ZXColors.PrimaryLight,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (tool.installLogs.isNotEmpty()) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                "Copy Log",
                                tint = ZXColors.TextSecondary,
                                modifier = Modifier.padding(start = 6.dp).size(15.dp).clickable(onClick = onCopyLog)
                            )
                        }
                    }
                    if (tool.installLogs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp))
                                .background(ZXColors.BackgroundDeep).padding(7.dp)
                        ) {
                            Text(
                                text = tool.installLogs.takeLast(3).joinToString("\n"),
                                color = ZXColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                lineHeight = 12.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
