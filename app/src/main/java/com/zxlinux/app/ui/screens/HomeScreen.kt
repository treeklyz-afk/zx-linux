package com.zxlinux.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.R
import com.zxlinux.app.core.ExtractionStatus
import com.zxlinux.app.core.SubScreen
import com.zxlinux.app.core.ToolItem
import com.zxlinux.app.core.UbuntuState
import com.zxlinux.app.core.ZXLinuxService
import com.zxlinux.app.core.ZxPackManager
import com.zxlinux.app.ui.components.AnimatedGlowAura
import com.zxlinux.app.ui.components.BrandToolIcon
import com.zxlinux.app.ui.components.PulsingBeaconDot
import com.zxlinux.app.ui.components.UbuntuCircleBadge
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.ZXStatusPill
import com.zxlinux.app.ui.components.bounceClickable
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    status: ExtractionStatus,
    tools: List<ToolItem>,
    zxPackManager: ZxPackManager,
    onOpenDrawer: () -> Unit,
    onOpenProInfo: () -> Unit,
    onExtractUbuntu: () -> Unit,
    onNavigateSub: (SubScreen) -> Unit,
    onOpenPackHub: () -> Unit,
    onOpenDeployHub: () -> Unit,
    onOpenCodeEditor: () -> Unit,
    onQuickToolClick: (ToolItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val serviceRunning by ZXLinuxService.isRunning.collectAsState()
    val uptimeLabel by ZXLinuxService.uptimeLabel.collectAsState()
    val activePorts by ZXLinuxService.activePorts.collectAsState()
    val packStatus by zxPackManager.status.collectAsState()

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    // 2×2 Quick Tools grid (VS Code Editor, Python 3, Cloudflared, Git)
    val gridIds = listOf("vscode", "python3", "cloudflared", "git")
    val gridTools = gridIds.mapNotNull { id -> tools.firstOrNull { it.id == id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1A0906), ZXColors.Background, ZXColors.Background)
                )
            )
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onOpenDrawer, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Menu, "File Manager Menu", tint = ZXColors.TextPrimary, modifier = Modifier.size(24.dp))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ZX Linux", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = ZXColors.TextPrimary)
                Text("Code • Tunnel • Automate", fontSize = 10.sp, color = ZXColors.PrimaryLight, letterSpacing = 0.6.sp)
            }

            IconButton(onClick = onOpenProInfo, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.WorkspacePremium, "Edition", tint = ZXColors.Primary, modifier = Modifier.size(24.dp))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Hero Banner
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + slideInVertically { -it / 4 }
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(166.dp)
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(
                            1.dp,
                            Brush.horizontalGradient(
                                listOf(ZXColors.Red.copy(alpha = 0.55f), ZXColors.Primary, ZXColors.Amber.copy(alpha = 0.55f))
                            ),
                            RoundedCornerShape(20.dp)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.hero_zx_linux),
                        contentDescription = "ZX Linux",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    AnimatedGlowAura(colors = listOf(ZXColors.Primary, ZXColors.Red, ZXColors.Amber))
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA050507))))
                    )
                }

                val isReady = status.state == UbuntuState.READY && status.prootAvailable
                ZXStatusPill(
                    text = if (isReady) "Connected to ZX Linux" else status.statusText.replace("Ubuntu", "ZX Linux", ignoreCase = true),
                    isOnline = isReady,
                    modifier = Modifier.offset(y = (-2).dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ZX Linux ARM64 Core Card
        val isReady = status.state == UbuntuState.READY
        ZXCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (isReady) ZXColors.CardBorderGlow.copy(alpha = 0.65f) else ZXColors.Amber.copy(alpha = 0.55f),
            onClick = {
                if (status.state == UbuntuState.NOT_EXTRACTED || status.state == UbuntuState.ERROR) {
                    onExtractUbuntu()
                } else {
                    onNavigateSub(SubScreen.TERMINAL)
                }
            },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                UbuntuCircleBadge(size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (status.arch.contains("ARM64")) "ZX Linux ARM64" else "ZX Linux Workspace",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ZXColors.TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = status.detailText.replace("Ubuntu", "ZX Linux", ignoreCase = true).ifEmpty { "ZX Linux • Ready (Offline)" },
                        fontSize = 11.sp,
                        color = if (isReady) ZXColors.TextSecondary else ZXColors.Amber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (isReady) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                    contentDescription = "Status",
                    tint = if (isReady) ZXColors.Green else ZXColors.Amber,
                    modifier = Modifier.size(25.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2×2 Quick Actions Grid (Terminal, Desktop, File Manager, Toolchain)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            QuickActionCard(
                title = "Terminal",
                subtitle = "PRoot Bash",
                icon = Icons.Rounded.Terminal,
                accent = ZXColors.Primary,
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.TERMINAL) }
            )
            QuickActionCard(
                title = "Desktop",
                subtitle = "Apps & GitHub",
                icon = Icons.Rounded.Computer,
                accent = ZXColors.Red,
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.DESKTOP) }
            )
        }
        Spacer(modifier = Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            QuickActionCard(
                title = "File Manager",
                subtitle = "/home/zx",
                icon = Icons.Rounded.Folder,
                accent = ZXColors.Amber,
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.FILES) }
            )
            QuickActionCard(
                title = "Toolchain",
                subtitle = "Install PKGs",
                icon = Icons.Rounded.Build,
                accent = ZXColors.Blue,
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.TOOLCHAIN) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Pack Hub & Deploy Hub Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            QuickActionCard(
                title = if (packStatus.updateAvailable) "Pack Hub • New!" else "Pack Hub",
                subtitle = when {
                    packStatus.isInstalling -> "${(packStatus.progress * 100).toInt()}% downloading..."
                    packStatus.updateAvailable -> "Hot-update ${packStatus.latestTag}"
                    packStatus.installed -> "v${packStatus.installedVersion.ifBlank { "6.0" }} • Modules"
                    else -> "Install zx1.tar"
                },
                icon = if (packStatus.updateAvailable) Icons.Rounded.Update else Icons.Rounded.CloudDownload,
                accent = if (packStatus.installed) ZXColors.Green else ZXColors.Primary,
                modifier = Modifier.weight(1f),
                onClick = onOpenPackHub
            )
            QuickActionCard(
                title = "Deploy Hub",
                subtitle = if (packStatus.installed) "Bots & Tunnel" else "Locked • zx1.tar",
                icon = if (packStatus.installed) Icons.Rounded.RocketLaunch else Icons.Rounded.Lock,
                accent = if (packStatus.installed) Color(0xFF229ED9) else ZXColors.Amber,
                modifier = Modifier.weight(1f),
                onClick = onOpenDeployHub
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Floating Video Downloader Banner Card (YouTube / Instagram / TikTok / Reels -> /sdcard/Download/ZXVideos)
        ZXCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ZXColors.Primary.copy(alpha = 0.72f),
            backgroundColor = Color(0xFF1A0B08),
            onClick = { onNavigateSub(SubScreen.VIDEO_DOWNLOAD) },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(ZXColors.Red, ZXColors.Primary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Download, "Video Downloader", tint = Color.White, modifier = Modifier.size(21.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Video Downloader • Floating", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "YT • IG • Reels • Floating Icon • Format Picker → SDCard",
                        color = Color(0xFFFDBA74),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "OPEN",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(ZXColors.Primary)
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Airgorah — WiFi Security Audit Dashboard (Live Android Scan + airgorah-agent v0.9.0)
        ZXCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = Color(0xFF06B6D4).copy(alpha = 0.72f),
            backgroundColor = Color(0xFF07161C),
            onClick = { onNavigateSub(SubScreen.AIRGORAH) },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF06B6D4), Color(0xFF0284C7))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Radar, "Airgorah", tint = Color.White, modifier = Modifier.size(21.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Airgorah • WiFi Audit", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Live AP Scan • Interfaces • Captures • v0.9.0 ARM64",
                        color = Color(0xFF67E8F9),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "OPEN",
                    color = Color(0xFF041016),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF06B6D4))
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // One-Tap zx1.tar Tool Pack Card (Hot-Updateable Pack Hub entry)
        if (!packStatus.installed || packStatus.isInstalling || packStatus.updateAvailable) {
            ZXCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (packStatus.updateAvailable) ZXColors.GreenBorder.copy(alpha = 0.7f) else ZXColors.Primary.copy(alpha = 0.65f),
                backgroundColor = if (packStatus.updateAvailable) Color(0xFF071B16) else Color(0xFF190C08),
                onClick = onOpenPackHub,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background((if (packStatus.updateAvailable) ZXColors.Green else ZXColors.Primary).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (packStatus.updateAvailable) Icons.Rounded.Update else Icons.Rounded.CloudDownload,
                            null,
                            tint = if (packStatus.updateAvailable) ZXColors.Green else ZXColors.PrimaryLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (packStatus.updateAvailable) "zx1.tar Update Ready!" else "Install zx1.tar v6.2",
                            color = ZXColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                packStatus.isInstalling -> packStatus.message
                                packStatus.updateAvailable -> "Hot-update yt-dlp, ffmpeg & tools (${packStatus.latestTag})"
                                else -> "Unlock VS Code, Python, yt-dlp, ffmpeg, Bots & Deploy"
                            },
                            color = if (packStatus.updateAvailable) ZXColors.Green else ZXColors.PrimaryLight,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (packStatus.isInstalling) {
                        Text(
                            "Cancel",
                            color = ZXColors.Red,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, ZXColors.Red.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .clickable { zxPackManager.cancelDownload() }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    } else {
                        Text(
                            if (packStatus.updateAvailable) "UPDATE" else "OPEN",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (packStatus.updateAvailable) ZXColors.Green else ZXColors.Primary)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                if (packStatus.isInstalling) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { packStatus.progress.coerceIn(0.02f, 1f) },
                        color = ZXColors.Primary,
                        trackColor = ZXColors.SurfaceElevated,
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50))
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Background Server Service Card (tapping opens Deploy Hub)
        ZXCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (serviceRunning) ZXColors.GreenBorder.copy(alpha = 0.6f) else ZXColors.CardBorder,
            backgroundColor = if (serviceRunning) Color(0xFF071B16) else ZXColors.Surface,
            onClick = onOpenDeployHub,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (serviceRunning) ZXColors.Green.copy(alpha = 0.18f) else ZXColors.Primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Dns,
                        null,
                        tint = if (serviceRunning) ZXColors.Green else ZXColors.PrimaryLight,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Server & Bot Service", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ZXColors.TextPrimary)
                        if (serviceRunning) PulsingBeaconDot(color = ZXColors.Green, size = 6.dp)
                    }
                    Text(
                        text = if (serviceRunning) {
                            if (activePorts.isEmpty()) "Active • $uptimeLabel • Tap for Deploy Hub"
                            else "${activePorts.joinToString { ":${it.port}" }} • $uptimeLabel"
                        } else if (packStatus.installed) "Tap to manage bots & Cloudflared tunnel"
                        else "Locked • Install zx1.tar first",
                        fontSize = 10.sp,
                        color = if (serviceRunning) ZXColors.Green else ZXColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = serviceRunning,
                    onCheckedChange = { ZXLinuxService.toggle(context) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = ZXColors.Green,
                        uncheckedTrackColor = ZXColors.SurfaceElevated
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Quick Tools Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Tools", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ZXColors.TextPrimary)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onNavigateSub(SubScreen.TOOLCHAIN) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text("View All", fontSize = 12.sp, color = ZXColors.PrimaryLight, fontWeight = FontWeight.Medium)
                Icon(Icons.Rounded.ChevronRight, "View all", tint = ZXColors.PrimaryLight, modifier = Modifier.size(16.dp))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2×2 GRID LAYOUT for Tools with crisp rich icon cards + strict zx1.tar lock badge!
        gridTools.chunked(2).forEach { rowPair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                rowPair.forEach { tool ->
                    GridToolCard(
                        tool = tool,
                        packInstalled = packStatus.installed,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (tool.id == "vscode") {
                                onOpenCodeEditor()
                            } else {
                                onQuickToolClick(tool)
                            }
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(9.dp))
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(68.dp)
            .bounceClickable(scaleDown = 0.94f, onClick = onClick)
            .clip(RoundedCornerShape(15.dp)),
        shape = RoundedCornerShape(15.dp),
        color = ZXColors.Surface,
        border = BorderStroke(1.dp, ZXColors.CardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, title, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = ZXColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(subtitle, color = ZXColors.TextMuted, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun GridToolCard(
    tool: ToolItem,
    packInstalled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isLocked = !packInstalled && tool.id in setOf("vscode", "python3", "cloudflared", "git")
    val title = when (tool.id) {
        "vscode" -> "Real VS Code"
        "python3" -> "Python 3"
        "cloudflared" -> "Cloudflared"
        "git" -> "Git VCS"
        else -> tool.name
    }
    val sub = when {
        isLocked -> "Locked • zx1.tar"
        tool.id == "vscode" -> "Dark Mobile IDE"
        tool.installed -> tool.installedVersion.ifEmpty { "Ready" }
        else -> tool.subtitle
    }
    val isReady = !isLocked && (tool.id == "vscode" || tool.installed)

    Surface(
        modifier = modifier
            .height(104.dp)
            .bounceClickable(scaleDown = 0.94f, onClick = onClick)
            .clip(RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = ZXColors.Surface,
        border = BorderStroke(
            1.dp,
            when {
                isLocked -> ZXColors.Amber.copy(alpha = 0.4f)
                isReady -> Color(tool.colorHex).copy(alpha = 0.55f)
                else -> ZXColors.CardBorder
            }
        )
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            if (isLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(ZXColors.Amber.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = "Locked",
                        tint = ZXColors.Amber,
                        modifier = Modifier.size(13.dp)
                    )
                }
            } else if (isReady) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(ZXColors.Green)
                )
            }
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                BrandToolIcon(
                    toolId = tool.id,
                    accentColor = if (isLocked) ZXColors.TextMuted else Color(tool.colorHex),
                    size = 42.dp
                )
                Column {
                    Text(
                        text = title,
                        color = if (isLocked) ZXColors.TextSecondary else ZXColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = sub,
                        color = when {
                            isLocked -> ZXColors.Amber
                            isReady -> ZXColors.Green
                            else -> ZXColors.TextSecondary
                        },
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
