package com.zxlinux.app.ui.screens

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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.ViewInAr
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.ProjectItem
import com.zxlinux.app.core.ProjectRepository
import com.zxlinux.app.core.ProjectTemplate
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.theme.ZXColors

@Composable
fun ProjectsScreen(
    projectRepo: ProjectRepository,
    packInstalled: Boolean = true,
    onRunProject: (ProjectItem) -> Unit,
    onBrowseProject: (linuxPath: String) -> Unit
) {
    val context = LocalContext.current
    var projects by remember { mutableStateOf<List<ProjectItem>>(emptyList()) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var selectedTemplate by remember { mutableStateOf(ProjectTemplate.PYTHON) }
    var detailProject by remember { mutableStateOf<ProjectItem?>(null) }

    LaunchedEffect(refreshTick) {
        projects = projectRepo.listProjects()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.ViewInAr,
                    contentDescription = null,
                    tint = Color(0xFF60A5FA),
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Projects", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ZXColors.TextPrimary)
            }

            IconButton(
                onClick = {
                    newName = ""
                    showCreateDialog = true
                },
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ZXColors.Surface)
            ) {
                Icon(Icons.Rounded.Add, "New Project", tint = ZXColors.TextPrimary, modifier = Modifier.size(24.dp))
            }
        }

        // Projects List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(projects, key = { it.path }) { proj ->
                val locked = !packInstalled && (
                    proj.iconKey != "bash" ||
                        proj.runCmd.contains("python") ||
                        proj.runCmd.contains("node ") ||
                        proj.runCmd.contains("bot.py") ||
                        proj.runCmd.contains("http.server") ||
                        proj.runCmd.contains("gradle") ||
                        proj.runCmd.contains("zx-apk-build")
                    )
                ProjectCard(
                    project = proj,
                    locked = locked,
                    onClick = { detailProject = proj },
                    onRun = { onRunProject(proj) }
                )
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Create New Project", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        label = { Text("Project Name", color = ZXColors.TextSecondary) },
                        placeholder = { Text(selectedTemplate.folderHint, color = ZXColors.TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZXColors.PrimaryLight,
                            unfocusedBorderColor = ZXColors.CardBorder,
                            focusedTextColor = ZXColors.TextPrimary,
                            unfocusedTextColor = ZXColors.TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Template", color = ZXColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

                    ProjectTemplate.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { tpl ->
                                val active = tpl == selectedTemplate
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) ZXColors.Primary.copy(alpha = 0.25f) else ZXColors.SurfaceVariant,
                                    border = BorderStroke(1.dp, if (active) ZXColors.PrimaryLight else ZXColors.CardBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedTemplate = tpl }
                                ) {
                                    Text(
                                        text = tpl.label,
                                        color = if (active) Color.White else ZXColors.TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                ZXPrimaryButton(
                    text = "Create",
                    height = 38.dp,
                    onClick = {
                        projectRepo.createProject(newName, selectedTemplate)
                        showCreateDialog = false
                        refreshTick++
                        Toast.makeText(context, "Project created in /home/zx/Projects", Toast.LENGTH_SHORT).show()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel", color = ZXColors.TextSecondary)
                }
            }
        )
    }

    detailProject?.let { proj ->
        AlertDialog(
            onDismissRequest = { detailProject = null },
            containerColor = ZXColors.Surface,
            title = { Text(proj.name, color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Type: ${proj.templateType}", color = ZXColors.TextSecondary, fontSize = 13.sp)
                    Text("Main file: ${proj.mainFile}", color = ZXColors.TextSecondary, fontSize = 13.sp)
                    Text("Size: ${proj.sizeLabel}", color = ZXColors.TextSecondary, fontSize = 13.sp)
                    Text("Run cmd: ${proj.runCmd}", color = ZXColors.PrimaryLight, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ZXColors.SurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    detailProject = null
                                    onBrowseProject("/home/zx/Projects/${proj.name}")
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.FolderOpen, null, tint = Color(0xFF60A5FA), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Files", color = ZXColors.TextPrimary, fontSize = 12.sp)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ZXColors.RedBg,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    projectRepo.deleteProject(proj)
                                    detailProject = null
                                    refreshTick++
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = ZXColors.Red, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Delete", color = ZXColors.Red, fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                ZXPrimaryButton(
                    text = "Run",
                    height = 38.dp,
                    onClick = {
                        detailProject = null
                        onRunProject(proj)
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { detailProject = null }) {
                    Text("Close", color = ZXColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ProjectCard(
    project: ProjectItem,
    locked: Boolean = false,
    onClick: () -> Unit,
    onRun: () -> Unit
) {
    val icon = when (project.iconKey) {
        "cpp" -> Icons.Rounded.Code
        "game" -> Icons.Rounded.SportsEsports
        "web" -> Icons.Rounded.Language
        "bash" -> Icons.Rounded.Terminal
        else -> Icons.Rounded.Code
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ZXColors.Surface,
        border = BorderStroke(1.dp, if (locked) ZXColors.Amber.copy(alpha = 0.4f) else ZXColors.CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(project.colorHex).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(project.colorHex),
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    color = ZXColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (locked) "Install zx1.tar to run • ${project.sizeLabel}" else "${project.templateType} • ${project.sizeLabel}",
                    color = if (locked) ZXColors.Amber else ZXColors.TextSecondary,
                    fontSize = 12.sp
                )
            }

            IconButton(
                onClick = onRun,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (locked) ZXColors.Amber.copy(alpha = 0.16f) else ZXColors.Primary.copy(alpha = 0.2f))
            ) {
                Icon(
                    imageVector = if (locked) Icons.Rounded.Lock else Icons.Rounded.PlayArrow,
                    contentDescription = if (locked) "Locked — install zx1.tar" else "Run ${project.name}",
                    tint = if (locked) ZXColors.Amber else ZXColors.PrimaryLight,
                    modifier = Modifier.size(if (locked) 21.dp else 28.dp)
                )
            }
        }
    }
}
