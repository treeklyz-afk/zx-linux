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
 * Real GitHub API & Automation Connector for Desktop & Settings.
 * Supports:
 *  - PAT Authentication & real profile/repo listing
 *  - Creating new GitHub repositories directly via REST API
 *  - One-tap Clone into /home/zx/Projects
 *  - One-tap Push Any Local Project / Folder (git init + commit + push!)
 *  - Auto-configures ~/.gitconfig and optional `gh` CLI auth token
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
            val json = apiRequest("GET", "https://api.github.com/user", token)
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
            configureGitAndGh(name, email, token)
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
            val json = apiRequest("GET", "https://api.github.com/user/repos?sort=updated&per_page=30", token)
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

    suspend fun createRepository(name: String, isPrivate: Boolean = false, description: String = "Created from ZX Linux"): Result<GitHubRepo> =
        withContext(Dispatchers.IO) {
            val token = prefs.githubToken.value
            if (token.isBlank()) return@withContext Result.failure(IllegalStateException("Connect GitHub first"))
            val clean = name.trim().replace(Regex("[^a-zA-Z0-9._-]"), "-")
            if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Repo name required"))
            _isBusy.value = true
            _statusMessage.value = "Creating repo $clean..."
            try {
                val payload = JSONObject().apply {
                    put("name", clean)
                    put("private", isPrivate)
                    put("description", description)
                    put("auto_init", false)
                }
                val json = apiRequest("POST", "https://api.github.com/user/repos", token, payload.toString())
                val o = JSONObject(json)
                val repo = GitHubRepo(
                    name = o.optString("name"),
                    fullName = o.optString("full_name"),
                    cloneUrl = o.optString("clone_url"),
                    isPrivate = o.optBoolean("private", false),
                    language = "New",
                    description = o.optString("description"),
                    updatedAt = o.optString("updated_at").take(10)
                )
                fetchRepositories()
                _statusMessage.value = "Created ${repo.fullName}!"
                Result.success(repo)
            } catch (e: Exception) {
                ErrorLogManager.logThrowable("GitHubCreateRepo", e)
                _statusMessage.value = "Create failed: ${e.localizedMessage}"
                Result.failure(e)
            } finally {
                _isBusy.value = false
            }
        }

    suspend fun cloneRepoToProjects(repo: GitHubRepo): Result<String> = withContext(Dispatchers.IO) {
        if (!engine.canExecuteProot()) return@withContext Result.failure(IllegalStateException("Extract ZX Linux first"))
        val token = prefs.githubToken.value
        val authedUrl = if (token.isNotBlank() && repo.cloneUrl.startsWith("https://")) {
            repo.cloneUrl.replaceFirst("https://", "https://$token@")
        } else repo.cloneUrl
        _statusMessage.value = "Cloning ${repo.name}..."
        val out = engine.runCommandOnce("mkdir -p /home/zx/Projects && cd /home/zx/Projects && git clone \"$authedUrl\" 2>&1")
        val safeOut = if (token.isNotBlank()) out.replace(token, "***") else out
        val ok = File(engine.bootstrap.projectsDir, repo.name).exists()
        if (ok) {
            _statusMessage.value = "Cloned ${repo.name} into /home/zx/Projects"
            Result.success(safeOut)
        } else {
            ErrorLogManager.log("GitClone", "Failed to clone ${repo.fullName}", safeOut)
            _statusMessage.value = "Clone failed — install zx1.tar"
            Result.failure(IllegalStateException(safeOut.take(300)))
        }
    }

    suspend fun pushLocalProject(projectName: String, repoName: String, commitMsg: String = "Push from ZX Linux"): Result<String> =
        withContext(Dispatchers.IO) {
            if (!engine.canExecuteProot()) return@withContext Result.failure(IllegalStateException("Extract ZX Linux first"))
            val token = prefs.githubToken.value
            val login = prefs.githubLogin.value
            if (token.isBlank() || login.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Connect GitHub first"))
            }
            _isBusy.value = true
            _statusMessage.value = "Pushing $projectName → $login/$repoName..."
            try {
                val safeMsg = commitMsg.replace("\"", "'")
                val remoteUrl = "https://$token@github.com/$login/$repoName.git"
                val script = """
                    cd "/home/zx/Projects/$projectName" && \
                    ( [ -d .git ] || git init -b main ) && \
                    git add -A && \
                    ( git diff --cached --quiet || git commit -m "$safeMsg" ) && \
                    ( git remote get-url origin >/dev/null 2>&1 && git remote set-url origin "$remoteUrl" || git remote add origin "$remoteUrl" ) && \
                    BRANCH=$(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo main) && \
                    git push -u origin "${'$'}BRANCH" --force-with-lease 2>&1
                """.trimIndent()
                val out = engine.runCommandOnce(script)
                val safeOut = out.replace(token, "***")
                if (safeOut.contains("fatal:", ignoreCase = true) || safeOut.contains("error:", ignoreCase = true)) {
                    ErrorLogManager.log("GitPush", "Push failed for $projectName", safeOut)
                    _statusMessage.value = "Push error — check Error Logs"
                    Result.failure(IllegalStateException(safeOut.take(260)))
                } else {
                    _statusMessage.value = "Pushed $projectName → github.com/$login/$repoName!"
                    Result.success(safeOut)
                }
            } finally {
                _isBusy.value = false
            }
        }

    fun disconnect() {
        prefs.clearGitHubAccount()
        _user.value = null
        _repos.value = emptyList()
        _statusMessage.value = "Disconnected from GitHub"
    }

    private fun configureGitAndGh(name: String, email: String, token: String) {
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
                [safe]
                	directory = *
                """.trimIndent() + "\n"
            )
            // Export GH_TOKEN helper script for gh CLI & automation
            val ghEnv = File(engine.bootstrap.homeDir, ".zx_github_env")
            ghEnv.writeText("export GH_TOKEN=\"$token\"\n")
            val bashrc = File(engine.bootstrap.homeDir, ".bashrc")
            if (bashrc.exists() && !bashrc.readText().contains(".zx_github_env")) {
                bashrc.appendText("\n[ -f ~/.zx_github_env ] && source ~/.zx_github_env\n")
            }
        } catch (_: Exception) {
        }
    }

    private fun apiRequest(method: String, urlStr: String, token: String, body: String? = null): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("User-Agent", "ZXLinux-Android/5.0")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val resp = stream?.bufferedReader()?.readText() ?: ""
        conn.disconnect()
        if (code !in 200..299) {
            throw IllegalStateException("GitHub API HTTP $code: ${resp.take(180)}")
        }
        return resp
    }
}
