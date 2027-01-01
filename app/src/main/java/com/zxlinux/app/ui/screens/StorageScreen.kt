package com.zxlinux.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.AppPreferences
import com.zxlinux.app.core.ProjectRepository
import com.zxlinux.app.core.StorageAnalyzer
import com.zxlinux.app.core.StorageStats
import com.zxlinux.app.ui.components.StorageDonutChart
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.launch

@Composable
fun StorageScreen(
    analyzer: StorageAnalyzer,
    prefs: AppPreferences,
    onExportBackup: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cloudSync by prefs.cloudSyncEnabled.collectAsState()

    var stats by remember { mutableStateOf(StorageStats()) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var showManageDialog by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTick) {
        stats = analyzer.analyze()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.PieChart, null, tint = ZXColors.PrimaryLight, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text("Storage", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ZXColors.TextPrimary)
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Donut Chart + Legend Row (matching mockup)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StorageDonutChart(
                categories = stats.categories,
                centerValue = ProjectRepository.formatSize(stats.totalUsedBytes),
                centerSubtitle = "/ 20 GB",
                modifier = Modifier.size(164.dp)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                stats.categories.forEach { cat ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(cat.colorHex))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(cat.label, color = ZXColors.TextPrimary, fontSize = 13.sp)
                        }
                        Text(
                            text = ProjectRepository.formatSize(cat.bytes),
                            color = ZXColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        // Quota / Device Free Space Banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ZXColors.GreenBg)
                .border(1.dp, ZXColors.GreenBorder.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Rounded.CheckCircle, null, tint = ZXColors.Green, modifier = Modifier.size(28.dp))
            Column {
                Text(
                    text = "Local ZX Linux Storage Ready",
                    color = ZXColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Device Free: ${ProjectRepository.formatSize(stats.deviceFreeBytes)} • Offline Backup Available",
                    color = ZXColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        ZXPrimaryButton(
            text = "Manage Storage",
            onClick = { showManageDialog = true },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Sync with Cloud / Backup Toggle Card
        ZXCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = onExportBackup
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Cloud, null, tint = ZXColors.Blue, modifier = Modifier.size(24.dp))
                    Column {
                        Text("Sync with Cloud", color = ZXColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Tap to export /home/zx zip backup", color = ZXColors.TextSecondary, fontSize = 11.sp)
                    }
                }
                Switch(
                    checked = cloudSync,
                    onCheckedChange = { prefs.setCloudSyncEnabled(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = ZXColors.Primary,
                        uncheckedTrackColor = ZXColors.SurfaceElevated
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showManageDialog) {
        AlertDialog(
            onDismissRequest = { showManageDialog = false },
            containerColor = ZXColors.Surface,
            title = { Text("Manage Storage", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CleanupActionRow(
                        title = "Clean APT Cache",
                        subtitle = ProjectRepository.formatSize(stats.aptCacheBytes),
                        onClick = {
                            scope.launch {
                                val freed = analyzer.cleanAptCache()
                                Toast.makeText(context, "Freed ${ProjectRepository.formatSize(freed)}", Toast.LENGTH_SHORT).show()
                                refreshTick++
                            }
                        }
                    )
                    CleanupActionRow(
                        title = "Clean Temp Files (/tmp)",
                        subtitle = ProjectRepository.formatSize(stats.tmpBytes),
                        onClick = {
                            scope.launch {
                                val freed = analyzer.cleanTempFiles()
                                Toast.makeText(context, "Freed ${ProjectRepository.formatSize(freed)}", Toast.LENGTH_SHORT).show()
                                refreshTick++
                            }
                        }
                    )
                    CleanupActionRow(
                        title = "Clear Downloads",
                        subtitle = ProjectRepository.formatSize(stats.downloadsBytes),
                        onClick = {
                            scope.launch {
                                val freed = analyzer.cleanDownloads()
                                Toast.makeText(context, "Freed ${ProjectRepository.formatSize(freed)}", Toast.LENGTH_SHORT).show()
                                refreshTick++
                            }
                        }
                    )
                    ZXPrimaryButton(
                        text = "Optimize Storage (All Caches)",
                        height = 40.dp,
                        onClick = {
                            scope.launch {
                                val freed = analyzer.cleanAptCache() + analyzer.cleanTempFiles()
                                Toast.makeText(context, "Optimized! Freed ${ProjectRepository.formatSize(freed)}", Toast.LENGTH_SHORT).show()
                                refreshTick++
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showManageDialog = false }) {
                    Text("Close", color = ZXColors.PrimaryLight)
                }
            }
        )
    }
}

@Composable
private fun CleanupActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ZXColors.SurfaceVariant,
        border = BorderStroke(1.dp, ZXColors.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = ZXColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = ZXColors.TextSecondary, fontSize = 11.sp)
            }
            TextButton(onClick = onClick) {
                Icon(Icons.Rounded.DeleteSweep, null, tint = ZXColors.Amber, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clean", color = ZXColors.Amber, fontSize = 12.sp)
            }
        }
    }
}
