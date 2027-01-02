package com.zxlinux.app

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.VideoDownloaderManager
import com.zxlinux.app.core.ZXVideoAccessibilityService
import com.zxlinux.app.ui.theme.ZXColors
import com.zxlinux.app.ui.theme.ZXLinuxTheme

/**
 * Translucent bottom-sheet Activity launched when:
 *  - User taps the Floating Download icon over YouTube / Instagram / Chrome
 *  - User uses Android Share -> "ZX Video Downloader" from any video app
 *
 * Having window focus lets Android 10–15 safely read the clipboard URL on demand.
 */
class FloatingPickerActivity : ComponentActivity() {

    private var urlState = mutableStateOf("")
    private var autoReadDone = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = applicationContext as ZXLinuxApp
        val mgr = app.videoDownloaderManager
        handleShareIntent(intent, mgr)

        setContent {
            ZXLinuxTheme {
                val st by mgr.state.collectAsState()
                var urlInput by remember { urlState }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xA6000000))
                        .clickable { finish() },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                            .background(Color(0xFF0A0A0F))
                            .border(1.dp, ZXColors.Primary.copy(alpha = 0.45f), RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                            .clickable(enabled = false) {}
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Header
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.linearGradient(listOf(ZXColors.Red, ZXColors.Primary))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ZX Video Downloader", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                Text("Saves to /sdcard/Download/ZXVideos", color = ZXColors.TextSecondary, fontSize = 10.sp)
                            }
                            IconButton(onClick = {
                                val openMain = Intent(this@FloatingPickerActivity, MainActivity::class.java).apply {
                                    putExtra("open_sub_screen", "VIDEO_DOWNLOAD")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                }
                                startActivity(openMain)
                                finish()
                            }) {
                                Icon(Icons.Rounded.OpenInNew, "Open Full Screen", tint = ZXColors.PrimaryLight, modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.Rounded.Close, "Close", tint = ZXColors.TextSecondary, modifier = Modifier.size(20.dp))
                            }
                        }

                        // URL Row + Paste
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                placeholder = { Text("Paste YouTube / Instagram link...", fontSize = 12.sp, color = ZXColors.TextMuted) },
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
                                        val pasted = readClipboardUrl(mgr)
                                        if (pasted != null) {
                                            urlInput = pasted
                                            mgr.fetchFormats(pasted)
                                        } else {
                                            Toast.makeText(this@FloatingPickerActivity, "No URL in clipboard", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.ContentPaste, "Paste", tint = ZXColors.PrimaryLight, modifier = Modifier.size(20.dp))
                            }
                        }

                        // Fetch Formats Button
                        Button(
                            onClick = { mgr.fetchFormats(urlInput) },
                            enabled = urlInput.isNotBlank() && !st.fetchingFormats,
                            colors = ButtonDefaults.buttonColors(containerColor = ZXColors.Primary, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (st.fetchingFormats) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Checking Resolutions...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Rounded.Search, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Fetch Video Formats", fontWeight = FontWeight.Bold)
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

                        if (st.downloading) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                LinearProgressIndicator(
                                    progress = { st.progressPct.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                    color = ZXColors.Green,
                                    trackColor = ZXColors.SurfaceElevated
                                )
                                Text(st.statusText, color = ZXColors.Green, fontSize = 11.sp, maxLines = 2)
                            }
                        } else if (!st.error.isNullOrBlank()) {
                            Text(st.error!!, color = ZXColors.Red, fontSize = 11.sp)
                        } else {
                            Text(st.statusText, color = ZXColors.TextSecondary, fontSize = 10.sp, maxLines = 2)
                        }

                        // Format / Resolution Picker List
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            st.formats.forEach { opt ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ZXColors.Surface)
                                        .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (urlInput.isBlank()) {
                                                Toast.makeText(this@FloatingPickerActivity, "Paste a video URL first!", Toast.LENGTH_SHORT).show()
                                            } else {
                                                mgr.startDownload(urlInput, opt)
                                                Toast.makeText(this@FloatingPickerActivity, "Downloading ${opt.label} → sdcard/Download/ZXVideos", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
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
                                        "GET",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(ZXColors.Primary)
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        autoReadDone = false
        val mgr = (applicationContext as ZXLinuxApp).videoDownloaderManager
        handleShareIntent(intent, mgr)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !autoReadDone && urlState.value.isBlank()) {
            autoReadDone = true
            val mgr = (applicationContext as ZXLinuxApp).videoDownloaderManager
            val clipUrl = readClipboardUrl(mgr)
            val browserUrl = intent?.getStringExtra(EXTRA_DETECTED_URL)
                ?: ZXVideoAccessibilityService.lastDetectedUrl
            val chosen = clipUrl ?: browserUrl?.takeIf { mgr.isSupportedVideoUrl(it) }
            if (!chosen.isNullOrBlank()) {
                urlState.value = chosen
                mgr.fetchFormats(chosen)
            }
        }
    }

    private fun handleShareIntent(intent: Intent?, mgr: VideoDownloaderManager) {
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            val url = mgr.extractUrlFromText(shared)
            if (!url.isNullOrBlank()) {
                urlState.value = url
                autoReadDone = true
                mgr.fetchFormats(url)
                return
            }
        }
        val detected = intent?.getStringExtra(EXTRA_DETECTED_URL)
        if (!detected.isNullOrBlank() && mgr.isSupportedVideoUrl(detected) && urlState.value.isBlank()) {
            // Prefer clipboard first on focus if it holds a newer video link
            val clipHint = readClipboardUrl(mgr)
            val target = clipHint ?: detected
            urlState.value = target
            autoReadDone = true
            mgr.fetchFormats(target)
        }
    }

    private fun readClipboardUrl(mgr: VideoDownloaderManager): String? {
        return try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
            mgr.extractUrlFromText(text)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val EXTRA_DETECTED_URL = "extra_detected_url"
    }
}
