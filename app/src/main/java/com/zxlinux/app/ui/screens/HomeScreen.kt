package com.zxlinux.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.ExtractionStatus
import com.zxlinux.app.core.SubScreen
import com.zxlinux.app.core.ToolItem
import com.zxlinux.app.core.UbuntuState
import com.zxlinux.app.core.ZXLinuxService
import com.zxlinux.app.core.ZxPackManager
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.bounceClickable
import com.zxlinux.app.ui.theme.ZXColors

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
    onQuickToolClick: (ToolItem) -> Unit,
    announcementText: String = "",
    announcementUrl: String = "",
    showVideoDownloader: Boolean = true,
    showAirgorah: Boolean = true,
    showCodeEditor: Boolean = true,
    showMediaPack: Boolean = true,
    showDeployPack: Boolean = true
) {
    val context = LocalContext.current
    val scroll = rememberScrollState()
    val serviceRunning by ZXLinuxService.isRunning.collectAsState()
    val packStatus by zxPackManager.status.collectAsState()

    val mediaInstalled = zxPackManager.isPackInstalled("media")
    val deployInstalled = zxPackManager.isPackInstalled("deploy")
    val mediaCached = zxPackManager.isPackCachedOnSd("media")
    val deployCached = zxPackManager.isPackCachedOnSd("deploy")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Header — Drawer opens strictly on Menu tap (gestures disabled!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ZXColors.Surface)
                    .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenDrawer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Menu, "Menu", tint = ZXColors.TextPrimary, modifier = Modifier.size(21.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "ZX Linux",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "TERMUX",
                        color = Color(0xFF041016),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(ZXColors.Green)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    if (status.state == UbuntuState.READY) "Native ARM64 Ready • v7.0" else status.statusText,
                    color = ZXColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (status.state == UbuntuState.READY) Color(0xFF07211B) else Color(0xFF1F140A))
                    .border(
                        1.dp,
                        if (status.state == UbuntuState.READY) ZXColors.Green.copy(alpha = 0.5f) else ZXColors.Primary.copy(alpha = 0.5f),
                        RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        if (status.state == UbuntuState.READY) onOpenProInfo() else onExtractUbuntu()
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (status.state == UbuntuState.READY) ZXColors.Green else ZXColors.Primary)
                    )
                    Text(
                        if (status.state == UbuntuState.READY) (if (serviceRunning) "LIVE" else "v7.0") else "SETUP",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Optional Remote Announcement Banner (controlled by manifest.json)
        if (announcementText.isNotBlank()) {
            ZXCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ZXColors.Primary.copy(alpha = 0.65f),
                backgroundColor = Color(0xFF1A0D06),
                onClick = if (announcementUrl.startsWith("http")) {
                    {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(announcementUrl)))
                        } catch (_: Exception) {}
                    }
                } else null,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.NotificationsActive, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(18.dp))
                    Text(announcementText, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                }
            }
        }

        // Live Pack Install Progress Card (shown when downloading/extracting Media or Deploy pack)
        if (packStatus.isInstalling) {
            ZXCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ZXColors.Primary.copy(alpha = 0.7f),
                backgroundColor = Color(0xFF150B07),
                onClick = onOpenPackHub,
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(packStatus.message, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (packStatus.speedText.isNotBlank()) {
                            Text(packStatus.speedText, color = ZXColors.PrimaryLight, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                    LinearProgressIndicator(
                        progress = { packStatus.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = ZXColors.Primary,
                        trackColor = ZXColors.SurfaceElevated
                    )
                }
            }
        }

        // HERO YouTube Thumbnail Card — Termux Native Terminal
        YouTubeHeroToolCard(
            title = "Termux Terminal",
            subtitle = "Native ARM64 Bash • pkg install • zx-pack • Fast & Lightweight",
            badgeText = "NATIVE • BASH",
            channelTag = "ZX CORE ENGINE",
            icon = Icons.Rounded.Terminal,
            gradientColors = listOf(Color(0xFF0A2417), Color(0xFF0E4D2F), Color(0xFF10B981)),
            accentColor = ZXColors.Green,
            onClick = { onNavigateSub(SubScreen.TERMINAL) }
        )

        // Section Label
        Text(
            "TOOLS & WORKSPACE",
            color = ZXColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp
        )

        // 2-Column YouTube Thumbnail Grid
        if (showVideoDownloader || showAirgorah) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showVideoDownloader) {
                    YouTubeGridToolCard(
                        title = "Video Downloader",
                        subtitle = "Floating YT / IG / Reels",
                        badge = "FLOATING",
                        icon = Icons.Rounded.Download,
                        gradient = listOf(Color(0xFF3A0808), Color(0xFF991B1B), Color(0xFFF97316)),
                        accent = ZXColors.Primary,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateSub(SubScreen.VIDEO_DOWNLOAD) }
                    )
                }
                if (showAirgorah) {
                    YouTubeGridToolCard(
                        title = "Airgorah WiFi",
                        subtitle = "Scan, Connect & Report",
                        badge = "WIFI AUDIT",
                        icon = Icons.Rounded.Radar,
                        gradient = listOf(Color(0xFF061E29), Color(0xFF0E7490), Color(0xFF06B6D4)),
                        accent = Color(0xFF06B6D4),
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateSub(SubScreen.AIRGORAH) }
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            YouTubeGridToolCard(
                title = "File Manager",
                subtitle = "Home, SDCard & PKGs",
                badge = "FILES",
                icon = Icons.Rounded.Folder,
                gradient = listOf(Color(0xFF281A04), Color(0xFF92400E), Color(0xFFF59E0B)),
                accent = ZXColors.Amber,
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.FILES) }
            )
            if (showCodeEditor) {
                YouTubeGridToolCard(
                    title = "Code Editor",
                    subtitle = "Fast Offline Editor",
                    badge = "EDITOR",
                    icon = Icons.Rounded.Code,
                    gradient = listOf(Color(0xFF0C1A35), Color(0xFF1D4ED8), Color(0xFF38BDF8)),
                    accent = ZXColors.Blue,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateSub(SubScreen.CODE_EDITOR) }
                )
            }
        }

        // Modular Packs Section (SDCard persistent!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "MODULAR PACKS (SDCARD CACHED)",
                color = ZXColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
            Text(
                "Manage →",
                color = ZXColors.PrimaryLight,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onOpenPackHub)
            )
        }

        if (showMediaPack || showDeployPack) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showMediaPack) {
                    YouTubeGridToolCard(
                        title = "Media Tools",
                        subtitle = "yt-dlp • ffmpeg • aria2",
                        badge = when {
                            mediaInstalled -> "INSTALLED"
                            mediaCached -> "CACHED"
                            else -> "PACK"
                        },
                        badgeColor = if (mediaInstalled) ZXColors.Green else if (mediaCached) ZXColors.Amber else ZXColors.Primary,
                        icon = Icons.Rounded.VideoLibrary,
                        gradient = listOf(Color(0xFF2B0A22), Color(0xFF9D174D), Color(0xFFEC4899)),
                        accent = Color(0xFFF472B6),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (mediaInstalled) {
                                Toast.makeText(context, "Media Tools already installed! (Use Terminal: yt-dlp / ffmpeg)", Toast.LENGTH_SHORT).show()
                            } else {
                                onOpenPackHub()
                            }
                        }
                    )
                }
                if (showDeployPack) {
                    YouTubeGridToolCard(
                        title = "Deploy Tools",
                        subtitle = "cloudflared • gh • git",
                        badge = when {
                            deployInstalled -> "INSTALLED"
                            deployCached -> "CACHED"
                            else -> "PACK"
                        },
                        badgeColor = if (deployInstalled) ZXColors.Green else if (deployCached) ZXColors.Amber else ZXColors.Blue,
                        icon = Icons.Rounded.CloudUpload,
                        gradient = listOf(Color(0xFF0A1D2E), Color(0xFF0369A1), Color(0xFF38BDF8)),
                        accent = ZXColors.Blue,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (deployInstalled) {
                                onOpenDeployHub()
                            } else {
                                onOpenPackHub()
                            }
                        }
                    )
                }
            }
        }

        // Quick Toolchain + Deploy Hub Compact Cards
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ZXCard(
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.TOOLCHAIN) },
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(
                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(ZXColors.Primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Build, null, tint = ZXColors.Primary, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text("Toolchain", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("${tools.count { it.installed }}/${tools.size} pkg", color = ZXColors.TextSecondary, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }

            ZXCard(
                modifier = Modifier.weight(1f),
                onClick = onOpenPackHub,
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(
                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(ZXColors.Green.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.SdStorage, null, tint = ZXColors.Green, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text("Pack Hub", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("SDCard cache", color = ZXColors.TextSecondary, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun YouTubeHeroToolCard(
    title: String,
    subtitle: String,
    badgeText: String,
    channelTag: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    accentColor: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bounceClickable(onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(ZXColors.Surface)
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
    ) {
        // 16:7 sleek hero thumbnail banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2.25f)
                .background(Brush.linearGradient(gradientColors))
                .padding(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .align(Alignment.Center),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, title, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Text(
                badgeText,
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
            Text(
                channelTag,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = accentColor, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Text(subtitle, color = ZXColors.TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun YouTubeGridToolCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    gradient: List<Color>,
    accent: Color,
    modifier: Modifier = Modifier,
    badgeColor: Color = Color.Black.copy(alpha = 0.72f),
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .bounceClickable(onClick = onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(ZXColors.Surface)
            .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(14.dp))
    ) {
        // 16:9 YouTube Thumbnail Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9.2f)
                .background(Brush.linearGradient(gradient))
                .padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.3f))
                    .align(Alignment.Center),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, title, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Text(
                badge,
                color = Color.White,
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(RoundedCornerShape(5.dp))
                    .background(badgeColor)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    title,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (badge == "INSTALLED") {
                    Icon(Icons.Rounded.CheckCircle, null, tint = ZXColors.Green, modifier = Modifier.size(13.dp))
                }
            }
            Text(
                subtitle,
                color = ZXColors.TextSecondary,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
