package com.zxlinux.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.ErrorLogManager
import com.zxlinux.app.ui.theme.ZXColors

@Composable
fun ErrorLogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val entries by ErrorLogManager.entries.collectAsState()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZXColors.Surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.BugReport, null, tint = ZXColors.Red, modifier = Modifier.size(22.dp))
                Text(
                    text = "Error Logs (${entries.size})",
                    color = ZXColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            }
        },
        text = {
            if (entries.isEmpty()) {
                Text(
                    text = "No errors recorded. Everything is running cleanly!",
                    color = ZXColors.Green,
                    fontSize = 13.sp
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(entries) { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ZXColors.BackgroundDeep)
                                .border(1.dp, ZXColors.Red.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(9.dp)
                        ) {
                            Text(
                                text = "[${entry.timestamp}] ${entry.source}",
                                color = ZXColors.PrimaryLight,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = entry.message,
                                color = ZXColors.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                            if (entry.detail.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = entry.detail.take(400),
                                    color = ZXColors.TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp,
                                    lineHeight = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            ZXPrimaryButton(
                text = "Copy All",
                height = 38.dp,
                leadingIcon = {
                    Icon(Icons.Rounded.ContentCopy, null, tint = Color.White, modifier = Modifier.size(16.dp))
                },
                onClick = { ErrorLogManager.copyAllToClipboard(context) }
            )
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (entries.isNotEmpty()) {
                    TextButton(onClick = { ErrorLogManager.clear() }) {
                        Icon(Icons.Rounded.DeleteOutline, null, tint = ZXColors.Red, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Clear", color = ZXColors.Red, fontSize = 12.sp)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Close", color = ZXColors.TextSecondary, fontSize = 12.sp)
                }
            }
        }
    )
}
