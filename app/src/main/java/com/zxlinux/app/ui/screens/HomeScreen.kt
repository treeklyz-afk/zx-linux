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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.zxlinux.app.ui.components.AnimatedGlowAura
import com.zxlinux.app.ui.components.BrandToolIcon
import com.zxlinux.app.ui.components.PulsingBeaconDot
import com.zxlinux.app.ui.components.UbuntuCircleBadge
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.ZXStatusPill
import com.zxlinux.app.ui.components.bounceClickable
import com.zxlinux.app.ui.theme.ZXColors

@Composable
fun HomeScreen(
    status: ExtractionStatus,
    tools: List<ToolItem>,
    onOpenDrawer: () -> Unit,
    onOpenProInfo: () -> Unit,
    onExtractUbuntu: () -> Unit,
    onNavigateSub: (SubScreen) -> Unit,
    onQuickToolClick: (ToolItem) -> Unit
) {
    val context = LocalContext.current
    val scroll = rememberScrollState()
    val serviceRunning by ZXLinuxService.isRunning.collectAsState()
    val uptimeLabel by ZXLinuxService.uptimeLabel.collectAsState()
    val activePorts by ZXLinuxService.activePorts.collectAsState()

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val quickToolIds = listOf("vscode", "python3", "gcc", "node")
    val quickTools = quickToolIds.mapNotNull { id -> tools.firstOrNull { it.id == id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF120C2F), ZXColors.Background, ZXColors.Background)
                )
            )
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // Compact Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onOpenDrawer, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Menu, "Menu", tint = ZXColors.TextPrimary, modifier = Modifier.size(24.dp))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "ZX Linux",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZXColors.TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = "Cloud • Code • Create",
                    fontSize = 10.sp,
                    color = ZXColors.TextSecondary,
                    letterSpacing = 0.6.sp,
                    maxLines = 1
                )
            }

            IconButton(onClick = onOpenProInfo, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.WorkspacePremium, "Edition", tint = ZXColors.PrimaryLight, modifier = Modifier.size(24.dp))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Hero Banner with animated aura + overlapping pulsing status pill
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
                        .height(176.dp)
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(
                            1.dp,
                            Brush.horizontalGradient(
                                listOf(
                                    ZXColors.RoyalBlue.copy(alpha = 0.45f),
                                    ZXColors.PrimaryLight.copy(alpha = 0.65f),
                                    ZXColors.Blue.copy(alpha = 0.45f)
                                )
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
                    AnimatedGlowAura()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA090914)))
                            )
                    )
                }

                val isReady = status.state == UbuntuState.READY && status.prootAvailable
                ZXStatusPill(
                    text = if (isReady) "Connected to Ubuntu" else status.statusText,
                    isOnline = isReady,
                    modifier = Modifier.offset(y = (-2).dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Ubuntu ARM64 Card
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
                UbuntuCircleBadge(size = 40.dp)

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (status.arch.contains("ARM64")) "Ubuntu 24.04 ARM64" else "Ubuntu Workspace",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ZXColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = status.detailText.ifEmpty { "Detected • Ready (Offline)" },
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
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4 Quick Action Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickActionTile(
                title = "Terminal",
                icon = Icons.Rounded.Terminal,
                iconTint = ZXColors.Blue,
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.TERMINAL) }
            )
            QuickActionTile(
                title = "Desktop",
                icon = Icons.Rounded.Computer,
                iconTint = ZXColors.RoyalBlue,
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.DESKTOP) }
            )
            QuickActionTile(
                title = "Files",
                icon = Icons.Rounded.Folder,
                iconTint = Color(0xFF60A5FA),
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.FILES) }
            )
            QuickActionTile(
                title = "Toolchain",
                icon = Icons.Rounded.Build,
                iconTint = Color(0xFF818CF8),
                modifier = Modifier.weight(1f),
                onClick = { onNavigateSub(SubScreen.TOOLCHAIN) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Background Server Service Card (Keep deployed servers active!)
        ZXCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (serviceRunning) ZXColors.GreenBorder.copy(alpha = 0.65f) else ZXColors.CardBorder,
            backgroundColor = if (serviceRunning) Color(0xFF0A1F1B) else ZXColors.Surface,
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
                        .background(
                            if (serviceRunning) ZXColors.Green.copy(alpha = 0.18f)
                            else ZXColors.Primary.copy(alpha = 0.16f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = if (serviceRunning) ZXColors.Green else ZXColors.PrimaryLight,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Background Service",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ZXColors.TextPrimary,
                            maxLines = 1
                        )
                        if (serviceRunning) {
                            PulsingBeaconDot(color = ZXColors.Green, size = 6.dp)
                        }
                    }
                    Text(
                        text = if (serviceRunning) {
                            if (activePorts.isEmpty()) "Active • Uptime $uptimeLabel"
                            else "Ports: ${activePorts.joinToString { ":${it.port}" }} • $uptimeLabel"
                        } else {
                            "Keep servers & desktop alive"
                        },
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

        Spacer(modifier = Modifier.height(12.dp))

        // Quick Tools Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Quick Tools",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = ZXColors.TextPrimary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onNavigateSub(SubScreen.TOOLCHAIN) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text("View All", fontSize = 12.sp, color = ZXColors.RoyalBlue, fontWeight = FontWeight.Medium)
                Icon(Icons.Rounded.ChevronRight, "View all", tint = ZXColors.RoyalBlue, modifier = Modifier.size(16.dp))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Quick Tools 4 Cards with crisp custom vector icons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickTools.forEach { tool ->
                QuickToolCard(
                    tool = tool,
                    modifier = Modifier.weight(1f),
                    onClick = { onQuickToolClick(tool) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(74.dp)
            .bounceClickable(scaleDown = 0.92f, onClick = onClick)
            .clip(RoundedCornerShape(15.dp)),
        shape = RoundedCornerShape(15.dp),
        color = ZXColors.Surface,
        border = BorderStroke(1.dp, ZXColors.CardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = ZXColors.TextPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickToolCard(
    tool: ToolItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val label = when (tool.id) {
        "vscode" -> "VS Code"
        "python3" -> "Python"
        "gcc" -> "GCC"
        "node" -> "Node.js"
        else -> tool.name
    }
    Surface(
        modifier = modifier
            .height(76.dp)
            .bounceClickable(scaleDown = 0.92f, onClick = onClick)
            .clip(RoundedCornerShape(15.dp)),
        shape = RoundedCornerShape(15.dp),
        color = ZXColors.Surface,
        border = BorderStroke(
            1.dp,
            if (tool.installed) ZXColors.GreenBorder.copy(alpha = 0.7f) else ZXColors.CardBorder
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (tool.installed) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(ZXColors.Green)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                BrandToolIcon(
                    toolId = tool.id,
                    accentColor = Color(tool.colorHex),
                    size = 34.dp
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = label,
                    fontSize = 10.sp,
                    color = ZXColors.TextPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
