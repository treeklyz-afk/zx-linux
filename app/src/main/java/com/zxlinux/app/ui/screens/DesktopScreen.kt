package com.zxlinux.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zxlinux.app.R
import com.zxlinux.app.core.GitHubConnector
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
    GITHUB,
    FILES,
    TERMINAL,
    SYSTEM,
    BROWSER,
    TRASH
}

@Composable
fun DesktopScreen(
    engine: UbuntuEngine,
    githubConnector: GitHubConnector,
    onBack: () -> Unit,
    onNavigateSub: (SubScreen) -> Unit,
    onNavigateTab: (NavTab) -> Unit,
    onOpenFileInEditor: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOnline by engine.desktopOnline.collectAsState()
    val x11Installed by engine.x11Installed.collectAsState()
    val desktopUrl by engine.desktopUrl.collectAsState()
    val activePorts by ZXLinuxService.activePorts.collectAsState()
    val serviceRunning by ZXLinuxService.isRunning.collectAsState()

    val ghUser by githubConnector.user.collectAsState()
    val ghRepos by githubConnector.repos.collectAsState()
    val ghBusy by githubConnector.isBusy.collectAsState()
    val ghStatus by githubConnector.statusMessage.collectAsState()
    var ghTokenInput by remember { mutableStateOf("") }

    var fullscreen by remember { mutableStateOf(false) }
    var useX11WebView by remember { mutableStateOf(false) }
    var x11Loading by remember { mutableStateOf(false) }
    var x11Error by remember { mutableStateOf<String?>(null) }

    var openWindow by remember { mutableStateOf(DesktopWindowType.NONE) }
    var showAppMenu by remember { mutableStateOf(false) }
    var winOffsetX by remember { mutableFloatStateOf(12f) }
    var winOffsetY by remember { mutableFloatStateOf(18f) }

    var currentClock by remember { mutableStateOf("09:41") }
    LaunchedEffect(Unit) {
        if (!isOnline) engine.connectDesktop(preferX11 = false)
        githubConnector.refreshIfConnected()
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            currentClock = sdf.format(Date())
            delay(10_000L)
        }
    }

    var deskCmdInput by remember { mutableStateOf("") }
    var deskTermOutput by remember { mutableStateOf("zx@zx-linux:~$ Ready\nRun neofetch, pkg, python3, git, cloudflared, or ls.\n") }
    var deskFilesPath by remember { mutableStateOf(engine.bootstrap.homeDir.absolutePath) }

    fun openDeskWindow(type: DesktopWindowType) {
        showAppMenu = false
        openWindow = type
        winOffsetX = 0f
        winOffsetY = 6f
    }

    fun startX11Session() {
        scope.launch {
            x11Loading = true
            x11Error = null
            if (!ZXLinuxService.isRunning.value) ZXLinuxService.start(context)
            val url = engine.connectDesktop(preferX11 = true)
            if (url.startsWith("http://127.0.0.1")) {
                useX11WebView = true
            } else {
                x11Error = "XFCE4 + TigerVNC not installed yet. Install 'XFCE4 Desktop' from Toolchain."
            }
            x11Loading = false
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ZXColors.Background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!fullscreen) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = ZXColors.TextPrimary, modifier = Modifier.size(18.dp))
                        }
                        Icon(Icons.Rounded.Computer, null, tint = ZXColors.Primary, modifier = Modifier.size(22.dp))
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
                        ZXStatusPill(text = if (isOnline) "Online" else "Offline", isOnline = isOnline)
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = if (fullscreen) 0.dp else 10.dp)
                    .clip(RoundedCornerShape(if (fullscreen) 0.dp else 18.dp))
                    .border(
                        width = if (fullscreen) 0.dp else 1.dp,
                        color = ZXColors.CardBorderGlow.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(if (fullscreen) 0.dp else 18.dp)
                    )
                    .background(Color(0xFF06060A))
            ) {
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
                            Text("Tap Connect below", color = ZXColors.TextSecondary, fontSize = 11.sp)
                        }
                    }

                    x11Loading -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            AnimatedOrbitLoader(size = 56.dp, primaryColor = ZXColors.Primary, secondaryColor = ZXColors.Red)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text("Starting XFCE4 + noVNC...", color = ZXColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    useX11WebView && desktopUrl.startsWith("http://") -> {
                        X11NoVncWebView(
                            url = desktopUrl,
                            onError = { msg -> x11Error = msg; useX11WebView = false },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    else -> {
                        Image(
                            painter = painterResource(id = R.drawable.desktop_wallpaper),
                            contentDescription = "ZX Linux Wallpaper",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier.fillMaxSize().background(
                                Brush.verticalGradient(listOf(Color(0x44050507), Color.Transparent, Color(0x66050507)))
                            )
                        )

                        // Top XFCE Panel
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .background(Color(0xCC050507))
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
                                Text("Applications", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                text = if (ghUser != null) "gh:@${ghUser!!.login}" else "zx@zx-linux",
                                color = if (ghUser != null) ZXColors.PrimaryLight else Color(0xFFE4E4E7),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(currentClock, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }

                        // Desktop Shortcuts (2 clean columns on left!)
                        Row(
                            modifier = Modifier.padding(top = 36.dp, start = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                DesktopShortcutIcon("GitHub", Icons.Rounded.Hub, Color(0xFFFAFAFA)) {
                                    openDeskWindow(DesktopWindowType.GITHUB)
                                }
                                DesktopShortcutIcon("Home", Icons.Rounded.Folder, ZXColors.Amber) {
                                    deskFilesPath = engine.bootstrap.homeDir.absolutePath
                                    openDeskWindow(DesktopWindowType.FILES)
                                }
                                DesktopShortcutIcon("Terminal", Icons.Rounded.Terminal, Color(0xFF4ADE80)) {
                                    openDeskWindow(DesktopWindowType.TERMINAL)
                                }
                                DesktopShortcutIcon("Browser", Icons.Rounded.Language, ZXColors.Primary) {
                                    openDeskWindow(DesktopWindowType.BROWSER)
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                DesktopShortcutIcon("VS Code", Icons.Rounded.Code, ZXColors.Blue) {
                                    onNavigateSub(SubScreen.REAL_VSCODE)
                                }
                                DesktopShortcutIcon("Video DL", Icons.Rounded.Download, ZXColors.Primary) {
                                    onNavigateSub(SubScreen.VIDEO_DOWNLOAD)
                                }
                                DesktopShortcutIcon("Airgorah", Icons.Rounded.Radar, Color(0xFF06B6D4)) {
                                    onNavigateSub(SubScreen.AIRGORAH)
                                }
                                DesktopShortcutIcon("Monitor", Icons.Rounded.Memory, ZXColors.Red) {
                                    openDeskWindow(DesktopWindowType.SYSTEM)
                                }
                                DesktopShortcutIcon("Trash", Icons.Rounded.Delete, ZXColors.TextSecondary) {
                                    openDeskWindow(DesktopWindowType.TRASH)
                                }
                            }
                        }

                        // Draggable Window
                        androidx.compose.animation.AnimatedVisibility(
                            visible = openWindow != DesktopWindowType.NONE,
                            enter = fadeIn() + scaleIn(initialScale = 0.92f),
                            exit = fadeOut() + scaleOut(targetScale = 0.92f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 38.dp, bottom = 52.dp, start = 10.dp, end = 10.dp)
                                .offset { IntOffset(winOffsetX.roundToInt(), winOffsetY.roundToInt()) }
                        ) {
                            val winTitle = when (openWindow) {
                                DesktopWindowType.GITHUB -> "GitHub Connector"
                                DesktopWindowType.FILES -> "Files — ${deskFilesPath.removePrefix(engine.bootstrap.rootfsDir.absolutePath).ifEmpty { "/" }}"
                                DesktopWindowType.TERMINAL -> "Terminal — zx@zx-linux"
                                DesktopWindowType.SYSTEM -> "System & Server Monitor"
                                DesktopWindowType.BROWSER -> "Localhost Web Preview"
                                DesktopWindowType.TRASH -> "Trash"
                                DesktopWindowType.NONE -> ""
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((maxH - 102.dp).coerceIn(230.dp, 460.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xF50B0B10))
                                    .border(1.dp, ZXColors.CardBorderGlow.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .background(Color(0xFF1A100D))
                                        .pointerInput(Unit) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                winOffsetX = (winOffsetX + dragAmount.x).coerceIn(-60f, 60f)
                                                winOffsetY = (winOffsetY + dragAmount.y).coerceIn(-12f, 100f)
                                            }
                                        }
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(winTitle, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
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

                                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(10.dp)) {
                                    when (openWindow) {
                                        DesktopWindowType.GITHUB -> {
                                            if (ghUser == null) {
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Icon(Icons.Rounded.Hub, null, tint = Color.White, modifier = Modifier.size(24.dp))
                                                        Column {
                                                            Text("Connect GitHub Account", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                            Text("Paste your GitHub Personal Access Token (repo scope)", color = ZXColors.TextSecondary, fontSize = 10.sp)
                                                        }
                                                    }
                                                    OutlinedTextField(
                                                        value = ghTokenInput,
                                                        onValueChange = { ghTokenInput = it },
                                                        singleLine = true,
                                                        visualTransformation = PasswordVisualTransformation(),
                                                        placeholder = { Text("ghp_xxxxxxxxxxxx", color = ZXColors.TextMuted, fontSize = 12.sp) },
                                                        colors = OutlinedTextFieldDefaults.colors(
                                                            focusedBorderColor = ZXColors.Primary,
                                                            unfocusedBorderColor = ZXColors.CardBorder,
                                                            focusedTextColor = Color.White,
                                                            unfocusedTextColor = Color.White
                                                        ),
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    ZXPrimaryButton(
                                                        text = if (ghBusy) "Connecting..." else "Connect GitHub",
                                                        enabled = !ghBusy && ghTokenInput.isNotBlank(),
                                                        height = 40.dp,
                                                        onClick = {
                                                            scope.launch {
                                                                githubConnector.connectWithToken(ghTokenInput)
                                                                    .onSuccess {
                                                                        ghTokenInput = ""
                                                                        Toast.makeText(context, "Connected as @${it.login}", Toast.LENGTH_SHORT).show()
                                                                    }
                                                                    .onFailure {
                                                                        Toast.makeText(context, "Auth failed: ${it.message}", Toast.LENGTH_LONG).show()
                                                                    }
                                                            }
                                                        },
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    TextButton(onClick = {
                                                        val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/tokens/new?scopes=repo,read:user&description=ZX-Linux-Android"))
                                                        context.startActivity(i)
                                                    }) {
                                                        Text("Create Token on github.com →", color = ZXColors.PrimaryLight, fontSize = 11.sp)
                                                    }
                                                    ghStatus?.let {
                                                        Text(it, color = ZXColors.Amber, fontSize = 10.sp)
                                                    }
                                                }
                                            } else {
                                                Column(modifier = Modifier.fillMaxSize()) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Column {
                                                            Text("@${ghUser!!.login}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                            Text("${ghRepos.size} repos • git configured", color = ZXColors.Green, fontSize = 10.sp)
                                                        }
                                                        TextButton(onClick = { githubConnector.disconnect() }) {
                                                            Text("Disconnect", color = ZXColors.Red, fontSize = 11.sp)
                                                        }
                                                    }
                                                    ghStatus?.let {
                                                        Text(it, color = ZXColors.PrimaryLight, fontSize = 10.sp, modifier = Modifier.padding(bottom = 4.dp))
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "+ New Repo",
                                                            color = Color.White,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .background(ZXColors.SurfaceElevated)
                                                                .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(8.dp))
                                                                .clickable {
                                                                    scope.launch {
                                                                        val rName = "zx-project-${System.currentTimeMillis() % 1000}"
                                                                        githubConnector.createRepository(rName, isPrivate = false)
                                                                            .onSuccess { Toast.makeText(context, "Created ${it.name}", Toast.LENGTH_SHORT).show() }
                                                                    }
                                                                }
                                                                .padding(vertical = 6.dp),
                                                            textAlign = TextAlign.Center
                                                        )
                                                        Text(
                                                            text = "↑ Push Project",
                                                            color = Color.White,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .background(ZXColors.Primary)
                                                                .clickable {
                                                                    val target = ghRepos.firstOrNull()?.name ?: "zx-project"
                                                                    val proj = engine.bootstrap.projectsDir.listFiles()?.firstOrNull { it.isDirectory }?.name ?: "PyScript"
                                                                    scope.launch {
                                                                        githubConnector.pushLocalProject(proj, target)
                                                                            .onSuccess { Toast.makeText(context, "Pushed $proj → $target", Toast.LENGTH_SHORT).show() }
                                                                            .onFailure { Toast.makeText(context, "Push failed — check Error Logs", Toast.LENGTH_LONG).show() }
                                                                    }
                                                                }
                                                                .padding(vertical = 6.dp),
                                                            textAlign = TextAlign.Center
                                                        )
                                                    }
                                                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                        items(ghRepos, key = { it.fullName }) { repo ->
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .background(ZXColors.Surface)
                                                                    .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(8.dp))
                                                                    .padding(horizontal = 9.dp, vertical = 7.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                            ) {
                                                                Column(modifier = Modifier.weight(1f)) {
                                                                    Text(repo.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                                                    Text("${repo.language} • ${if (repo.isPrivate) "Private" else "Public"}", color = ZXColors.TextMuted, fontSize = 9.sp)
                                                                }
                                                                Text(
                                                                    text = "Clone",
                                                                    color = Color.White,
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier
                                                                        .clip(RoundedCornerShape(6.dp))
                                                                        .background(ZXColors.Primary)
                                                                        .clickable {
                                                                            scope.launch {
                                                                                githubConnector.cloneRepoToProjects(repo)
                                                                                    .onSuccess { Toast.makeText(context, "Cloned ${repo.name}", Toast.LENGTH_SHORT).show() }
                                                                                    .onFailure { Toast.makeText(context, "Clone failed — install zx1.tar", Toast.LENGTH_LONG).show() }
                                                                            }
                                                                        }
                                                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        DesktopWindowType.FILES -> {
                                            val dir = File(deskFilesPath)
                                            val entries = remember(deskFilesPath) {
                                                dir.listFiles()?.sortedWith(
                                                    compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() }
                                                ) ?: emptyList()
                                            }
                                            Column(modifier = Modifier.fillMaxSize()) {
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text("← Up", color = ZXColors.PrimaryLight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.clickable {
                                                            val p = dir.parentFile
                                                            if (p != null && p.absolutePath.startsWith(engine.bootstrap.rootfsDir.absolutePath)) {
                                                                deskFilesPath = p.absolutePath
                                                            }
                                                        }
                                                    )
                                                    Text("Full Manager", color = ZXColors.Blue, fontSize = 11.sp,
                                                        modifier = Modifier.clickable { onNavigateSub(SubScreen.FILES) })
                                                }
                                                Spacer(modifier = Modifier.height(5.dp))
                                                LazyColumn(modifier = Modifier.weight(1f)) {
                                                    items(entries) { f ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .clickable {
                                                                    if (f.isDirectory) {
                                                                        deskFilesPath = f.absolutePath
                                                                    } else {
                                                                        val rel = f.absolutePath.removePrefix(engine.bootstrap.rootfsDir.absolutePath)
                                                                        onOpenFileInEditor(rel)
                                                                    }
                                                                }
                                                                .padding(vertical = 6.dp, horizontal = 4.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Icon(
                                                                if (f.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                                                null,
                                                                tint = if (f.isDirectory) ZXColors.Amber else ZXColors.Blue,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                            Text(f.name, color = ZXColors.TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1)
                                                            Text(
                                                                if (f.isDirectory) "${f.listFiles()?.size ?: 0}" else ProjectRepository.formatSize(f.length()),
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
                                                    modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                                        .background(ZXColors.BackgroundDeep).padding(8.dp)
                                                ) {
                                                    LazyColumn {
                                                        item {
                                                            Text(deskTermOutput, color = Color(0xFFE4E4E7), fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 14.sp)
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    BasicTextField(
                                                        value = deskCmdInput,
                                                        onValueChange = { deskCmdInput = it },
                                                        singleLine = true,
                                                        textStyle = TextStyle(color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                                                        cursorBrush = SolidColor(ZXColors.Primary),
                                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                                        keyboardActions = KeyboardActions(onSend = {
                                                            val c = deskCmdInput.trim()
                                                            if (c.isNotEmpty()) {
                                                                deskCmdInput = ""
                                                                scope.launch {
                                                                    val res = if (engine.canExecuteProot()) engine.runCommandOnce(c) else "Extract ZX Linux ARM64 first."
                                                                    deskTermOutput = (deskTermOutput + "\nzx@zx-linux:~$ $c\n$res\n").takeLast(4000)
                                                                }
                                                            }
                                                        }),
                                                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(ZXColors.Surface)
                                                            .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 7.dp)
                                                    )
                                                    Box(
                                                        modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(ZXColors.Primary).clickable {
                                                            val c = deskCmdInput.trim()
                                                            if (c.isNotEmpty()) {
                                                                deskCmdInput = ""
                                                                scope.launch {
                                                                    val res = if (engine.canExecuteProot()) engine.runCommandOnce(c) else "Extract ZX Linux ARM64 first."
                                                                    deskTermOutput = (deskTermOutput + "\nzx@zx-linux:~$ $c\n$res\n").takeLast(4000)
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
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    "ZX Linux PRoot: ${if (engine.canExecuteProot()) "Ready (ARM64)" else "Not active"}",
                                                    color = if (engine.canExecuteProot()) ZXColors.Green else ZXColors.Amber,
                                                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                                                )
                                                Text("Background Service: ${if (serviceRunning) "Active" else "Stopped"}", color = ZXColors.TextPrimary, fontSize = 12.sp)
                                                if (activePorts.isEmpty()) {
                                                    Text("No localhost ports open yet.", color = ZXColors.TextSecondary, fontSize = 11.sp)
                                                } else {
                                                    activePorts.forEach { p ->
                                                        Text("• :${p.port} — ${p.label}", color = ZXColors.PrimaryLight, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                                    }
                                                }
                                                ZXPrimaryButton(
                                                    text = if (serviceRunning) "Stop Service" else "Start Service",
                                                    height = 38.dp,
                                                    onClick = { ZXLinuxService.toggle(context) },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }

                                        DesktopWindowType.BROWSER -> {
                                            val targetUrl = activePorts.firstOrNull()?.url
                                            if (targetUrl != null) {
                                                X11NoVncWebView(targetUrl, {}, Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)))
                                            } else {
                                                Column(
                                                    modifier = Modifier.fillMaxSize(),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(Icons.Rounded.Language, null, tint = ZXColors.Primary, modifier = Modifier.size(36.dp))
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text("No Local Server Open", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                    Text("Run a project or http.server 8080 first.", color = ZXColors.TextSecondary, fontSize = 11.sp)
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    ZXPrimaryButton("Open Projects", { onNavigateTab(NavTab.PROJECTS) }, height = 36.dp)
                                                }
                                            }
                                        }

                                        DesktopWindowType.TRASH -> {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Icon(Icons.Rounded.Delete, null, tint = ZXColors.TextSecondary, modifier = Modifier.size(36.dp))
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text("Trash is clean", color = Color.White, fontWeight = FontWeight.SemiBold)
                                                Spacer(modifier = Modifier.height(8.dp))
                                                ZXPrimaryButton("Manage Storage", { onNavigateTab(NavTab.STORAGE) }, height = 36.dp)
                                            }
                                        }

                                        DesktopWindowType.NONE -> Unit
                                    }
                                }
                            }
                        }

                        // Popup App Menu
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showAppMenu,
                            enter = fadeIn() + scaleIn(initialScale = 0.9f),
                            exit = fadeOut() + scaleOut(targetScale = 0.9f),
                            modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 50.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(190.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xF5101016))
                                    .border(1.dp, ZXColors.CardBorderGlow.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                AppMenuRow("GitHub Connector", Icons.Rounded.Hub, Color.White) { openDeskWindow(DesktopWindowType.GITHUB) }
                                AppMenuRow("VS Code Editor", Icons.Rounded.Code, ZXColors.Blue) {
                                    showAppMenu = false; onOpenFileInEditor("/home/zx/Projects/PyScript/main.py")
                                }
                                AppMenuRow("Terminal Emulator", Icons.Rounded.Terminal, Color(0xFF4ADE80)) { openDeskWindow(DesktopWindowType.TERMINAL) }
                                AppMenuRow("File Manager", Icons.Rounded.Folder, ZXColors.Amber) { openDeskWindow(DesktopWindowType.FILES) }
                                AppMenuRow("Toolchain Manager", Icons.Rounded.Build, ZXColors.Primary) { showAppMenu = false; onNavigateSub(SubScreen.TOOLCHAIN) }
                                AppMenuRow("Server Monitor", Icons.Rounded.Dns, ZXColors.Green) { openDeskWindow(DesktopWindowType.SYSTEM) }
                            }
                        }

                        // Floating Bottom Glass Dock
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xD8050507))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DockIconButton(Icons.Rounded.Apps, ZXColors.Primary, "Menu") { showAppMenu = !showAppMenu }
                            DockIconButton(Icons.Rounded.Hub, Color.White, "GitHub") { openDeskWindow(DesktopWindowType.GITHUB) }
                            DockIconButton(Icons.Rounded.Folder, ZXColors.Amber, "Files") { openDeskWindow(DesktopWindowType.FILES) }
                            DockIconButton(Icons.Rounded.Terminal, Color(0xFF4ADE80), "Term") { openDeskWindow(DesktopWindowType.TERMINAL) }
                            DockIconButton(Icons.Rounded.Language, ZXColors.Red, "Web") { openDeskWindow(DesktopWindowType.BROWSER) }
                        }
                    }
                }
            }

            if (x11Error != null && !fullscreen) {
                Text(x11Error!!, color = ZXColors.Amber, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
            }

            if (!fullscreen) {
                Spacer(modifier = Modifier.height(8.dp))
                ZXCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                    onClick = { if (x11Installed) startX11Session() else onNavigateSub(SubScreen.TOOLCHAIN) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.RocketLaunch, null, tint = ZXColors.Primary, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Full ZX Linux Desktop", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ZXColors.TextPrimary)
                            Text(
                                text = if (x11Installed) "Tap to launch X11 XFCE4 + noVNC" else "GitHub, VS Code & Terminal ready • Tap for X11",
                                fontSize = 10.sp, color = ZXColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ZXColors.Surface,
                        border = BorderStroke(1.dp, ZXColors.CardBorder),
                        modifier = Modifier.weight(1f).height(58.dp).bounceClickable(scaleDown = 0.94f) { fullscreen = true }
                    ) {
                        Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(Icons.Rounded.Fullscreen, "Fullscreen", tint = ZXColors.TextPrimary, modifier = Modifier.size(22.dp))
                            Text("Fullscreen", color = ZXColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isOnline) ZXColors.RedBg else ZXColors.GreenBg,
                        border = BorderStroke(1.dp, if (isOnline) ZXColors.Red.copy(alpha = 0.55f) else ZXColors.Green.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f).height(58.dp).bounceClickable(scaleDown = 0.94f) {
                            scope.launch {
                                if (isOnline) {
                                    useX11WebView = false; openWindow = DesktopWindowType.NONE; engine.disconnectDesktop()
                                } else {
                                    engine.connectDesktop(preferX11 = false)
                                }
                            }
                        }
                    ) {
                        Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(
                                Icons.Rounded.PowerSettingsNew,
                                if (isOnline) "Disconnect" else "Connect",
                                tint = if (isOnline) ZXColors.Red else ZXColors.Green,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = if (isOnline) "Disconnect" else "Connect",
                                color = if (isOnline) ZXColors.Red else ZXColors.Green,
                                fontSize = 11.sp, fontWeight = FontWeight.SemiBold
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
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xBB050507))
            ) {
                Icon(Icons.Rounded.FullscreenExit, "Exit Fullscreen", tint = Color.White)
            }
        }
    }
}

@Composable
private fun DesktopShortcutIcon(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(58.dp).bounceClickable(scaleDown = 0.88f, onClick = onClick).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xDD101016))
                .border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(21.dp))
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
    }
}

@Composable
private fun DockIconButton(icon: ImageVector, tint: Color, contentDesc: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(34.dp).bounceClickable(scaleDown = 0.85f, onClick = onClick)
            .clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDesc, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun AppMenuRow(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun X11NoVncWebView(url: String, onError: (String) -> Unit, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                setBackgroundColor(android.graphics.Color.parseColor("#06060A"))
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
                    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                        if (request?.isForMainFrame == true) {
                            onError("Could not connect to $url (${error?.description ?: "unreachable"})")
                        }
                    }
                }
                loadUrl(url)
            }
        },
        update = { wv -> if (wv.url != url) wv.loadUrl(url) },
        modifier = modifier
    )
}
