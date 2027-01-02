package com.zxlinux.sdk

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight stateful command session wrapper for embedding a Termux-like console in any app.
 */
class ZxTermuxSession(
    val id: String,
    val title: String,
    private val runtime: ZxProotRuntime
) {
    private val _history = MutableStateFlow<List<String>>(emptyList())
    val history: StateFlow<List<String>> = _history.asStateFlow()

    suspend fun run(command: String): ZxCommandResult {
        _history.value = _history.value + "$ $command"
        val res = runtime.exec(command)
        if (res.combinedOutput.isNotBlank()) {
            _history.value = _history.value + res.combinedOutput.lines()
        }
        return res
    }

    fun clear() {
        _history.value = emptyList()
    }
}

/**
 * Main entry point for the ZX Linux reusable SDK (`.aar`, `.jar`, `.tar`).
 *
 * Usage:
 * ```kotlin
 * ZxSdk.init(context)
 * val result = ZxSdk.exec("python3 --version")
 * val route = ZxSdk.cosoc().register(ZxCosocConfig(name = "my-app", backendUrl = "https://..."))
 * ```
 */
object ZxSdk {
    const val VERSION = "8.1.0"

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

    fun runtime(): ZxProotRuntime =
        checkNotNull(runtimeRef) { "ZxSdk.init(context) must be called first." }

    fun packs(): ZxPackClient = ZxPackClient(runtime())

    fun cosoc(baseUrl: String = ZxCosocClient.DEFAULT_GATEWAY_URL): ZxCosocClient =
        ZxCosocClient(baseUrl)

    fun createSession(title: String = "Session 1"): ZxTermuxSession =
        ZxTermuxSession("s-${System.currentTimeMillis()}", title, runtime())

    fun info(): ZxEnvironmentInfo = runtime().getEnvironmentInfo()

    suspend fun exec(command: String): ZxCommandResult = runtime().exec(command)
}
