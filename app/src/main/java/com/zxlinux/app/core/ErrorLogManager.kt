package com.zxlinux.app.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ErrorLogEntry(
    val timestamp: String,
    val source: String,
    val message: String,
    val detail: String = ""
)

/**
 * Centralized error logger & crash reporter.
 * Persists logs to disk so users can inspect and copy exact errors even after a crash.
 */
object ErrorLogManager {

    private var logFile: File? = null
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    private val _entries = MutableStateFlow<List<ErrorLogEntry>>(emptyList())
    val entries: StateFlow<List<ErrorLogEntry>> = _entries.asStateFlow()

    fun init(context: Context) {
        if (logFile != null) return
        val file = File(context.filesDir, "zx_error_logs.txt")
        logFile = file
        loadFromDisk(file)

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                log(
                    source = "CRASH/${thread.name}",
                    message = throwable.message ?: throwable.javaClass.simpleName,
                    detail = throwable.stackTraceToString().take(2500)
                )
            } catch (_: Exception) {
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun log(source: String, message: String, detail: String = "") {
        val entry = ErrorLogEntry(
            timestamp = timeFmt.format(Date()),
            source = source,
            message = message.trim().ifEmpty { "Unknown error" },
            detail = detail.trim().take(2500)
        )
        val updated = (listOf(entry) + _entries.value).take(80)
        _entries.value = updated
        persistEntry(entry)
    }

    fun logThrowable(source: String, t: Throwable) {
        log(source, t.message ?: t.javaClass.simpleName, t.stackTraceToString())
    }

    fun formatAllAsText(): String {
        val header = buildString {
            appendLine("=== ZX Linux v7.1.0 (Authentic Termux + Smart Floating DL) Error Log ===")
            appendLine("Time: ${dateFmt.format(Date())}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("=================================")
            appendLine()
        }
        val body = if (_entries.value.isEmpty()) {
            "No errors recorded."
        } else {
            _entries.value.joinToString("\n\n") { e ->
                buildString {
                    append("[${e.timestamp}] [${e.source}] ${e.message}")
                    if (e.detail.isNotBlank()) {
                        append("\n${e.detail}")
                    }
                }
            }
        }
        return header + body
    }

    fun copyAllToClipboard(context: Context) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("ZX Linux Error Log", formatAllAsText()))
        Toast.makeText(context, "Error log copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun clear() {
        _entries.value = emptyList()
        try {
            logFile?.writeText("")
        } catch (_: Exception) {
        }
    }

    private fun persistEntry(entry: ErrorLogEntry) {
        try {
            val file = logFile ?: return
            val block = "${entry.timestamp}\t${entry.source}\t${entry.message.replace("\n", " ")}\t${entry.detail.replace("\n", "\\n")}\n"
            file.appendText(block)
            // Cap file size ~120KB
            if (file.length() > 120_000L) {
                val lines = file.readLines().takeLast(60)
                file.writeText(lines.joinToString("\n") + "\n")
            }
        } catch (_: Exception) {
        }
    }

    private fun loadFromDisk(file: File) {
        if (!file.exists()) return
        try {
            val parsed = file.readLines().takeLast(60).reversed().mapNotNull { line ->
                val parts = line.split("\t", limit = 4)
                if (parts.size >= 3) {
                    ErrorLogEntry(
                        timestamp = parts[0],
                        source = parts[1],
                        message = parts[2],
                        detail = parts.getOrNull(3)?.replace("\\n", "\n") ?: ""
                    )
                } else null
            }
            _entries.value = parsed
        } catch (_: Exception) {
        }
    }
}
