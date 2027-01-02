package com.zxlinux.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.zxlinux.app.core.SavedStorage
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@Composable
fun CloudStorageScreen(
    cloudHub: CloudHubManager,
    onBack: () -> Unit,
    onOpenCosoc: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storages by cloudHub.storages.collectAsState()
    val remoteItems by cloudHub.storageItems.collectAsState()

    var selectedProvider by remember { mutableStateOf("b2") }
    var showAddDialog by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf("") }
    var activeUploadTarget by remember { mutableStateOf<SavedStorage?>(null) }

    var nameInput by remember { mutableStateOf("") }
    var endpointInput by remember { mutableStateOf("") }
    var keyInput by remember { mutableStateOf("") }
    var secretInput by remember { mutableStateOf("") }
    var bucketInput by remember { mutableStateOf("") }
    var publicBaseInput by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = activeUploadTarget ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        statusMsg = "Uploading to ${target.provider.uppercase()}..."
        scope.launch {
            runCatching {
                val (fname, bytes) = cloudHub.readUriBytes(uri)
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                when (target.provider) {
                    "cloudinary" -> cloudHub.uploadToCloudinaryBytes(target, fname, bytes, mime).getOrThrow()
                    "supabase" -> cloudHub.uploadToSupabaseBytes(target, fname, bytes, mime).getOrThrow()
                    else -> error("Direct upload works for Cloudinary & Supabase; B2/R2 test buckets via Sync.")
                }
            }.onSuccess { url ->
                statusMsg = "Uploaded! $url"
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Uploaded URL", url))
                Toast.makeText(context, "Uploaded & URL copied!", Toast.LENGTH_SHORT).show()
            }.onFailure {
                statusMsg = "Error: ${it.message}"
            }
            busy = false
        }
    }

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
                Text("Cloud Storage", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("Backblaze B2 • Cloudinary • Supabase • R2/S3", color = ZXColors.TextSecondary, fontSize = 10.sp)
            }
            IconButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(ZXColors.Primary.copy(alpha = 0.2f))
            ) {
                Icon(Icons.Rounded.Add, "Add Storage", tint = ZXColors.PrimaryLight)
            }
        }

        // Banner
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(2.35f).clip(RoundedCornerShape(15.dp)).border(1.dp, Color(0xFFA855F7).copy(alpha = 0.45f), RoundedCornerShape(15.dp))
        ) {
            Image(painterResource(R.drawable.card_cloud_storage), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))))
            Row(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("${storages.size} Vault(s) Linked", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Free tiers supported & Cosoc ready", color = Color(0xFFD8B4FE), fontSize = 10.sp)
                }
                Button(
                    onClick = onOpenCosoc,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9333EA)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Link in Cosoc", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Provider Selector
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("b2" to "B2", "cloudinary" to "Cloudinary", "supabase" to "Supabase", "r2" to "R2 / S3").forEach { (id, label) ->
                FilterChip(
                    selected = selectedProvider == id,
                    onClick = { selectedProvider = id },
                    label = { Text(label, fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF9333EA).copy(alpha = 0.35f), selectedLabelColor = Color.White)
                )
            }
        }

        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(color = ZXColors.Primary, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(statusMsg, color = ZXColors.TextSecondary, fontSize = 11.sp)
            }
        } else if (statusMsg.isNotBlank()) {
            Text(statusMsg, color = if (statusMsg.startsWith("Error")) ZXColors.Red else ZXColors.Green, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }

        val filtered = storages.filter { it.provider == selectedProvider }
        Text("SAVED ${selectedProvider.uppercase()} ACCOUNTS (${filtered.size})", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        if (filtered.isEmpty()) {
            ZXCard(modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                    Text("No ${selectedProvider.uppercase()} storage connected yet.", color = ZXColors.TextSecondary, fontSize = 11.sp)
                    TextButton(onClick = { showAddDialog = true }) {
                        Text("+ Connect ${selectedProvider.uppercase()}", color = ZXColors.PrimaryLight, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            filtered.forEach { s ->
                ZXCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    s.publicBaseUrl.ifBlank { s.endpointOrCloud },
                                    color = Color(0xFFD8B4FE),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { cloudHub.removeStorage(s.id) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Delete, "Delete", tint = ZXColors.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (s.provider == "b2" || s.provider == "supabase") {
                                Button(
                                    onClick = {
                                        busy = true
                                        statusMsg = "Listing ${s.provider.uppercase()} buckets..."
                                        scope.launch {
                                            val res = if (s.provider == "b2") cloudHub.testBackblazeB2(s) else cloudHub.fetchSupabaseBuckets(s)
                                            res.onSuccess { statusMsg = "Found ${it.size} bucket(s)!" }
                                                .onFailure { statusMsg = "Error: ${it.message}" }
                                            busy = false
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ZXColors.Green, contentColor = Color.Black),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Sync Buckets", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (s.provider == "cloudinary" || s.provider == "supabase") {
                                Button(
                                    onClick = {
                                        activeUploadTarget = s
                                        filePicker.launch(arrayOf("*/*"))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ZXColors.Primary),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Rounded.CloudUpload, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Upload File", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (remoteItems.isNotEmpty()) {
            Text("BUCKETS & UPLOADED URLS", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            remoteItems.forEach { item ->
                ZXCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.name} (${item.sizeText})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(item.url, color = ZXColors.Green, fontSize = 9.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Storage URL", item.url))
                            Toast.makeText(context, "Copied URL", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.ContentCopy, "Copy", tint = ZXColors.TextSecondary, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    if (showAddDialog) {
        val (epLabel, keyLabel, secretLabel) = when (selectedProvider) {
            "b2" -> Triple("Public Download URL (optional)", "Key ID (keyID)", "Application Key")
            "cloudinary" -> Triple("Cloud Name (e.g. demo)", "API Key (optional for unsigned)", "API Secret or unsigned:<preset>")
            "supabase" -> Triple("Project URL (https://xxx.supabase.co)", "Anon/Service Key", "Service/Anon Key")
            else -> Triple("R2/S3 Endpoint URL", "Access Key ID", "Secret Access Key")
        }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Add ${selectedProvider.uppercase()} Storage", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(nameInput, { nameInput = it }, label = { Text("Display Name") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(endpointInput, { endpointInput = it }, label = { Text(epLabel) }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(keyInput, { keyInput = it }, label = { Text(keyLabel) }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(secretInput, { secretInput = it }, label = { Text(secretLabel) }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(bucketInput, { bucketInput = it }, label = { Text("Bucket Name (Supabase/B2/R2)") }, singleLine = true, colors = darkFieldColors())
                    OutlinedTextField(publicBaseInput, { publicBaseInput = it }, label = { Text("Public CDN Base URL (for Cosoc)") }, placeholder = { Text("https://res.cloudinary.com/demo") }, singleLine = true, colors = darkFieldColors())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val autoPublic = publicBaseInput.trim().ifBlank {
                        when (selectedProvider) {
                            "cloudinary" -> "https://res.cloudinary.com/${endpointInput.trim()}"
                            "supabase" -> "${endpointInput.trim().trimEnd('/')}/storage/v1/object/public/${bucketInput.trim()}"
                            else -> endpointInput.trim()
                        }
                    }
                    cloudHub.saveStorage(
                        SavedStorage(
                            id = "${selectedProvider}-${System.currentTimeMillis()}",
                            provider = selectedProvider,
                            name = nameInput.ifBlank { "${selectedProvider.uppercase()} Storage" },
                            endpointOrCloud = endpointInput.trim(),
                            keyIdOrApiKey = keyInput.trim(),
                            secretOrPreset = secretInput.trim(),
                            bucketName = bucketInput.trim(),
                            publicBaseUrl = autoPublic
                        )
                    )
                    showAddDialog = false
                    nameInput = ""; endpointInput = ""; keyInput = ""; secretInput = ""; bucketInput = ""; publicBaseInput = ""
                }) { Text("Save", color = ZXColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = ZXColors.TextSecondary) } }
        )
    }
}
