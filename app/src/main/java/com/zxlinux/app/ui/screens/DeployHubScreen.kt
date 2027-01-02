package com.zxlinux.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.AppPreferences
import com.zxlinux.app.core.BotAndTunnelManager
import com.zxlinux.app.core.ZXLinuxService
import com.zxlinux.app.core.ZxPackManager
import com.zxlinux.app.ui.components.PulsingBeaconDot
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.theme.ZXColors

/**
 * Dedicated Deploy, Telegram Bots & Cloudflared Tunnel Screen (`SubScreen.DEPLOY_HUB`).
 * Strictly locked until `zx-linux.tar` is installed!
 */
@Composable
fun DeployHubScreen(
    prefs: AppPreferences,
    zxPackManager: ZxPackManager,
    botTunnelManager: BotAndTunnelManager,
    onBack: () -> Unit,
    onOpenPackHub: () -> Unit
) {
    val context = LocalContext.current
    val packStatus by zxPackManager.status.collectAsState()
    val serviceRunning by ZXLinuxService.isRunning.collectAsState()
    val uptimeLabel by ZXLinuxService.uptimeLabel.collectAsState()
    val activePorts by ZXLinuxService.activePorts.collectAsState()
    val botStatus by botTunnelManager.botStatus.collectAsState()
    val tunnelStatus by botTunnelManager.tunnelStatus.collectAsState()

    val botTokenPref by prefs.telegramBotToken.collectAsState()
    val botScriptPref by prefs.telegramBotScript.collectAsState()
    val botAutoRestart by prefs.telegramBotAutoRestart.collectAsState()

    var botTokenInput by remember(botTokenPref) { mutableStateOf(botTokenPref) }
    var botScriptInput by remember(botScriptPref) { mutableStateOf(botScriptPref) }
    var tunnelPortInput by remember { mutableStateOf(tunnelStatus.port.toString()) }

    Column(modifier = Modifier.fillMaxSize().background(ZXColors.Background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Icon(Icons.Rounded.Public, null, tint = ZXColors.Primary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Deploy, Bots & Tunnels", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }

        if (!packStatus.installed) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Lock, null, tint = ZXColors.Primary, modifier = Modifier.size(56.dp))
                    Text("Deploy Features Locked", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Python, Telegram Bot Polling, Cloudflared Tunnels & Server Deploy unlock right after installing zx-linux.tar once.",
                        color = ZXColors.TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center
                    )
                    ZXPrimaryButton("Install zx-linux.tar to Unlock", onOpenPackHub, Modifier.fillMaxWidth())
                }
            }
            return
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Background Service Card
            item {
                ZXCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (serviceRunning) ZXColors.GreenBorder else ZXColors.CardBorder
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Dns, null, tint = if (serviceRunning) ZXColors.Green else ZXColors.Primary, modifier = Modifier.size(24.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("24/7 Background Service", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    if (serviceRunning) PulsingBeaconDot(ZXColors.Green, size = 6.dp)
                                }
                                Text(
                                    text = if (serviceRunning) "Running • Uptime $uptimeLabel" else "Start to keep bots & tunnels live",
                                    color = if (serviceRunning) ZXColors.Green else ZXColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Switch(
                            checked = serviceRunning,
                            onCheckedChange = { ZXLinuxService.toggle(context) },
                            colors = SwitchDefaults.colors(checkedTrackColor = ZXColors.Green)
                        )
                    }
                    if (activePorts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        activePorts.forEach { p ->
                            Text("• :${p.port} — ${p.label}", color = ZXColors.Blue, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        }
                    }
                }
            }

            // Cloudflared Local Tunnel Card
            item {
                ZXCard(modifier = Modifier.fillMaxWidth(), borderColor = ZXColors.Primary.copy(alpha = 0.55f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Public, null, tint = ZXColors.Primary, modifier = Modifier.size(22.dp))
                        Text("Cloudflared Public Tunnel", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = tunnelPortInput,
                        onValueChange = { tunnelPortInput = it.filter { ch -> ch.isDigit() }.take(5) },
                        singleLine = true,
                        label = { Text("Local Port (e.g. 8080, 3000, 8443)", color = ZXColors.TextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZXColors.Primary,
                            unfocusedBorderColor = ZXColors.CardBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Status: ${tunnelStatus.statusText}", color = if (tunnelStatus.publicUrl.isNotBlank()) ZXColors.Green else ZXColors.Amber, fontSize = 11.sp)
                    if (tunnelStatus.publicUrl.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
                                .background(ZXColors.GreenBg).padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(tunnelStatus.publicUrl, color = ZXColors.Green, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.ContentCopy, "Copy", tint = ZXColors.Green,
                                modifier = Modifier.size(18.dp).clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Tunnel URL", tunnelStatus.publicUrl))
                                    Toast.makeText(context, "Copied URL", Toast.LENGTH_SHORT).show()
                                })
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    ZXPrimaryButton(
                        text = if (tunnelStatus.isRunning) "Stop Tunnel" else "Start Tunnel",
                        height = 42.dp,
                        onClick = {
                            if (tunnelStatus.isRunning) botTunnelManager.stopTunnel()
                            else botTunnelManager.startTunnel(tunnelPortInput.toIntOrNull() ?: 8080)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Telegram Bot Polling Runner Card
            item {
                ZXCard(modifier = Modifier.fillMaxWidth(), borderColor = Color(0xFF229ED9).copy(alpha = 0.55f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.SmartToy, null, tint = Color(0xFF229ED9), modifier = Modifier.size(22.dp))
                        Text("Telegram Bot Polling (Python)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = botTokenInput,
                        onValueChange = {
                            botTokenInput = it
                            prefs.setTelegramBotToken(it)
                            (context.applicationContext as? com.zxlinux.app.ZXLinuxApp)?.bootstrap?.syncEnvSecrets(it, prefs.githubToken.value)
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text("BOT_TOKEN (auto-saved)", color = ZXColors.TextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZXColors.Primary,
                            unfocusedBorderColor = ZXColors.CardBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = botScriptInput,
                        onValueChange = { botScriptInput = it },
                        singleLine = true,
                        label = { Text("Script Path", color = ZXColors.TextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZXColors.Primary,
                            unfocusedBorderColor = ZXColors.CardBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Auto-restart on crash", color = ZXColors.TextPrimary, fontSize = 12.sp)
                        Switch(
                            checked = botAutoRestart,
                            onCheckedChange = { prefs.setTelegramBotAutoRestart(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = ZXColors.Primary)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(9.dp))
                            .background(ZXColors.BackgroundDeep).border(1.dp, ZXColors.CardBorder, RoundedCornerShape(9.dp)).padding(8.dp)
                    ) {
                        LazyColumn {
                            items(botStatus.logs.ifEmpty { listOf("Status: ${botStatus.statusText}") }) { line ->
                                Text(line, color = Color(0xFFE4E4E7), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ZXPrimaryButton(
                            text = if (botStatus.isRunning) "Stop Bot" else "Start Polling",
                            height = 42.dp,
                            leadingIcon = {
                                Icon(if (botStatus.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                if (botStatus.isRunning) botTunnelManager.stopBotPolling()
                                else botTunnelManager.startBotPolling(botScriptInput, botTokenInput)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ZXColors.SurfaceVariant,
                            border = BorderStroke(1.dp, ZXColors.CardBorder),
                            modifier = Modifier.height(42.dp).clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Bot Logs", botStatus.logs.joinToString("\n")))
                                Toast.makeText(context, "Bot logs copied", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.ContentCopy, "Copy Logs", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
