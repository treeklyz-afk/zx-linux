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
import androidx.compose.material.icons.rounded.CloudDone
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
    val bookmarks by cloudHub.videoBookmarks.collectAsState()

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
                        "v8.1",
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
                    "Cloud Suite • Cloudflare Cosoc Edge",
                    color = ZXColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF07211B))
                    .border(1.dp, ZXColors.Green.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .clickable { onNavigateSub(SubScreen.COSOC) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(ZXColors.Green))
                    Text("CF LIVE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(announcementUrl))) }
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

        // Live Pack Download Banner (only when actively downloading/extracting)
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

        // FEATURE 4 (HERO): Cosoc All-in-One Unified Server powered by Cloudflare Workers
        CloudHeroCard(
            imageRes = R.drawable.card_cosoc,
            title = "Cosoc Unified Server",
            subtitle = if (cosocProjects.isEmpty()) "Link Backend + Hosting + Storage → 1 Live URL" else "${cosocProjects.size} live gateway(s) • treeklyz.workers.dev",
            badgeText = if (cosocProjects.isEmpty()) "CLOUDFLARE" else "${cosocProjects.size} LIVE",
            topTag = "4 • COSOC NEXUS",
            accentColor = ZXColors.Primary,
            onClick = { onNavigateSub(SubScreen.COSOC) }
        )

        // Section Label
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("CLOUD & MEDIA SUITE", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Text("v8.1 • SDK Ready", color = ZXColors.Green, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }

        // Row 1: 1. Any Video Direct Link Play | 2. Backend Host (Render, GitHub, APIs)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CloudGridCard(
                imageRes = R.drawable.card_video_player,
                title = "1. Video Player",
                subtitle = "Direct MP4 • M3U8 • yt-dlp",
                badge = "${bookmarks.size} LINKS",
                badgeColor = Color(0xFFEF4444),
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.VIDEO_PLAYER) }
            )
            CloudGridCard(
                imageRes = R.drawable.card_backend_host,
                title = "2. Backend Host",
                subtitle = "Render • Railway • Fly • API",
                badge = if (backends.isEmpty()) "CONNECT" else "${backends.size} SAVED",
                badgeColor = if (backends.isEmpty()) ZXColors.Primary else ZXColors.Green,
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.BACKEND_HOST) }
            )
        }

        // Row 2: 3. Web Hosting (InfinityFree, Google, CF, Netlify, Vercel) | 4. Cloud Storage (B2, Cloudinary, Supabase)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CloudGridCard(
                imageRes = R.drawable.card_hosting,
                title = "3. Hosting",
                subtitle = "InfinityFree • Google • CF",
                badge = "${hostings.size} SITES",
                badgeColor = Color(0xFF06B6D4),
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.HOSTING) }
            )
            CloudGridCard(
                imageRes = R.drawable.card_cloud_storage,
                title = "4. Storage",
                subtitle = "B2 • Cloudinary • Supabase",
                badge = if (storages.isEmpty()) "FREE TIER" else "${storages.size} VAULTS",
                badgeColor = Color(0xFF9333EA),
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.CLOUD_STORAGE) }
            )
        }

        // Connected Cloudflare Edge Strip
        ZXCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = Color(0xFF06B6D4).copy(alpha = 0.4f),
            backgroundColor = Color(0xFF071318),
            onClick = { onNavigateSub(SubScreen.COSOC) },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF06B6D4).copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CloudDone, null, tint = Color(0xFF67E8F9), modifier = Modifier.size(19.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Cloudflare Edge Connected", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("zx-cosoc-gateway.treeklyz.workers.dev", color = Color(0xFF67E8F9), fontSize = 9.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.AutoAwesome, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(16.dp))
            }
        }

        // Clean hint pointing to Settings where ALL dev/Termux tools now live
        ZXCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ZXColors.CardBorder,
            backgroundColor = ZXColors.Surface,
            onClick = onOpenSettings,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Settings, null, tint = ZXColors.Primary, modifier = Modifier.size(18.dp))
                Text(
                    "Termux Terminal, Packs, File Manager, Code Editor, Toolchain & SDK moved to Settings →",
                    color = ZXColors.TextSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f),
                    lineHeight = 14.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun CloudHeroCard(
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
            .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.98f)) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0x33000000), Color.Transparent, Color(0xBB000000)))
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
                    .background(accentColor.copy(alpha = 0.9f))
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
private fun CloudGridCard(
    @DrawableRes imageRes: Int,
    title: String,
    subtitle: String,
    badge: String,
    modifier: Modifier = Modifier,
    badgeColor: Color = ZXColors.Primary,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .bounceClickable(onClick = onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(ZXColors.Surface)
            .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(14.dp))
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9.5f)) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))
                )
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
                    .background(badgeColor.copy(alpha = 0.9f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = ZXColors.TextSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
