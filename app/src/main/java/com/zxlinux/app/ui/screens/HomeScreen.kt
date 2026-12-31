package com.zxlinux.app.ui.screens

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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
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
import com.zxlinux.app.ui.components.UbuntuCircleBadge
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.ZXStatusPill
import com.zxlinux.app.ui.theme.ZXColors

@Composable
fun HomeScreen(
    status: ExtractionStatus,
    tools: List<ToolItem>,
    onOpenDrawer: () -> Unit,
    onOpenProInfo: () -> Unit,
    onNavigateSub: (SubScreen) -> Unit,
    onQuickToolClick: (ToolItem) -> Unit
) {
    val scroll = rememberScrollState()
    val quickToolIds = listOf("vscode", "python3", "gcc", "node")
    val quickTools = quickToolIds.mapNotNull { id -> tools.firstOrNull { it.id == id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF100B29), ZXColors.Background, ZXColors.Background)
                )
            )
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Top Bar: Menu • ZX Linux / Cloud • Code • Create • Crown
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onOpenDrawer) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Menu",
                    tint = ZXColors.TextPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "ZX Linux",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZXColors.TextPrimary
                )
                Text(
                    text = "Cloud • Code • Create",
                    fontSize = 11.sp,
                    color = ZXColors.TextSecondary,
                    letterSpacing = 0.5.sp
                )
            }

            IconButton(onClick = onOpenProInfo) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = "ZX Edition",
                    tint = ZXColors.PrimaryLight,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Hero Banner with Tux + Server Rack + Overlapping Status Pill
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .padding(bottom = 14.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        1.dp,
                        Brush.horizontalGradient(
                            listOf(
                                ZXColors.RoyalBlue.copy(alpha = 0.35f),
                                ZXColors.PrimaryLight.copy(alpha = 0.5f),
                                ZXColors.RoyalBlue.copy(alpha = 0.35f)
                            )
                        ),
                        RoundedCornerShape(22.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.hero_zx_linux),
                    contentDescription = "ZX Linux Penguin and Server",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0x88090914))
                            )
                        )
                )
            }

            val isOnline = status.state == UbuntuState.READY
            ZXStatusPill(
                text = if (isOnline) "Connected to Ubuntu" else status.statusText,
                isOnline = isOnline,
                modifier = Modifier.offset(y = (-2).dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Ubuntu ARM64 Detected • Ready Card
        ZXCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (status.state == UbuntuState.READY) ZXColors.CardBorderGlow.copy(alpha = 0.65f) else ZXColors.CardBorder,
            onClick = { onNavigateSub(SubScreen.TERMINAL) },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UbuntuCircleBadge(size = 44.dp)

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (status.arch.contains("ARM64")) "Ubuntu ARM64" else "Ubuntu Workspace",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = ZXColors.TextPrimary
                    )
                    Text(
                        text = status.detailText.ifEmpty { "Detected • Ready" },
                        fontSize = 12.sp,
                        color = ZXColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Ready",
                    tint = if (status.state == UbuntuState.READY) ZXColors.Green else ZXColors.Amber,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4 Quick Action Cards: Terminal, Desktop, Files, Toolchain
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

        Spacer(modifier = Modifier.height(18.dp))

        // Quick Tools Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Quick Tools",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = ZXColors.TextPrimary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onNavigateSub(SubScreen.TOOLCHAIN) }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "View All",
                    fontSize = 13.sp,
                    color = ZXColors.RoyalBlue,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "View all",
                    tint = ZXColors.RoyalBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick Tools 4 Tiles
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

        Spacer(modifier = Modifier.height(22.dp))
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
            .height(82.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = ZXColors.Surface,
        border = BorderStroke(1.dp, ZXColors.CardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = ZXColors.TextPrimary,
                maxLines = 1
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
            .height(84.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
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
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(tool.colorHex).copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tool.shortBadge,
                        color = Color(tool.colorHex),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = label,
                    fontSize = 11.sp,
                    color = ZXColors.TextPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}
