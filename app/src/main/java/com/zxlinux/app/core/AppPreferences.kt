package com.zxlinux.app.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("zx_linux_prefs", Context.MODE_PRIVATE)

    private val _onboardingCompleted = MutableStateFlow(prefs.getBoolean("onboarding_done", false))
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    private val _userName = MutableStateFlow(prefs.getString("user_name", "ZX User") ?: "ZX User")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _terminalFontSize = MutableStateFlow(prefs.getInt("term_font_size", 12))
    val terminalFontSize: StateFlow<Int> = _terminalFontSize.asStateFlow()

    private val _editorFontSize = MutableStateFlow(prefs.getInt("editor_font_size", 12))
    val editorFontSize: StateFlow<Int> = _editorFontSize.asStateFlow()

    private val _editorWordWrap = MutableStateFlow(prefs.getBoolean("editor_wrap", true))
    val editorWordWrap: StateFlow<Boolean> = _editorWordWrap.asStateFlow()

    private val _editorLineNumbers = MutableStateFlow(prefs.getBoolean("editor_lines", true))
    val editorLineNumbers: StateFlow<Boolean> = _editorLineNumbers.asStateFlow()

    private val _editorTabSize = MutableStateFlow(prefs.getInt("editor_tab_size", 4))
    val editorTabSize: StateFlow<Int> = _editorTabSize.asStateFlow()

    private val _defaultShellId = MutableStateFlow(prefs.getString("default_shell", "ubuntu_bash") ?: "ubuntu_bash")
    val defaultShellId: StateFlow<String> = _defaultShellId.asStateFlow()

    private val _autoStartShell = MutableStateFlow(prefs.getBoolean("auto_start_shell", true))
    val autoStartShell: StateFlow<Boolean> = _autoStartShell.asStateFlow()

    private val _autoStartBgService = MutableStateFlow(prefs.getBoolean("auto_bg_service", true))
    val autoStartBgService: StateFlow<Boolean> = _autoStartBgService.asStateFlow()

    private val _keepScreenAwake = MutableStateFlow(prefs.getBoolean("keep_awake", true))
    val keepScreenAwake: StateFlow<Boolean> = _keepScreenAwake.asStateFlow()

    private val _cloudSyncEnabled = MutableStateFlow(prefs.getBoolean("cloud_sync", true))
    val cloudSyncEnabled: StateFlow<Boolean> = _cloudSyncEnabled.asStateFlow()

    private val _desktopResolution = MutableStateFlow(prefs.getString("desktop_res", "1280x720") ?: "1280x720")
    val desktopResolution: StateFlow<String> = _desktopResolution.asStateFlow()

    private val _showHiddenFiles = MutableStateFlow(prefs.getBoolean("show_hidden", false))
    val showHiddenFiles: StateFlow<Boolean> = _showHiddenFiles.asStateFlow()

    private val _zxPackInstalled = MutableStateFlow(prefs.getBoolean("zx1_pack_installed", false))
    val zxPackInstalled: StateFlow<Boolean> = _zxPackInstalled.asStateFlow()

    private val _githubToken = MutableStateFlow(prefs.getString("gh_token", "") ?: "")
    val githubToken: StateFlow<String> = _githubToken.asStateFlow()

    private val _githubLogin = MutableStateFlow(prefs.getString("gh_login", "") ?: "")
    val githubLogin: StateFlow<String> = _githubLogin.asStateFlow()

    private val _githubName = MutableStateFlow(prefs.getString("gh_name", "") ?: "")
    val githubName: StateFlow<String> = _githubName.asStateFlow()

    private val _githubEmail = MutableStateFlow(prefs.getString("gh_email", "") ?: "")
    val githubEmail: StateFlow<String> = _githubEmail.asStateFlow()

    private val _telegramBotToken = MutableStateFlow(prefs.getString("tg_bot_token", "") ?: "")
    val telegramBotToken: StateFlow<String> = _telegramBotToken.asStateFlow()

    private val _telegramBotScript = MutableStateFlow(
        prefs.getString("tg_bot_script", "/home/zx/Projects/TelegramBot/bot.py") ?: "/home/zx/Projects/TelegramBot/bot.py"
    )
    val telegramBotScript: StateFlow<String> = _telegramBotScript.asStateFlow()

    private val _telegramBotAutoRestart = MutableStateFlow(prefs.getBoolean("tg_bot_autorestart", true))
    val telegramBotAutoRestart: StateFlow<Boolean> = _telegramBotAutoRestart.asStateFlow()

    private val _tunnelDefaultPort = MutableStateFlow(prefs.getInt("tunnel_port", 8080))
    val tunnelDefaultPort: StateFlow<Int> = _tunnelDefaultPort.asStateFlow()

    private val _commandHistory = MutableStateFlow(loadHistory())
    val commandHistory: StateFlow<List<String>> = _commandHistory.asStateFlow()

    fun setOnboardingCompleted(done: Boolean) {
        prefs.edit().putBoolean("onboarding_done", done).apply()
        _onboardingCompleted.value = done
    }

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

    fun setEditorFontSize(size: Int) {
        val clamped = size.coerceIn(9, 22)
        prefs.edit().putInt("editor_font_size", clamped).apply()
        _editorFontSize.value = clamped
    }

    fun setEditorWordWrap(enabled: Boolean) {
        prefs.edit().putBoolean("editor_wrap", enabled).apply()
        _editorWordWrap.value = enabled
    }

    fun setEditorLineNumbers(enabled: Boolean) {
        prefs.edit().putBoolean("editor_lines", enabled).apply()
        _editorLineNumbers.value = enabled
    }

    fun setEditorTabSize(size: Int) {
        val s = if (size == 2) 2 else 4
        prefs.edit().putInt("editor_tab_size", s).apply()
        _editorTabSize.value = s
    }

    fun setDefaultShellId(id: String) {
        prefs.edit().putString("default_shell", id).apply()
        _defaultShellId.value = id
    }

    fun setAutoStartShell(enabled: Boolean) {
        prefs.edit().putBoolean("auto_start_shell", enabled).apply()
        _autoStartShell.value = enabled
    }

    fun setAutoStartBgService(enabled: Boolean) {
        prefs.edit().putBoolean("auto_bg_service", enabled).apply()
        _autoStartBgService.value = enabled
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

    fun setZxPackInstalled(installed: Boolean) {
        prefs.edit().putBoolean("zx1_pack_installed", installed).apply()
        _zxPackInstalled.value = installed
    }

    fun saveGitHubAccount(token: String, login: String, name: String, email: String) {
        prefs.edit()
            .putString("gh_token", token)
            .putString("gh_login", login)
            .putString("gh_name", name)
            .putString("gh_email", email)
            .apply()
        _githubToken.value = token
        _githubLogin.value = login
        _githubName.value = name
        _githubEmail.value = email
    }

    fun clearGitHubAccount() {
        prefs.edit()
            .remove("gh_token")
            .remove("gh_login")
            .remove("gh_name")
            .remove("gh_email")
            .apply()
        _githubToken.value = ""
        _githubLogin.value = ""
        _githubName.value = ""
        _githubEmail.value = ""
    }

    fun setTelegramBotToken(token: String) {
        prefs.edit().putString("tg_bot_token", token.trim()).apply()
        _telegramBotToken.value = token.trim()
    }

    fun setTelegramBotScript(path: String) {
        prefs.edit().putString("tg_bot_script", path.trim()).apply()
        _telegramBotScript.value = path.trim()
    }

    fun setTelegramBotAutoRestart(enabled: Boolean) {
        prefs.edit().putBoolean("tg_bot_autorestart", enabled).apply()
        _telegramBotAutoRestart.value = enabled
    }

    fun setTunnelDefaultPort(port: Int) {
        val p = port.coerceIn(1, 65535)
        prefs.edit().putInt("tunnel_port", p).apply()
        _tunnelDefaultPort.value = p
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
            return listOf("neofetch", "python3 --version", "git --version", "cloudflared --version", "ls -la", "zx-info")
        }
        return raw.split("\u001E").filter { it.isNotBlank() }
    }
}
