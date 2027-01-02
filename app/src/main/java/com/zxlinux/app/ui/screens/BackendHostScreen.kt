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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.zxlinux.app.core.GitHubConnector
import com.zxlinux.app.core.SavedBackend
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@Composable
fun BackendHostScreen(
    cloudHub: CloudHubManager,
    githubConnector: GitHubConnector,
    onBack: () -> Unit,
    onOpenCosoc: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backends by cloudHub.backends.collectAsState()
    val renderServices by cloudHub.renderServices.collectAsState()
    val ghRepos by githubConnector.repos.collectAsState()
    val ghLogin by githubConnector.prefs.githubLogin.collectAsState()

    var selectedProvider by remember { mutableStateOf("render") }
    var busy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showCreateRender by remember { mutableStateOf(false) }

    var nameInput by remember { mutableStateOf("") }
    var tokenInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }

    var svcName by remember { mutableStateOf("") }
    var svcRepo by remember { mutableStateOf("") }
    var svcBranch by remember { mutableStateOf("main") }
    var svcBuild by remember { mutableStateOf("npm install") }
    var svcStart by remember { mutableStateOf("npm start") }
    var svcRuntime by remember { mutableStateOf("node") }

    val activeRender = backends.firstOrNull { it.provider == "render" && it.token.isNotBlank() }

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
                Text("Backend Host", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("Render • GitHub • Railway • Fly.io • Custom API", color = ZXColors.TextSecondary, fontSize = 10.sp)
            }
            IconButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(ZXColors.Primary.copy(alpha = 0.2f))
            ) {
                Icon(Icons.Rounded.Add, "Add Backend", tint = ZXColors.PrimaryLight)
            }
        }

        // Hero Banner
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(2.35f).clip(RoundedCornerShape(15.dp)).border(1.dp, ZXColors.Green.copy(alpha = 0.4f), RoundedCornerShape(15.dp))
        ) {
            Image(painterResource(R.drawable.card_backend_host), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))))
            Row(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("${backends.size} Backend(s) Saved", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                    Text(if (ghLogin.isNotBlank()) "GitHub linked: @$ghLogin" else "Connect Render API token to deploy live", color = ZXColors.Green, fontSize = 10.sp)
                }
                Button(
                    onClick = onOpenCosoc,
                    colors = ButtonDefaults.buttonColors(containerColor = ZXColors.Primary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Link in Cosoc", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Provider Filter Chips
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("render" to "Render", "railway" to "Railway", "fly" to "Fly.io", "custom" to "Custom").forEach { (id, label) ->
                FilterChip(
                    selected = selectedProvider == id,
                    onClick = { selectedProvider = id },
                    label = { Text(label, fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ZXColors.Primary.copy(alpha = 0.28f), selectedLabelColor = Color.White)
                )
            }
        }

        // Quick Action Row for Render
        if (selectedProvider == "render") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (activeRender == null) {
                            showAddDialog = true
                        } else {
                            busy = true
                            statusText = "Fetching Render services..."
                            scope.launch {
                                cloudHub.fetchRenderServices(activeRender.token)
                                    .onSuccess { list -> statusText = "Loaded ${list.size} Render service(s)" }
                                    .onFailure { statusText = "Error: ${it.message}" }
                                busy = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZXColors.Green, contentColor = Color.Black),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (activeRender == null) "Add Render Token" else "Sync Services", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                if (activeRender != null) {
                    OutlinedButton(
                        onClick = { showCreateRender = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.RocketLaunch, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Service", color = Color.White, fontSize = 11.sp)
                    }
                }
            }
        }

        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(color = ZXColors.Primary, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(statusText, color = ZXColors.TextSecondary, fontSize = 11.sp)
            }
        } else if (statusText.isNotBlank()) {
            Text(statusText, color = if (statusText.startsWith("Error")) ZXColors.Red else ZXColors.Green, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }

        // Live Render Services
        if (selectedProvider == "render" && renderServices.isNotEmpty() && activeRender != null) {
            Text("LIVE RENDER SERVICES (${renderServices.size})", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            renderServices.forEach { svc ->
                ZXCard(modifier = Modifier.fillMaxWidth(), borderColor = if (svc.status == "live") ZXColors.Green.copy(alpha = 0.45f) else ZXColors.CardBorder) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(svc.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text("${svc.type} • ${svc.branch} • ${svc.status.uppercase()}", color = if (svc.status == "live") ZXColors.Green else ZXColors.Amber, fontSize = 10.sp)
                            }
                            if (svc.url.isNotBlank()) {
                                IconButton(onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(svc.url))) }
                                }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.OpenInBrowser, "Open", tint = ZXColors.PrimaryLight, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                        if (svc.url.isNotBlank()) {
                            Text(svc.url, color = ZXColors.TextSecondary, fontSize = 9.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            ActionSmallBtn("Deploy", Icons.Rounded.CloudUpload, ZXColors.Primary) {
                                scope.launch {
                                    cloudHub.renderAction(activeRender.token, svc.id, "deploy")
                                        .onSuccess { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, "Err: ${it.message}", Toast.LENGTH_LONG).show() }
                                }
                            }
                            ActionSmallBtn("Restart", Icons.Rounded.Refresh, ZXColors.Blue) {
                                scope.launch {
                                    cloudHub.renderAction(activeRender.token, svc.id, "restart")
                                        .onSuccess { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, "Err: ${it.message}", Toast.LENGTH_LONG).show() }
                                }
                            }
                            ActionSmallBtn(
                                if (svc.status == "suspended") "Resume" else "Suspend",
                                if (svc.status == "suspended") Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                ZXColors.Amber
                            ) {
                                val act = if (svc.status == "suspended") "resume" else "suspend"
                                scope.launch {
                                    cloudHub.renderAction(activeRender.token, svc.id, act)
                                        .onSuccess {
                                            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                                            cloudHub.fetchRenderServices(activeRender.token)
                                        }
                                        .onFailure { Toast.makeText(context, "Err: ${it.message}", Toast.LENGTH_LONG).show() }
                                }
                            }
                            if (svc.url.isNotBlank()) {
                                ActionSmallBtn("Save", Icons.Rounded.Add, ZXColors.Green) {
                                    cloudHub.saveBackend(
                                        SavedBackend(
                                            id = "render-svc-${svc.id}",
                                            provider = "render",
                                            name = svc.name,
                                            token = activeRender.token,
                                            baseUrl = svc.url
                                        )
                                    )
                                    Toast.makeText(context, "Saved for Cosoc linking!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            }
        }

        // Saved Backends List
        val filtered = backends.filter { it.provider == selectedProvider || selectedProvider == "custom" }
        Text("SAVED BACKEND SERVERS (${filtered.size})", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        if (filtered.isEmpty()) {
            ZXCard(modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                    Icon(Icons.Rounded.Hub, null, tint = ZXColors.TextMuted, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(6.dp))
                    Text("No ${selectedProvider.uppercase()} backend added yet.", color = ZXColors.TextSecondary, fontSize = 11.sp)
                    TextButton(onClick = { showAddDialog = true }) {
                        Text("+ Add Token or Backend URL", color = ZXColors.PrimaryLight, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            filtered.forEach { b ->
                ZXCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(b.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(b.provider.uppercase() + if (b.token.isNotBlank()) " • Token Saved" else "", color = ZXColors.Green, fontSize = 9.sp)
                            if (b.baseUrl.isNotBlank()) {
                                Text(b.baseUrl, color = ZXColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (b.baseUrl.startsWith("http")) {
                            IconButton(onClick = {
                                scope.launch {
                                    cloudHub.pingUrl(b.baseUrl)
                                        .onSuccess { Toast.makeText(context, "Ping: $it", Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, "Ping failed: ${it.message}", Toast.LENGTH_SHORT).show() }
                                }
                            }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Refresh, "Ping", tint = ZXColors.Green, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Backend URL", b.baseUrl))
                                Toast.makeText(context, "Copied URL", Toast.LENGTH_SHORT).show()
                            }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.ContentCopy, "Copy", tint = ZXColors.TextSecondary, modifier = Modifier.size(15.dp))
                            }
                        }
                        IconButton(onClick = { cloudHub.removeBackend(b.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Delete, "Delete", tint = ZXColors.Red, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    // Add Backend / Token Dialog
    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Add ${selectedProvider.uppercase()} Backend", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        colors = darkFieldColors()
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Server Base URL (optional for Render token)") },
                        placeholder = { Text("https://my-api.onrender.com") },
                        singleLine = true,
                        colors = darkFieldColors()
                    )
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("API Token / Key (rnd_...)") },
                        singleLine = true,
                        colors = darkFieldColors()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val item = SavedBackend(
                        id = "${selectedProvider}-${System.currentTimeMillis()}",
                        provider = selectedProvider,
                        name = nameInput.ifBlank { "${selectedProvider.uppercase()} Backend" },
                        token = tokenInput.trim(),
                        baseUrl = urlInput.trim()
                    )
                    cloudHub.saveBackend(item)
                    showAddDialog = false
                    if (selectedProvider == "render" && item.token.isNotBlank()) {
                        busy = true
                        statusText = "Connecting to Render..."
                        scope.launch {
                            cloudHub.fetchRenderServices(item.token)
                                .onSuccess { statusText = "Connected! ${it.size} service(s) loaded." }
                                .onFailure { statusText = "Error: ${it.message}" }
                            busy = false
                        }
                    }
                    nameInput = ""; tokenInput = ""; urlInput = ""
                }) { Text("Save", color = ZXColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = ZXColors.TextSecondary) } }
        )
    }

    // Create New Render Service from GitHub Repo Dialog
    if (showCreateRender && activeRender != null) {
        AlertDialog(
            onDismissRequest = { showCreateRender = false },
            containerColor = ZXColors.Surface,
            title = { Text("Create Render Web Service", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(svcName, { svcName = it }, label = { Text("Service Name") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(svcRepo, { svcRepo = it }, label = { Text("GitHub Repo URL") }, placeholder = { Text("https://github.com/user/repo") }, singleLine = true, colors = darkFieldColors())
                    if (ghRepos.isNotEmpty()) {
                        Text("Quick pick from GitHub:", color = ZXColors.TextMuted, fontSize = 10.sp)
                        ghRepos.take(4).forEach { r ->
                            Text(
                                "• ${r.fullName}",
                                color = ZXColors.PrimaryLight,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable {
                                    svcRepo = r.cloneUrl.removeSuffix(".git")
                                    if (svcName.isBlank()) svcName = r.name
                                }.padding(vertical = 2.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("node", "python", "go", "docker").forEach { rt ->
                            FilterChip(selected = svcRuntime == rt, onClick = {
                                svcRuntime = rt
                                if (rt == "python") { svcBuild = "pip install -r requirements.txt"; svcStart = "python app.py" }
                                if (rt == "node") { svcBuild = "npm install"; svcStart = "npm start" }
                            }, label = { Text(rt, fontSize = 9.sp) })
                        }
                    }
                    OutlinedTextField(svcBranch, { svcBranch = it }, label = { Text("Branch") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(svcBuild, { svcBuild = it }, label = { Text("Build Command") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(svcStart, { svcStart = it }, label = { Text("Start Command") }, singleLine = true, colors = darkFieldColors())
                }
            },
            confirmButton = {
                TextButton(enabled = svcName.isNotBlank() && svcRepo.isNotBlank(), onClick = {
                    showCreateRender = false
                    busy = true
                    statusText = "Creating Render service..."
                    scope.launch {
                        cloudHub.createRenderWebService(activeRender.token, svcName, svcRepo, svcBranch, svcBuild, svcStart, svcRuntime)
                            .onSuccess {
                                statusText = "Created ${it.name}! ${it.url}"
                                cloudHub.fetchRenderServices(activeRender.token)
                            }
                            .onFailure { statusText = "Error: ${it.message}" }
                        busy = false
                    }
                }) { Text("Create Live", color = ZXColors.Green, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showCreateRender = false }) { Text("Cancel", color = ZXColors.TextSecondary) } }
        )
    }
}

@Composable
private fun ActionSmallBtn(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(13.dp))
        Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ZXColors.Primary,
    unfocusedBorderColor = ZXColors.CardBorder,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = ZXColors.PrimaryLight,
    unfocusedLabelColor = ZXColors.TextMuted
)
