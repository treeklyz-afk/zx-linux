package com.zxlinux.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.FileNode
import com.zxlinux.app.core.FileRepository
import com.zxlinux.app.core.ProjectRepository
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@Composable
fun FilesScreen(
    engine: UbuntuEngine,
    fileRepo: FileRepository,
    initialPath: String = "/home/zx",
    refreshSignal: Int = 0,
    onBack: () -> Unit,
    onRequestUpload: (currentLinuxPath: String) -> Unit,
    onOpenInTerminal: (linuxPath: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val showHidden by engine.prefs.showHiddenFiles.collectAsState()

    var currentPath by remember(initialPath) { mutableStateOf(initialPath) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<FileNode>>(emptyList()) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var showTopMenu by remember { mutableStateOf(false) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var createAsFile by remember { mutableStateOf(false) }

    var renameTarget by remember { mutableStateOf<FileNode?>(null) }
    var renameValue by remember { mutableStateOf("") }

    var editingFile by remember { mutableStateOf<FileNode?>(null) }
    var editingContent by remember { mutableStateOf("") }

    LaunchedEffect(currentPath, showHidden, query, refreshTick, refreshSignal) {
        items = fileRepo.listDirectory(currentPath, showHidden = showHidden, query = query)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (currentPath != "/home/zx" && currentPath != "/") {
                        currentPath = currentPath.substringBeforeLast("/", "/").ifEmpty { "/" }
                    } else {
                        onBack()
                    }
                }) {
                    Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = ZXColors.TextPrimary, modifier = Modifier.size(20.dp))
                }
                Icon(Icons.Rounded.Folder, null, tint = Color(0xFF60A5FA), modifier = Modifier.size(26.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Files", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ZXColors.TextPrimary)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) query = ""
                }) {
                    Icon(
                        if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = ZXColors.TextPrimary
                    )
                }
                Box {
                    IconButton(onClick = { showTopMenu = true }) {
                        Icon(Icons.Rounded.MoreVert, "More", tint = ZXColors.TextPrimary)
                    }
                    DropdownMenu(
                        expanded = showTopMenu,
                        onDismissRequest = { showTopMenu = false },
                        modifier = Modifier.background(ZXColors.SurfaceElevated)
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (showHidden) "Hide dotfiles" else "Show hidden files", color = ZXColors.TextPrimary) },
                            onClick = { showTopMenu = false; engine.prefs.setShowHiddenFiles(!showHidden) }
                        )
                        DropdownMenuItem(
                            text = { Text("Go to /home/zx", color = ZXColors.TextPrimary) },
                            onClick = { showTopMenu = false; currentPath = "/home/zx" }
                        )
                        DropdownMenuItem(
                            text = { Text("Go to / (Root)", color = ZXColors.TextPrimary) },
                            onClick = { showTopMenu = false; currentPath = "/" }
                        )
                        DropdownMenuItem(
                            text = { Text("Open in Terminal", color = ZXColors.PrimaryLight) },
                            onClick = { showTopMenu = false; onOpenInTerminal(currentPath) }
                        )
                        DropdownMenuItem(
                            text = { Text("Refresh", color = ZXColors.TextPrimary) },
                            onClick = { showTopMenu = false; refreshTick++ }
                        )
                    }
                }
            }
        }

        if (searchOpen) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search in $currentPath...", color = ZXColors.TextMuted) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ZXColors.PrimaryLight,
                    unfocusedBorderColor = ZXColors.CardBorder,
                    focusedTextColor = ZXColors.TextPrimary,
                    unfocusedTextColor = ZXColors.TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }

        // Path Breadcrumb Bar
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ZXColors.Surface,
            border = BorderStroke(1.dp, ZXColors.CardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.ChevronRight, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = currentPath,
                    color = ZXColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // File List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (items.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (query.isNotEmpty()) "No matching files" else "Folder is empty",
                            color = ZXColors.TextMuted,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                items(items, key = { it.relativeToRootfs }) { node ->
                    FileRowItem(
                        node = node,
                        onClick = {
                            if (node.isDirectory) {
                                currentPath = node.relativeToRootfs
                            } else {
                                editingContent = fileRepo.readTextFile(node.relativeToRootfs).getOrElse { "" }
                                editingFile = node
                            }
                        },
                        onRename = {
                            renameValue = node.name
                            renameTarget = node
                        },
                        onCopyPath = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Path", node.relativeToRootfs))
                            Toast.makeText(context, "Copied: ${node.relativeToRootfs}", Toast.LENGTH_SHORT).show()
                        },
                        onOpenTerminal = { onOpenInTerminal(if (node.isDirectory) node.relativeToRootfs else currentPath) },
                        onDelete = {
                            fileRepo.delete(node.relativeToRootfs)
                                .onSuccess {
                                    refreshTick++
                                    Toast.makeText(context, "Deleted ${node.name}", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure {
                                    Toast.makeText(context, it.message ?: "Delete failed", Toast.LENGTH_SHORT).show()
                                }
                        }
                    )
                }
            }
        }

        // Bottom Buttons: Upload • New Folder
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ZXColors.Surface,
                border = BorderStroke(1.dp, ZXColors.CardBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onRequestUpload(currentPath) }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Upload, "Upload", tint = ZXColors.PrimaryLight, modifier = Modifier.size(22.dp))
                    Text("Upload", color = ZXColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF1F1642),
                border = BorderStroke(1.dp, ZXColors.CardBorderGlow.copy(alpha = 0.7f)),
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        createAsFile = false
                        newFolderName = ""
                        showNewFolderDialog = true
                    }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Add, "New Folder", tint = ZXColors.PrimaryLight, modifier = Modifier.size(22.dp))
                    Text("New Folder", color = ZXColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = ZXColors.Surface,
            title = {
                Text(
                    if (createAsFile) "Create New File" else "Create New Folder",
                    color = ZXColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { createAsFile = false }) {
                            Text("Folder", color = if (!createAsFile) ZXColors.PrimaryLight else ZXColors.TextMuted)
                        }
                        TextButton(onClick = { createAsFile = true }) {
                            Text("File", color = if (createAsFile) ZXColors.PrimaryLight else ZXColors.TextMuted)
                        }
                    }
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        singleLine = true,
                        placeholder = { Text(if (createAsFile) "script.py" else "MyFolder", color = ZXColors.TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZXColors.PrimaryLight,
                            unfocusedBorderColor = ZXColors.CardBorder,
                            focusedTextColor = ZXColors.TextPrimary,
                            unfocusedTextColor = ZXColors.TextPrimary
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = if (createAsFile) {
                        fileRepo.createFile(currentPath, newFolderName)
                    } else {
                        fileRepo.createFolder(currentPath, newFolderName)
                    }
                    res.onSuccess {
                        showNewFolderDialog = false
                        refreshTick++
                    }.onFailure {
                        Toast.makeText(context, it.message ?: "Error", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("Create", color = ZXColors.PrimaryLight, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text("Cancel", color = ZXColors.TextSecondary)
                }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = ZXColors.Surface,
            title = { Text("Rename", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZXColors.PrimaryLight,
                        unfocusedBorderColor = ZXColors.CardBorder,
                        focusedTextColor = ZXColors.TextPrimary,
                        unfocusedTextColor = ZXColors.TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    fileRepo.rename(target.relativeToRootfs, renameValue)
                    renameTarget = null
                    refreshTick++
                }) {
                    Text("Save", color = ZXColors.PrimaryLight)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = ZXColors.TextSecondary)
                }
            }
        )
    }

    editingFile?.let { file ->
        AlertDialog(
            onDismissRequest = { editingFile = null },
            containerColor = ZXColors.Surface,
            title = { Text(file.name, color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold, maxLines = 1) },
            text = {
                OutlinedTextField(
                    value = editingContent,
                    onValueChange = { editingContent = it },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = ZXColors.TextPrimary
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZXColors.PrimaryLight,
                        unfocusedBorderColor = ZXColors.CardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                )
            },
            confirmButton = {
                ZXPrimaryButton(
                    text = "Save",
                    height = 38.dp,
                    onClick = {
                        scope.launch {
                            fileRepo.writeTextFile(file.relativeToRootfs, editingContent)
                                .onSuccess { Toast.makeText(context, "Saved ${file.name}", Toast.LENGTH_SHORT).show() }
                                .onFailure { Toast.makeText(context, "Save failed", Toast.LENGTH_SHORT).show() }
                            editingFile = null
                            refreshTick++
                        }
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { editingFile = null }) {
                    Text("Close", color = ZXColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun FileRowItem(
    node: FileNode,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onCopyPath: () -> Unit,
    onOpenTerminal: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (node.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
            contentDescription = null,
            tint = if (node.isDirectory) Color(0xFF60A5FA) else ZXColors.PrimaryLight,
            modifier = Modifier.size(34.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = node.name,
                color = ZXColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (node.isDirectory) "${node.itemCount} items" else ProjectRepository.formatSize(node.sizeBytes),
                color = ZXColors.TextSecondary,
                fontSize = 12.sp
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Rounded.MoreVert, "Options", tint = ZXColors.TextSecondary, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.background(ZXColors.SurfaceElevated)
            ) {
                DropdownMenuItem(
                    text = { Text("Rename", color = ZXColors.TextPrimary) },
                    onClick = { menuExpanded = false; onRename() }
                )
                DropdownMenuItem(
                    text = { Text("Copy Path", color = ZXColors.TextPrimary) },
                    onClick = { menuExpanded = false; onCopyPath() }
                )
                DropdownMenuItem(
                    text = { Text("Open in Terminal", color = ZXColors.PrimaryLight) },
                    onClick = { menuExpanded = false; onOpenTerminal() }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = ZXColors.Red) },
                    onClick = { menuExpanded = false; onDelete() }
                )
            }
        }
    }
}
