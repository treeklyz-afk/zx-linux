package com.zxlinux.app.core

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Manages BOTH:
 *  1. Official Cloudflare Local Tunnel (`cloudflared tunnel --url http://127.0.0.1:<port>`)
 *  2. Python Telegram Bot Polling Runner (runs inside PRoot backed by Foreground Service)
 */
class BotAndTunnelManager(
    private val context: Context,
    private val engine: UbuntuEngine,
    private val prefs: AppPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // --- Cloudflared Local Tunnel ---
    private val _tunnelStatus = MutableStateFlow(TunnelStatus(port = prefs.tunnelDefaultPort.value))
    val tunnelStatus: StateFlow<TunnelStatus> = _tunnelStatus.asStateFlow()
    private var tunnelJob: Job? = null
    private var tunnelProcess: Process? = null

    private val tunnelUrlRegex = Regex("""https://[a-zA-Z0-9-]+\.trycloudflare\.com""")

    fun startTunnel(port: Int) {
        stopTunnel()
        prefs.setTunnelDefaultPort(port)
        if (!engine.canExecuteProot()) {
            _tunnelStatus.value = TunnelStatus(isRunning = false, port = port, statusText = "ZX Linux not extracted")
            ErrorLogManager.log("Cloudflared", "Cannot start tunnel: ZX Linux PRoot unavailable")
            return
        }
        ZXLinuxService.start(context)
        _tunnelStatus.value = TunnelStatus(isRunning = true, port = port, statusText = "Starting tunnel on :$port...")
        tunnelJob = scope.launch {
            try {
                val cmd = "cloudflared tunnel --no-autoupdate --url http://127.0.0.1:$port 2>&1"
                val proc = engine.startRawProotProcess(cmd)
                tunnelProcess = proc
                val reader = BufferedReader(InputStreamReader(proc.inputStream))
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val text = line ?: continue
                    val match = tunnelUrlRegex.find(text)
                    if (match != null) {
                        _tunnelStatus.value = TunnelStatus(
                            isRunning = true,
                            port = port,
                            publicUrl = match.value,
                            statusText = "Live on ${match.value}"
                        )
                    } else if (text.contains("command not found", ignoreCase = true)) {
                        _tunnelStatus.value = TunnelStatus(
                            isRunning = false,
                            port = port,
                            statusText = "Install zx1.tar pack for cloudflared"
                        )
                        ErrorLogManager.log("Cloudflared", "cloudflared binary not installed — install zx1.tar")
                    }
                }
                val code = proc.waitFor()
                _tunnelStatus.value = TunnelStatus(isRunning = false, port = port, statusText = "Stopped (code $code)")
            } catch (e: Exception) {
                ErrorLogManager.logThrowable("Cloudflared", e)
                _tunnelStatus.value = TunnelStatus(isRunning = false, port = port, statusText = "Error: ${e.localizedMessage}")
            } finally {
                tunnelProcess = null
            }
        }
    }

    fun stopTunnel() {
        tunnelJob?.cancel()
        tunnelJob = null
        try {
            tunnelProcess?.destroyForcibly()
        } catch (_: Exception) {
        }
        tunnelProcess = null
        _tunnelStatus.value = TunnelStatus(isRunning = false, port = prefs.tunnelDefaultPort.value, statusText = "Stopped")
    }

    // --- Telegram Bot Polling Runner ---
    private val _botStatus = MutableStateFlow(BotPollingStatus(scriptPath = prefs.telegramBotScript.value))
    val botStatus: StateFlow<BotPollingStatus> = _botStatus.asStateFlow()
    private var botJob: Job? = null
    private var botProcess: Process? = null
    @Volatile
    private var botStopRequested = false

    fun startBotPolling(scriptPath: String = prefs.telegramBotScript.value, token: String = prefs.telegramBotToken.value) {
        stopBotPolling()
        botStopRequested = false
        prefs.setTelegramBotScript(scriptPath)
        if (token.isNotBlank()) prefs.setTelegramBotToken(token)
        engine.bootstrap.syncEnvSecrets(prefs.telegramBotToken.value, prefs.githubToken.value)

        if (!engine.canExecuteProot()) {
            val msg = "ZX Linux ARM64 PRoot is not ready yet."
            _botStatus.value = BotPollingStatus(isRunning = false, scriptPath = scriptPath, statusText = msg, logs = listOf(msg))
            ErrorLogManager.log("TelegramBot", msg)
            return
        }

        ZXLinuxService.start(context)

        botJob = scope.launch {
            var restarts = 0
            while (!botStopRequested) {
                _botStatus.value = _botStatus.value.copy(
                    isRunning = true,
                    scriptPath = scriptPath,
                    statusText = if (restarts == 0) "Polling active..." else "Polling active (restart #$restarts)",
                    restartCount = restarts
                )
                appendBotLog("[ZX] Launching $scriptPath ...")
                try {
                    val safeToken = prefs.telegramBotToken.value.replace("\"", "")
                    val envExport = if (safeToken.isNotBlank()) "export BOT_TOKEN=\"$safeToken\" TELEGRAM_BOT_TOKEN=\"$safeToken\"; " else ""
                    val workDir = scriptPath.substringBeforeLast("/", "/home/zx")
                    val cmd = "${envExport}cd \"$workDir\" && python3 -u \"$scriptPath\" 2>&1"
                    val proc = engine.startRawProotProcess(cmd, workingDir = workDir)
                    botProcess = proc

                    val reader = BufferedReader(InputStreamReader(proc.inputStream))
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        val txt = line ?: continue
                        val masked = if (safeToken.isNotBlank()) txt.replace(safeToken, "***TOKEN***") else txt
                        appendBotLog(masked)
                    }
                    val exitCode = proc.waitFor()
                    appendBotLog("[ZX] Bot exited with code $exitCode")
                    if (exitCode != 0) {
                        ErrorLogManager.log("TelegramBot", "Bot exited with code $exitCode", _botStatus.value.logs.takeLast(8).joinToString("\n"))
                    }
                } catch (e: Exception) {
                    appendBotLog("[Error] ${e.localizedMessage}")
                    ErrorLogManager.logThrowable("TelegramBot", e)
                } finally {
                    botProcess = null
                }

                if (botStopRequested || !prefs.telegramBotAutoRestart.value || restarts >= 8) {
                    break
                }
                restarts++
                appendBotLog("[ZX] Auto-restarting in 4s...")
                delay(4000L)
            }
            _botStatus.value = _botStatus.value.copy(
                isRunning = false,
                statusText = if (botStopRequested) "Stopped" else "Exited"
            )
        }
    }

    fun stopBotPolling() {
        botStopRequested = true
        botJob?.cancel()
        botJob = null
        try {
            botProcess?.destroyForcibly()
        } catch (_: Exception) {
        }
        botProcess = null
        _botStatus.value = _botStatus.value.copy(isRunning = false, statusText = "Stopped")
    }

    fun clearBotLogs() {
        _botStatus.value = _botStatus.value.copy(logs = emptyList())
    }

    private fun appendBotLog(line: String) {
        val next = (_botStatus.value.logs + line).takeLast(200)
        _botStatus.value = _botStatus.value.copy(logs = next)
    }
}
