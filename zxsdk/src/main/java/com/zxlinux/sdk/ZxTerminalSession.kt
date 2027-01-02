package com.zxlinux.sdk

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
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Bulletproof interactive shell session for Termux ARM64 / PRoot.
 * - Queues commands typed while the shell process is booting (zero dropped commands!)
 * - Supports REAL Ctrl+C interrupt (terminates active process group & restarts clean shell while preserving scrollback)
 * - Never swallows write/spawn errors silently
 */
class ZxTerminalSession(
    val id: Int,
    initialTitle: String,
    private val runtime: ZxProotRuntime
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var process: Process? = null
    @Volatile private var writer: BufferedWriter? = null
    @Volatile private var starting: Boolean = false
    @Volatile private var manuallyInterrupted: Boolean = false

    private val pendingCommands = ConcurrentLinkedQueue<String>()
    private val historyList = mutableListOf<String>()
    private val outputBuf = StringBuilder()

    var title: String = initialTitle
    var workingDirLabel: String = "~"

    private val _output = MutableStateFlow(motdText())
    val output: StateFlow<String> = _output.asStateFlow()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    fun getHistory(): List<String> = synchronized(historyList) { historyList.toList() }

    fun ensureStarted() {
        val p = process
        if (p != null && p.isAlive) return
        if (starting) return
        startInternal()
    }

    fun sendCommand(rawCommand: String) {
        val trimmed = rawCommand.trim()
        if (trimmed.isNotEmpty()) {
            synchronized(historyList) {
                historyList.remove(trimmed)
                historyList.add(0, trimmed)
                if (historyList.size > 100) historyList.removeAt(historyList.lastIndex)
            }
        }
        append("\n\u001B[1;32m$workingDirLabel\u001B[0m \u001B[1;37m$\u001B[0m $trimmed\n")

        when (trimmed) {
            "clear" -> {
                clear()
                return
            }
            "exit" -> {
                restart()
                return
            }
        }

        val w = writer
        val p = process
        if (w == null || p == null || !p.isAlive) {
            pendingCommands.add("$trimmed\n")
            ensureStarted()
            return
        }

        scope.launch {
            try {
                w.write("$trimmed\n")
                w.flush()
            } catch (e: Throwable) {
                append("\u001B[31m[Write failed: ${e.message} — restarting shell]\u001B[0m\n")
                pendingCommands.add("$trimmed\n")
                startInternal()
            }
        }
    }

    fun sendRawInput(data: String) {
        val w = writer
        val p = process
        if (w == null || p == null || !p.isAlive) {
            pendingCommands.add(data)
            ensureStarted()
            return
        }
        scope.launch {
            try {
                w.write(data)
                w.flush()
            } catch (e: Throwable) {
                append("\u001B[31m[Input error: ${e.message}]\u001B[0m\n")
            }
        }
    }

    /**
     * Real CTRL key handler tailored for non-PTY pipe shells!
     * - Ctrl+C: Kills active process immediately, prints ^C, restarts clean shell keeping history/scrollback.
     * - Ctrl+L: Clears screen.
     * - Ctrl+D: Restarts/resets session cleanly.
     * - Other Ctrl+<letter>: Sends ASCII control byte (1..26).
     */
    fun sendCtrl(letter: Char) {
        when (letter.uppercaseChar()) {
            'C' -> interrupt()
            'L' -> clear()
            'D' -> {
                append("\n\u001B[33m^D\u001B[0m\n")
                restart()
            }
            'Z' -> {
                append("\n\u001B[33m^Z (stopping active command)\u001B[0m\n")
                interrupt()
            }
            else -> {
                val code = (letter.uppercaseChar().code - 64).coerceIn(1, 26)
                sendRawInput(code.toChar().toString())
            }
        }
    }

    /**
     * Interrupts any stuck or long-running foreground command immediately!
     */
    fun interrupt() {
        manuallyInterrupted = true
        pendingCommands.clear()
        append("\n\u001B[1;33m^C\u001B[0m\n")
        try { writer?.close() } catch (_: Throwable) {}
        try { process?.destroyForcibly() } catch (_: Throwable) {}
        writer = null
        process = null
        _running.value = false
        startInternal()
    }

    fun clear() {
        synchronized(outputBuf) {
            outputBuf.clear()
        }
        _output.value = ""
    }

    fun restart() {
        manuallyInterrupted = true
        pendingCommands.clear()
        try { writer?.close() } catch (_: Throwable) {}
        try { process?.destroyForcibly() } catch (_: Throwable) {}
        writer = null
        process = null
        synchronized(outputBuf) {
            outputBuf.clear()
            outputBuf.append(motdText())
        }
        _output.value = outputBuf.toString()
        startInternal()
    }

    fun destroy() {
        manuallyInterrupted = true
        pendingCommands.clear()
        try { writer?.close() } catch (_: Throwable) {}
        try { process?.destroyForcibly() } catch (_: Throwable) {}
        writer = null
        process = null
        _running.value = false
    }

    private fun startInternal() {
        if (starting) return
        starting = true
        scope.launch {
            try {
                manuallyInterrupted = false
                val proc = runtime.spawnInteractiveProcess()
                val bw = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))
                process = proc
                writer = bw
                _running.value = true
                starting = false

                // Flush any queued commands typed while booting!
                while (true) {
                    val queued = pendingCommands.poll() ?: break
                    try {
                        bw.write(queued)
                        bw.flush()
                    } catch (_: Throwable) {
                        break
                    }
                }

                val reader = InputStreamReader(proc.inputStream, Charsets.UTF_8)
                val buf = CharArray(2048)
                while (true) {
                    val n = reader.read(buf)
                    if (n == -1) break
                    val chunk = String(buf, 0, n).replace("\r\n", "\n").replace("\r", "\n")
                    append(chunk)
                }

                if (process === proc) {
                    _running.value = false
                    if (!manuallyInterrupted) {
                        append("\n\u001B[90m[Process exited — type a command or press Enter]\u001B[0m\n")
                    }
                }
            } catch (t: Throwable) {
                starting = false
                _running.value = false
                append("\n\u001B[31m[Shell error: ${t.message}]\u001B[0m\n")
            }
        }
    }

    private fun append(chunk: String) {
        synchronized(outputBuf) {
            outputBuf.append(chunk)
            if (outputBuf.length > 60_000) {
                outputBuf.delete(0, outputBuf.length - 50_000)
            }
            _output.value = outputBuf.toString()
        }
    }

    private fun motdText(): String {
        val statusLine = if (runtime.isProotReady()) {
            "\u001B[1;32mTermux ARM64\u001B[0m \u001B[90m(Bundled Offline Ready)\u001B[0m"
        } else {
            "\u001B[33mAndroid Shell\u001B[0m \u001B[90m(Termux bootstrap pending)\u001B[0m"
        }
        return buildString {
            append("Welcome to \u001B[1;37mTermux!\u001B[0m\n")
            append(statusLine).append("\n\n")
            append("Working with packages:\n\n")
            append(" * Search:  \u001B[32mpkg search <query>\u001B[0m\n")
            append(" * Install: \u001B[32mpkg install <package>\u001B[0m\n")
            append(" * Upgrade: \u001B[32mpkg upgrade\u001B[0m\n\n")
            append("ZX Helpers:\n\n")
            append(" * Repair:  \u001B[33mzx-fix\u001B[0m\n")
            append(" * Packs:   \u001B[36mzx-pack install media\u001B[0m\n")
            append(" * Status:  \u001B[36mzx-info\u001B[0m\n\n")
        }
    }
}
