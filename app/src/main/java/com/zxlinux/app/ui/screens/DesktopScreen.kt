package com.zxlinux.app.ui.screens

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zxlinux.app.core.NavTab
import com.zxlinux.app.core.SubScreen
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.ZXStatusPill
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DesktopScreen(
    engine: UbuntuEngine,
    onBack: () -> Unit,
    onNavigateSub: (SubScreen) -> Unit,
    onNavigateTab: (NavTab) -> Unit
) {
    val scope = rememberCoroutineScope()
    val isOnline by engine.desktopOnline.collectAsState()
    val desktopUrl by engine.desktopUrl.collectAsState()
    val x11Installed by engine.x11Installed.collectAsState()
    var fullscreen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!isOnline) {
            engine.connectDesktop(preferX11 = x11Installed)
        }
    }

    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    val bridge = remember(engine) {
        object {
            @JavascriptInterface
            fun navigate(target: String) {
                mainHandler.post {
                    when (target) {
                        "terminal" -> onNavigateSub(SubScreen.TERMINAL)
                        "files" -> onNavigateSub(SubScreen.FILES)
                        "toolchain" -> onNavigateSub(SubScreen.TOOLCHAIN)
                        "projects" -> onNavigateTab(NavTab.PROJECTS)
                        "storage" -> onNavigateTab(NavTab.STORAGE)
                    }
                }
            }

            @JavascriptInterface
            fun listHomeJson(): String {
                val arr = JSONArray()
                val files = engine.bootstrap.homeDir.listFiles()?.sortedWith(
                    compareByDescending<java.io.File> { it.isDirectory }.thenBy { it.name.lowercase() }
                ) ?: emptyList()
                files.forEach { f ->
                    val o = JSONObject()
                    o.put("name", f.name)
                    o.put("dir", f.isDirectory)
                    o.put("meta", if (f.isDirectory) "${f.listFiles()?.size ?: 0} items" else "${f.length()} B")
                    arr.put(o)
                }
                return arr.toString()
            }

            @JavascriptInterface
            fun execCommand(cmd: String): String {
                if (!engine.canExecuteProot()) {
                    return when (cmd.trim()) {
                        "pwd" -> "/home/zx"
                        "whoami" -> "zx"
                        "ls" -> engine.bootstrap.homeDir.list()?.sorted()?.joinToString("  ") ?: ""
                        "uname -a" -> "Linux ubuntu ARM64 (Offline ZX Desktop)"
                        else -> "Use Full Shell for full interactive PRoot commands."
                    }
                }
                return runBlocking { engine.runCommandOnce(cmd) }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ZXColors.Background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!fullscreen) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowBackIosNew,
                                contentDescription = "Back",
                                tint = ZXColors.TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Computer,
                            contentDescription = null,
                            tint = ZXColors.RoyalBlue,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Desktop",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = ZXColors.TextPrimary
                        )
                    }

                    ZXStatusPill(
                        text = if (isOnline) "Online" else "Offline",
                        isOnline = isOnline,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }

            // Desktop Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = if (fullscreen) 0.dp else 12.dp)
                    .clip(RoundedCornerShape(if (fullscreen) 0.dp else 18.dp))
                    .border(
                        width = if (fullscreen) 0.dp else 1.dp,
                        color = ZXColors.CardBorderGlow.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(if (fullscreen) 0.dp else 18.dp)
                    )
                    .background(Color(0xFF0A0C1B))
            ) {
                if (isOnline) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                webViewClient = WebViewClient()
                                webChromeClient = WebChromeClient()
                                addJavascriptInterface(bridge, "ZXDesktop")
                                loadUrl(desktopUrl)
                            }
                        },
                        update = { wv ->
                            if (wv.url != desktopUrl) {
                                wv.loadUrl(desktopUrl)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Computer,
                            contentDescription = null,
                            tint = ZXColors.TextMuted,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Desktop Disconnected", color = ZXColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Tap Connect below to launch Ubuntu Desktop", color = ZXColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }

            if (!fullscreen) {
                Spacer(modifier = Modifier.height(12.dp))

                // Info Banner Card
                ZXCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    onClick = {
                        if (!x11Installed) onNavigateSub(SubScreen.TOOLCHAIN)
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RocketLaunch,
                            contentDescription = null,
                            tint = ZXColors.PrimaryLight,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Full Ubuntu Desktop",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = ZXColors.TextPrimary
                            )
                            Text(
                                text = if (x11Installed) {
                                    "XFCE4 + noVNC Ready • Mouse & Keyboard Support"
                                } else {
                                    "Offline Built-in Active • Tap to add X11 XFCE4"
                                },
                                fontSize = 11.sp,
                                color = ZXColors.TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Fullscreen & Disconnect Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ZXColors.Surface,
                        border = BorderStroke(1.dp, ZXColors.CardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(74.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { fullscreen = true }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fullscreen,
                                contentDescription = "Fullscreen",
                                tint = ZXColors.TextPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                            Text("Fullscreen", color = ZXColors.TextPrimary, fontSize = 12.sp)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isOnline) ZXColors.RedBg else ZXColors.GreenBg,
                        border = BorderStroke(1.dp, if (isOnline) ZXColors.Red.copy(alpha = 0.55f) else ZXColors.Green.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(74.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                scope.launch {
                                    if (isOnline) engine.disconnectDesktop()
                                    else engine.connectDesktop(preferX11 = x11Installed)
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = if (isOnline) "Disconnect" else "Connect",
                                tint = if (isOnline) ZXColors.Red else ZXColors.Green,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = if (isOnline) "Disconnect" else "Connect",
                                color = if (isOnline) ZXColors.Red else ZXColors.Green,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        if (fullscreen) {
            IconButton(
                onClick = { fullscreen = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xAA090914))
            ) {
                Icon(
                    imageVector = Icons.Rounded.FullscreenExit,
                    contentDescription = "Exit Fullscreen",
                    tint = Color.White
                )
            }
        }
    }
}
