package com.zxlinux.app.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

data class TermuxSessionInfo(
    val id: Int,
    val title: String,
    val running: Boolean = false,
    val lines: List<TerminalLine> = emptyList(),
    val workingDir: String = "~"
)

/**
 * Real Multi-Session Termux Session Manager.
 * Each session runs an independent native Termux `bash --login` process inside
 * `/data/data/com.termux/files/usr`, staying alive even when switching screens.
 */
class TermuxSessionManager(
    val engine: UbuntuEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionIdGen = AtomicInteger(1)
    private val lineIdGen = AtomicLong(1L)

    private val processes = mutableMapOf<Int, Process>()
    private val writers = mutableMapOf<Int, BufferedWriter>()

    private val _sessions = MutableStateFlow<List<TermuxSessionInfo>>(emptyList())
    val sessions: StateFlow<List<TermuxSessionInfo>> = _sessions.asStateFlow()

    private val _activeSessionId = MutableStateFlow(0)
    val activeSessionId: StateFlow<Int> = _activeSessionId.asStateFlow()

    @Volatile
    private var pendingExternalCommand: String? = null

    fun consumePendingCommand(): String? {
        val cmd = pendingExternalCommand
        pendingExternalCommand = null
        return cmd
    }

    fun ensureDefaultSession() {
        if (_sessions.value.isEmpty()) {
            createNewSession()
        } else {
            val active = _sessions.value.firstOrNull { it.id == _activeSessionId.value }
            if (active != null && !active.running && engine.canExecuteProot()) {
                startProcessForSession(active.id)
            }
        }
    }

    fun activeSession(): TermuxSessionInfo? {
        return _sessions.value.firstOrNull { it.id == _activeSessionId.value }
            ?: _sessions.value.firstOrNull()
    }

    fun createNewSession(customTitle: String? = null): Int {
        val id = sessionIdGen.getAndIncrement()
        val label = customTitle ?: "[$id] Termux"
        val info = TermuxSessionInfo(id = id, title = label, running = false, lines = motdLines())
        _sessions.value = _sessions.value + info
        _activeSessionId.value = id
        if (engine.canExecuteProot()) {
            startProcessForSession(id)
        } else {
            appendLine(id, "\u001B[33m[!]\u001B[0m Termux bootstrap not extracted yet. Tap 'Setup Termux' below.")
        }
        return id
    }

    fun switchSession(id: Int) {
        if (_sessions.value.any { it.id == id }) {
            _activeSessionId.value = id
        }
    }

    fun renameSession(id: Int, newTitle: String) {
        val trimmed = newTitle.trim().take(28)
        if (trimmed.isEmpty()) return
        _sessions.value = _sessions.value.map {
            if (it.id == id) it.copy(title = trimmed) else it
        }
    }

    fun closeSession(id: Int) {
        try { writers.remove(id)?.close() } catch (_: Exception) {}
        try { processes.remove(id)?.destroyForcibly() } catch (_: Exception) {}
        val remaining = _sessions.value.filter { it.id != id }
        _sessions.value = remaining
        if (remaining.isEmpty()) {
            createNewSession()
        } else if (_activeSessionId.value == id) {
            _activeSessionId.value = remaining.last().id
        }
    }

    fun clearActiveSession() {
        val id = _activeSessionId.value
        _sessions.value = _sessions.value.map {
            if (it.id == id) it.copy(lines = listOf(TerminalLine(lineIdGen.getAndIncrement(), "\u001B[1;32m~\u001B[0m $ "))) else it
        }
    }

    fun sendCommand(rawCommand: String, sessionId: Int = _activeSessionId.value) {
        val trimmed = rawCommand.trim()
        if (trimmed.isNotEmpty()) {
            pendingExternalCommand = trimmed
        }
        if (trimmed.isEmpty()) {
            sendRawInput("\n", sessionId)
            return
        }
        engine.prefs.addHistoryCommand(trimmed)
        appendLine(sessionId, "\u001B[1;32m~\u001B[0m $ $trimmed")

        if (trimmed == "clear") {
            clearActiveSession()
            return
        }
        if (trimmed == "exit") {
            closeSession(sessionId)
            return
        }

        if (!engine.canExecuteProot()) {
            appendLine(sessionId, "\u001B[31m[Unavailable]\u001B[0m Termux ARM64 not extracted yet.", isError = true)
            return
        }
        val proc = processes[sessionId]
        if (proc == null || !proc.isAlive) {
            startProcessForSession(sessionId)
            scope.launch {
                kotlinx.coroutines.delay(450)
                sendRawInput("$trimmed\n", sessionId)
            }
        } else {
            sendRawInput("$trimmed\n", sessionId)
        }
    }

    fun sendRawInput(data: String, sessionId: Int = _activeSessionId.value) {
        scope.launch {
            try {
                writers[sessionId]?.write(data)
                writers[sessionId]?.flush()
            } catch (_: Exception) {
            }
        }
    }

    fun sendCtrl(ch: Char, sessionId: Int = _activeSessionId.value) {
        val code = (ch.uppercaseChar().code - 64).coerceIn(1, 26)
        sendRawInput(code.toChar().toString(), sessionId)
    }

    fun restartActiveSession() {
        val id = _activeSessionId.value
        try { writers.remove(id)?.close() } catch (_: Exception) {}
        try { processes.remove(id)?.destroyForcibly() } catch (_: Exception) {}
        _sessions.value = _sessions.value.map {
            if (it.id == id) it.copy(lines = motdLines(), running = false) else it
        }
        if (engine.canExecuteProot()) startProcessForSession(id)
    }

    private fun startProcessForSession(id: Int) {
        scope.launch {
            try {
                val proc = engine.spawnInteractiveShellProcess()
                processes[id] = proc
                writers[id] = BufferedWriter(OutputStreamWriter(proc.outputStream))
                setSessionRunning(id, true)

                val reader = InputStreamReader(proc.inputStream, Charsets.UTF_8)
                val charBuf = CharArray(1024)
                val lineBuf = StringBuilder()

                fun flushLine(isCr: Boolean) {
                    val text = lineBuf.toString()
                    lineBuf.clear()
                    if (isCr) {
                        replaceLastLine(id, text)
                    } else {
                        appendLine(id, text)
                    }
                }

                while (true) {
                    val read = reader.read(charBuf)
                    if (read == -1) break
                    for (i in 0 until read) {
                        val c = charBuf[i]
                        when (c) {
                            '\n' -> flushLine(false)
                            '\r' -> if (lineBuf.isNotEmpty()) flushLine(true)
                            else -> lineBuf.append(c)
                        }
                    }
                    if (lineBuf.isNotEmpty() && (lineBuf.endsWith("$ ") || lineBuf.endsWith("# ") || lineBuf.endsWith("] "))) {
                        flushLine(false)
                    }
                }
                if (lineBuf.isNotEmpty()) flushLine(false)
                setSessionRunning(id, false)
                appendLine(id, "\u001B[90m[Process completed - press Enter or New Session]\u001B[0m")
            } catch (e: Exception) {
                setSessionRunning(id, false)
                appendLine(id, "\u001B[31m[Shell error] ${e.message}\u001B[0m", isError = true)
            }
        }
    }

    private fun setSessionRunning(id: Int, running: Boolean) {
        _sessions.value = _sessions.value.map {
            if (it.id == id) it.copy(running = running) else it
        }
    }

    private fun appendLine(id: Int, text: String, isError: Boolean = false) {
        _sessions.value = _sessions.value.map { s ->
            if (s.id == id) {
                val next = (s.lines + TerminalLine(lineIdGen.getAndIncrement(), text, isError)).takeLast(900)
                s.copy(lines = next)
            } else s
        }
    }

    private fun replaceLastLine(id: Int, text: String) {
        _sessions.value = _sessions.value.map { s ->
            if (s.id == id) {
                val list = s.lines.toMutableList()
                if (list.isEmpty()) {
                    list.add(TerminalLine(lineIdGen.getAndIncrement(), text))
                } else {
                    list[list.lastIndex] = TerminalLine(list.last().id, text)
                }
                s.copy(lines = list)
            } else s
        }
    }

    private fun motdLines(): List<TerminalLine> = listOf(
        "Welcome to \u001B[1;32mTermux!\u001B[0m  \u001B[90m(ZX Linux v7.1 ARM64)\u001B[0m",
        "",
        "Docs:       https://termux.dev/docs",
        "Community:  https://termux.dev/community",
        "",
        "Working with packages:",
        " * Search:  \u001B[32mpkg search <query>\u001B[0m",
        " * Install: \u001B[32mpkg install <package>\u001B[0m",
        " * Upgrade: \u001B[32mpkg upgrade\u001B[0m",
        "",
        "ZX Modular Packs (cached on SDCard):",
        " * Media:   \u001B[36mzx-pack install media\u001B[0m",
        " * Deploy:  \u001B[33mzx-pack install deploy\u001B[0m",
        ""
    ).map { TerminalLine(lineIdGen.getAndIncrement(), it) }
}
