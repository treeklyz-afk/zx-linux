package com.zxlinux.app.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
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
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.viewinterop.AndroidView
import com.zxlinux.app.R
import com.zxlinux.app.core.CloudHubManager
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.core.ZxPackManager
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VideoPlayerScreen(
    cloudHub: CloudHubManager,
    engine: UbuntuEngine,
    zxPackManager: ZxPackManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bookmarks by cloudHub.videoBookmarks.collectAsState()

    var urlInput by remember { mutableStateOf("") }
    var activeUrl by remember { mutableStateOf("") }
    var useWebMode by remember { mutableStateOf(false) }
    var isLooping by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var isBuffering by remember { mutableStateOf(false) }
    var isResolving by remember { mutableStateOf(false) }
    var metaText by remember { mutableStateOf("") }
    var playerError by remember { mutableStateOf("") }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    fun launchStream(raw: String, preferWeb: Boolean? = null) {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            Toast.makeText(context, "Paste a direct video link first", Toast.LENGTH_SHORT).show()
            return
        }
        playerError = ""
        metaText = ""

        val looksSocial = listOf("youtube.com/watch", "youtu.be/", "instagram.com/", "tiktok.com/", "x.com/", "twitter.com/")
            .any { trimmed.contains(it, ignoreCase = true) }

        if (looksSocial && zxPackManager.isPackInstalled("media")) {
            isResolving = true
            scope.launch {
                val res = engine.runCommandOnce("yt-dlp -f 'best[ext=mp4]/best' -g \"${trimmed.replace("\"", "")}\" | head -n 1")
                isResolving = false
                val direct = res.trim().lines().firstOrNull { it.startsWith("http") }
                if (direct != null) {
                    activeUrl = direct
                    useWebMode = preferWeb ?: false
                    isBuffering = true
                    metaText = "Resolved direct stream via yt-dlp!"
                } else {
                    useWebMode = true
                    activeUrl = trimmed
                    metaText = "Opening in Web Player fallback"
                }
            }
        } else {
            activeUrl = trimmed
            useWebMode = preferWeb ?: (trimmed.contains(".m3u8", true) || looksSocial)
            isBuffering = !useWebMode
            scope.launch {
                cloudHub.inspectDirectVideo(trimmed).onSuccess { o ->
                    if (o.optBoolean("ok")) {
                        val ct = o.optString("contentType")
                        val len = o.optString("contentLength").toLongOrNull()
                        val mb = if (len != null && len > 0) " • %.1f MB".format(len / (1024.0 * 1024.0)) else ""
                        metaText = "${o.optInt("status")} OK • $ct$mb"
                    }
                }
            }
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
                onClick = { activeUrl = ""; onBack() },
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(ZXColors.Surface)
            ) {
                Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Any Video Player", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("Direct MP4, MKV, WebM, M3U8/HLS & yt-dlp", color = ZXColors.TextSecondary, fontSize = 10.sp)
            }
        }

        // Player Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
                .border(1.dp, ZXColors.Primary.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (activeUrl.isBlank()) {
                Image(
                    painter = painterResource(id = R.drawable.card_video_player),
                    contentDescription = "Player",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color(0x44000000), Color(0xBB000000)))
                    )
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = ZXColors.Primary, modifier = Modifier.size(44.dp))
                    Text("Paste any video URL below to stream", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            } else if (useWebMode) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            webChromeClient = WebChromeClient()
                            if (activeUrl.contains(".m3u8", true) || activeUrl.contains(".mp4", true) || activeUrl.contains(".webm", true)) {
                                val html = """
                                    <!doctype html><html><body style="margin:0;background:#000;display:flex;align-items:center;justify-content:center;height:100vh;">
                                    <video src="$activeUrl" controls autoplay playsinline ${if (isLooping) "loop" else ""} style="width:100%;height:100%;background:#000;"></video>
                                    </body></html>
                                """.trimIndent()
                                loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                            } else {
                                loadUrl(activeUrl)
                            }
                        }
                    },
                    update = { wv ->
                        if (activeUrl.contains(".m3u8", true) || activeUrl.contains(".mp4", true) || activeUrl.contains(".webm", true)) {
                            val html = """
                                <!doctype html><html><body style="margin:0;background:#000;display:flex;align-items:center;justify-content:center;height:100vh;">
                                <video src="$activeUrl" controls autoplay playsinline ${if (isLooping) "loop" else ""} style="width:100%;height:100%;background:#000;"></video>
                                </body></html>
                            """.trimIndent()
                            if (wv.tag != activeUrl + isLooping) {
                                wv.tag = activeUrl + isLooping
                                wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                            }
                        } else if (wv.url != activeUrl) {
                            wv.loadUrl(activeUrl)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val mc = MediaController(ctx)
                            mc.setAnchorView(this)
                            setMediaController(mc)
                            setOnPreparedListener { mp ->
                                mediaPlayerRef = mp
                                isBuffering = false
                                mp.isLooping = isLooping
                                runCatching {
                                    mp.playbackParams = mp.playbackParams.setSpeed(playbackSpeed)
                                }
                                start()
                            }
                            setOnErrorListener { _, what, extra ->
                                isBuffering = false
                                playerError = "Native error ($what/$extra) — switched to Web mode"
                                useWebMode = true
                                true
                            }
                            tag = activeUrl
                            setVideoURI(Uri.parse(activeUrl))
                        }
                    },
                    update = { vv ->
                        if (vv.tag != activeUrl) {
                            vv.tag = activeUrl
                            isBuffering = true
                            vv.setVideoURI(Uri.parse(activeUrl))
                        }
                        mediaPlayerRef?.let { mp ->
                            runCatching {
                                mp.isLooping = isLooping
                                mp.playbackParams = mp.playbackParams.setSpeed(playbackSpeed)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isBuffering || isResolving) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.background(Color(0x99000000), RoundedCornerShape(10.dp)).padding(12.dp)) {
                    CircularProgressIndicator(color = ZXColors.Primary, modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(if (isResolving) "Resolving via yt-dlp..." else "Buffering...", color = Color.White, fontSize = 10.sp)
                }
            }
        }

        if (metaText.isNotBlank()) {
            Text(metaText, color = ZXColors.Green, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
        if (playerError.isNotBlank()) {
            Text(playerError, color = ZXColors.Amber, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }

        // URL Input & Quick Paste
        OutlinedTextField(
            value = urlInput,
            onValueChange = { urlInput = it },
            label = { Text("Direct Video URL (MP4 / MKV / M3U8 / Link)", fontSize = 11.sp) },
            placeholder = { Text("https://example.com/video.mp4", fontSize = 11.sp) },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val pasted = cm?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                    if (pasted.isNotBlank()) urlInput = pasted
                }) {
                    Icon(Icons.Rounded.ContentPaste, "Paste", tint = ZXColors.PrimaryLight, modifier = Modifier.size(18.dp))
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ZXColors.Primary,
                unfocusedBorderColor = ZXColors.CardBorder,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { launchStream(urlInput) },
                colors = ButtonDefaults.buttonColors(containerColor = ZXColors.Primary, contentColor = Color.White),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Play Now", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { activeUrl = ""; isBuffering = false; playerError = "" },
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Stop, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Stop", color = Color.White)
            }
            IconButton(
                onClick = {
                    val u = urlInput.ifBlank { activeUrl }
                    if (u.isNotBlank()) {
                        cloudHub.addVideoBookmark(u.substringAfterLast('/').substringBefore('?').ifBlank { "Saved Video" }, u)
                        Toast.makeText(context, "Saved to bookmarks", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(ZXColors.Surface)
            ) {
                Icon(Icons.Rounded.BookmarkAdd, "Save", tint = ZXColors.Amber)
            }
        }

        // Player Controls Chips
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = useWebMode,
                onClick = { if (activeUrl.isNotBlank()) useWebMode = !useWebMode },
                label = { Text(if (useWebMode) "Web/HLS" else "Native", fontSize = 10.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ZXColors.Primary.copy(alpha = 0.25f), selectedLabelColor = Color.White)
            )
            FilterChip(
                selected = isLooping,
                onClick = { isLooping = !isLooping },
                leadingIcon = { Icon(Icons.Rounded.Repeat, null, modifier = Modifier.size(14.dp)) },
                label = { Text("Loop", fontSize = 10.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ZXColors.Green.copy(alpha = 0.25f), selectedLabelColor = Color.White)
            )
            FilterChip(
                selected = playbackSpeed != 1.0f,
                onClick = {
                    playbackSpeed = when (playbackSpeed) {
                        1.0f -> 1.25f
                        1.25f -> 1.5f
                        1.5f -> 2.0f
                        else -> 1.0f
                    }
                },
                leadingIcon = { Icon(Icons.Rounded.Speed, null, modifier = Modifier.size(14.dp)) },
                label = { Text("${playbackSpeed}x", fontSize = 10.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ZXColors.Blue.copy(alpha = 0.25f), selectedLabelColor = Color.White)
            )
            if (activeUrl.startsWith("http")) {
                FilterChip(
                    selected = false,
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(activeUrl))) }
                    },
                    leadingIcon = { Icon(Icons.Rounded.OpenInBrowser, null, modifier = Modifier.size(14.dp)) },
                    label = { Text("Ext", fontSize = 10.sp) }
                )
            }
        }

        // Bookmarks / History
        Text("SAVED & TEST STREAMS", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
        bookmarks.forEach { bm ->
            ZXCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                onClick = {
                    urlInput = bm.url
                    launchStream(bm.url)
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = ZXColors.Primary, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(bm.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(bm.url, color = ZXColors.TextMuted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = FontFamily.Monospace)
                    }
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Video URL", bm.url))
                        Toast.makeText(context, "Copied URL", Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.ContentCopy, "Copy", tint = ZXColors.TextSecondary, modifier = Modifier.size(15.dp))
                    }
                    IconButton(onClick = { cloudHub.removeVideoBookmark(bm.url) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Delete, "Delete", tint = ZXColors.Red, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}
