package com.zxlinux.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.R
import com.zxlinux.app.core.CloudHubManager
import com.zxlinux.app.core.SavedBackend
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.bounceClickable
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@Composable
fun CosocScreen(
    cloudHub: CloudHubManager,
    onBack: () -> Unit,
    onOpenVideoPlayer: () -> Unit = {},
    onOpenBackendHost: () -> Unit = {},
    onOpenHosting: () -> Unit = {},
    onOpenStorage: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val backends by cloudHub.backends.collectAsState()
    val hostings by cloudHub.hostings.collectAsState()
    val storages by cloudHub.storages.collectAsState()
    val projects by cloudHub.cosocProjects.collectAsState()
    val bookmarks by cloudHub.videoBookmarks.collectAsState()
    val cfStatus by cloudHub.cfStatus.collectAsState()

    var nameInput by remember { mutableStateOf("My Cosoc Server") }
    var slugInput by remember { mutableStateOf("") }
    var backendUrlInput by remember { mutableStateOf(backends.firstOrNull { it.baseUrl.isNotBlank() }?.baseUrl.orEmpty()) }
    var hostingUrlInput by remember { mutableStateOf(hostings.firstOrNull { it.siteUrl.isNotBlank() }?.siteUrl.orEmpty()) }
    var storageUrlInput by remember { mutableStateOf(storages.firstOrNull { it.publicBaseUrl.isNotBlank() }?.publicBaseUrl.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("") }

    // Quick Render Token Connect Dialog directly on tap!
    var showRenderTokenDialog by remember { mutableStateOf(false) }
    var renderTokenInput by remember { mutableStateOf("") }
    val renderConnected = backends.any { it.provider == "render" && it.token.isNotBlank() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header (NO raw backend URL shown!)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(ZXColors.Surface)
            ) {
                Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Cosoc Hub", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text("All Connectors • $cfStatus", color = ZXColors.Green, fontSize = 10.sp)
            }
        }

        // ALL TOOL CARDS INSIDE COSOC (2×2 Real-Image Grid!)
        Text("CONNECTORS & MEDIA", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CosocToolCard(
                imageRes = R.drawable.card_video_player,
                icon = Icons.Rounded.PlayCircle,
                title = "Video Player",
                subtitle = "Direct MP4 • M3U8 • yt-dlp",
                badge = "${bookmarks.size} LINKS",
                accent = Color(0xFFEF4444),
                modifier = Modifier.weight(1f),
                onClick = onOpenVideoPlayer
            )
            CosocToolCard(
                imageRes = R.drawable.card_backend_host,
                icon = Icons.Rounded.Dns,
                title = "Render Host",
                subtitle = if (renderConnected) "Token linked • Manage" else "Tap to connect token",
                badge = if (renderConnected) "LINKED" else "TOKEN",
                accent = if (renderConnected) ZXColors.Green else ZXColors.Primary,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (renderConnected) onOpenBackendHost() else showRenderTokenDialog = true
                }
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CosocToolCard(
                imageRes = R.drawable.card_hosting,
                icon = Icons.Rounded.Public,
                title = "Host & DB",
                subtitle = "phpMyAdmin • InfinityFree • Web",
                badge = "${hostings.size} SITES",
                accent = Color(0xFF06B6D4),
                modifier = Modifier.weight(1f),
                onClick = onOpenHosting
            )
            CosocToolCard(
                imageRes = R.drawable.card_cloud_storage,
                icon = Icons.Rounded.CloudQueue,
                title = "Storage",
                subtitle = "B2 • Cloudinary • Supabase",
                badge = "${storages.size} VAULTS",
                accent = Color(0xFF9333EA),
                modifier = Modifier.weight(1f),
                onClick = onOpenStorage
            )
        }

        // Quick manage Render button if not connected yet
        if (!renderConnected) {
            TextButton(
                onClick = onOpenBackendHost,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
            ) {
                Text("Or open full Backend Host manager →", color = ZXColors.PrimaryLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        // ALL-IN-ONE UNIFIED SERVER BUILDER (Hides internal gateway hostname!)
        ZXCard(modifier = Modifier.fillMaxWidth(), borderColor = ZXColors.Primary.copy(alpha = 0.4f)) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("LINK ALL INTO ONE SERVER", color = ZXColors.PrimaryLight, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)

                OutlinedTextField(nameInput, { nameInput = it }, label = { Text("Project Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = darkFieldColors())
                OutlinedTextField(slugInput, { slugInput = it }, label = { Text("Custom Route Name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = darkFieldColors())

                OutlinedTextField(backendUrlInput, { backendUrlInput = it }, label = { Text("Backend / Render URL (/api/*)") }, placeholder = { Text("https://my-api.onrender.com") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = darkFieldColors())
                if (backends.any { it.baseUrl.isNotBlank() }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        backends.filter { it.baseUrl.isNotBlank() }.take(3).forEach { b ->
                            Text(b.name, color = ZXColors.Green, fontSize = 9.sp, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(ZXColors.Green.copy(alpha = 0.14f)).clickable { backendUrlInput = b.baseUrl }.padding(horizontal = 7.dp, vertical = 3.dp))
                        }
                    }
                }

                OutlinedTextField(hostingUrlInput, { hostingUrlInput = it }, label = { Text("Hosting URL (/*)") }, placeholder = { Text("https://mysite.infinityfreeapp.com") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = darkFieldColors())
                if (hostings.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        hostings.take(3).forEach { h ->
                            Text(h.name, color = Color(0xFF67E8F9), fontSize = 9.sp, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF06B6D4).copy(alpha = 0.16f)).clickable { hostingUrlInput = h.siteUrl }.padding(horizontal = 7.dp, vertical = 3.dp))
                        }
                    }
                }

                OutlinedTextField(storageUrlInput, { storageUrlInput = it }, label = { Text("Storage CDN URL (/media/*)") }, placeholder = { Text("https://res.cloudinary.com/demo") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = darkFieldColors())
                if (storages.any { it.publicBaseUrl.isNotBlank() }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        storages.filter { it.publicBaseUrl.isNotBlank() }.take(3).forEach { s ->
                            Text(s.name, color = Color(0xFFD8B4FE), fontSize = 9.sp, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF9333EA).copy(alpha = 0.2f)).clickable { storageUrlInput = s.publicBaseUrl }.padding(horizontal = 7.dp, vertical = 3.dp))
                        }
                    }
                }

                Button(
                    enabled = !busy && (backendUrlInput.isNotBlank() || hostingUrlInput.isNotBlank() || storageUrlInput.isNotBlank()),
                    onClick = {
                        busy = true
                        statusText = "Generating unified server link..."
                        scope.launch {
                            cloudHub.createCosocUnifiedServer(
                                name = nameInput,
                                slug = slugInput,
                                backendLabel = "Backend",
                                backendUrl = backendUrlInput,
                                hostingLabel = "Hosting",
                                hostingUrl = hostingUrlInput,
                                storageLabel = "Storage",
                                storageUrl = storageUrlInput
                            ).onSuccess { proj ->
                                statusText = "Unified Server LIVE!"
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Cosoc URL", proj.publicUrl))
                                Toast.makeText(context, "Generated & copied live URL!", Toast.LENGTH_LONG).show()
                            }.onFailure {
                                statusText = "Error: ${it.message}"
                            }
                            busy = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZXColors.Primary, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Generate Unified Public URL", fontWeight = FontWeight.Bold)
                }

                if (statusText.isNotBlank()) {
                    Text(statusText, color = if (statusText.startsWith("Error")) ZXColors.Red else ZXColors.Green, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }

        // Generated Projects List
        if (projects.isNotEmpty()) {
            Text("YOUR UNIFIED SERVERS (${projects.size})", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            projects.forEach { p ->
                ZXCard(modifier = Modifier.fillMaxWidth(), borderColor = ZXColors.Green.copy(alpha = 0.45f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(p.publicUrl, color = ZXColors.Green, fontSize = 9.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    cloudHub.pingUrl(p.configUrl)
                                        .onSuccess { Toast.makeText(context, "Online: $it", Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, "Ping err: ${it.message}", Toast.LENGTH_SHORT).show() }
                                }
                            }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.Refresh, "Ping", tint = ZXColors.Green, modifier = Modifier.size(15.dp)) }
                            IconButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Cosoc URL", p.publicUrl))
                                Toast.makeText(context, "Copied URL", Toast.LENGTH_SHORT).show()
                            }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.ContentCopy, "Copy", tint = Color.White, modifier = Modifier.size(15.dp)) }
                            IconButton(onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.configUrl))) }
                            }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.OpenInBrowser, "Open", tint = ZXColors.PrimaryLight, modifier = Modifier.size(15.dp)) }
                            IconButton(onClick = { cloudHub.removeCosocProject(p.slug) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Delete, "Delete", tint = ZXColors.Red, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    // Quick 1-Field Render Token Connector Dialog
    if (showRenderTokenDialog) {
        AlertDialog(
            onDismissRequest = { showRenderTokenDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Connect Render", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste your Render API Key (Account Settings → API Keys) to connect and manage all services & deploys.",
                        color = ZXColors.TextSecondary,
                        fontSize = 11.sp
                    )
                    OutlinedTextField(
                        value = renderTokenInput,
                        onValueChange = { renderTokenInput = it },
                        label = { Text("Render API Token (rnd_...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = darkFieldColors()
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = renderTokenInput.isNotBlank(), onClick = {
                    val tok = renderTokenInput.trim()
                    cloudHub.saveBackend(SavedBackend("render-${System.currentTimeMillis()}", "render", "Render Account", token = tok))
                    showRenderTokenDialog = false
                    renderTokenInput = ""
                    scope.launch {
                        cloudHub.fetchRenderServices(tok)
                            .onSuccess {
                                Toast.makeText(context, "Connected! ${it.size} Render service(s)", Toast.LENGTH_SHORT).show()
                                onOpenBackendHost()
                            }
                            .onFailure {
                                Toast.makeText(context, "Error: ${it.message}", Toast.LENGTH_LONG).show()
                                onOpenBackendHost()
                            }
                    }
                }) { Text("Connect", color = ZXColors.Green, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRenderTokenDialog = false }) { Text("Cancel", color = ZXColors.TextSecondary) }
            }
        )
    }
}

@Composable
private fun CosocToolCard(
    @DrawableRes imageRes: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .bounceClickable(onClick = onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(ZXColors.Surface)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9.5f)) {
            Image(painterResource(imageRes), title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA000000)))))
            Box(
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp).size(26.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
            }
            Text(
                badge,
                color = Color.White,
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(5.dp)).background(accent.copy(alpha = 0.9f)).padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = ZXColors.TextSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
