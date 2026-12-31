package com.zxlinux.app.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("zx_linux_prefs", Context.MODE_PRIVATE)

    private val _userName = MutableStateFlow(prefs.getString("user_name", "ZX User") ?: "ZX User")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _terminalFontSize = MutableStateFlow(prefs.getInt("term_font_size", 12))
    val terminalFontSize: StateFlow<Int> = _terminalFontSize.asStateFlow()

    private val _defaultShellId = MutableStateFlow(prefs.getString("default_shell", "ubuntu_bash") ?: "ubuntu_bash")
    val defaultShellId: StateFlow<String> = _defaultShellId.asStateFlow()

    private val _autoStartShell = MutableStateFlow(prefs.getBoolean("auto_start_shell", true))
    val autoStartShell: StateFlow<Boolean> = _autoStartShell.asStateFlow()

    private val _keepScreenAwake = MutableStateFlow(prefs.getBoolean("keep_awake", true))
    val keepScreenAwake: StateFlow<Boolean> = _keepScreenAwake.asStateFlow()

    private val _cloudSyncEnabled = MutableStateFlow(prefs.getBoolean("cloud_sync", true))
    val cloudSyncEnabled: StateFlow<Boolean> = _cloudSyncEnabled.asStateFlow()

    private val _desktopResolution = MutableStateFlow(prefs.getString("desktop_res", "1280x720") ?: "1280x720")
    val desktopResolution: StateFlow<String> = _desktopResolution.asStateFlow()

    private val _showHiddenFiles = MutableStateFlow(prefs.getBoolean("show_hidden", false))
    val showHiddenFiles: StateFlow<Boolean> = _showHiddenFiles.asStateFlow()

    private val _commandHistory = MutableStateFlow(loadHistory())
    val commandHistory: StateFlow<List<String>> = _commandHistory.asStateFlow()

    fun setUserName(name: String) {
        val clean = name.trim().ifEmpty { "ZX User" }.take(32)
        prefs.edit().putString("user_name", clean).apply()
        _userName.value = clean
    }

    fun setTerminalFontSize(size: Int) {
        val clamped = size.coerceIn(9, 20)
        prefs.edit().putInt("term_font_size", clamped).apply()
        _terminalFontSize.value = clamped
    }

    fun setDefaultShellId(id: String) {
        prefs.edit().putString("default_shell", id).apply()
        _defaultShellId.value = id
    }

    fun setAutoStartShell(enabled: Boolean) {
        prefs.edit().putBoolean("auto_start_shell", enabled).apply()
        _autoStartShell.value = enabled
    }

    fun setKeepScreenAwake(enabled: Boolean) {
        prefs.edit().putBoolean("keep_awake", enabled).apply()
        _keepScreenAwake.value = enabled
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("cloud_sync", enabled).apply()
        _cloudSyncEnabled.value = enabled
    }

    fun setDesktopResolution(res: String) {
        prefs.edit().putString("desktop_res", res).apply()
        _desktopResolution.value = res
    }

    fun setShowHiddenFiles(show: Boolean) {
        prefs.edit().putBoolean("show_hidden", show).apply()
        _showHiddenFiles.value = show
    }

    fun addHistoryCommand(cmd: String) {
        val trimmed = cmd.trim()
        if (trimmed.isEmpty()) return
        val updated = (listOf(trimmed) + _commandHistory.value.filter { it != trimmed }).take(50)
        _commandHistory.value = updated
        prefs.edit().putString("cmd_history", updated.joinToString("\u001E")).apply()
    }

    fun clearHistory() {
        _commandHistory.value = emptyList()
        prefs.edit().remove("cmd_history").apply()
    }

    private fun loadHistory(): List<String> {
        val raw = prefs.getString("cmd_history", null)
        if (raw.isNullOrBlank()) {
            return listOf("neofetch", "ls -la", "pwd", "uname -a", "cat /etc/os-release", "zx-info")
        }
        return raw.split("\u001E").filter { it.isNotBlank() }
    }
}
