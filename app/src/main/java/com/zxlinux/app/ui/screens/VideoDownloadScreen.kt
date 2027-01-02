package com.zxlinux.app.ui.screens

import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.zxlinux.app.core.FloatingVideoService
import com.zxlinux.app.core.VideoDownloaderManager
import com.zxlinux.app.core.ZXVideoAccessibilityService
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.theme.ZXColors
import java.io.File

private fun isAccessibilityServiceEnabled(context: Context): Boolean {
    return try {
        val expected = ComponentName(context, ZXVideoAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    } catch (_: Exception) {
        false
    }
}

private fun openOverlaySettings(context: Context) {
    try {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Open Settings → Display over other apps", Toast.LENGTH_LONG).show()
    }
}

private fun openAccessibilitySettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        Toast.makeText(context, "Open Settings → Accessibility → ZX Linux", Toast.LENGTH_LONG).show()
    }
}

private fun openMediaFile(context: Context, path: String, isAudio: Boolean) {
    try {
        val file = File(path)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, if (isAudio) "audio/*" else "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Saved at: $path", Toast.LENGTH_LONG).show()
    }
}

@Composable
fun VideoDownloadScreen(
    videoDownloaderManager: VideoDownloaderManager,
    onBack: () -> Unit,
    onOpenPackHub: () -> Unit
) {
    val context = LocalContext.current
    val st by videoDownloaderManager.state.collectAsState()

    var urlInput by remember(st.activeUrl) { mutableStateOf(st.activeUrl) }
    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasAccessibility by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }

    fun refreshPerms() {
        hasOverlay = Settings.canDrawOverlays(context)
        hasAccessibility = isAccessibilityServiceEnabled(context)
        videoDownloaderManager.refreshReadiness()
        videoDownloaderManager.refreshDownloadedList()
    }

    LaunchedEffect(Unit) {
        refreshPerms()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0A0F))
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = ZXColors.TextPrimary, modifier = Modifier.size(18.dp))
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(ZXColors.Red, ZXColors.Primary))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Video Downloader", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1)
                Text("Floating Overlay • YT / IG / Reels", color = ZXColors.TextSecondary, fontSize = 10.sp, maxLines = 1)
            }
            IconButton(onClick = { refreshPerms() }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = ZXColors.PrimaryLight, modifier = Modifier.size(20.dp))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Floating Download Service Master Toggle Card
            ZXCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (st.floatingEnabled && hasOverlay) ZXColors.Green.copy(alpha = 0.7f) else ZXColors.Primary.copy(alpha = 0.6f),
                backgroundColor = if (st.floatingEnabled && hasOverlay) Color(0xFF071A14) else Color(0xFF170B08),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (st.floatingEnabled) Brush.linearGradient(listOf(ZXColors.Green, Color(0xFF059669)))
                                    else Brush.linearGradient(listOf(ZXColors.Red, ZXColors.Primary))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Layers, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Floating Download Icon", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                            Text(
                                if (st.floatingEnabled) "Active — tap icon over YouTube or Instagram"
                                else "Turn ON to show floating button on screen",
                                color = ZXColors.TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = st.floatingEnabled,
                            onCheckedChange = { wantOn ->
                                if (wantOn) {
                                    hasOverlay = Settings.canDrawOverlays(context)
                                    if (!hasOverlay) {
                                        Toast.makeText(context, "Allow 'Display over other apps' first!", Toast.LENGTH_LONG).show()
                                        openOverlaySettings(context)
                                    } else {
                                        videoDownloaderManager.setFloatingEnabled(true)
                                        FloatingVideoService.start(context)
                                        Toast.makeText(context, "Floating download icon started!", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    videoDownloaderManager.setFloatingEnabled(false)
                                    FloatingVideoService.stop(context)
                                    Toast.makeText(context, "Floating download icon stopped", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ZXColors.Green
                            )
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Only show on YouTube / IG / Browsers", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text("Requires optional Accessibility toggle below", color = ZXColors.TextMuted, fontSize = 9.sp)
                        }
                        Switch(
                            checked = st.autoDetectOnly,
                            onCheckedChange = { only ->
                                videoDownloaderManager.setAutoDetectOnly(only)
                                if (st.floatingEnabled) {
                                    FloatingVideoService.setVisible(context, !only)
                                }
                            }
                        )
                    }

                    // Permission Helper Buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { openOverlaySettings(context) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(9.dp),
                            contentPadding = PaddingValues(vertical = 7.dp, horizontal = 6.dp)
                        ) {
                            Icon(
                                if (hasOverlay) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                                null,
                                tint = if (hasOverlay) ZXColors.Green else ZXColors.Amber,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (hasOverlay) "Overlay OK" else "Allow Overlay", color = Color.White, fontSize = 10.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { openAccessibilitySettings(context) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(9.dp),
                            contentPadding = PaddingValues(vertical = 7.dp, horizontal = 6.dp)
                        ) {
                            Icon(
                                if (hasAccessibility) Icons.Rounded.CheckCircle else Icons.Rounded.AccessibilityNew,
                                null,
                                tint = if (hasAccessibility) ZXColors.Green else Color(0xFF38BDF8),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (hasAccessibility) "Auto-Detect ON" else "Auto-Detect", color = Color.White, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }

            if (!st.ytdlpReady) {
                ZXCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = ZXColors.Amber.copy(alpha = 0.65f),
                    backgroundColor = Color(0xFF191206),
                    onClick = onOpenPackHub,
                    contentPadding = PaddingValues(11.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Warning, null, tint = ZXColors.Amber, modifier = Modifier.size(18.dp))
                        Text("Install/Update zx1.tar via Pack Hub to enable yt-dlp + ffmpeg downloading.", color = Color(0xFFFDE68A), fontSize = 11.sp, modifier = Modifier.weight(1f))
                    }
                }
            }

            // Direct Link Download Box
            Text("DOWNLOAD BY LINK (OR USE SHARE → ZX LINUX)", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("https://youtube.com/... or instagram.com/...", fontSize = 11.sp, color = ZXColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(11.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZXColors.Primary,
                        unfocusedBorderColor = ZXColors.CardBorder,
                        focusedContainerColor = ZXColors.Surface,
                        unfocusedContainerColor = ZXColors.Surface,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(ZXColors.SurfaceVariant)
                        .clickable {
                            try {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                val found = videoDownloaderManager.extractUrlFromText(text)
                                if (found != null) {
                                    urlInput = found
                                    videoDownloaderManager.fetchFormats(found)
                                } else {
                                    Toast.makeText(context, "No video URL in clipboard", Toast.LENGTH_SHORT).show()
                                }
                            } catch (_: Exception) {
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.ContentPaste, "Paste", tint = ZXColors.PrimaryLight, modifier = Modifier.size(20.dp))
                }
            }

            Button(
                onClick = { videoDownloaderManager.fetchFormats(urlInput) },
                enabled = urlInput.isNotBlank() && !st.fetchingFormats,
                colors = ButtonDefaults.buttonColors(containerColor = ZXColors.Primary, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (st.fetchingFormats) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Fetching Resolutions...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Rounded.Search, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Fetch Formats & Resolutions", fontWeight = FontWeight.Bold)
                }
            }

            // Progress / Status Card
            if (st.downloading || !st.error.isNullOrBlank() || st.lastSavedPath.isNotBlank()) {
                ZXCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = when {
                        st.downloading -> ZXColors.Green.copy(alpha = 0.7f)
                        !st.error.isNullOrBlank() -> ZXColors.Red.copy(alpha = 0.7f)
                        else -> ZXColors.Green.copy(alpha = 0.5f)
                    },
                    contentPadding = PaddingValues(11.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (st.downloading) {
                            LinearProgressIndicator(
                                progress = { st.progressPct.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                color = ZXColors.Green,
                                trackColor = ZXColors.SurfaceElevated
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                st.error ?: st.statusText,
                                color = if (!st.error.isNullOrBlank()) ZXColors.Red else Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (st.downloading) {
                                IconButton(onClick = { videoDownloaderManager.cancelDownload() }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Cancel, "Cancel", tint = ZXColors.Red, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (st.videoTitle.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ZXColors.Surface)
                        .padding(10.dp)
                ) {
                    Icon(Icons.Rounded.VideoLibrary, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(st.videoTitle, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val meta = listOfNotNull(st.videoSite.takeIf { it.isNotBlank() }, st.videoDuration.takeIf { it.isNotBlank() }).joinToString(" • ")
                        if (meta.isNotBlank()) Text(meta, color = ZXColors.TextSecondary, fontSize = 10.sp)
                    }
                }
            }

            // Format & Resolution Options
            Text("SELECT FORMAT & RESOLUTION → /sdcard/Download/ZXVideos", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            st.formats.forEach { opt ->
                ZXCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (urlInput.isBlank()) {
                            Toast.makeText(context, "Paste a YouTube/Instagram link first!", Toast.LENGTH_SHORT).show()
                        } else {
                            videoDownloaderManager.startDownload(urlInput, opt)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            if (opt.isAudioOnly) Icons.Rounded.AudioFile else Icons.Rounded.HighQuality,
                            null,
                            tint = if (opt.isAudioOnly) Color(0xFF38BDF8) else ZXColors.Primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(opt.label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                listOfNotNull(opt.subLabel, opt.sizeText.takeIf { it.isNotBlank() }).joinToString(" • "),
                                color = ZXColors.TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            "DOWNLOAD",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(ZXColors.Primary)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Downloaded Videos History
            Spacer(Modifier.height(4.dp))
            Text("DOWNLOADED VIDEOS (/sdcard/Download)", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            if (st.downloadedFiles.isEmpty()) {
                ZXCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FolderOpen, null, tint = ZXColors.TextMuted, modifier = Modifier.size(20.dp))
                        Text("No downloaded videos yet. Turn ON the floating icon or paste a link above!", color = ZXColors.TextSecondary, fontSize = 11.sp)
                    }
                }
            } else {
                st.downloadedFiles.forEach { item ->
                    ZXCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                if (item.isAudio) Icons.Rounded.AudioFile else Icons.Rounded.PlayArrow,
                                null,
                                tint = if (item.isAudio) Color(0xFF38BDF8) else ZXColors.Green,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(VideoDownloaderManager.formatBytes(item.sizeBytes), color = ZXColors.TextMuted, fontSize = 10.sp)
                            }
                            IconButton(onClick = { openMediaFile(context, item.path, item.isAudio) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.PlayArrow, "Play", tint = ZXColors.Green, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = {
                                try {
                                    File(item.path).delete()
                                    videoDownloaderManager.refreshDownloadedList()
                                    Toast.makeText(context, "Deleted ${item.name}", Toast.LENGTH_SHORT).show()
                                } catch (_: Exception) {
                                }
                            }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Delete, "Delete", tint = ZXColors.Red, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
