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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.zxlinux.app.core.ZxPackManager
import com.zxlinux.app.ui.components.AnimatedOrbitLoader
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.components.bounceClickable
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Pure OLED Dark, True Mobile-Viewport Responsive Real VS Code (`code-server` ARM64)!
 * - Forces Default Dark Modern + OLED black/orange settings.json BEFORE booting
 * - Disables desktop Restricted Mode banner, minimap, and huge right Copilot sidebar
 * - True 1:1 mobile viewport (`useWideViewPort = false`) with crisp Mobile Quick Action Bar
 * - Locked until `zx1.tar` is installed!
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RealVSCodeScreen(
    engine: UbuntuEngine,
    zxPackManager: ZxPackManager,
    workspacePath: String = "/home/zx",
    onBack: () -> Unit,
    onOpenPackHub: () -> Unit,
    onSwitchToBuiltInEditor: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val packStatus by zxPackManager.status.collectAsState()

    val port = 8443
    val url = "http://127.0.0.1:$port"

    var serverReady by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Applying Dark Mobile VS Code config...") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var fullscreen by remember { mutableStateOf(false) }
    var textZoom by remember { mutableIntStateOf(95) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun sendShortcut(key: String, code: String, keyCode: Int, ctrl: Boolean = false, shift: Boolean = false) {
        val js = """
            (function(){
              var ev = new KeyboardEvent('keydown', {
                key: '$key', code: '$code', keyCode: $keyCode, which: $keyCode,
                ctrlKey: $ctrl, shiftKey: $shift, bubbles: true, cancelable: true
              });
              (document.activeElement || document.body).dispatchEvent(ev);
              window.dispatchEvent(ev);
            })();
        """.trimIndent()
        webViewRef?.evaluateJavascript(js, null)
    }

    fun injectMobileDarkCss(wv: WebView?) {
        val js = """
            (function(){
              try {
                var id = 'zx-mobile-vscode-css';
                if (!document.getElementById(id)) {
                  var st = document.createElement('style');
                  st.id = id;
                  st.textContent = `
                    .auxiliarybar, .notifications-toasts .notification-toast-container { max-width: 92vw !important; }
                    .part.auxiliarybar { display: none !important; }
                    .minimap { display: none !important; }
                    .part.banner { display: none !important; }
                    body, .monaco-workbench { background: #0A0A0E !important; color: #FAFAFA !important; }
                    .part.activitybar { width: 42px !important; }
                    .monaco-workbench .part.sidebar { max-width: 72vw !important; }
                  `;
                  document.head.appendChild(st);
                }
              } catch(e) {}
            })();
        """.trimIndent()
        wv?.evaluateJavascript(js, null)
    }

    suspend fun bootCodeServer() {
        if (!zxPackManager.isAlreadyInstalled()) return
        serverReady = false
        errorText = null
        statusText = "Applying OLED Dark Mobile settings..."
        withContext(Dispatchers.IO) {
            zxPackManager.ensureMobileDarkVSCodeConfig()
        }
        try { ZXLinuxService.start(context) } catch (_: Exception) {}

        val alreadyUp = withContext(Dispatchers.IO) {
            try {
                Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 300); true }
            } catch (_: Exception) { false }
        }
        if (alreadyUp) {
            serverReady = true
            return
        }

        statusText = "Starting Dark VS Code Server (:$port)..."
        withContext(Dispatchers.IO) {
            try {
                engine.startRawProotProcess(
                    "zx-vscode $port \"$workspacePath\" >/tmp/zx-vscode.log 2>&1 || " +
                        "code-server --bind-addr 127.0.0.1:$port --auth none --disable-workspace-trust --disable-telemetry --disable-update-check \"$workspacePath\" >/tmp/zx-vscode.log 2>&1"
                )
            } catch (e: Exception) {
                ErrorLogManager.logThrowable("RealVSCode", e)
            }
        }

        for (attempt in 1..80) {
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
                statusText = "Booting Dark Mobile IDE... (${attempt / 2}s)"
            }
            delay(500L)
        }
        val tail = withContext(Dispatchers.IO) {
            engine.runCommandOnce("tail -n 20 /tmp/zx-vscode.log 2>/dev/null || echo 'Log unavailable'")
        }
        ErrorLogManager.log("RealVSCode", "code-server startup timeout", tail)
        errorText = "code-server timeout. Check Error Logs.\n${tail.take(220)}"
    }

    LaunchedEffect(packStatus.installed) {
        if (packStatus.installed) bootCodeServer()
    }

    if (!packStatus.installed) {
        Box(
            modifier = Modifier.fillMaxSize().background(ZXColors.Background).padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.Lock, null, tint = ZXColors.Primary, modifier = Modifier.size(54.dp))
                Text("Real VS Code Locked", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Download & install zx1.tar once from Pack Hub to unlock Dark Mobile VS Code, Python3, Git, Bots & Cloudflared.",
                    color = ZXColors.TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center
                )
                ZXPrimaryButton("Open Pack Hub & Install", onOpenPackHub, Modifier.fillMaxWidth())
                TextButton(onClick = onBack) { Text("Go Back", color = ZXColors.TextSecondary) }
            }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A0A0E))) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!fullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF101016))
                        .padding(horizontal = 4.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Icon(Icons.Rounded.Code, null, tint = ZXColors.Primary, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text("VS Code Dark", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("Mobile Responsive • :$port", color = ZXColors.Green, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { webViewRef?.reload() }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Refresh, "Reload", tint = ZXColors.TextSecondary, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = {
                            try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
                        }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.OpenInBrowser, "Browser", tint = ZXColors.PrimaryLight, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = { fullscreen = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Fullscreen, "Fullscreen", tint = Color.White, modifier = Modifier.size(19.dp))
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
                            Spacer(modifier = Modifier.height(14.dp))
                            ZXPrimaryButton("Retry Launch", { scope.launch { bootCodeServer() } }, Modifier.fillMaxWidth(0.75f))
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = onSwitchToBuiltInEditor) {
                                Text("Open Fast Built-in Editor", color = ZXColors.PrimaryLight)
                            }
                        }
                    }

                    !serverReady -> {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            AnimatedOrbitLoader(size = 62.dp, primaryColor = ZXColors.Primary, secondaryColor = ZXColors.Red)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(statusText, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Dark theme • No Restricted Mode • Mobile Layout", color = ZXColors.TextMuted, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(14.dp))
                            TextButton(onClick = onSwitchToBuiltInEditor) {
                                Text("Fast Editor Fallback", color = ZXColors.PrimaryLight, fontSize = 12.sp)
                            }
                        }
                    }

                    else -> {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    webViewRef = this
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
                                        // TRUE 1:1 mobile viewport (prevents tiny zoomed-out desktop layout!)
                                        useWideViewPort = false
                                        loadWithOverviewMode = false
                                        this.textZoom = textZoom
                                        setSupportZoom(true)
                                        builtInZoomControls = true
                                        displayZoomControls = false
                                    }
                                    webChromeClient = WebChromeClient()
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            super.onPageFinished(view, url)
                                            injectMobileDarkCss(view)
                                        }

                                        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                            if (request?.isForMainFrame == true) {
                                                errorText = "WebView error: ${error?.description}"
                                            }
                                        }
                                    }
                                    loadUrl(url)
                                }
                            },
                            update = { wv ->
                                wv.settings.textZoom = textZoom
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Crisp Mobile VS Code Action Bar
            if (serverReady) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF101016))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VSCodeChip("Files") { sendShortcut("b", "KeyB", 66, ctrl = true) }
                    VSCodeChip("Terminal") { sendShortcut("`", "Backquote", 192, ctrl = true) }
                    VSCodeChip("Palette") { sendShortcut("P", "KeyP", 80, ctrl = true, shift = true) }
                    VSCodeChip("Save") { sendShortcut("s", "KeyS", 83, ctrl = true) }
                    VSCodeChip("Find") { sendShortcut("f", "KeyF", 70, ctrl = true) }
                    VSCodeChip("A−") { textZoom = (textZoom - 10).coerceAtLeast(70) }
                    VSCodeChip("A+") { textZoom = (textZoom + 10).coerceAtMost(140) }
                    VSCodeChip("Fast Edit") { onSwitchToBuiltInEditor() }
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
                    .background(Color(0xBB050507))
            ) {
                Icon(Icons.Rounded.FullscreenExit, "Exit Fullscreen", tint = Color.White)
            }
        }
    }
}

@Composable
private fun VSCodeChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = ZXColors.SurfaceVariant,
        border = BorderStroke(1.dp, ZXColors.CardBorder),
        modifier = Modifier.bounceClickable(scaleDown = 0.9f, onClick = onClick)
    ) {
        Text(
            text = label,
            color = ZXColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
