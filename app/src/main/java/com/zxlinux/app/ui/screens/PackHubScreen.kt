package com.zxlinux.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.R
import com.zxlinux.app.core.ZxPackManager
import com.zxlinux.app.core.ZxPackModule
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.theme.ZXColors

@Composable
fun PackHubScreen(
    zxPackManager: ZxPackManager,
    onBack: () -> Unit,
    onRunModuleCommand: (ZxPackModule) -> Unit
) {
    val context = LocalContext.current
    val status by zxPackManager.status.collectAsState()

    val linuxInstalled = zxPackManager.isPackInstalled("linux")
    val mediaInstalled = zxPackManager.isPackInstalled("media")
    val linuxCached = zxPackManager.isPackCachedOnSd("linux")
    val mediaCached = zxPackManager.isPackCachedOnSd("media")
    val hasAllFiles = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else true

    LaunchedEffect(Unit) {
        zxPackManager.refreshInstalledState()
        zxPackManager.checkForPackUpdate()
    }

    Column(modifier = Modifier.fillMaxSize().background(ZXColors.Background)) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF0A0A0F)).padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = ZXColors.TextPrimary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("ZX Pack Hub", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Text("zx-linux.tar & zx-media.tar", color = ZXColors.TextSecondary, fontSize = 10.sp)
            }
            IconButton(onClick = {
                zxPackManager.refreshInstalledState()
                zxPackManager.checkForPackUpdate()
            }) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = ZXColors.PrimaryLight)
            }
        }

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Storage Permission Banner (no EPERM ever — falls back automatically!)
            ZXCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (hasAllFiles) ZXColors.Green.copy(alpha = 0.55f) else ZXColors.Amber.copy(alpha = 0.55f),
                backgroundColor = if (hasAllFiles) Color(0xFF071A14) else Color(0xFF1A1407),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.SdStorage, null, tint = if (hasAllFiles) ZXColors.Green else ZXColors.Amber, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (hasAllFiles) "SDCard Persistent Cache ON" else "App Storage Cache Active",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                if (hasAllFiles) "Packs cache at /sdcard/ZXLinux/packs/ (survives reinstall)."
                                else "Downloads work with zero EPERM error. Grant All Files Access to keep packs after uninstall.",
                                color = ZXColors.TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                    if (!hasAllFiles && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(
                                        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
                                    )
                                } catch (_: Exception) {
                                    try {
                                        context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                                    } catch (_: Exception) {}
                                }
                            },
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Grant All Files Access (Optional)", color = ZXColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (status.isInstalling) {
                ZXCard(modifier = Modifier.fillMaxWidth(), borderColor = ZXColors.Primary.copy(alpha = 0.7f), contentPadding = PaddingValues(12.dp)) {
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
                ZXCard(modifier = Modifier.fillMaxWidth(), borderColor = ZXColors.Red.copy(alpha = 0.65f), contentPadding = PaddingValues(12.dp)) {
                    Text(status.error!!, color = ZXColors.Red, fontSize = 11.sp)
                }
            }

            // 1. zx-linux.tar (Complete Termux + Deploy + Linux CLI)
            PackImageCard(
                imageRes = R.drawable.card_linux_core,
                title = "ZX Linux Core (zx-linux.tar)",
                subtitle = "Termux ARM64 • python • git • ssh • cloudflared • gh • jq • nano • zx-fix",
                cliCmd = "zx-pack install linux",
                installed = linuxInstalled,
                cached = linuxCached,
                busy = status.isInstalling,
                onAction = {
                    if (linuxInstalled) {
                        Toast.makeText(context, "zx-linux.tar already installed!", Toast.LENGTH_SHORT).show()
                    } else {
                        zxPackManager.installModularPack("linux")
                    }
                }
            )

            // 2. zx-media.tar (All Latest Media Tools)
            PackImageCard(
                imageRes = R.drawable.card_media,
                title = "ZX Media Tools (zx-media.tar)",
                subtitle = "Latest yt-dlp • ffmpeg • ffprobe • aria2 • python",
                cliCmd = "zx-pack install media",
                installed = mediaInstalled,
                cached = mediaCached,
                busy = status.isInstalling,
                onAction = {
                    if (mediaInstalled) {
                        Toast.makeText(context, "zx-media.tar already installed!", Toast.LENGTH_SHORT).show()
                    } else {
                        zxPackManager.installModularPack("media")
                    }
                }
            )

            ZXCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("TERMINAL COMMANDS", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "zx-pack install linux\nzx-pack install media\nzx-fix\npkg install nodejs-lts clang golang",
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
private fun PackImageCard(
    imageRes: Int,
    title: String,
    subtitle: String,
    cliCmd: String,
    installed: Boolean,
    cached: Boolean,
    busy: Boolean,
    onAction: () -> Unit
) {
    ZXCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (installed) ZXColors.Green.copy(alpha = 0.6f) else ZXColors.CardBorder,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(
                    painter = painterResource(id = imageRes),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 88.dp, height = 52.dp).clip(RoundedCornerShape(10.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    Text(subtitle, color = ZXColors.TextSecondary, fontSize = 10.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        when {
                            installed -> "Installed & Ready"
                            cached -> "Cached locally (0 MB download!)"
                            else -> "One-time download"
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
                Text(if (installed) "Already Installed" else if (cached) "Install Offline" else "Download & Install", fontWeight = FontWeight.Bold)
            }
        }
    }
}
