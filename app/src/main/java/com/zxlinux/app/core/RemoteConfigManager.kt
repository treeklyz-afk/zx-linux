package com.zxlinux.app.core

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class RemotePackInfo(
    val id: String,
    val name: String,
    val subtitle: String,
    val version: String,
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String,
    val tools: List<String>
)

data class RemoteMaintenanceState(
    val enabled: Boolean = false,
    val title: String = "ZX Linux Maintenance",
    val message: String = "Upgrading services. Please check back shortly.",
    val eta: String = "",
    val allowTerminal: Boolean = true
)

data class RemoteAnnouncementState(
    val enabled: Boolean = false,
    val text: String = "",
    val actionUrl: String = ""
)

data class RemoteFeaturesState(
    val videoDownloader: Boolean = true,
    val airgorah: Boolean = false,
    val codeEditor: Boolean = true,
    val mediaPack: Boolean = true,
    val deployPack: Boolean = true,
    val toolchain: Boolean = true
)

data class RemoteUpdateState(
    val latestVersionCode: Int = 14,
    val latestVersionName: String = "8.0.0",
    val apkUrl: String = "",
    val changelog: String = "",
    val forceUpdate: Boolean = false
)

data class RemoteConfigState(
    val loadedFromNetwork: Boolean = false,
    val version: String = "8.0.0",
    val maintenance: RemoteMaintenanceState = RemoteMaintenanceState(),
    val announcement: RemoteAnnouncementState = RemoteAnnouncementState(),
    val features: RemoteFeaturesState = RemoteFeaturesState(),
    val update: RemoteUpdateState = RemoteUpdateState(),
    val packs: List<RemotePackInfo> = RemoteConfigManager.defaultPacks(),
    val patchVersion: String = "",
    val patchScriptUrl: String = "",
    val patchSha256: String = ""
)

/**
 * Fetches & caches real-time `manifest.json` from GitHub Releases (latest).
 * Powers:
 *  - Real-time Maintenance Mode (no APK rebuild needed!)
 *  - Dynamic Home feature flags & announcements
 *  - Modular pack catalog (`media` & `deploy`) with SHA-256 checksums
 *  - Safe APK self-update notifications
 *  - SHA-256 verified script/config patch metadata (note: Android 14+ forbids
 *    writable dynamic .dex bytecode loading for security & stability).
 */
class RemoteConfigManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheFile: File = File("/sdcard/ZXLinux/manifest.json")
    private val internalCacheFile: File = File(context.filesDir, "manifest_cache.json")

    private val _config = MutableStateFlow(RemoteConfigState())
    val config: StateFlow<RemoteConfigState> = _config.asStateFlow()

    init {
        loadCached()
        refresh()
    }

    private fun loadCached() {
        val raw = when {
            cacheFile.exists() && cacheFile.canRead() -> try { cacheFile.readText() } catch (_: Exception) { "" }
            internalCacheFile.exists() -> try { internalCacheFile.readText() } catch (_: Exception) { "" }
            else -> ""
        }
        if (raw.isNotBlank()) {
            parseManifest(raw, fromNetwork = false)
        }
    }

    fun refresh() {
        scope.launch {
            val sources = listOf(
                "${CloudHubManager.INTERNAL_GATEWAY}/api/app/config",
                MANIFEST_URL
            )
            for (src in sources) {
                try {
                    val conn = (URL(src).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 8000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "ZXLinux/8.2")
                        setRequestProperty("Cache-Control", "no-cache")
                    }
                    val ok = conn.responseCode in 200..299
                    val body = if (ok) conn.inputStream.bufferedReader().readText() else ""
                    conn.disconnect()
                    if (ok && body.trimStart().startsWith("{")) {
                        try { internalCacheFile.writeText(body) } catch (_: Exception) {}
                        try {
                            cacheFile.parentFile?.mkdirs()
                            if (cacheFile.parentFile?.canWrite() == true) {
                                cacheFile.writeText(body)
                            }
                        } catch (_: Exception) {}
                        parseManifest(body, fromNetwork = true)
                        return@launch
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun parseManifest(raw: String, fromNetwork: Boolean) {
        try {
            val obj = JSONObject(raw)
            val m = obj.optJSONObject("maintenance")
            val maint = RemoteMaintenanceState(
                enabled = m?.optBoolean("enabled", false) ?: false,
                title = m?.optString("title", "ZX Linux Maintenance") ?: "ZX Linux Maintenance",
                message = m?.optString("message", "Upgrading services. Please check back shortly.") ?: "",
                eta = m?.optString("eta", "") ?: "",
                allowTerminal = m?.optBoolean("allow_terminal", true) ?: true
            )
            val a = obj.optJSONObject("announcement")
            val ann = RemoteAnnouncementState(
                enabled = a?.optBoolean("enabled", false) ?: false,
                text = a?.optString("text", "") ?: "",
                actionUrl = a?.optString("action_url", "") ?: ""
            )
            val f = obj.optJSONObject("features")
            val feat = RemoteFeaturesState(
                videoDownloader = f?.optBoolean("video_downloader", true) ?: true,
                airgorah = f?.optBoolean("airgorah", true) ?: true,
                codeEditor = f?.optBoolean("code_editor", true) ?: true,
                mediaPack = f?.optBoolean("media_pack", true) ?: true,
                deployPack = f?.optBoolean("deploy_pack", true) ?: true,
                toolchain = f?.optBoolean("toolchain", true) ?: true
            )
            val u = obj.optJSONObject("update")
            val upd = RemoteUpdateState(
                latestVersionCode = u?.optInt("latest_version_code", 12) ?: 12,
                latestVersionName = u?.optString("latest_version_name", "7.0.0") ?: "7.0.0",
                apkUrl = u?.optString("apk_url", "") ?: "",
                changelog = u?.optString("changelog", "") ?: "",
                forceUpdate = u?.optBoolean("force_update", false) ?: false
            )
            val p = obj.optJSONObject("patch")
            val packsArr: JSONArray? = obj.optJSONArray("packs")
            val packs = if (packsArr != null && packsArr.length() > 0) {
                (0 until packsArr.length()).mapNotNull { i ->
                    val po = packsArr.optJSONObject(i) ?: return@mapNotNull null
                    val toolsArr = po.optJSONArray("tools")
                    val tools = if (toolsArr != null) {
                        (0 until toolsArr.length()).map { ti -> toolsArr.optString(ti) }.filter { it.isNotBlank() }
                    } else emptyList()
                    RemotePackInfo(
                        id = po.optString("id"),
                        name = po.optString("name", po.optString("id")),
                        subtitle = po.optString("subtitle", ""),
                        version = po.optString("version", "7.0.0"),
                        fileName = po.optString("file", "zx-${po.optString("id")}.tar.xz"),
                        url = po.optString("url"),
                        sizeBytes = po.optLong("size_bytes", 0L),
                        sha256 = po.optString("sha256", ""),
                        tools = tools
                    )
                }
            } else {
                defaultPacks()
            }

            _config.value = RemoteConfigState(
                loadedFromNetwork = fromNetwork,
                version = obj.optString("version", "7.0.0"),
                maintenance = maint,
                announcement = ann,
                features = feat,
                update = upd,
                packs = packs,
                patchVersion = if (p?.optBoolean("enabled", false) == true) p.optString("version", "") else "",
                patchScriptUrl = if (p?.optBoolean("enabled", false) == true) p.optString("script_url", "") else "",
                patchSha256 = if (p?.optBoolean("enabled", false) == true) p.optString("sha256", "") else ""
            )
        } catch (_: Exception) {
        }
    }

    companion object {
        const val MANIFEST_URL =
            "https://github.com/treeklyz-afk/zx-linux/releases/latest/download/manifest.json"
        const val RELEASE_BASE =
            "https://github.com/treeklyz-afk/zx-linux/releases/latest/download"

        fun defaultPacks(): List<RemotePackInfo> = listOf(
            RemotePackInfo(
                id = "media",
                name = "Media Tools Pack",
                subtitle = "yt-dlp • ffmpeg • aria2 • python",
                version = "7.0.0",
                fileName = "zx-media.tar",
                url = "$RELEASE_BASE/zx-media.tar",
                sizeBytes = 0L,
                sha256 = "",
                tools = listOf("yt-dlp", "ffmpeg", "ffprobe", "aria2c", "python3")
            ),
            RemotePackInfo(
                id = "linux",
                name = "ZX Linux Core Pack",
                subtitle = "Termux ARM64 • python • git • ssh • cloudflared • gh",
                version = "8.0.0",
                fileName = "zx-linux.tar",
                url = "$RELEASE_BASE/zx-linux.tar",
                sizeBytes = 0L,
                sha256 = "",
                tools = listOf("cloudflared", "gh", "git", "ssh", "python3", "zx-tunnel", "zx-gh-push")
            )
        )
    }
}
