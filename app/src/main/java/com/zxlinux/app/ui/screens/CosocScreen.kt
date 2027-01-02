package com.zxlinux.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@Composable
fun CosocScreen(
    cloudHub: CloudHubManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val backends by cloudHub.backends.collectAsState()
    val hostings by cloudHub.hostings.collectAsState()
    val storages by cloudHub.storages.collectAsState()
    val projects by cloudHub.cosocProjects.collectAsState()
    val cfGateway by cloudHub.cfGatewayUrl.collectAsState()
    val cfStatus by cloudHub.cfStatus.collectAsState()

    var nameInput by remember { mutableStateOf("My Cosoc Server") }
    var slugInput by remember { mutableStateOf("") }
    var backendUrlInput by remember { mutableStateOf(backends.firstOrNull { it.baseUrl.isNotBlank() }?.baseUrl.orEmpty()) }
    var hostingUrlInput by remember { mutableStateOf(hostings.firstOrNull { it.id != "cf-default" }?.siteUrl.orEmpty()) }
    var storageUrlInput by remember { mutableStateOf(storages.firstOrNull { it.publicBaseUrl.isNotBlank() }?.publicBaseUrl.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(ZXColors.Surface)
            ) {
                Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Cosoc Unified Server", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("Link Backend + Hosting + Storage → 1 Cloudflare URL", color = ZXColors.TextSecondary, fontSize = 10.sp)
            }
        }

        // Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2.2f)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, ZXColors.Primary.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
        ) {
            Image(painterResource(R.drawable.card_cosoc), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))))
            Column(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                Text("CLOUDFLARE EDGE NEXUS", color = ZXColors.PrimaryLight, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Text(cfGateway, color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(cfStatus, color = ZXColors.Green, fontSize = 9.sp)
            }
        }

        // Builder Form
        ZXCard(modifier = Modifier.fillMaxWidth(), borderColor = ZXColors.Primary.copy(alpha = 0.35f)) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("BUILD UNIFIED SERVER", color = ZXColors.PrimaryLight, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)

                OutlinedTextField(nameInput, { nameInput = it }, label = { Text("Project Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = darkFieldColors())
                OutlinedTextField(slugInput, { slugInput = it }, label = { Text("Custom Slug (optional, e.g. my-hub)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = darkFieldColors())

                // Backend picker + input
                OutlinedTextField(
                    backendUrlInput,
                    { backendUrlInput = it },
                    label = { Text("Backend Host URL (/api/*)") },
                    placeholder = { Text("https://my-api.onrender.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = darkFieldColors()
                )
                if (backends.any { it.baseUrl.isNotBlank() }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        backends.filter { it.baseUrl.isNotBlank() }.take(3).forEach { b ->
                            Text(
                                b.name,
                                color = ZXColors.Green,
                                fontSize = 9.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ZXColors.Green.copy(alpha = 0.14f))
                                    .clickable { backendUrlInput = b.baseUrl }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Hosting picker + input
                OutlinedTextField(
                    hostingUrlInput,
                    { hostingUrlInput = it },
                    label = { Text("Web Hosting URL (/*)") },
                    placeholder = { Text("https://mysite.infinityfreeapp.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = darkFieldColors()
                )
                if (hostings.any { it.id != "cf-default" }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        hostings.filter { it.id != "cf-default" }.take(3).forEach { h ->
                            Text(
                                h.name,
                                color = Color(0xFF67E8F9),
                                fontSize = 9.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF06B6D4).copy(alpha = 0.16f))
                                    .clickable { hostingUrlInput = h.siteUrl }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Storage picker + input
                OutlinedTextField(
                    storageUrlInput,
                    { storageUrlInput = it },
                    label = { Text("Cloud Storage URL (/media/*)") },
                    placeholder = { Text("https://res.cloudinary.com/demo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = darkFieldColors()
                )
                if (storages.any { it.publicBaseUrl.isNotBlank() }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        storages.filter { it.publicBaseUrl.isNotBlank() }.take(3).forEach { s ->
                            Text(
                                s.name,
                                color = Color(0xFFD8B4FE),
                                fontSize = 9.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF9333EA).copy(alpha = 0.2f))
                                    .clickable { storageUrlInput = s.publicBaseUrl }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Button(
                    enabled = !busy && (backendUrlInput.isNotBlank() || hostingUrlInput.isNotBlank() || storageUrlInput.isNotBlank()),
                    onClick = {
                        busy = true
                        statusText = "Registering live Cloudflare Cosoc URL..."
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
                                statusText = "LIVE: ${proj.publicUrl}"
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
                    if (busy) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Generate Unified Cloudflare URL", fontWeight = FontWeight.Bold)
                }

                if (statusText.isNotBlank()) {
                    Text(
                        statusText,
                        color = if (statusText.startsWith("Error")) ZXColors.Red else ZXColors.Green,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // Live Generated Cosoc Projects
        Text("LIVE COSOC SERVERS (${projects.size})", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
        if (projects.isEmpty()) {
            ZXCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Connect a Backend, Hosting, or Storage URL above to generate your single unified Cloudflare Edge URL (with /api/*, /media/*, /*, and /.cosoc routes).",
                    color = ZXColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        } else {
            projects.forEach { p ->
                ZXCard(modifier = Modifier.fillMaxWidth(), borderColor = ZXColors.Green.copy(alpha = 0.45f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                Text(p.publicUrl, color = ZXColors.Green, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    cloudHub.pingUrl(p.configUrl)
                                        .onSuccess { Toast.makeText(context, "Gateway: $it", Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, "Ping err: ${it.message}", Toast.LENGTH_SHORT).show() }
                                }
                            }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.Refresh, "Ping", tint = ZXColors.Green, modifier = Modifier.size(16.dp)) }
                            IconButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Cosoc URL", p.publicUrl))
                                Toast.makeText(context, "Copied unified URL", Toast.LENGTH_SHORT).show()
                            }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.ContentCopy, "Copy", tint = Color.White, modifier = Modifier.size(15.dp)) }
                            IconButton(onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.configUrl))) }
                            }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.OpenInBrowser, "Open", tint = ZXColors.PrimaryLight, modifier = Modifier.size(16.dp)) }
                            IconButton(onClick = { cloudHub.removeCosocProject(p.slug) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Delete, "Delete", tint = ZXColors.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                        if (p.backendUrl.isNotBlank()) {
                            Text("/api/* → ${p.backendUrl}", color = ZXColors.TextSecondary, fontSize = 9.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (p.storageUrl.isNotBlank()) {
                            Text("/media/* → ${p.storageUrl}", color = ZXColors.TextSecondary, fontSize = 9.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (p.hostingUrl.isNotBlank()) {
                            Text("/* → ${p.hostingUrl}", color = ZXColors.TextSecondary, fontSize = 9.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}
