package com.zxlinux.app.ui.screens

import android.annotation.SuppressLint
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zxlinux.app.R
import com.zxlinux.app.core.NavTab
import com.zxlinux.app.core.ProjectRepository
import com.zxlinux.app.core.SubScreen
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.core.ZXLinuxService
import com.zxlinux.app.ui.components.AnimatedOrbitLoader
import com.zxlinux.app.ui.components.UbuntuCircleBadge
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.components.ZXStatusPill
import com.zxlinux.app.ui.components.bounceClickable
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class DesktopWindowType {
    NONE,
    FILES,
    TERMINAL,
    SYSTEM,
    BROWSER,
    TRASH
}

/**
 * Zero-blank-screen Native Compose Ubuntu Desktop + Real X11 XFCE4/noVNC Hybrid!
 * Loads instantaneously offline with real alpine wallpaper, draggable floating windows,
 * live /home/zx file explorer, real PRoot inline terminal, live server monitor,
 * and 1-tap switching to full X11 XFCE4 + noVNC once installed.
 */
@Composable
fun DesktopScreen(
    engine: UbuntuEngine,
    onBack: () -> Unit,
    onNavigateSub: (SubScreen) -> Unit,
    onNavigateTab: (NavTab) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOnline by engine.desktopOnline.collectAsState()
    val x11Installed by engine.x11Installed.collectAsState()
    val desktopUrl by engine.desktopUrl.collectAsState()
    val activePorts by ZXLinuxService.activePorts.collectAsState()
    val serviceRunning by ZXLinuxService.isRunning.collectAsState()

    var fullscreen by remember { mutableStateOf(false) }
    var useX11WebView by remember { mutableStateOf(false) }
    var x11Loading by remember { mutableStateOf(false) }
    var x11Error by remember { mutableStateOf<String?>(null) }

    var openWindow by remember { mutableStateOf(DesktopWindowType.NONE) }
    var showAppMenu by remember { mutableStateOf(false) }
    var winOffsetX by remember { mutableFloatStateOf(16f) }
    var winOffsetY by remember { mutableFloatStateOf(24f) }

    var currentClock by remember { mutableStateOf("09:41") }
    LaunchedEffect(Unit) {
        if (!isOnline) {
            engine.connectDesktop(preferX11 = false)
        }
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            currentClock = sdf.format(Date())
            delay(10_000L)
        }
    }

    // Inline desktop terminal state
    var deskCmdInput by remember { mutableStateOf("") }
    var deskTermOutput by remember { mutableStateOf("zx@ubuntu:~$ Ready\nRun ls, pwd, uname -a, neofetch, or any Ubuntu command.\n") }
    var deskFilesPath by remember { mutableStateOf(engine.bootstrap.homeDir.absolutePath) }

    fun openDeskWindow(type: DesktopWindowType) {
        showAppMenu = false
        openWindow = type
        winOffsetX = 12f
        winOffsetY = 20f
    }

    fun startX11Session() {
        scope.launch {
            x11Loading = true
            x11Error = null
            if (!ZXLinuxService.isRunning.value) {
                ZXLinuxService.start(context)
            }
            val url = engine.connectDesktop(preferX11 = true)
            if (url.startsWith("http://127.0.0.1")) {
                useX11WebView = true
            } else {
                x11Error = "XFCE4 + TigerVNC not installed yet. Install 'XFCE4 Desktop' from Toolchain Manager."
            }
            x11Loading = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!fullscreen) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = ZXColors.TextPrimary, modifier = Modifier.size(18.dp))
                        }
                        Icon(Icons.Rounded.Computer, null, tint = ZXColors.RoyalBlue, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(7.dp))
                        Text("Desktop", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ZXColors.TextPrimary)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        if (x11Installed) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (useX11WebView) ZXColors.Primary else ZXColors.Surface,
                                border = BorderStroke(1.dp, ZXColors.CardBorderGlow.copy(alpha = 0.6f)),
                                modifier = Modifier.bounceClickable {
                                    if (useX11WebView) useX11WebView = false else startX11Session()
                                }
                            ) {
                                Text(
                                    text = if (useX11WebView) "Native UI" else "X11 VNC",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                        ZXStatusPill(
                            text = if (isOnline) "Online" else "Offline",
                            isOnline = isOnline
                        )
                    }
                }
            }

            // Main Desktop Canvas
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = if (fullscreen) 0.dp else 10.dp)
                    .clip(RoundedCornerShape(if (fullscreen) 0.dp else 18.dp))
                    .border(
                        width = if (fullscreen) 0.dp else 1.dp,
                        color = ZXColors.CardBorderGlow.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(if (fullscreen) 0.dp else 18.dp)
                    )
                    .background(Color(0xFF0A0C1B))
            ) {
                val maxW = maxWidth
                val maxH = maxHeight

                when {
                    !isOnline -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Computer, null, tint = ZXColors.TextMuted, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Desktop Disconnected", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Tap Connect below to launch Ubuntu Desktop", color = ZXColors.TextSecondary, fontSize = 11.sp)
                        }
                    }

                    x11Loading -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            AnimatedOrbitLoader(size = 56.dp)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text("Starting XFCE4 + noVNC...", color = ZXColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    useX11WebView && desktopUrl.startsWith("http://") -> {
                        X11NoVncWebView(
                            url = desktopUrl,
                            onError = { msg ->
                                x11Error = msg
                                useX11WebView = false
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    else -> {
                        // Crisp Native Alpine Wallpaper
                        Image(
                            painter = painterResource(id = R.drawable.desktop_wallpaper),
                            contentDescription = "Ubuntu Wallpaper",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Subtle dark tint for crisp desktop icon legibility
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x33090914), Color.Transparent, Color(0x55090914))
                                    )
                                )
                        )

                        // XFCE-style Top Status Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .background(Color(0xB8090918))
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.clickable { showAppMenu = !showAppMenu }
                            ) {
                                UbuntuCircleBadge(size = 15.dp)
                                Text(
                                    text = "Applications",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "zx@ubuntu",
                                color = Color(0xFFE2E8F0),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = currentClock,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        // Desktop Icons Grid (left side, clean & touch friendly)
                        Column(
                            modifier = Modifier
                                .padding(top = 36.dp, start = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DesktopShortcutIcon("Home", Icons.Rounded.Folder, Color(0xFF38BDF8)) {
                                deskFilesPath = engine.bootstrap.homeDir.absolutePath
                                openDeskWindow(DesktopWindowType.FILES)
                            }
                            DesktopShortcutIcon("Terminal", Icons.Rounded.Terminal, Color(0xFF4ADE80)) {
                                openDeskWindow(DesktopWindowType.TERMINAL)
                            }
                            DesktopShortcutIcon("Browser", Icons.Rounded.Language, Color(0xFFFB923C)) {
                                openDeskWindow(DesktopWindowType.BROWSER)
                            }
                            DesktopShortcutIcon("Monitor", Icons.Rounded.Memory, Color(0xFFA855F7)) {
                                openDeskWindow(DesktopWindowType.SYSTEM)
                            }
                            DesktopShortcutIcon("Trash", Icons.Rounded.Delete, Color(0xFF94A3B8)) {
                                openDeskWindow(DesktopWindowType.TRASH)
                            }
                        }

                        // Draggable Floating Window
                        androidx.compose.animation.AnimatedVisibility(
                            visible = openWindow != DesktopWindowType.NONE,
                            enter = fadeIn() + scaleIn(initialScale = 0.92f),
                            exit = fadeOut() + scaleOut(targetScale = 0.92f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 42.dp, bottom = 54.dp, start = 12.dp, end = 12.dp)
                                .offset { IntOffset(winOffsetX.roundToInt(), winOffsetY.roundToInt()) }
                        ) {
                            val winTitle = when (openWindow) {
                                DesktopWindowType.FILES -> "Thunar — ${deskFilesPath.removePrefix(engine.bootstrap.rootfsDir.absolutePath).ifEmpty { "/" }}"
                                DesktopWindowType.TERMINAL -> "xfce4-terminal — zx@ubuntu"
                                DesktopWindowType.SYSTEM -> "System & Server Monitor"
                                DesktopWindowType.BROWSER -> "Web Preview — localhost"
                                DesktopWindowType.TRASH -> "Trash"
                                DesktopWindowType.NONE -> ""
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((maxH - 110.dp).coerceIn(220.dp, 420.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xF00D0E20))
                                    .border(1.dp, ZXColors.CardBorderGlow.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                            ) {
                                // Window Title Bar (draggable!)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .background(Color(0xFF1D1942))
                                        .pointerInput(Unit) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                winOffsetX = (winOffsetX + dragAmount.x).coerceIn(-80f, 80f)
                                                winOffsetY = (winOffsetY + dragAmount.y).coerceIn(-20f, 120f)
                                            }
                                        }
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = winTitle,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(ZXColors.Red)
                                                .clickable { openWindow = DesktopWindowType.NONE },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Close, "Close", tint = Color.White, modifier = Modifier.size(12.dp))
                                        }
                                    }
                                }

                                // Window Body
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(10.dp)
                                ) {
                                    when (openWindow) {
                                        DesktopWindowType.FILES -> {
                                            val dir = File(deskFilesPath)
                                            val entries = remember(deskFilesPath) {
                                                dir.listFiles()?.sortedWith(
                                                    compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() }
                                                ) ?: emptyList()
                                            }
                                            Column(modifier = Modifier.fillMaxSize()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "← Up",
                                                        color = ZXColors.PrimaryLight,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.clickable {
                                                            val parent = dir.parentFile
                                                            if (parent != null && parent.absolutePath.startsWith(engine.bootstrap.rootfsDir.absolutePath)) {
                                                                deskFilesPath = parent.absolutePath
                                                            }
                                                        }
                                                    )
                                                    Text(
                                                        text = "Open Full Files",
                                                        color = ZXColors.Blue,
                                                        fontSize = 11.sp,
                                                        modifier = Modifier.clickable { onNavigateSub(SubScreen.FILES) }
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                LazyColumn(modifier = Modifier.weight(1f)) {
                                                    items(entries) { f ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .clickable {
                                                                    if (f.isDirectory) deskFilesPath = f.absolutePath
                                                                }
                                                                .padding(vertical = 6.dp, horizontal = 4.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Icon(
                                                                if (f.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                                                null,
                                                                tint = if (f.isDirectory) ZXColors.Blue else ZXColors.PrimaryLight,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                            Text(
                                                                text = f.name,
                                                                color = ZXColors.TextPrimary,
                                                                fontSize = 12.sp,
                                                                modifier = Modifier.weight(1f),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = if (f.isDirectory) "${f.listFiles()?.size ?: 0}" else ProjectRepository.formatSize(f.length()),
                                                                color = ZXColors.TextMuted,
                                                                fontSize = 10.sp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        DesktopWindowType.TERMINAL -> {
                                            Column(modifier = Modifier.fillMaxSize()) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(ZXColors.BackgroundDeep)
                                                        .padding(8.dp)
                                                ) {
                                                    LazyColumn {
                                                        item {
                                                            Text(
                                                                text = deskTermOutput,
                                                                color = Color(0xFFE2E8F0),
                                                                fontFamily = FontFamily.Monospace,
                                                                fontSize = 10.sp,
                                                                lineHeight = 14.sp
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    BasicTextField(
                                                        value = deskCmdInput,
                                                        onValueChange = { deskCmdInput = it },
                                                        singleLine = true,
                                                        textStyle = TextStyle(
                                                            color = Color.White,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 11.sp
                                                        ),
                                                        cursorBrush = SolidColor(ZXColors.PrimaryLight),
                                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                                        keyboardActions = KeyboardActions(onSend = {
                                                            val c = deskCmdInput.trim()
                                                            if (c.isNotEmpty()) {
                                                                deskCmdInput = ""
                                                                scope.launch {
                                                                    val res = if (engine.canExecuteProot()) {
                                                                        engine.runCommandOnce(c)
                                                                    } else {
                                                                        "Open Full Terminal to inspect or extract Ubuntu ARM64."
                                                                    }
                                                                    deskTermOutput = (deskTermOutput + "\nzx@ubuntu:~$ $c\n$res\n").takeLast(4000)
                                                                }
                                                            }
                                                        }),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(ZXColors.Surface)
                                                            .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(8.dp))
                                                            .padding(horizontal = 8.dp, vertical = 7.dp)
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(32.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(ZXColors.Primary)
                                                            .clickable {
                                                                val c = deskCmdInput.trim()
                                                                if (c.isNotEmpty()) {
                                                                    deskCmdInput = ""
                                                                    scope.launch {
                                                                        val res = if (engine.canExecuteProot()) {
                                                                            engine.runCommandOnce(c)
                                                                        } else {
                                                                            "Open Full Terminal to inspect or extract Ubuntu ARM64."
                                                                        }
                                                                        deskTermOutput = (deskTermOutput + "\nzx@ubuntu:~$ $c\n$res\n").takeLast(4000)
                                                                    }
                                                                }
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Rounded.Send, "Run", tint = Color.White, modifier = Modifier.size(15.dp))
                                                    }
                                                }
                                            }
                                        }

                                        DesktopWindowType.SYSTEM -> {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    "Ubuntu PRoot: ${if (engine.canExecuteProot()) "Ready (ARM64)" else "Not active"}",
                                                    color = if (engine.canExecuteProot()) ZXColors.Green else ZXColors.Amber,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    "Background Service: ${if (serviceRunning) "Running" else "Stopped"}",
                                                    color = ZXColors.TextPrimary,
                                                    fontSize = 12.sp
                                                )
                                                if (activePorts.isEmpty()) {
                                                    Text(
                                                        "No localhost server ports open yet. Start a Python/Node server in Terminal.",
                                                        color = ZXColors.TextSecondary,
                                                        fontSize = 11.sp
                                                    )
                                                } else {
                                                    activePorts.forEach { p ->
                                                        Text(
                                                            "• :${p.port} — ${p.label} (${p.url})",
                                                            color = ZXColors.Blue,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 11.sp
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                ZXPrimaryButton(
                                                    text = if (serviceRunning) "Stop Server Service" else "Start Server Service",
                                                    height = 38.dp,
                                                    onClick = { ZXLinuxService.toggle(context) },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }

                                        DesktopWindowType.BROWSER -> {
                                            val targetUrl = activePorts.firstOrNull()?.url
                                            if (targetUrl != null) {
                                                X11NoVncWebView(
                                                    url = targetUrl,
                                                    onError = {},
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(RoundedCornerShape(8.dp))
                                                )
                                            } else {
                                                Column(
                                                    modifier = Modifier.fillMaxSize(),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(Icons.Rounded.Language, null, tint = ZXColors.Orange, modifier = Modifier.size(38.dp))
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text("No Local Server Detected", color = ZXColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        "Run a project in Projects or start python3 -m http.server 8080 in Terminal to preview live here.",
                                                        color = ZXColors.TextSecondary,
                                                        fontSize = 11.sp,
                                                        textAlign = TextAlign.Center
                                                    )
                                                    Spacer(modifier = Modifier.height(10.dp))
                                                    ZXPrimaryButton(
                                                        text = "Open Projects",
                                                        height = 36.dp,
                                                        onClick = { onNavigateTab(NavTab.PROJECTS) }
                                                    )
                                                }
                                            }
                                        }

                                        DesktopWindowType.TRASH -> {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Icon(Icons.Rounded.Delete, null, tint = ZXColors.TextSecondary, modifier = Modifier.size(38.dp))
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text("Trash is clean", color = ZXColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                                                Spacer(modifier = Modifier.height(8.dp))
                                                ZXPrimaryButton(
                                                    text = "Manage Storage",
                                                    height = 36.dp,
                                                    onClick = { onNavigateTab(NavTab.STORAGE) }
                                                )
                                            }
                                        }

                                        DesktopWindowType.NONE -> Unit
                                    }
                                }
                            }
                        }

                        // Applications Popup Menu
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showAppMenu,
                            enter = fadeIn() + scaleIn(initialScale = 0.9f),
                            exit = fadeOut() + scaleOut(targetScale = 0.9f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 10.dp, bottom = 50.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(190.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xF511122A))
                                    .border(1.dp, ZXColors.CardBorderGlow.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                AppMenuRow("Terminal Emulator", Icons.Rounded.Terminal, Color(0xFF4ADE80)) {
                                    openDeskWindow(DesktopWindowType.TERMINAL)
                                }
                                AppMenuRow("Full Shell Screen", Icons.Rounded.Terminal, ZXColors.PrimaryLight) {
                                    showAppMenu = false; onNavigateSub(SubScreen.TERMINAL)
                                }
                                AppMenuRow("Thunar Files", Icons.Rounded.Folder, ZXColors.Blue) {
                                    openDeskWindow(DesktopWindowType.FILES)
                                }
                                AppMenuRow("Toolchain Manager", Icons.Rounded.Build, ZXColors.Amber) {
                                    showAppMenu = false; onNavigateSub(SubScreen.TOOLCHAIN)
                                }
                                AppMenuRow("Server Monitor", Icons.Rounded.Dns, ZXColors.Green) {
                                    openDeskWindow(DesktopWindowType.SYSTEM)
                                }
                            }
                        }

                        // Floating Bottom Glass Dock
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xC809091A))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DockIconButton(Icons.Rounded.Apps, ZXColors.PrimaryLight, "Menu") { showAppMenu = !showAppMenu }
                            DockIconButton(Icons.Rounded.Folder, ZXColors.Blue, "Files") { openDeskWindow(DesktopWindowType.FILES) }
                            DockIconButton(Icons.Rounded.Terminal, Color(0xFF4ADE80), "Term") { openDeskWindow(DesktopWindowType.TERMINAL) }
                            DockIconButton(Icons.Rounded.Language, ZXColors.Orange, "Web") { openDeskWindow(DesktopWindowType.BROWSER) }
                            DockIconButton(Icons.Rounded.Memory, ZXColors.Yellow, "Sys") { openDeskWindow(DesktopWindowType.SYSTEM) }
                        }
                    }
                }
            }

            if (x11Error != null && !fullscreen) {
                Text(
                    text = x11Error!!,
                    color = ZXColors.Amber,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }

            if (!fullscreen) {
                Spacer(modifier = Modifier.height(8.dp))

                ZXCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    onClick = {
                        if (x11Installed) startX11Session() else onNavigateSub(SubScreen.TOOLCHAIN)
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.RocketLaunch, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(24.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Full Ubuntu Desktop", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ZXColors.TextPrimary)
                            Text(
                                text = if (x11Installed) "Tap to launch X11 XFCE4 + noVNC" else "Touch-ready offline desktop • Tap to add X11 XFCE4",
                                fontSize = 10.sp,
                                color = ZXColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ZXColors.Surface,
                        border = BorderStroke(1.dp, ZXColors.CardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(62.dp)
                            .bounceClickable(scaleDown = 0.94f) { fullscreen = true }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Fullscreen, "Fullscreen", tint = ZXColors.TextPrimary, modifier = Modifier.size(24.dp))
                            Text("Fullscreen", color = ZXColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isOnline) ZXColors.RedBg else ZXColors.GreenBg,
                        border = BorderStroke(
                            1.dp,
                            if (isOnline) ZXColors.Red.copy(alpha = 0.55f) else ZXColors.Green.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(62.dp)
                            .bounceClickable(scaleDown = 0.94f) {
                                scope.launch {
                                    if (isOnline) {
                                        useX11WebView = false
                                        openWindow = DesktopWindowType.NONE
                                        engine.disconnectDesktop()
                                    } else {
                                        engine.connectDesktop(preferX11 = false)
                                    }
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Rounded.PowerSettingsNew,
                                if (isOnline) "Disconnect" else "Connect",
                                tint = if (isOnline) ZXColors.Red else ZXColors.Green,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = if (isOnline) "Disconnect" else "Connect",
                                color = if (isOnline) ZXColors.Red else ZXColors.Green,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        if (fullscreen) {
            IconButton(
                onClick = { fullscreen = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xAA090914))
            ) {
                Icon(Icons.Rounded.FullscreenExit, "Exit Fullscreen", tint = Color.White)
            }
        }
    }
}

@Composable
private fun DesktopShortcutIcon(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(62.dp)
            .bounceClickable(scaleDown = 0.88f, onClick = onClick)
            .clip(RoundedCornerShape(10.dp))
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Color(0xCC111226))
                .border(1.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DockIconButton(
    icon: ImageVector,
    tint: Color,
    contentDesc: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .bounceClickable(scaleDown = 0.85f, onClick = onClick)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDesc, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun AppMenuRow(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun X11NoVncWebView(
    url: String,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                setBackgroundColor(android.graphics.Color.parseColor("#0A0C1B"))
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = true
                    allowContentAccess = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    useWideViewPort = true
                    loadWithOverviewMode = true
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
                            onError("Could not connect to $url (${error?.description ?: "unreachable"})")
                        }
                    }
                }
                loadUrl(url)
            }
        },
        update = { wv ->
            if (wv.url != url) wv.loadUrl(url)
        },
        modifier = modifier
    )
}
