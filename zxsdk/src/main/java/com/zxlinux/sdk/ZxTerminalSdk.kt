package com.zxlinux.sdk

import android.content.Context

/**
 * ZX Terminal SDK v8.2.0 — Pure Complete Working Termux Terminal for ANY Android App.
 *
 * Includes ONLY the Termux Terminal engine & drop-in UI widget:
 * - `ZxTerminalView(context)` — complete AMOLED Termux UI with selectable ANSI output,
 *   pinned command input, sticky CTRL / ^C / ALT / ESC / TAB / COPY / PASTE, history & multi-sessions.
 * - `ZxTerminalSession` — interactive bash/PRoot session with command queue & real interrupt().
 * - `ZxProotRuntime` — Termux ARM64 PRoot runner (falls back to `/system/bin/sh` when unextracted).
 * - `ZxAnsiRenderer` — ANSI escape color renderer for native TextView.
 */
object ZxTerminalSdk {
    const val VERSION = "8.2.0"

    @Volatile
    private var runtimeRef: ZxProotRuntime? = null

    fun init(context: Context): ZxProotRuntime {
        val existing = runtimeRef
        if (existing != null) return existing
        val created = ZxProotRuntime(context.applicationContext)
        created.ensureDirectories()
        runtimeRef = created
        return created
    }

    fun setRuntime(runtime: ZxProotRuntime) {
        runtime.ensureDirectories()
        runtimeRef = runtime
    }

    fun runtime(): ZxProotRuntime =
        checkNotNull(runtimeRef) { "ZxTerminalSdk.init(context) must be called first." }

    fun createView(context: Context): ZxTerminalView = ZxTerminalView(context)

    fun createSession(title: String = "Termux"): ZxTerminalSession =
        ZxTerminalSession(1, title, runtime())

    fun exec(command: String): ZxCommandResult = runtime().execBlocking(command)
}
