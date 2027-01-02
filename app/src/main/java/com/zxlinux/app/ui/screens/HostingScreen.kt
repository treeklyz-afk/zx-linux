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
import androidx.compose.material.icons.rounded.Storage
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

    var selectedProvider by remember { mutableStateOf("infinityfree") }
    var showAddDialog by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf("") }

    var nameInput by remember { mutableStateOf("") }
    var siteUrlInput by remember { mutableStateOf("") }
    var hostInput by remember { mutableStateOf("") }
    var userInput by remember { mutableStateOf("") }
    var tokenInput by remember { mutableStateOf("") }
    var pmaUrlInput by remember { mutableStateOf("") }
    var dbHostInput by remember { mutableStateOf("") }
    var dbNameInput by remember { mutableStateOf("") }
    var dbUserInput by remember { mutableStateOf("") }
    var dbPassInput by remember { mutableStateOf("") }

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
                Text("Host & phpMyAdmin", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("InfinityFree • cPanel • Google • Netlify • Vercel", color = ZXColors.TextSecondary, fontSize = 10.sp)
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
                    Text("${hostings.size} Hosting Account(s)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Save Site + phpMyAdmin + MySQL details", color = Color(0xFF67E8F9), fontSize = 10.sp)
                }
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF06B6D4), contentColor = Color.Black),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("+ Add Host", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Provider Chips
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("infinityfree" to "InfinityFree", "cpanel" to "cPanel", "google" to "Google", "netlify" to "Netlify", "vercel" to "Vercel").forEach { (id, label) ->
                FilterChip(
                    selected = selectedProvider == id,
                    onClick = { selectedProvider = id },
                    label = { Text(label, fontSize = 9.sp, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF06B6D4).copy(alpha = 0.28f), selectedLabelColor = Color.White)
                )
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

        val filtered = hostings.filter { it.provider == selectedProvider }
        Text("SAVED ${selectedProvider.uppercase()} HOSTS (${filtered.size})", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        if (filtered.isEmpty()) {
            ZXCard(modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                    Icon(Icons.Rounded.Storage, null, tint = ZXColors.TextMuted, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(4.dp))
                    Text("Add your ${selectedProvider.uppercase()} site & phpMyAdmin / DB details.", color = ZXColors.TextSecondary, fontSize = 11.sp)
                    TextButton(onClick = { showAddDialog = true }) {
                        Text("+ Add Hosting Details", color = Color(0xFF67E8F9), fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            filtered.forEach { h ->
                ZXCard(modifier = Modifier.fillMaxWidth(), borderColor = Color(0xFF06B6D4).copy(alpha = 0.35f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(h.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(h.siteUrl, color = Color(0xFF67E8F9), fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    cloudHub.pingUrl(h.siteUrl)
                                        .onSuccess { Toast.makeText(context, "Ping: $it", Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, "Failed: ${it.message}", Toast.LENGTH_SHORT).show() }
                                }
                            }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.Refresh, "Ping", tint = ZXColors.Green, modifier = Modifier.size(16.dp)) }
                            IconButton(onClick = { cloudHub.removeHosting(h.id) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Delete, "Delete", tint = ZXColors.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                        if (h.dbHost.isNotBlank() || h.dbName.isNotBlank() || h.dbUser.isNotBlank()) {
                            Text(
                                "MySQL: ${h.dbHost} • DB: ${h.dbName} • User: ${h.dbUser}",
                                color = ZXColors.TextSecondary,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (h.phpMyAdminUrl.startsWith("http")) {
                                Button(
                                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(h.phpMyAdminUrl))) } },
                                    colors = ButtonDefaults.buttonColors(containerColor = ZXColors.Primary),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Rounded.OpenInBrowser, null, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open phpMyAdmin", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (h.dbHost.isNotBlank() || h.dbName.isNotBlank()) {
                                Button(
                                    onClick = {
                                        val creds = "DB_HOST=${h.dbHost}\nDB_NAME=${h.dbName}\nDB_USER=${h.dbUser}\nDB_PASS=${h.dbPass}\nPHPMYADMIN=${h.phpMyAdminUrl}"
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("DB Credentials", creds))
                                        Toast.makeText(context, "Copied DB credentials (.env)", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ZXColors.SurfaceElevated),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy .env", fontSize = 9.sp)
                                }
                            }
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
            title = { Text("Add ${selectedProvider.uppercase()} + phpMyAdmin", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(nameInput, { nameInput = it }, label = { Text("Label (e.g. My Site)") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(siteUrlInput, { siteUrlInput = it }, label = { Text("Public Site URL") }, placeholder = { Text("https://mysite.infinityfreeapp.com") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(pmaUrlInput, { pmaUrlInput = it }, label = { Text("phpMyAdmin URL") }, placeholder = { Text("https://cpanel.infinityfree.com/pma") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(dbHostInput, { dbHostInput = it }, label = { Text("MySQL Hostname") }, placeholder = { Text("sql123.infinityfree.com") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(dbNameInput, { dbNameInput = it }, label = { Text("Database Name") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(dbUserInput, { dbUserInput = it }, label = { Text("DB Username") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(dbPassInput, { dbPassInput = it }, label = { Text("DB Password") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(hostInput, { hostInput = it }, label = { Text("FTP Host (optional)") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(userInput, { userInput = it }, label = { Text("FTP Username (optional)") }, singleLine = true, colors = darkFieldColors())
                    if (selectedProvider in setOf("netlify", "vercel")) {
                        OutlinedTextField(tokenInput, { tokenInput = it }, label = { Text("API Token") }, singleLine = true, colors = darkFieldColors())
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    cloudHub.saveHosting(
                        SavedHosting(
                            id = "${selectedProvider}-${System.currentTimeMillis()}",
                            provider = selectedProvider,
                            name = nameInput.ifBlank { "${selectedProvider.uppercase()} Host" },
                            siteUrl = siteUrlInput.trim(),
                            token = tokenInput.trim(),
                            hostOrAccount = hostInput.trim(),
                            username = userInput.trim(),
                            phpMyAdminUrl = pmaUrlInput.trim(),
                            dbHost = dbHostInput.trim(),
                            dbName = dbNameInput.trim(),
                            dbUser = dbUserInput.trim(),
                            dbPass = dbPassInput.trim()
                        )
                    )
                    showAddDialog = false
                    nameInput = ""; siteUrlInput = ""; pmaUrlInput = ""; dbHostInput = ""; dbNameInput = ""; dbUserInput = ""; dbPassInput = ""; hostInput = ""; userInput = ""; tokenInput = ""
                }) { Text("Save", color = ZXColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = ZXColors.TextSecondary) } }
        )
    }
}
