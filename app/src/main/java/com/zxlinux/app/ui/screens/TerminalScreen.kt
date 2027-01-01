package com.zxlinux.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.AnsiParser
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.core.ZXLinuxService
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.components.ZXStatusPill
import com.zxlinux.app.ui.components.bounceClickable
import com.zxlinux.app.ui.theme.ZXColors

@Composable
fun TerminalScreen(
    engine: UbuntuEngine,
    onBack: () -> Unit,
    onExtractUbuntu: () -> Unit
) {
    val context = LocalContext.current
    val lines by engine.terminalLines.collectAsState()
    val running by engine.shellRunning.collectAsState()
    val selectedShell by engine.selectedShell.collectAsState()
    val fontSize by engine.prefs.terminalFontSize.collectAsState()
    val history by engine.prefs.commandHistory.collectAsState()
    val serviceRunning by ZXLinuxService.isRunning.collectAsState()
    val canRun = engine.canExecuteProot()

    var input by remember { mutableStateOf("") }
    var showShellMenu by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(canRun) {
        engine.ensureShellStarted()
    }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.size - 1)
        }
    }

    fun submitCommand() {
        val cmd = input
        input = ""
        engine.sendCommand(cmd)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
            .imePadding()
    ) {
        // Header with quick Background Service button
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
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ZXColors.Primary.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Terminal, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Terminal", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ZXColors.TextPrimary)
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = if (serviceRunning) ZXColors.GreenBg else ZXColors.Surface,
                border = BorderStroke(1.dp, if (serviceRunning) ZXColors.GreenBorder else ZXColors.CardBorder),
                modifier = Modifier
                    .padding(end = 6.dp)
                    .bounceClickable { ZXLinuxService.toggle(context) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Dns,
                        null,
                        tint = if (serviceRunning) ZXColors.Green else ZXColors.TextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (serviceRunning) "BG On" else "BG Off",
                        color = if (serviceRunning) ZXColors.Green else ZXColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        // Shell Selector + Status Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ZXColors.Surface,
                    border = BorderStroke(1.dp, ZXColors.CardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showShellMenu = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = selectedShell.label,
                            color = ZXColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = ZXColors.TextSecondary, modifier = Modifier.size(17.dp))
                    }
                }
                DropdownMenu(
                    expanded = showShellMenu,
                    onDismissRequest = { showShellMenu = false },
                    modifier = Modifier.background(ZXColors.SurfaceElevated)
                ) {
                    engine.shellOptions.forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt.label, color = ZXColors.TextPrimary) },
                            onClick = { showShellMenu = false; engine.selectShell(opt) }
                        )
                    }
                }
            }

            ZXStatusPill(
                text = if (running) "Running" else "Offline",
                isOnline = running
            )
        }

        // One-tap Extract ZX Linux Banner when not ready
        if (!canRun && engine.bootstrap.hasBundledRootfs()) {
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                ZXPrimaryButton(
                    text = "Extract ZX Linux Now",
                    height = 40.dp,
                    onClick = onExtractUbuntu,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Terminal Output Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ZXColors.BackgroundDeep)
                .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(14.dp))
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(lines, key = { it.id }) { line ->
                    val parsed = remember(line.rawText, line.isError) {
                        AnsiParser.parse(
                            line.rawText,
                            if (line.isError) ZXColors.Red else Color(0xFFE5E7EB)
                        )
                    }
                    Text(
                        text = parsed,
                        fontFamily = FontFamily.Monospace,
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize + 4).sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Termux++ Extra Keys Bar for effortless mobile typing & heavy downloads
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val extraKeys = listOf(
                "CTRL+C" to { engine.sendCtrlC() },
                "CTRL+D" to { engine.sendRawInput("\u0004") },
                "TAB" to { engine.sendRawInput("\t") },
                "ESC" to { engine.sendRawInput("\u001B") },
                "↑" to { history.firstOrNull()?.let { input = it } ?: Unit },
                "pkg i " to { input = "pkg install " },
                "pip " to { input = "pkg pip " },
                "npm " to { input = "pkg npm " },
                "yt-dlp " to { input = "zx-video " },
                "bgdl " to { input = "zx-bg-dl " },
                "zx-get " to { input = "zx-get " },
                "storage" to { engine.sendCommand("termux-setup-storage") },
                "clone " to { input = "pkg clone " },
                "fix" to { engine.sendCommand("pkg fix") },
                "apt up" to { engine.sendCommand("pkg update") },
                "gh " to { input = "gh " },
                "push" to { engine.sendCommand("zx-gh-push") },
                "apk" to { engine.sendCommand("zx-apk-build") },
                "~" to { input += "~" },
                "/" to { input += "/" },
                "-" to { input += "-" },
                "|" to { input += "|" },
                "neofetch" to { engine.sendCommand("neofetch") },
                "ls -la" to { engine.sendCommand("ls -la") }
            )
            extraKeys.forEach { (label, action) ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ZXColors.SurfaceVariant,
                    border = BorderStroke(1.dp, ZXColors.CardBorder),
                    modifier = Modifier.bounceClickable(scaleDown = 0.9f, onClick = action)
                ) {
                    Text(
                        text = label,
                        color = ZXColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Command Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ZXColors.Surface,
                border = BorderStroke(1.dp, ZXColors.CardBorder),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedShell.asRoot) "#" else "$",
                        color = if (selectedShell.asRoot) ZXColors.Red else ZXColors.Green,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = ZXColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        ),
                        cursorBrush = SolidColor(ZXColors.PrimaryLight),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitCommand() }),
                        decorationBox = { inner ->
                            Box {
                                if (input.isEmpty()) {
                                    Text("Type command...", color = ZXColors.TextMuted, fontSize = 13.sp)
                                }
                                inner()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .bounceClickable(scaleDown = 0.9f) { submitCommand() }
                    .clip(RoundedCornerShape(12.dp))
                    .background(ZXColors.Primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Send, "Send", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }

        // Quick Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            TermActionChip("Clear", Icons.Rounded.DeleteSweep, Modifier.weight(1f)) { engine.clearTerminal() }
            TermActionChip("History", Icons.Rounded.History, Modifier.weight(1f)) { showHistoryDialog = true }
            TermActionChip("Resize", Icons.Rounded.OpenInFull, Modifier.weight(1f)) {
                val next = when {
                    fontSize < 12 -> 12
                    fontSize < 14 -> 14
                    fontSize < 16 -> 16
                    else -> 10
                }
                engine.prefs.setTerminalFontSize(next)
                Toast.makeText(context, "Font size: ${next}sp", Toast.LENGTH_SHORT).show()
            }
            Box(modifier = Modifier.weight(1f)) {
                TermActionChip("More", Icons.Rounded.MoreHoriz, Modifier.fillMaxWidth()) { showMoreMenu = true }
                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                    modifier = Modifier.background(ZXColors.SurfaceElevated)
                ) {
                    DropdownMenuItem(
                        text = { Text("Run neofetch", color = ZXColors.TextPrimary) },
                        onClick = { showMoreMenu = false; engine.sendCommand("neofetch") }
                    )
                    DropdownMenuItem(
                        text = { Text("Run zx-info", color = ZXColors.TextPrimary) },
                        onClick = { showMoreMenu = false; engine.sendCommand("zx-info") }
                    )
                    DropdownMenuItem(
                        text = { Text("Copy Output", color = ZXColors.TextPrimary) },
                        onClick = {
                            showMoreMenu = false
                            val text = lines.joinToString("\n") { AnsiParser.stripAnsi(it.rawText) }
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("ZX Terminal", text))
                            Toast.makeText(context, "Copied terminal output", Toast.LENGTH_SHORT).show()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Restart Shell", color = ZXColors.PrimaryLight) },
                        onClick = { showMoreMenu = false; engine.restartShell() }
                    )
                    DropdownMenuItem(
                        text = { Text("Re-extract ZX Linux", color = ZXColors.Amber) },
                        onClick = { showMoreMenu = false; onExtractUbuntu() }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Command History", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(240.dp)) {
                    items(history) { cmd ->
                        Text(
                            text = "$ $cmd",
                            color = ZXColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    showHistoryDialog = false
                                    input = cmd
                                }
                                .padding(vertical = 9.dp, horizontal = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) {
                    Text("Close", color = ZXColors.PrimaryLight)
                }
            },
            dismissButton = {
                TextButton(onClick = { engine.prefs.clearHistory() }) {
                    Text("Clear", color = ZXColors.Red)
                }
            }
        )
    }
}

@Composable
private fun TermActionChip(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ZXColors.Surface,
        border = BorderStroke(1.dp, ZXColors.CardBorder),
        modifier = modifier
            .height(46.dp)
            .bounceClickable(scaleDown = 0.92f, onClick = onClick)
            .clip(RoundedCornerShape(10.dp))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, label, tint = ZXColors.TextSecondary, modifier = Modifier.size(16.dp))
            Text(label, color = ZXColors.TextSecondary, fontSize = 9.sp, maxLines = 1, softWrap = false)
        }
    }
}
