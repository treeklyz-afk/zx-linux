package com.zxlinux.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.AppPreferences
import com.zxlinux.app.core.FileRepository
import com.zxlinux.app.ui.components.bounceClickable
import com.zxlinux.app.ui.theme.ZXColors

/**
 * VS Code Dark+ inspired Mobile Code Editor built directly into ZX Linux!
 * Features:
 *  - Real line-number gutter synced with editor scroll
 *  - Live syntax highlighting (.py, .cpp, .c, .js, .ts, .html, .css, .json, .sh, .md)
 *  - Dirty dot indicator, real save to Ubuntu rootfs, Find bar, font resize
 *  - Mobile coding symbol toolbar & 1-tap Run in Ubuntu Terminal!
 */
@Composable
fun CodeEditorScreen(
    linuxFilePath: String,
    fileRepo: FileRepository,
    prefs: AppPreferences,
    onBack: () -> Unit,
    onRunCommand: (String) -> Unit
) {
    val context = LocalContext.current
    val fontSize by prefs.editorFontSize.collectAsState()
    val showLineNumbers by prefs.editorLineNumbers.collectAsState()
    val tabSize by prefs.editorTabSize.collectAsState()

    var activePath by remember(linuxFilePath) { mutableStateOf(linuxFilePath) }
    var text by remember(activePath) { mutableStateOf("") }
    var savedText by remember(activePath) { mutableStateOf("") }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var newFileName by remember { mutableStateOf("") }

    val fileName = remember(activePath) { activePath.substringAfterLast("/") }
    val extension = remember(fileName) { fileName.substringAfterLast(".", "").lowercase() }
    val isDirty = text != savedText
    val lineCount = remember(text) { text.count { it == '\n' } + 1 }

    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()

    LaunchedEffect(activePath) {
        val loaded = fileRepo.readTextFile(activePath).getOrElse { "" }
        text = loaded
        savedText = loaded
    }

    fun saveCurrent() {
        fileRepo.writeTextFile(activePath, text)
            .onSuccess {
                savedText = text
                Toast.makeText(context, "Saved $fileName", Toast.LENGTH_SHORT).show()
            }
            .onFailure {
                Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    fun runCurrentFile() {
        if (isDirty) saveCurrent()
        val dir = activePath.substringBeforeLast("/", "/home/zx")
        val cmd = when (extension) {
            "py" -> "cd \"$dir\" && python3 -u \"$fileName\""
            "cpp", "cc" -> "cd \"$dir\" && g++ -O2 \"$fileName\" -o /tmp/zx_out && /tmp/zx_out"
            "c" -> "cd \"$dir\" && gcc -O2 \"$fileName\" -o /tmp/zx_out && /tmp/zx_out"
            "js" -> "cd \"$dir\" && node \"$fileName\""
            "sh" -> "cd \"$dir\" && bash \"$fileName\""
            "html" -> "cd \"$dir\" && python3 -m http.server 8080"
            else -> "cd \"$dir\" && cat \"$fileName\""
        }
        onRunCommand(cmd)
    }

    val highlighter = remember(extension) { SyntaxHighlightTransformation(extension) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0E))
            .imePadding()
    ) {
        // Top IDE Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF13131A))
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = ZXColors.TextPrimary, modifier = Modifier.size(17.dp))
                }
                Icon(Icons.Rounded.Code, null, tint = ZXColors.Primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = fileName,
                            color = ZXColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isDirty) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(ZXColors.PrimaryLight)
                            )
                        }
                    }
                    Text(
                        text = activePath,
                        color = ZXColors.TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showFindBar = !showFindBar }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Search, "Find", tint = ZXColors.TextSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { showNewFileDialog = true }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Add, "New File", tint = ZXColors.TextSecondary, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = { saveCurrent() }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Rounded.Save,
                        "Save",
                        tint = if (isDirty) ZXColors.Primary else ZXColors.Green,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(34.dp)
                        .bounceClickable(scaleDown = 0.9f) { runCurrentFile() }
                        .clip(RoundedCornerShape(9.dp))
                        .background(ZXColors.Green.copy(alpha = 0.2f))
                        .border(1.dp, ZXColors.Green.copy(alpha = 0.6f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, "Run", tint = ZXColors.Green, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Active Tab Strip + Font Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0E0E14))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF1A1A24))
                    .border(1.dp, ZXColors.Primary.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${extension.uppercase().ifEmpty { "TXT" }}  •  $lineCount lines",
                    color = ZXColors.PrimaryLight,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { prefs.setEditorFontSize(fontSize - 1) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.TextDecrease, "Smaller", tint = ZXColors.TextSecondary, modifier = Modifier.size(16.dp))
                }
                Text("${fontSize}sp", color = ZXColors.TextMuted, fontSize = 10.sp)
                IconButton(onClick = { prefs.setEditorFontSize(fontSize + 1) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.TextIncrease, "Larger", tint = ZXColors.TextSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Find Bar
        if (showFindBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF15151E))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val matches = remember(text, findQuery) {
                    if (findQuery.isEmpty()) 0 else Regex(Regex.escape(findQuery), RegexOption.IGNORE_CASE).findAll(text).count()
                }
                BasicTextField(
                    value = findQuery,
                    onValueChange = { findQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                    cursorBrush = SolidColor(ZXColors.Primary),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ZXColors.BackgroundDeep)
                        .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    decorationBox = { inner ->
                        Box {
                            if (findQuery.isEmpty()) Text("Find in file...", color = ZXColors.TextMuted, fontSize = 12.sp)
                            inner()
                        }
                    }
                )
                Text("$matches", color = ZXColors.PrimaryLight, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                IconButton(onClick = { showFindBar = false; findQuery = "" }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, "Close", tint = ZXColors.TextSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Main Code Editor Viewport with Line Numbers Gutter
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF0A0A0E))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(verticalScroll)
                    .padding(vertical = 8.dp)
            ) {
                if (showLineNumbers) {
                    Column(
                        modifier = Modifier
                            .width(42.dp)
                            .fillMaxHeight()
                            .background(Color(0xFF0E0E14))
                            .padding(end = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        for (i in 1..lineCount) {
                            Text(
                                text = "$i",
                                color = ZXColors.TextMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = fontSize.sp,
                                lineHeight = (fontSize + 5).sp
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(horizontalScroll)
                        .padding(horizontal = 10.dp)
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        textStyle = TextStyle(
                            color = Color(0xFFE4E4E7),
                            fontFamily = FontFamily.Monospace,
                            fontSize = fontSize.sp,
                            lineHeight = (fontSize + 5).sp
                        ),
                        cursorBrush = SolidColor(ZXColors.Primary),
                        visualTransformation = highlighter,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Quick Coding Symbols Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF13131A))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val tabStr = " ".repeat(tabSize)
            val symbols = listOf(
                "TAB" to tabStr,
                "{" to "{",
                "}" to "}",
                "(" to "(",
                ")" to ")",
                "[" to "[",
                "]" to "]",
                "\"" to "\"",
                "'" to "'",
                ":" to ":",
                ";" to ";",
                "=" to " = ",
                "#" to "# ",
                "//" to "// ",
                "->" to " -> ",
                "def " to "def ",
                "print()" to "print()"
            )
            symbols.forEach { (label, insert) ->
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = ZXColors.SurfaceVariant,
                    border = BorderStroke(1.dp, ZXColors.CardBorder),
                    modifier = Modifier.bounceClickable(scaleDown = 0.9f) { text += insert }
                ) {
                    Text(
                        text = label,
                        color = ZXColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }

    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("New File", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newFileName,
                    onValueChange = { newFileName = it },
                    singleLine = true,
                    placeholder = { Text("app.py", color = ZXColors.TextMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZXColors.Primary,
                        unfocusedBorderColor = ZXColors.CardBorder,
                        focusedTextColor = ZXColors.TextPrimary,
                        unfocusedTextColor = ZXColors.TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val parent = activePath.substringBeforeLast("/", "/home/zx")
                    fileRepo.createFile(parent, newFileName, "")
                        .onSuccess {
                            val clean = newFileName.trim().replace("/", "_")
                            activePath = "$parent/$clean"
                            showNewFileDialog = false
                            newFileName = ""
                        }
                }) {
                    Text("Create", color = ZXColors.Primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) {
                    Text("Cancel", color = ZXColors.TextSecondary)
                }
            }
        )
    }
}

private class SyntaxHighlightTransformation(private val ext: String) : VisualTransformation {
    private val keywordColor = Color(0xFFFB923C)   // Flame Orange
    private val stringColor = Color(0xFF4ADE80)    // Green
    private val commentColor = Color(0xFF6B7280)   // Muted Gray
    private val numberColor = Color(0xFFFACC15)    // Yellow
    private val typeColor = Color(0xFF38BDF8)      // Sky Blue

    private val keywords = when (ext) {
        "py" -> setOf(
            "def", "class", "import", "from", "return", "if", "elif", "else", "for", "while",
            "try", "except", "finally", "with", "as", "pass", "break", "continue", "and",
            "or", "not", "in", "is", "None", "True", "False", "lambda", "async", "await", "yield"
        )
        "cpp", "c", "h", "cc" -> setOf(
            "int", "float", "double", "char", "void", "bool", "auto", "const", "return", "if",
            "else", "for", "while", "switch", "case", "break", "class", "struct", "public",
            "private", "namespace", "using", "std", "include", "true", "false", "nullptr"
        )
        "js", "ts" -> setOf(
            "const", "let", "var", "function", "return", "if", "else", "for", "while", "class",
            "import", "export", "from", "async", "await", "try", "catch", "true", "false", "null"
        )
        "sh", "bash" -> setOf(
            "if", "then", "else", "fi", "for", "in", "do", "done", "while", "case", "esac",
            "echo", "export", "cd", "ls", "mkdir", "rm", "exit", "function", "local"
        )
        else -> emptySet()
    }

    private val tokenRegex = Regex(
        """(#[^\n]*|//[^\n]*|"([^"\\]|\\.)*"|'([^'\\]|\\.)*'|\b\d+(\.\d+)?\b|\b[A-Za-z_][A-Za-z0-9_]*\b)"""
    )

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val highlighted = buildAnnotatedString {
            append(raw)
            if (raw.length > 32_000) return@buildAnnotatedString // keep huge files blazing fast
            for (m in tokenRegex.findAll(raw)) {
                val tok = m.value
                val style = when {
                    tok.startsWith("#") && ext in setOf("py", "sh", "bash", "yml", "yaml") ->
                        SpanStyle(color = commentColor)
                    tok.startsWith("//") && ext !in setOf("py", "sh", "bash") ->
                        SpanStyle(color = commentColor)
                    tok.startsWith("\"") || tok.startsWith("'") ->
                        SpanStyle(color = stringColor)
                    tok[0].isDigit() ->
                        SpanStyle(color = numberColor)
                    tok in keywords ->
                        SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold)
                    tok in setOf("print", "console", "std", "main", "String", "List", "dict", "json", "os") ->
                        SpanStyle(color = typeColor)
                    else -> null
                }
                if (style != null) {
                    addStyle(style, m.range.first, m.range.last + 1)
                }
            }
        }
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}
