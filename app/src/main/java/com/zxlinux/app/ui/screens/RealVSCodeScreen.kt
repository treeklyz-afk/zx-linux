package com.zxlinux.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zxlinux.app.core.ErrorLogManager
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.core.ZXLinuxService
import com.zxlinux.app.ui.components.AnimatedOrbitLoader
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Full Real VS Code (`code-server` ARM64) running locally inside Ubuntu PRoot!
 * Accessible from Home, Desktop, and Toolchain after installing `zx1.tar v5.0`.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RealVSCodeScreen(
    engine: UbuntuEngine,
    workspacePath: String = "/home/zx",
    onBack: () -> Unit,
    onSwitchToBuiltInEditor: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val port = 8443
    val url = "http://127.0.0.1:$port"

    var serverReady by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Starting Real VS Code Server...") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var fullscreen by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }

    suspend fun bootCodeServer() {
        serverReady = false
        errorText = null
        statusText = "Launching code-server on 127.0.0.1:$port..."
        try {
            ZXLinuxService.start(context)
        } catch (_: Exception) {
        }

        val alreadyUp = withContext(Dispatchers.IO) {
            try {
                Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 300); true }
            } catch (_: Exception) { false }
        }
        if (alreadyUp) {
            serverReady = true
            return
        }

        withContext(Dispatchers.IO) {
            try {
                engine.startRawProotProcess("zx-vscode $port \"$workspacePath\" >/tmp/zx-vscode.log 2>&1 || code-server --bind-addr 127.0.0.1:$port --auth none \"$workspacePath\" >/tmp/zx-vscode.log 2>&1")
            } catch (e: Exception) {
                ErrorLogManager.logThrowable("RealVSCode", e)
            }
        }

        // Poll until code-server binds port 8443 (up to ~35 seconds on cold start)
        for (attempt in 1..70) {
            val ok = withContext(Dispatchers.IO) {
                try {
                    Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 250); true }
                } catch (_: Exception) { false }
            }
            if (ok) {
                serverReady = true
                return
            }
            if (attempt % 4 == 0) {
                statusText = "Booting Node & VS Code workbench... (${attempt / 2}s)"
            }
            delay(500L)
        }
        val tail = withContext(Dispatchers.IO) {
            engine.runCommandOnce("tail -n 20 /tmp/zx-vscode.log 2>/dev/null || echo 'Log unavailable'")
        }
        ErrorLogManager.log("RealVSCode", "code-server startup timeout", tail)
        errorText = "code-server took too long to start. Check Error Logs or use built-in editor.\n${tail.take(240)}"
    }

    LaunchedEffect(Unit) {
        bootCodeServer()
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A0A0E))) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!fullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF13131A))
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = Color.White, modifier = Modifier.size(17.dp))
                        }
                        Icon(Icons.Rounded.Code, null, tint = ZXColors.Blue, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text("Real VS Code", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("127.0.0.1:$port • $workspacePath", color = ZXColors.Green, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { reloadKey++ }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Refresh, "Reload", tint = ZXColors.TextSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            } catch (_: Exception) {
                            }
                        }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.OpenInBrowser, "Open Browser", tint = ZXColors.PrimaryLight, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { fullscreen = true }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Fullscreen, "Fullscreen", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    errorText != null -> {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("VS Code Server Issue", color = ZXColors.Red, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(errorText!!, color = ZXColors.TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center, fontFamily = FontFamily.Monospace)
                            Spacer(modifier = Modifier.height(16.dp))
                            ZXPrimaryButton("Retry Launch", { scope.launch { bootCodeServer() } }, Modifier.fillMaxWidth(0.75f))
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = onSwitchToBuiltInEditor) {
                                Text("Use Built-in Fast Editor Instead", color = ZXColors.PrimaryLight)
                            }
                        }
                    }

                    !serverReady -> {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            AnimatedOrbitLoader(size = 64.dp, primaryColor = ZXColors.Blue, secondaryColor = ZXColors.Primary)
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(statusText, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Full ARM64 VS Code workbench + integrated terminal & APK build", color = ZXColors.TextMuted, fontSize = 11.sp, textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(16.dp))
                            TextButton(onClick = onSwitchToBuiltInEditor) {
                                Text("Open Fast Built-in Editor", color = ZXColors.PrimaryLight, fontSize = 12.sp)
                            }
                        }
                    }

                    else -> {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                                    setBackgroundColor(android.graphics.Color.parseColor("#0A0A0E"))
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        databaseEnabled = true
                                        allowFileAccess = true
                                        allowContentAccess = true
                                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                        useWideViewPort = true
                                        loadWithOverviewMode = true
                                        setSupportZoom(true)
                                        builtInZoomControls = true
                                        displayZoomControls = false
                                    }
                                    webChromeClient = WebChromeClient()
                                    webViewClient = object : WebViewClient() {
                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            error: WebResourceError?
                                        ) {
                                            if (request?.isForMainFrame == true) {
                                                errorText = "WebView error: ${error?.description}"
                                            }
                                        }
                                    }
                                    loadUrl(url)
                                }
                            },
                            update = { wv ->
                                if (reloadKey > 0) wv.reload()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        if (fullscreen) {
            IconButton(
                onClick = { fullscreen = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xAA050507))
            ) {
                Icon(Icons.Rounded.FullscreenExit, "Exit Fullscreen", tint = Color.White)
            }
        }
    }
}
