package com.zxlinux.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.core.ZXLinuxService
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Dedicated ZX Studio — 3D Cartoon Video Studio screen (`SubScreen.ZX_STUDIO`).
 * Auto-boots the real Python localhost backend on `http://127.0.0.1:8550`
 * (Blender CLI + HyperFrames + FFmpeg + Whisper + Workflow automation)
 * and falls back smoothly to the bundled offline Studio UI asset immediately.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ZXStudioScreen(
    engine: UbuntuEngine,
    onBack: () -> Unit,
    onOpenPackHub: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val port = 8550
    val localUrl = "http://127.0.0.1:$port"
    val offlineAssetUrl = "file:///android_asset/studio/index.html"

    var targetUrl by remember { mutableStateOf(offlineAssetUrl) }
    var serverLive by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var fileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        fileChooserCallback?.onReceiveValue(if (uris.isNotEmpty()) uris.toTypedArray() else null)
        fileChooserCallback = null
    }

    suspend fun isPortOpen(p: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            Socket().use { it.connect(InetSocketAddress("127.0.0.1", p), 250) }
            true
        } catch (_: Exception) {
            false
        }
    }

    LaunchedEffect(Unit) {
        if (engine.canExecuteProot()) {
            engine.bootstrap.ensureRuntimeHelpers()
            ZXLinuxService.start(context)
            // Start Python localhost studio backend silently
            withContext(Dispatchers.IO) {
                if (!isPortOpen(port)) {
                    try {
                        engine.runCommandOnce(
                            "mkdir -p /home/zx/Studio/projects && " +
                                "pkill -f 'zx-studio.*$port' >/dev/null 2>&1 || true; " +
                                "nohup zx-studio $port >/tmp/zx-studio.log 2>&1 &"
                        )
                    } catch (_: Exception) {
                    }
                }
            }
            // Wait up to 4s for backend; switch seamlessly from offline preview to live backend!
            for (i in 0 until 8) {
                if (isPortOpen(port)) {
                    serverLive = true
                    targetUrl = localUrl
                    webViewRef?.loadUrl(localUrl)
                    break
                }
                delay(500L)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07060D))
    ) {
        if (!fullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF100D1E))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF8B5CF6).copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MovieCreation, null, tint = Color(0xFFC4B5FD), modifier = Modifier.size(17.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("ZX Studio", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (serverLive) "Live Backend :$port" else "Offline Studio Ready",
                            color = if (serverLive) ZXColors.Green else ZXColors.PrimaryLight,
                            fontSize = 9.sp
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { webViewRef?.reload() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Refresh, "Reload", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(localUrl)))
                        } catch (_: Exception) {
                        }
                    }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.OpenInBrowser, "Open in Browser", tint = ZXColors.PrimaryLight, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { fullscreen = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Fullscreen, "Fullscreen", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.parseColor("#07060D"))
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = true
                            allowContentAccess = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            useWideViewPort = false
                            loadWithOverviewMode = false
                            cacheMode = WebSettings.LOAD_DEFAULT
                        }
                        webViewClient = WebViewClient()
                        webChromeClient = object : WebChromeClient() {
                            override fun onShowFileChooser(
                                webView: WebView?,
                                callback: ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?
                            ): Boolean {
                                fileChooserCallback = callback
                                filePicker.launch(arrayOf("*/*"))
                                return true
                            }
                        }
                        loadUrl(targetUrl)
                        webViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (fullscreen) {
                IconButton(
                    onClick = { fullscreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xBB100D1E))
                ) {
                    Icon(Icons.Rounded.FullscreenExit, "Exit Fullscreen", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
