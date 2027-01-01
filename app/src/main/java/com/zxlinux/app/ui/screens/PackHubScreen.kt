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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.ZxPackManager
import com.zxlinux.app.core.ZxPackModule
import com.zxlinux.app.ui.components.AnimatedOrbitLoader
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.components.bounceClickable
import com.zxlinux.app.ui.theme.ZXColors

/**
 * Dedicated ZX Pack Hub & Hot-Update Screen (`SubScreen.PACK_HUB`).
 * Users install or hot-update `zx1.tar` here WITHOUT updating the APK!
 * Dynamically renders all feature modules shipped inside `/etc/zx1_manifest.json`.
 */
@Composable
fun PackHubScreen(
    zxPackManager: ZxPackManager,
    onBack: () -> Unit,
    onRunModuleCommand: (ZxPackModule) -> Unit
) {
    val status by zxPackManager.status.collectAsState()

    LaunchedEffect(Unit) {
        zxPackManager.refreshInstalledState()
    }

    Column(modifier = Modifier.fillMaxSize().background(ZXColors.Background)) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Icon(Icons.Rounded.Extension, null, tint = ZXColors.Primary, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("ZX Pack Hub", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(
                onClick = { zxPackManager.checkForPackUpdate() },
                enabled = !status.checkingUpdate && !status.isInstalling
            ) {
                Icon(
                    Icons.Rounded.Update,
                    "Check Update",
                    tint = if (status.updateAvailable) ZXColors.Green else ZXColors.PrimaryLight
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Hero Pack Card
            item {
                ZXCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = when {
                        status.updateAvailable -> ZXColors.GreenBorder
                        status.installed -> ZXColors.CardBorderGlow.copy(alpha = 0.6f)
                        else -> ZXColors.Primary
                    },
                    backgroundColor = if (status.installed) Color(0xFF0A1412) else Color(0xFF1A0B07)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (status.isInstalling || status.checkingUpdate) {
                            AnimatedOrbitLoader(size = 44.dp, primaryColor = ZXColors.Primary, secondaryColor = ZXColors.Red)
                        } else {
                            Box(
                                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(13.dp))
                                    .background((if (status.installed) ZXColors.Green else ZXColors.Primary).copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (status.installed) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload,
                                    null,
                                    tint = if (status.installed) ZXColors.Green else ZXColors.PrimaryLight,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    status.updateAvailable -> "Update Available!"
                                    status.installed -> "zx1.tar Installed"
                                    else -> "zx1.tar Mega Pack"
                                },
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (status.installedVersion.isNotBlank()) {
                                    "Installed: v${status.installedVersion} ${if (status.latestTag.isNotBlank()) "• Latest: ${status.latestTag}" else ""}"
                                } else "Unlocks Python, Real VS Code, Bots, CF & GitHub",
                                color = if (status.installed) ZXColors.Green else ZXColors.PrimaryLight,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = status.message.ifBlank {
                            "Hot-updateable archive: new features, Dark Mobile VS Code configs, scripts & tools update via zx1.tar with NO APK reinstall needed."
                        },
                        color = ZXColors.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )

                    if (status.isInstalling) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { status.progress.coerceIn(0.02f, 1f) },
                            color = ZXColors.Primary,
                            trackColor = ZXColors.SurfaceElevated,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${(status.progress * 100).toInt()}% • Background safe", color = ZXColors.TextMuted, fontSize = 10.sp)
                            Text(
                                "Cancel",
                                color = ZXColors.Red,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { zxPackManager.cancelDownload() }
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(12.dp))
                        val context = androidx.compose.ui.platform.LocalContext.current
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (status.installed && !status.updateAvailable) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ZXColors.GreenBg,
                                    border = BorderStroke(1.dp, ZXColors.GreenBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .bounceClickable {
                                            android.widget.Toast.makeText(
                                                context,
                                                "Already Installed (v${status.installedVersion.ifBlank { "6.1.0" }})! To uninstall, open File Manager → Packages.",
                                                android.widget.Toast.LENGTH_LONG
                                            ).show()
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, null, tint = ZXColors.Green, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            "Already Installed",
                                            color = ZXColors.Green,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else {
                                ZXPrimaryButton(
                                    text = if (status.updateAvailable) "Hot-Update zx1.tar" else "Install zx1.tar Now",
                                    height = 44.dp,
                                    onClick = {
                                        zxPackManager.startDownloadAndInstall(forceReinstall = status.updateAvailable)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ZXColors.SurfaceVariant,
                                border = BorderStroke(1.dp, ZXColors.CardBorder),
                                modifier = Modifier.height(44.dp).bounceClickable { zxPackManager.checkForPackUpdate() }
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Refresh, "Check Update", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                        if (status.installed && !status.updateAvailable) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Uninstall safely from File Manager → Packages • Tap refresh to check updates",
                                color = ZXColors.TextMuted,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            // Dynamic Modules loaded straight from /etc/zx1_manifest.json
            item {
                Text(
                    text = if (status.installed) "INSTALLED PACK MODULES (${status.modules.size})" else "UNLOCKED AFTER INSTALLING zx1.tar",
                    color = ZXColors.PrimaryLight,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(top = 6.dp, start = 2.dp)
                )
            }

            if (status.installed) {
                items(status.modules, key = { it.id }) { mod ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ZXColors.Surface,
                        border = BorderStroke(1.dp, ZXColors.CardBorder),
                        modifier = Modifier.fillMaxWidth().bounceClickable { onRunModuleCommand(mod) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                                    .background(ZXColors.Primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(mod.category.take(3).uppercase(), color = ZXColors.PrimaryLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mod.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(mod.description, color = ZXColors.TextSecondary, fontSize = 11.sp)
                                Text(mod.command, color = ZXColors.TextMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp, maxLines = 1)
                            }
                            Icon(Icons.Rounded.PlayArrow, "Run", tint = ZXColors.Primary, modifier = Modifier.size(26.dp))
                        }
                    }
                }
            } else {
                val preview = listOf(
                    "Real VS Code Dark Mobile" to "Full code-server ARM64 tuned for phone screens",
                    "Python 3.12 + Telegram Bots" to "Run Python scripts & 24/7 polling bots",
                    "Cloudflared Public Tunnel" to "Expose localhost ports to trycloudflare.com URLs",
                    "Git & GitHub CLI (gh)" to "Clone, commit, push & automate repositories",
                    "Termux-Compat Toolkit (85 DEBs)" to "curl, wget, jq, zip, unzip, nano, vim, ssh, htop, tmux, make",
                    "Android APK Builder" to "zx-apk-build + Gradle starter workflow"
                )
                items(preview) { (title, desc) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ZXColors.Surface,
                        border = BorderStroke(1.dp, ZXColors.CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(desc, color = ZXColors.TextSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
