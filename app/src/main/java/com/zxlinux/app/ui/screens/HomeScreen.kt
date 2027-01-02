package com.zxlinux.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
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
    showAirgorah: Boolean = false,
    showCodeEditor: Boolean = true,
    showMediaPack: Boolean = true,
    showDeployPack: Boolean = true,
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val scroll = rememberScrollState()
    val serviceRunning by ZXLinuxService.isRunning.collectAsState()
    val packStatus by zxPackManager.status.collectAsState()

    val linuxInstalled = status.state == UbuntuState.READY || zxPackManager.isPackInstalled("linux")
    val mediaInstalled = zxPackManager.isPackInstalled("media")
    val linuxCached = zxPackManager.isPackCachedOnSd("linux")
    val mediaCached = zxPackManager.isPackCachedOnSd("media")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header — Drawer opens strictly on Menu icon tap (gestures disabled!)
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
                    Text("ZX Linux", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "v8.0",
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
                    if (linuxInstalled) "Termux ARM64 Ready" else "Install zx-linux.tar to activate",
                    color = ZXColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (linuxInstalled) Color(0xFF07211B) else Color(0xFF1F140A))
                    .border(
                        1.dp,
                        if (linuxInstalled) ZXColors.Green.copy(alpha = 0.55f) else ZXColors.Primary.copy(alpha = 0.55f),
                        RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        if (linuxInstalled) onOpenProInfo() else onExtractUbuntu()
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (linuxInstalled) ZXColors.Green else ZXColors.Primary)
                    )
                    Text(
                        if (linuxInstalled) (if (serviceRunning) "LIVE" else "READY") else "SETUP",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Optional Remote Announcement Banner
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

        // Live Download / Extract Progress Banner
        if (packStatus.isInstalling || status.state == UbuntuState.EXTRACTING) {
            val prog = if (packStatus.isInstalling) packStatus.progress else status.progress
            val msg = if (packStatus.isInstalling) packStatus.message else status.statusText
            val sub = if (packStatus.isInstalling) packStatus.speedText else status.detailText
            ZXCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ZXColors.Primary.copy(alpha = 0.7f),
                backgroundColor = Color(0xFF150B07),
                onClick = onOpenPackHub,
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(msg, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (sub.isNotBlank()) {
                            Text(sub, color = ZXColors.PrimaryLight, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                    LinearProgressIndicator(
                        progress = { prog.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = ZXColors.Primary,
                        trackColor = ZXColors.SurfaceElevated
                    )
                }
            }
        }

        // HERO Real-Image Thumbnail Card — Termux Terminal
        RealImageHeroCard(
            imageRes = R.drawable.card_termux,
            title = "Termux Terminal",
            subtitle = if (linuxInstalled) "Multi-Session Bash • pkg • zx-pack • zx-fix" else "Tap Setup to download zx-linux.tar once",
            badgeText = if (linuxInstalled) "NATIVE • BASH" else "SETUP FIRST",
            topTag = "TERMUX ARM64",
            accentColor = ZXColors.Green,
            onClick = { onNavigateSub(SubScreen.TERMINAL) }
        )

        // Packs Section
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("CORE PACKS", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Text(
                "Pack Hub →",
                color = ZXColors.PrimaryLight,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onOpenPackHub)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RealImageGridCard(
                imageRes = R.drawable.card_linux_core,
                title = "ZX Linux Core",
                subtitle = "python • git • ssh • cf • gh",
                badge = when {
                    linuxInstalled -> "READY"
                    linuxCached -> "CACHED"
                    else -> "zx-linux.tar"
                },
                badgeColor = if (linuxInstalled) ZXColors.Green else if (linuxCached) ZXColors.Amber else ZXColors.Primary,
                installed = linuxInstalled,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (linuxInstalled) {
                        Toast.makeText(context, "ZX Linux Core already installed!", Toast.LENGTH_SHORT).show()
                    } else {
                        onExtractUbuntu()
                    }
                }
            )
            RealImageGridCard(
                imageRes = R.drawable.card_media,
                title = "Media Tools",
                subtitle = "yt-dlp • ffmpeg • aria2",
                badge = when {
                    mediaInstalled -> "READY"
                    mediaCached -> "CACHED"
                    else -> "zx-media.tar"
                },
                badgeColor = if (mediaInstalled) ZXColors.Green else if (mediaCached) ZXColors.Amber else Color(0xFFEC4899),
                installed = mediaInstalled,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (mediaInstalled) {
                        Toast.makeText(context, "Media Tools already installed!", Toast.LENGTH_SHORT).show()
                    } else {
                        onOpenPackHub()
                    }
                }
            )
        }

        // Workspace Tools Section
        Text("WORKSPACE & TOOLS", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RealImageGridCard(
                imageRes = R.drawable.card_files,
                title = "File Manager",
                subtitle = "Home, SDCard & PKGs",
                badge = "FILES",
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.FILES) }
            )
            if (showCodeEditor) {
                RealImageGridCard(
                    imageRes = R.drawable.card_editor,
                    title = "Code Editor",
                    subtitle = "Fast Offline Editor",
                    badge = "CODE",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenCodeEditor
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RealImageGridCard(
                imageRes = R.drawable.card_toolchain,
                title = "Toolchain",
                subtitle = "${tools.count { it.installed }}/${tools.size} Termux pkgs",
                badge = "PKG",
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.TOOLCHAIN) }
            )
            ZXCard(
                modifier = Modifier.weight(1f),
                borderColor = ZXColors.Primary.copy(alpha = 0.45f),
                backgroundColor = Color(0xFF130D0B),
                onClick = onOpenSettings,
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 11.4f),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ZXColors.Primary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Settings, null, tint = ZXColors.Primary, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text("Settings Hub", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            "Video DL • Tunnel • Bot • GitHub",
                            color = ZXColors.TextSecondary,
                            fontSize = 9.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun RealImageHeroCard(
    @DrawableRes imageRes: Int,
    title: String,
    subtitle: String,
    badgeText: String,
    topTag: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bounceClickable(onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(ZXColors.Surface)
            .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2.05f)
        ) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x33000000), Color.Transparent, Color(0xBB000000))
                        )
                    )
            )
            Text(
                topTag,
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
            Text(
                badgeText,
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.2f)),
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
private fun RealImageGridCard(
    @DrawableRes imageRes: Int,
    title: String,
    subtitle: String,
    badge: String,
    modifier: Modifier = Modifier,
    badgeColor: Color = Color.Black.copy(alpha = 0.75f),
    installed: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .bounceClickable(onClick = onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(ZXColors.Surface)
            .border(1.dp, if (installed) ZXColors.Green.copy(alpha = 0.45f) else ZXColors.CardBorder, RoundedCornerShape(14.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000))))
            )
            Text(
                badge,
                color = Color.White,
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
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
                if (installed) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = ZXColors.Green, modifier = Modifier.size(13.dp))
                }
            }
            Text(subtitle, color = ZXColors.TextSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
