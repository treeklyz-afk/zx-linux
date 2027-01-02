package com.zxlinux.app.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Verified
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
import com.zxlinux.app.core.CloudHubManager
import com.zxlinux.app.core.ExtractionStatus
import com.zxlinux.app.core.SubScreen
import com.zxlinux.app.core.ToolItem
import com.zxlinux.app.core.UbuntuState
import com.zxlinux.app.core.ZxPackManager
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.bounceClickable
import com.zxlinux.app.ui.theme.ZXColors

@Composable
fun HomeScreen(
    status: ExtractionStatus,
    tools: List<ToolItem>,
    zxPackManager: ZxPackManager,
    cloudHub: CloudHubManager,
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
    val packStatus by zxPackManager.status.collectAsState()
    val backends by cloudHub.backends.collectAsState()
    val hostings by cloudHub.hostings.collectAsState()
    val storages by cloudHub.storages.collectAsState()
    val cosocProjects by cloudHub.cosocProjects.collectAsState()
    val linuxInstalled = status.state == UbuntuState.READY || zxPackManager.isPackInstalled("linux")
    val connectedTotal = backends.size + hostings.size + storages.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Minimal OLED Header — Drawer opens strictly on Menu icon tap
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
                    Text("ZX Linux", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "v8.3",
                        color = Color(0xFF041016),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(ZXColors.Primary)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    if (linuxInstalled) "Termux ARM64 Ready" else "Tap Setup to install zx-linux.tar",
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
                    .clickable { if (linuxInstalled) onOpenProInfo() else onExtractUbuntu() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (linuxInstalled) ZXColors.Green else ZXColors.Primary))
                    Text(if (linuxInstalled) "READY" else "SETUP", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                    { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(announcementUrl))) } }
                } else null,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.NotificationsActive, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(18.dp))
                    Text(announcementText, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                }
            }
        }

        // Active Download Banner (only when installing)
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
                        if (sub.isNotBlank()) Text(sub, color = ZXColors.PrimaryLight, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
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

        // CARD 1 (BIG TOP CARD): TERMUX TERMINAL
        HomeBigCard(
            imageRes = R.drawable.card_termux,
            topTag = "TERMUX ARM64",
            badgeText = if (linuxInstalled) "OPEN SHELL" else "SETUP",
            title = "Termux Terminal",
            subtitle = "Full native shell • Working CTRL, ^C, Copy, Paste & Multi-Session",
            accentColor = ZXColors.Green,
            icon = Icons.Rounded.Terminal,
            aspectRatio = 1.65f,
            onClick = { onNavigateSub(SubScreen.TERMINAL) }
        )

        // CARD 2: COSOC ALL-IN-ONE HUB (Contains Video Player, Render, Host/phpMyAdmin, Storage, Unified Server!)
        HomeBigCard(
            imageRes = R.drawable.card_cosoc,
            topTag = "ALL-IN-ONE HUB",
            badgeText = if (cosocProjects.isNotEmpty()) "${cosocProjects.size} LIVE" else "$connectedTotal LINKED",
            title = "Cosoc",
            subtitle = "Video Player • Render • Host (phpMyAdmin) • Storage • Unified Server",
            accentColor = ZXColors.Primary,
            icon = Icons.Rounded.AutoAwesome,
            aspectRatio = 1.95f,
            onClick = { onNavigateSub(SubScreen.COSOC) }
        )

        // BOTTOM CARD: ABOUT (Owner: Raja-Dev — NO backend URL displayed!)
        ZXCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ZXColors.CardBorderGlow.copy(alpha = 0.35f),
            backgroundColor = Color(0xFF0E0E12),
            onClick = onOpenProInfo,
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ZXColors.Primary.copy(alpha = 0.18f))
                        .border(1.dp, ZXColors.Primary.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Person, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(24.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("About ZX Linux", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Icon(Icons.Rounded.Verified, null, tint = ZXColors.Green, modifier = Modifier.size(14.dp))
                    }
                    Text(
                        "Owner: Raja-Dev • v8.3.0",
                        color = ZXColors.PrimaryLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Cloud Sync Active • Pure Termux SDK Ready",
                        color = ZXColors.TextSecondary,
                        fontSize = 9.sp
                    )
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = ZXColors.TextMuted)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun HomeBigCard(
    @DrawableRes imageRes: Int,
    topTag: String,
    badgeText: String,
    title: String,
    subtitle: String,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    aspectRatio: Float,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bounceClickable(onClick = onClick)
            .clip(RoundedCornerShape(18.dp))
            .background(ZXColors.Surface)
            .border(1.2.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio)) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0x33000000), Color.Transparent, Color(0xCC000000)))
                )
            )
            Text(
                topTag,
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            Text(
                badgeText,
                color = Color.Black,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(accentColor)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(accentColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accentColor, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Text(subtitle, color = ZXColors.TextSecondary, fontSize = 10.sp, maxLines = 2, lineHeight = 14.sp, overflow = TextOverflow.Ellipsis)
            }
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = accentColor, modifier = Modifier.size(20.dp))
            }
        }
    }
}
