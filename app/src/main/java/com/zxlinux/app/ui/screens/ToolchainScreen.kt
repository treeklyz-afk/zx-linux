package com.zxlinux.app.ui.screens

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.ToolCategory
import com.zxlinux.app.core.ToolItem
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@Composable
fun ToolchainScreen(
    engine: UbuntuEngine,
    onBack: () -> Unit,
    onOpenTerminalWithCmd: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val tools by engine.tools.collectAsState()
    val bannerMessage by engine.toolBannerMessage.collectAsState()
    val isProbing by engine.isProbingTools.collectAsState()

    var selectedCategory by remember { mutableStateOf(ToolCategory.ALL) }
    var showVersionDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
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
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = ZXColors.TextPrimary, modifier = Modifier.size(20.dp))
            }
            Icon(Icons.Rounded.Build, null, tint = Color(0xFF60A5FA), modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Toolchain Manager", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ZXColors.TextPrimary)
        }

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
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
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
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

        // Tool List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.id }) { tool ->
                ToolCardRow(
                    tool = tool,
                    onInstall = { scope.launch { engine.installTool(tool) } },
                    onRemove = { scope.launch { engine.removeTool(tool) } },
                    onRunInTerminal = { onOpenTerminalWithCmd(tool.installCmd) }
                )
            }
        }

        // Status Banner (e.g. "GCC Installed Successfully!")
        bannerMessage?.let { msg ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ZXColors.GreenBg)
                    .border(1.dp, ZXColors.GreenBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, null, tint = ZXColors.Green, modifier = Modifier.size(20.dp))
                Text(
                    text = msg,
                    color = ZXColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    Icons.Rounded.Close,
                    "Dismiss",
                    tint = ZXColors.TextSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { engine.clearToolBanner() }
                )
            }
        }

        // Bottom Check Version button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(t.name, color = ZXColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(
                                    text = if (t.installed) t.installedVersion.ifEmpty { "Installed" } else "Not installed",
                                    color = if (t.installed) ZXColors.Green else ZXColors.TextMuted,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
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
    onRemove: () -> Unit,
    onRunInTerminal: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ZXColors.Surface,
        border = BorderStroke(
            1.dp,
            if (tool.installed) ZXColors.GreenBorder.copy(alpha = 0.5f) else ZXColors.CardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { if (!tool.installed && !tool.installing) onRunInTerminal() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(tool.colorHex).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tool.shortBadge,
                    color = Color(tool.colorHex),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tool.name,
                    color = ZXColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (tool.installed && tool.installedVersion.isNotEmpty()) {
                        tool.installedVersion
                    } else {
                        tool.subtitle
                    },
                    color = if (tool.installed) ZXColors.Green else ZXColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            when {
                tool.installing -> {
                    CircularProgressIndicator(
                        color = ZXColors.PrimaryLight,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp)
                    )
                }
                tool.installed -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ZXColors.GreenBg,
                        border = BorderStroke(1.dp, ZXColors.GreenBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onRemove)
                    ) {
                        Text(
                            text = "Installed",
                            color = ZXColors.Green,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                else -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ZXColors.Primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onInstall)
                    ) {
                        Text(
                            text = "Install",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
