package com.zxlinux.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.ZXLinuxApp
import com.zxlinux.app.core.AnsiParser
import com.zxlinux.app.core.TermuxSessionInfo
import com.zxlinux.app.core.TermuxSessionManager
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.core.ZXLinuxService
import kotlinx.coroutines.launch

private val TermuxBlack = Color(0xFF000000)
private val TermuxDrawerBg = Color(0xFF1A1A1A)
private val TermuxDrawerCard = Color(0xFF262626)
private val TermuxGreen = Color(0xFF4CAF50)
private val TermuxKeyDivider = Color(0xFF2B2B2B)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TerminalScreen(
    engine: UbuntuEngine,
    onBack: () -> Unit,
    onExtractUbuntu: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ZXLinuxApp
    val sessionMgr: TermuxSessionManager = app.termuxSessionManager
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    val sessions by sessionMgr.sessions.collectAsState()
    val activeSessionId by sessionMgr.activeSessionId.collectAsState()
    val activeSession = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.firstOrNull()
    val fontSize by engine.prefs.terminalFontSize.collectAsState()
    val history by engine.prefs.commandHistory.collectAsState()
    val serviceRunning by ZXLinuxService.isRunning.collectAsState()
    val canRun = engine.canExecuteProot()

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val listState = rememberLazyListState()

    var input by remember { mutableStateOf("") }
    var ctrlLatched by remember { mutableStateOf(false) }
    var altLatched by remember { mutableStateOf(false) }
    var historyIdx by remember { mutableIntStateOf(-1) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSelectDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<TermuxSessionInfo?>(null) }
    var renameText by remember { mutableStateOf("") }

    fun copyAllOutput() {
        val all = activeSession?.lines?.joinToString("\n") { AnsiParser.stripAnsi(it.rawText) }.orEmpty()
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Termux Output", all))
        Toast.makeText(context, "Copied session output", Toast.LENGTH_SHORT).show()
    }

    fun pasteFromClipboard() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val pasted = cm?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        if (pasted.isBlank()) {
            Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
            return
        }
        input += pasted.replace("\r", "")
        Toast.makeText(context, "Pasted ${pasted.length} chars", Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(canRun) {
        sessionMgr.ensureDefaultSession()
    }

    LaunchedEffect(activeSession?.lines?.size, activeSessionId) {
        val sz = activeSession?.lines?.size ?: 0
        if (sz > 0) {
            listState.animateScrollToItem(sz - 1)
        }
    }

    fun submitInput() {
        val text = input
        input = ""
        historyIdx = -1
        if (ctrlLatched && text.length == 1) {
            ctrlLatched = false
            sessionMgr.sendCtrl(text[0])
            return
        }
        if (ctrlLatched && text.isEmpty()) {
            ctrlLatched = false
            sessionMgr.sendRawInput("\u0003")
            return
        }
        ctrlLatched = false
        altLatched = false
        sessionMgr.sendCommand(text)
    }

    // Authentic Termux Left Drawer — swipe from left edge OR tap [≡] extra key!
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = TermuxDrawerBg,
                drawerContentColor = Color.White,
                modifier = Modifier.width(250.dp).fillMaxHeight()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Drawer Top Title (matches Termux)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF121212))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("TERMUX", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                            Text("Sessions (${sessions.size})", color = TermuxGreen, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        IconButton(
                            onClick = {
                                scope.launch { drawerState.close() }
                                onBack()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.ArrowBackIosNew, "Back to Home", tint = Color(0xFFBDBDBD), modifier = Modifier.size(16.dp))
                        }
                    }

                    HorizontalDivider(color = TermuxKeyDivider)

                    // Active Sessions List (tap to switch, long-press to rename, × to close)
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        items(sessions, key = { it.id }) { sess ->
                            val selected = sess.id == activeSessionId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (selected) TermuxDrawerCard else Color.Transparent)
                                    .combinedClickable(
                                        onClick = {
                                            sessionMgr.switchSession(sess.id)
                                            scope.launch { drawerState.close() }
                                        },
                                        onLongClick = {
                                            renameTarget = sess
                                            renameText = sess.title
                                        }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (sess.running) TermuxGreen else Color(0xFF757575))
                                )
                                Text(
                                    sess.title,
                                    color = if (selected) Color.White else Color(0xFFBDBDBD),
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { sessionMgr.closeSession(sess.id) },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, "Close", tint = Color(0xFF888888), modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = TermuxKeyDivider)

                    // Quick Utility Row (Clear / Copy / History / Restart)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(onClick = {
                            sessionMgr.clearActiveSession()
                            scope.launch { drawerState.close() }
                        }) { Icon(Icons.Rounded.DeleteSweep, "Clear", tint = Color(0xFFCCCCCC), modifier = Modifier.size(19.dp)) }
                        IconButton(onClick = {
                            val all = activeSession?.lines?.joinToString("\n") { AnsiParser.stripAnsi(it.rawText) }.orEmpty()
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Termux Output", all))
                            Toast.makeText(context, "Copied session output", Toast.LENGTH_SHORT).show()
                        }) { Icon(Icons.Rounded.ContentCopy, "Copy", tint = Color(0xFFCCCCCC), modifier = Modifier.size(18.dp)) }
                        IconButton(onClick = {
                            showHistoryDialog = true
                            scope.launch { drawerState.close() }
                        }) { Icon(Icons.Rounded.History, "History", tint = Color(0xFFCCCCCC), modifier = Modifier.size(19.dp)) }
                        IconButton(onClick = {
                            sessionMgr.restartActiveSession()
                            scope.launch { drawerState.close() }
                        }) { Icon(Icons.Rounded.Refresh, "Restart", tint = Color(0xFFCCCCCC), modifier = Modifier.size(19.dp)) }
                    }

                    // Font Size Control
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Font Size", color = Color(0xFFAAAAAA), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "−",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(TermuxDrawerCard)
                                    .clickable { engine.prefs.setTerminalFontSize((fontSize - 1).coerceAtLeast(9)) }
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                            Text("$fontSize", color = TermuxGreen, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            Text(
                                "+",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(TermuxDrawerCard)
                                    .clickable { engine.prefs.setTerminalFontSize((fontSize + 1).coerceAtMost(22)) }
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // Authentic Termux Bottom Buttons: KEYBOARD | NEW SESSION
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch { drawerState.close() }
                                keyboard?.show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(4.dp),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Keyboard, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("KEYBOARD", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                sessionMgr.createNewSession()
                                scope.launch { drawerState.close() }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TermuxDrawerCard, contentColor = Color.White),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(4.dp),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = TermuxGreen, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("NEW SESSION", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }

                    // Wake Lock Button (mirrors official Termux notification/drawer!)
                    TextButton(
                        onClick = {
                            if (serviceRunning) {
                                ZXLinuxService.stop(context)
                                Toast.makeText(context, "Wake lock released", Toast.LENGTH_SHORT).show()
                            } else {
                                ZXLinuxService.start(context)
                                Toast.makeText(context, "Wake lock acquired", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            if (serviceRunning) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            null,
                            tint = if (serviceRunning) TermuxGreen else Color(0xFFCCCCCC),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (serviceRunning) "RELEASE WAKELOCK" else "ACQUIRE WAKELOCK",
                            color = if (serviceRunning) TermuxGreen else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    TextButton(
                        onClick = {
                            scope.launch { drawerState.close() }
                            onBack()
                        },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Text("← BACK TO HOME", color = Color(0xFF9E9E9E), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    ) {
        // Pure AMOLED Black Full-Screen Termux Terminal Canvas
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TermuxBlack)
                .imePadding()
        ) {
            if (!canRun) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Termux ARM64 Ready to Extract", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Unpacks official Termux bootstrap offline (~35 MB).", color = Color(0xFF9E9E9E), fontSize = 12.sp)
                        Button(
                            onClick = onExtractUbuntu,
                            colors = ButtonDefaults.buttonColors(containerColor = TermuxGreen, contentColor = Color.Black)
                        ) {
                            Text("Extract Termux Now", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                // Terminal Output Area — Selectable text (long-press any line for Copy/Select handles!)
                SelectionContainer(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .combinedClickable(
                                onClick = { keyboard?.show() },
                                onLongClick = { showMoreMenu = true }
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        items(activeSession?.lines.orEmpty(), key = { it.id }) { line ->
                            Text(
                                text = AnsiParser.parse(line.rawText),
                                color = if (line.isError) Color(0xFFFF6B6B) else Color.White,
                                fontSize = fontSize.sp,
                                lineHeight = (fontSize * 1.32f).sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                // Inline Authentic Termux Prompt Input Line
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TermuxBlack)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (ctrlLatched) "^" else "~ $ ",
                        color = if (ctrlLatched) Color(0xFFFFEB3B) else TermuxGreen,
                        fontSize = fontSize.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    BasicTextField(
                        value = input,
                        onValueChange = { newVal ->
                            if (ctrlLatched && newVal.length == 1 && input.isEmpty()) {
                                ctrlLatched = false
                                sessionMgr.sendCtrl(newVal[0])
                            } else {
                                input = newVal
                            }
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = fontSize.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitInput() }),
                        modifier = Modifier.weight(1f)
                    )
                    if (activeSession?.id != null && sessions.size > 1) {
                        Text(
                            "[${sessions.indexOfFirst { it.id == activeSessionId } + 1}/${sessions.size}]",
                            color = TermuxGreen.copy(alpha = 0.7f),
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.clickable { scope.launch { drawerState.open() } }.padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            // Authentic Termux Flat Extra Keys Bar with COPY / PASTE / SELECT
            HorizontalDivider(color = TermuxKeyDivider, thickness = 0.7.dp)
            Row(modifier = Modifier.fillMaxWidth().background(TermuxBlack)) {
                TermuxKey(label = "≡", modifier = Modifier.weight(1f)) { scope.launch { drawerState.open() } }
                TermuxKey(label = "ESC", modifier = Modifier.weight(1f)) { sessionMgr.sendRawInput("\u001B") }
                TermuxKey(label = "COPY", modifier = Modifier.weight(1f)) { copyAllOutput() }
                TermuxKey(label = "PASTE", modifier = Modifier.weight(1f)) { pasteFromClipboard() }
                TermuxKey(label = "SEL", modifier = Modifier.weight(1f)) { showSelectDialog = true }
                TermuxKey(label = "↑", modifier = Modifier.weight(1f)) {
                    if (history.isNotEmpty()) {
                        historyIdx = (historyIdx + 1).coerceAtMost(history.lastIndex)
                        input = history[historyIdx]
                    }
                }
                TermuxKey(label = "PGUP", modifier = Modifier.weight(1f)) {
                    scope.launch {
                        val cur = listState.firstVisibleItemIndex
                        listState.animateScrollToItem((cur - 12).coerceAtLeast(0))
                    }
                }
                TermuxKey(label = "MORE", modifier = Modifier.weight(1f)) { showMoreMenu = true }
            }
            HorizontalDivider(color = TermuxKeyDivider, thickness = 0.5.dp)
            Row(modifier = Modifier.fillMaxWidth().background(TermuxBlack)) {
                TermuxKey(label = "TAB", modifier = Modifier.weight(1f)) { sessionMgr.sendRawInput("\t") }
                TermuxKey(label = "CTRL", active = ctrlLatched, modifier = Modifier.weight(1f)) { ctrlLatched = !ctrlLatched }
                TermuxKey(label = "ALT", active = altLatched, modifier = Modifier.weight(1f)) { altLatched = !altLatched }
                TermuxKey(label = "/", modifier = Modifier.weight(1f)) { input += "/" }
                TermuxKey(label = "−", modifier = Modifier.weight(1f)) { input += "-" }
                TermuxKey(label = "↓", modifier = Modifier.weight(1f)) {
                    if (historyIdx > 0) {
                        historyIdx--
                        input = history[historyIdx]
                    } else {
                        historyIdx = -1
                        input = ""
                    }
                }
                TermuxKey(label = "PGDN", modifier = Modifier.weight(1f)) {
                    scope.launch {
                        val sz = activeSession?.lines?.size ?: 0
                        if (sz > 0) listState.animateScrollToItem((listState.firstVisibleItemIndex + 12).coerceAtMost(sz - 1))
                    }
                }
                TermuxKey(label = "|", modifier = Modifier.weight(1f)) { input += "|" }
            }
        }
    }

    // Authentic Termux Long-Press / MORE Context Menu
    if (showMoreMenu) {
        AlertDialog(
            onDismissRequest = { showMoreMenu = false },
            containerColor = TermuxDrawerBg,
            title = { Text("Termux Options", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = { showMoreMenu = false; showSelectDialog = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.SelectAll, null, tint = TermuxGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Select & Copy Text (Multi-line)", color = Color.White, modifier = Modifier.weight(1f))
                    }
                    TextButton(onClick = { showMoreMenu = false; copyAllOutput() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.ContentCopy, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Copy All Output", color = Color.White, modifier = Modifier.weight(1f))
                    }
                    TextButton(onClick = { showMoreMenu = false; pasteFromClipboard() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.ContentPaste, null, tint = TermuxGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Paste from Clipboard", color = Color.White, modifier = Modifier.weight(1f))
                    }
                    TextButton(onClick = { showMoreMenu = false; sessionMgr.clearActiveSession() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.DeleteSweep, null, tint = Color(0xFFFFB74D), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Terminal", color = Color.White, modifier = Modifier.weight(1f))
                    }
                    TextButton(onClick = { showMoreMenu = false; sessionMgr.restartActiveSession() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Refresh, null, tint = Color(0xFF90CAF9), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reset Session", color = Color.White, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMoreMenu = false }) { Text("Close", color = TermuxGreen) } }
        )
    }

    // Full Scrollback Selectable Text Modal (for smooth multi-screen drag selection + copy!)
    if (showSelectDialog) {
        val fullText = activeSession?.lines?.joinToString("\n") { AnsiParser.stripAnsi(it.rawText) }.orEmpty()
        AlertDialog(
            onDismissRequest = { showSelectDialog = false },
            containerColor = TermuxBlack,
            title = { Text("Select Text (Long-press)", color = TermuxGreen, fontFamily = FontFamily.Monospace, fontSize = 14.sp) },
            text = {
                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .background(Color(0xFF0E0E0E), RoundedCornerShape(8.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(
                            text = fullText.ifBlank { "(No output yet)" },
                            color = Color.White,
                            fontSize = fontSize.sp,
                            lineHeight = (fontSize * 1.35f).sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { copyAllOutput(); showSelectDialog = false }) {
                    Text("Copy All", color = TermuxGreen, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSelectDialog = false }) { Text("Close", color = Color(0xFFBDBDBD)) }
            }
        )
    }

    // Rename Session Dialog (triggered by long-pressing a session inside drawer)
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = TermuxDrawerBg,
            title = { Text("Rename Session", color = Color.White, fontFamily = FontFamily.Monospace) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    sessionMgr.renameSession(target.id, renameText)
                    renameTarget = null
                }) { Text("Save", color = TermuxGreen, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = Color(0xFFBDBDBD)) }
            }
        )
    }

    // History Dialog
    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            containerColor = TermuxDrawerBg,
            title = { Text("Command History", color = Color.White, fontFamily = FontFamily.Monospace) },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth().height(240.dp)) {
                    items(history) { cmd ->
                        Text(
                            cmd,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    input = cmd
                                    showHistoryDialog = false
                                }
                                .padding(vertical = 8.dp)
                        )
                        HorizontalDivider(color = TermuxKeyDivider)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("Close", color = TermuxGreen) }
            }
        )
    }
}

@Composable
private fun TermuxKey(
    label: String,
    active: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(34.dp)
            .background(if (active) TermuxGreen.copy(alpha = 0.25f) else TermuxBlack)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (active) TermuxGreen else Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
    }
}
