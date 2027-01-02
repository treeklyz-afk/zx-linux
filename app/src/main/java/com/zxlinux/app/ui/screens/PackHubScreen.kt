package com.zxlinux.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.ZxPackManager
import com.zxlinux.app.core.ZxPackModule
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.theme.ZXColors

/**
 * Modular Termux Pack Hub (v7.0.0).
 * Only TWO clean packs: Media Tools & Deploy Tools.
 * Cached permanently at `/sdcard/ZXLinux/packs/` so reinstalls never re-download!
 */
@Composable
fun PackHubScreen(
    zxPackManager: ZxPackManager,
    onBack: () -> Unit,
    onRunModuleCommand: (ZxPackModule) -> Unit
) {
    val context = LocalContext.current
    val status by zxPackManager.status.collectAsState()

    val mediaInstalled = zxPackManager.isPackInstalled("media")
    val deployInstalled = zxPackManager.isPackInstalled("deploy")
    val mediaCached = zxPackManager.isPackCachedOnSd("media")
    val deployCached = zxPackManager.isPackCachedOnSd("deploy")

    LaunchedEffect(Unit) {
        zxPackManager.refreshInstalledState()
        zxPackManager.checkForPackUpdate()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0A0F))
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = ZXColors.TextPrimary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Modular Pack Hub", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Text("Media & Deploy • Cached on SDCard", color = ZXColors.TextSecondary, fontSize = 10.sp)
            }
            IconButton(onClick = {
                zxPackManager.refreshInstalledState()
                zxPackManager.checkForPackUpdate()
            }) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = ZXColors.PrimaryLight)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Persistent SDCard Storage Info Banner
            ZXCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ZXColors.Green.copy(alpha = 0.55f),
                backgroundColor = Color(0xFF071A14),
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.SdStorage, null, tint = ZXColors.Green, modifier = Modifier.size(22.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reinstall-Proof SDCard Cache", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(
                            "Packs save to /sdcard/ZXLinux/packs/ — reinstall the app anytime and install offline with 0 MB re-download.",
                            color = Color(0xFFA7F3D0),
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // Live Progress Banner
            if (status.isInstalling) {
                ZXCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = ZXColors.Primary.copy(alpha = 0.7f),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(status.message, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        LinearProgressIndicator(
                            progress = { status.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                            color = ZXColors.Primary,
                            trackColor = ZXColors.SurfaceElevated
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${(status.progress * 100).toInt()}%", color = ZXColors.PrimaryLight, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            Text(status.speedText, color = ZXColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            } else if (!status.error.isNullOrBlank()) {
                ZXCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = ZXColors.Red.copy(alpha = 0.65f),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Text(status.error!!, color = ZXColors.Red, fontSize = 11.sp)
                }
            }

            // 1. Media Tools Pack
            ModularPackCard(
                title = "Media Tools Pack",
                subtitle = "yt-dlp • ffmpeg • ffprobe • aria2 • python",
                cliCmd = "zx-pack install media",
                installed = mediaInstalled,
                cached = mediaCached,
                busy = status.isInstalling,
                gradient = listOf(Color(0xFF9D174D), Color(0xFFEC4899)),
                icon = Icons.Rounded.VideoLibrary,
                onAction = {
                    if (mediaInstalled) {
                        Toast.makeText(context, "Media Tools already installed!", Toast.LENGTH_SHORT).show()
                    } else {
                        zxPackManager.installModularPack("media")
                    }
                }
            )

            // 2. Deploy Tools Pack
            ModularPackCard(
                title = "Deploy Tools Pack",
                subtitle = "cloudflared • gh • git • openssh • python",
                cliCmd = "zx-pack install deploy",
                installed = deployInstalled,
                cached = deployCached,
                busy = status.isInstalling,
                gradient = listOf(Color(0xFF0369A1), Color(0xFF38BDF8)),
                icon = Icons.Rounded.CloudUpload,
                onAction = {
                    if (deployInstalled) {
                        Toast.makeText(context, "Deploy Tools already installed!", Toast.LENGTH_SHORT).show()
                    } else {
                        zxPackManager.installModularPack("deploy")
                    }
                }
            )

            // Terminal Quick Commands Card
            ZXCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("INSTALL FROM TERMUX TERMINAL", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "zx-pack install media\nzx-pack install deploy\npkg install python nodejs-lts git",
                        color = Color(0xFF9BE9A8),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun ModularPackCard(
    title: String,
    subtitle: String,
    cliCmd: String,
    installed: Boolean,
    cached: Boolean,
    busy: Boolean,
    gradient: List<Color>,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onAction: () -> Unit
) {
    ZXCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (installed) ZXColors.Green.copy(alpha = 0.6f) else ZXColors.CardBorder,
        contentPadding = PaddingValues(13.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Brush.linearGradient(gradient)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, title, tint = Color.White, modifier = Modifier.size(25.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                    Text(subtitle, color = ZXColors.TextSecondary, fontSize = 10.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        when {
                            installed -> "Installed & Ready"
                            cached -> "Cached on SDCard (0 MB download!)"
                            else -> "Download ~25–30 MB once → SDCard"
                        },
                        color = if (installed) ZXColors.Green else if (cached) ZXColors.Amber else ZXColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                "$ $cliCmd",
                color = Color(0xFF9BE9A8),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF04070B))
                    .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(7.dp))
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            )
            Button(
                onClick = onAction,
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (installed) ZXColors.Green.copy(alpha = 0.22f) else ZXColors.Primary,
                    contentColor = if (installed) ZXColors.Green else Color.White
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(if (installed) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        installed -> "Already Installed"
                        cached -> "Install Offline from SDCard"
                        else -> "Download & Install"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
