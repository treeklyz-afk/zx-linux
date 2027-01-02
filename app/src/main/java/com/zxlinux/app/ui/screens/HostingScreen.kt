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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.zxlinux.app.core.SavedHosting
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@Composable
fun HostingScreen(
    cloudHub: CloudHubManager,
    onBack: () -> Unit,
    onOpenCosoc: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hostings by cloudHub.hostings.collectAsState()
    val hostingSites by cloudHub.hostingSites.collectAsState()
    val cfStatus by cloudHub.cfStatus.collectAsState()

    var selectedProvider by remember { mutableStateOf("cloudflare") }
    var showAddDialog by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf("") }

    var nameInput by remember { mutableStateOf("") }
    var siteUrlInput by remember { mutableStateOf("") }
    var tokenInput by remember { mutableStateOf("") }
    var hostInput by remember { mutableStateOf("") }
    var userInput by remember { mutableStateOf("") }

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
                Text("Web Hosting", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("Cloudflare • InfinityFree • Google • Netlify • Vercel", color = ZXColors.TextSecondary, fontSize = 10.sp)
            }
            IconButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(ZXColors.Primary.copy(alpha = 0.2f))
            ) {
                Icon(Icons.Rounded.Add, "Add Host", tint = ZXColors.PrimaryLight)
            }
        }

        // Banner
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(2.35f).clip(RoundedCornerShape(15.dp)).border(1.dp, Color(0xFF06B6D4).copy(alpha = 0.45f), RoundedCornerShape(15.dp))
        ) {
            Image(painterResource(R.drawable.card_hosting), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))))
            Row(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Global Edge Hosting", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                    Text(cfStatus, color = Color(0xFF67E8F9), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = {
                        scope.launch {
                            cloudHub.checkCloudflareGateway()
                                .onSuccess { statusMsg = "Cloudflare: $it" }
                                .onFailure { statusMsg = "Error: ${it.message}" }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF06B6D4), contentColor = Color.Black),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Ping CF", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Provider Chips
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("cloudflare" to "CF", "infinityfree" to "InfinityFree", "google" to "Google", "netlify" to "Netlify", "vercel" to "Vercel").forEach { (id, label) ->
                FilterChip(
                    selected = selectedProvider == id,
                    onClick = { selectedProvider = id },
                    label = { Text(label, fontSize = 9.sp, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ZXColors.Primary.copy(alpha = 0.28f), selectedLabelColor = Color.White)
                )
            }
        }

        // Provider Info / Quick Setup Tip
        ZXCard(modifier = Modifier.fillMaxWidth(), borderColor = ZXColors.CardBorderGlow.copy(alpha = 0.35f)) {
            val (tipTitle, tipBody, consoleUrl) = when (selectedProvider) {
                "cloudflare" -> Triple(
                    "Cloudflare Workers & Pages (Connected)",
                    "Account treeklyz@gmail.com linked via plugin. Gateway: https://zx-cosoc-gateway.treeklyz.workers.dev",
                    "https://dash.cloudflare.com"
                )
                "infinityfree" -> Triple(
                    "InfinityFree (Free PHP + MySQL + FTP)",
                    "Save your ftpupload.net host, epiz_ username & domain URL below to link your site into Cosoc!",
                    "https://app.infinityfree.com"
                )
                "google" -> Triple(
                    "Google Hosting / Firebase Hosting / Cloud Run",
                    "Add your *.web.app, *.firebaseapp.com, or *.run.app URL to monitor and combine inside Cosoc.",
                    "https://console.firebase.google.com"
                )
                "netlify" -> Triple(
                    "Netlify Live Sites API",
                    "Save a Netlify Personal Access Token to fetch and inspect all your live sites directly.",
                    "https://app.netlify.com"
                )
                else -> Triple(
                    "Vercel Projects API",
                    "Save a Vercel token to sync your *.vercel.app projects directly inside ZX Linux.",
                    "https://vercel.com/dashboard"
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(tipTitle, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(tipBody, color = ZXColors.TextSecondary, fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(consoleUrl))) } }, contentPadding = PaddingValues(0.dp)) {
                        Text("Open Console →", color = ZXColors.PrimaryLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = onOpenCosoc, contentPadding = PaddingValues(0.dp)) {
                        Text("Link in Cosoc →", color = ZXColors.Green, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (statusMsg.isNotBlank()) {
            Text(statusMsg, color = if (statusMsg.startsWith("Error")) ZXColors.Red else ZXColors.Green, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }

        // Sync live sites for Netlify / Vercel
        val tokenHost = hostings.firstOrNull { it.provider == selectedProvider && it.token.isNotBlank() }
        if (selectedProvider in setOf("netlify", "vercel") && tokenHost != null) {
            Button(
                onClick = {
                    scope.launch {
                        val res = if (selectedProvider == "netlify") cloudHub.fetchNetlifySites(tokenHost.token) else cloudHub.fetchVercelProjects(tokenHost.token)
                        res.onSuccess { statusMsg = "Synced ${it.size} live site(s)!" }
                            .onFailure { statusMsg = "Error: ${it.message}" }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ZXColors.Primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Sync ${selectedProvider.uppercase()} Sites", fontWeight = FontWeight.Bold)
            }
        }

        if (hostingSites.isNotEmpty() && selectedProvider in setOf("netlify", "vercel")) {
            Text("SYNCED SITES", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            hostingSites.filter { it.provider == selectedProvider }.forEach { site ->
                ZXCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(site.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(site.url, color = ZXColors.Green, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(site.url))) } }) {
                            Icon(Icons.Rounded.OpenInBrowser, "Open", tint = ZXColors.PrimaryLight)
                        }
                    }
                }
            }
        }

        // Saved Hosting Sites
        val filtered = hostings.filter { it.provider == selectedProvider }
        Text("SAVED ${selectedProvider.uppercase()} SITES (${filtered.size})", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        filtered.forEach { h ->
            ZXCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(h.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(h.siteUrl, color = Color(0xFF67E8F9), fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (h.hostOrAccount.isNotBlank() || h.username.isNotBlank()) {
                            Text("${h.hostOrAccount} ${h.username}".trim(), color = ZXColors.TextMuted, fontSize = 9.sp)
                        }
                    }
                    IconButton(onClick = {
                        scope.launch {
                            cloudHub.pingUrl(h.siteUrl)
                                .onSuccess { Toast.makeText(context, "Ping: $it", Toast.LENGTH_SHORT).show() }
                                .onFailure { Toast.makeText(context, "Failed: ${it.message}", Toast.LENGTH_SHORT).show() }
                        }
                    }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.Refresh, "Ping", tint = ZXColors.Green, modifier = Modifier.size(16.dp)) }
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Site URL", h.siteUrl))
                        Toast.makeText(context, "Copied URL", Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.ContentCopy, "Copy", tint = ZXColors.TextSecondary, modifier = Modifier.size(15.dp)) }
                    if (h.id != "cf-default") {
                        IconButton(onClick = { cloudHub.removeHosting(h.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Delete, "Delete", tint = ZXColors.Red, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Add ${selectedProvider.uppercase()} Hosting", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(nameInput, { nameInput = it }, label = { Text("Site Label") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(siteUrlInput, { siteUrlInput = it }, label = { Text("Public Site URL") }, placeholder = { Text("https://mysite.infinityfreeapp.com") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(hostInput, { hostInput = it }, label = { Text("FTP Host / Account ID (optional)") }, placeholder = { Text("ftpupload.net") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(userInput, { userInput = it }, label = { Text("Username (optional)") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(tokenInput, { tokenInput = it }, label = { Text("API Token (Netlify/Vercel/CF)") }, singleLine = true, colors = darkFieldColors())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    cloudHub.saveHosting(
                        SavedHosting(
                            id = "${selectedProvider}-${System.currentTimeMillis()}",
                            provider = selectedProvider,
                            name = nameInput.ifBlank { "${selectedProvider.uppercase()} Site" },
                            siteUrl = siteUrlInput.trim(),
                            token = tokenInput.trim(),
                            hostOrAccount = hostInput.trim(),
                            username = userInput.trim()
                        )
                    )
                    showAddDialog = false
                    nameInput = ""; siteUrlInput = ""; tokenInput = ""; hostInput = ""; userInput = ""
                }) { Text("Save", color = ZXColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = ZXColors.TextSecondary) } }
        )
    }
}
