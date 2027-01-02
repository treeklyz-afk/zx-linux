package com.zxlinux.app.ui.screens

import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zxlinux.app.ZXLinuxApp
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.sdk.ZxProotRuntime
import com.zxlinux.sdk.ZxTerminalSdk
import com.zxlinux.sdk.ZxTerminalView

private val TermuxBlack = Color(0xFF000000)
private val TermuxGreen = Color(0xFF4CAF50)

/**
 * Bulletproof AMOLED Termux Terminal powered directly by the pure `ZxTerminalView` SDK widget:
 * - Native selectable ANSI-colored output (long-press ANY text to Copy / Select All / Share)
 * - ALWAYS-VISIBLE pinned command input (`~ $` + EditText + ↵ Send button)
 * - ALWAYS-VISIBLE 2-row Flat Extra Keys Bar (`≡`, `ESC`, `COPY`, `PASTE`, `^C`, `↑`, `PGUP`, `CLR` | `TAB`, `CTRL`, `ALT`, `/`, `-`, `↓`, `PGDN`, `|`)
 * - Real Ctrl+C process interrupt & multi-session switcher!
 */
@Composable
fun TerminalScreen(
    engine: UbuntuEngine,
    onBack: () -> Unit,
    onExtractUbuntu: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ZXLinuxApp
    val canRun = engine.canExecuteProot()

    val runtime = remember(canRun) {
        ZxProotRuntime(
            context = context.applicationContext,
            prefixDir = app.bootstrap.rootfsDir,
            homeDir = app.bootstrap.homeDir,
            cacheDir = app.bootstrap.cacheDir,
            tmpDir = app.bootstrap.prootTmpDir
        )
    }

    LaunchedEffect(canRun) {
        if (canRun) {
            app.bootstrap.ensureRuntimeHelpers()
        }
        ZxTerminalSdk.setRuntime(runtime)
    }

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
                    Text("Termux ARM64 Ready to Install", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Download zx-linux.tar once to unlock pkg, python, git, cloudflared & full Linux shell.", color = Color(0xFF9E9E9E), fontSize = 12.sp)
                    Button(
                        onClick = onExtractUbuntu,
                        colors = ButtonDefaults.buttonColors(containerColor = TermuxGreen, contentColor = Color.Black)
                    ) {
                        Text("Setup Termux Now", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            var viewRef: ZxTerminalView? = null
            DisposableEffect(Unit) {
                onDispose {
                    viewRef?.release()
                }
            }

            AndroidView(
                factory = { ctx ->
                    ZxTerminalSdk.setRuntime(runtime)
                    ZxTerminalView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setTerminalFontSize(engine.prefs.terminalFontSize.value.toFloat())
                        onBackPressed = onBack
                        viewRef = this
                        post { focusKeyboard() }
                    }
                },
                update = { tv ->
                    tv.setTerminalFontSize(engine.prefs.terminalFontSize.value.toFloat())
                    val pending = app.termuxSessionManager.consumePendingCommand()
                    if (!pending.isNullOrBlank()) {
                        tv.sendCommand(pending)
                    }
                },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }
}
