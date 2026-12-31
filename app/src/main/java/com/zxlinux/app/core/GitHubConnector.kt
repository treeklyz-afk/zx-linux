package com.zxlinux.app.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Real GitHub API Connector for Desktop & Settings.
 * Authenticates via Personal Access Token (PAT), fetches real user profile & repositories,
 * configures git inside Ubuntu (/home/zx/.gitconfig), and clones repos straight into /home/zx/Projects.
 */
class GitHubConnector(
    private val engine: UbuntuEngine,
    private val prefs: AppPreferences
) {
    private val _user = MutableStateFlow<GitHubUser?>(null)
    val user: StateFlow<GitHubUser?> = _user.asStateFlow()

    private val _repos = MutableStateFlow<List<GitHubRepo>>(emptyList())
    val repos: StateFlow<List<GitHubRepo>> = _repos.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val isConnected: Boolean
        get() = prefs.githubToken.value.isNotBlank() && prefs.githubLogin.value.isNotBlank()

    suspend fun connectWithToken(rawToken: String): Result<GitHubUser> = withContext(Dispatchers.IO) {
        val token = rawToken.trim()
        if (token.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Token cannot be empty"))
        _isBusy.value = true
        _statusMessage.value = "Connecting to GitHub..."
        try {
            val json = apiGet("https://api.github.com/user", token)
            val obj = JSONObject(json)
            val login = obj.optString("login")
            val name = obj.optString("name").ifBlank { login }
            val email = obj.optString("email").ifBlank { "$login@users.noreply.github.com" }
            val ghUser = GitHubUser(
                login = login,
                name = name,
                email = email,
                publicRepos = obj.optInt("public_repos", 0),
                privateRepos = obj.optInt("total_private_repos", 0),
                followers = obj.optInt("followers", 0),
                avatarUrl = obj.optString("avatar_url")
            )
            prefs.saveGitHubAccount(token, login, name, email)
            _user.value = ghUser
            configureGitConfig(name, email)
            _statusMessage.value = "Connected as @$login"
            fetchRepositories()
            Result.success(ghUser)
        } catch (e: Exception) {
            ErrorLogManager.logThrowable("GitHubConnector", e)
            _statusMessage.value = "Error: ${e.localizedMessage}"
            Result.failure(e)
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun refreshIfConnected() {
        val token = prefs.githubToken.value
        if (token.isBlank()) return
        if (_user.value == null) {
            _user.value = GitHubUser(
                login = prefs.githubLogin.value,
                name = prefs.githubName.value.ifBlank { prefs.githubLogin.value },
                email = prefs.githubEmail.value,
                publicRepos = 0,
                privateRepos = 0,
                followers = 0,
                avatarUrl = ""
            )
        }
        fetchRepositories()
    }

    suspend fun fetchRepositories(): Result<List<GitHubRepo>> = withContext(Dispatchers.IO) {
        val token = prefs.githubToken.value
        if (token.isBlank()) return@withContext Result.failure(IllegalStateException("Not connected"))
        _isBusy.value = true
        try {
            val json = apiGet("https://api.github.com/user/repos?sort=updated&per_page=30", token)
            val arr = JSONArray(json)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        GitHubRepo(
                            name = o.optString("name"),
                            fullName = o.optString("full_name"),
                            cloneUrl = o.optString("clone_url"),
                            isPrivate = o.optBoolean("private", false),
                            language = o.optString("language").ifBlank { "Text" },
                            description = o.optString("description"),
                            updatedAt = o.optString("updated_at").take(10)
                        )
                    )
                }
            }
            _repos.value = list
            Result.success(list)
        } catch (e: Exception) {
            ErrorLogManager.logThrowable("GitHubRepos", e)
            Result.failure(e)
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun cloneRepoToProjects(repo: GitHubRepo): Result<String> = withContext(Dispatchers.IO) {
        if (!engine.canExecuteProot()) {
            return@withContext Result.failure(IllegalStateException("Extract Ubuntu first"))
        }
        val token = prefs.githubToken.value
        val authedUrl = if (token.isNotBlank() && repo.cloneUrl.startsWith("https://")) {
            repo.cloneUrl.replaceFirst("https://", "https://$token@")
        } else {
            repo.cloneUrl
        }
        _statusMessage.value = "Cloning ${repo.name}..."
        val out = engine.runCommandOnce(
            "mkdir -p /home/zx/Projects && cd /home/zx/Projects && git clone \"$authedUrl\" 2>&1"
        )
        // Strip token from any log message
        val safeOut = if (token.isNotBlank()) out.replace(token, "***") else out
        val ok = File(engine.bootstrap.projectsDir, repo.name).exists()
        if (ok) {
            _statusMessage.value = "Cloned ${repo.name} into /home/zx/Projects"
            Result.success(safeOut)
        } else {
            ErrorLogManager.log("GitClone", "Failed to clone ${repo.fullName}", safeOut)
            _statusMessage.value = "Clone failed — check if git is installed (zx1.tar)"
            Result.failure(IllegalStateException(safeOut.take(300)))
        }
    }

    fun disconnect() {
        prefs.clearGitHubAccount()
        _user.value = null
        _repos.value = emptyList()
        _statusMessage.value = "Disconnected from GitHub"
    }

    private fun configureGitConfig(name: String, email: String) {
        try {
            val gitConfig = File(engine.bootstrap.homeDir, ".gitconfig")
            gitConfig.parentFile?.mkdirs()
            gitConfig.writeText(
                """
                [user]
                	name = $name
                	email = $email
                [init]
                	defaultBranch = main
                """.trimIndent() + "\n"
            )
        } catch (_: Exception) {
        }
    }

    private fun apiGet(urlStr: String, token: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("User-Agent", "ZXLinux-Android/3.0")
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.readText() ?: ""
        conn.disconnect()
        if (code !in 200..299) {
            throw IllegalStateException("GitHub API HTTP $code: ${body.take(180)}")
        }
        return body
    }
}
