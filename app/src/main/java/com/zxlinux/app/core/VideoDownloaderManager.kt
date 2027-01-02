package com.zxlinux.app.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import com.zxlinux.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.Locale

data class VideoFormatOption(
    val id: String,
    val label: String,
    val subLabel: String,
    val formatSelector: String,
    val isAudioOnly: Boolean = false,
    val ext: String = "mp4",
    val sizeText: String = ""
)

data class DownloadedVideoItem(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isAudio: Boolean
)

data class VideoDownloadState(
    val activeUrl: String = "",
    val videoTitle: String = "",
    val videoDuration: String = "",
    val videoSite: String = "",
    val fetchingFormats: Boolean = false,
    val formats: List<VideoFormatOption> = VideoDownloaderManager.defaultPresets(),
    val downloading: Boolean = false,
    val progressPct: Float = 0f,
    val speedText: String = "",
    val etaText: String = "",
    val statusText: String = "Ready — paste YouTube, Instagram, TikTok, or any video link",
    val lastSavedPath: String = "",
    val error: String? = null,
    val floatingEnabled: Boolean = false,
    val autoDetectOnly: Boolean = false,
    val ytdlpReady: Boolean = false,
    val downloadedFiles: List<DownloadedVideoItem> = emptyList()
)

class VideoDownloaderManager(
    private val context: Context,
    private val engine: UbuntuEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(VideoDownloadState())
    val state: StateFlow<VideoDownloadState> = _state.asStateFlow()

    private val prefs = context.getSharedPreferences("zx_video_dl", Context.MODE_PRIVATE)
    private var activeProcess: Process? = null
    private var downloadJob: Job? = null

    init {
        val enabled = prefs.getBoolean("floating_enabled", false)
        val autoOnly = prefs.getBoolean("auto_detect_only", false)
        _state.value = _state.value.copy(
            floatingEnabled = enabled,
            autoDetectOnly = autoOnly
        )
        createNotificationChannel()
        refreshReadiness()
        refreshDownloadedList()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val ch = NotificationChannel(
                NOTIF_CHANNEL_ID,
                "ZX Video Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live progress for YouTube/Instagram video downloads"
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun updateNotification(title: String, text: String, progress: Int = -1, ongoing: Boolean = true) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val builder = NotificationCompat.Builder(context, NOTIF_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
        if (progress in 0..100) {
            builder.setProgress(100, progress, false)
        }
        nm.notify(NOTIF_ID, builder.build())
    }

    fun setFloatingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("floating_enabled", enabled).apply()
        _state.value = _state.value.copy(floatingEnabled = enabled)
    }

    fun setAutoDetectOnly(autoOnly: Boolean) {
        prefs.edit().putBoolean("auto_detect_only", autoOnly).apply()
        _state.value = _state.value.copy(autoDetectOnly = autoOnly)
    }

    fun setUrl(url: String) {
        _state.value = _state.value.copy(activeUrl = url.trim(), error = null)
    }

    fun refreshReadiness() {
        scope.launch {
            val ok = File(engine.bootstrap.rootfsDir, "bin/yt-dlp").exists() ||
                File(engine.bootstrap.rootfsDir, "usr/local/bin/yt-dlp").exists() ||
                File(engine.bootstrap.rootfsDir, "usr/bin/yt-dlp").exists()
            _state.value = _state.value.copy(ytdlpReady = ok)
        }
    }

    fun getTargetDownloadDir(): Pair<File, String> {
        val sdRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val zxFolder = File(sdRoot, "ZXVideos")
        try {
            if (!zxFolder.exists()) zxFolder.mkdirs()
            if (zxFolder.exists() && zxFolder.canWrite()) {
                return zxFolder to "/sdcard/Download/ZXVideos"
            }
        } catch (_: Exception) {
        }
        try {
            if (!sdRoot.exists()) sdRoot.mkdirs()
            if (sdRoot.exists() && sdRoot.canWrite()) {
                return sdRoot to "/sdcard/Download"
            }
        } catch (_: Exception) {
        }
        val fallback = File(engine.bootstrap.homeDir, "Downloads").apply { mkdirs() }
        return fallback to "/home/zx/Downloads"
    }

    fun refreshDownloadedList() {
        scope.launch {
            val exts = setOf("mp4", "mkv", "webm", "mov", "mp3", "m4a", "opus")
            val dirs = listOf(
                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ZXVideos"),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                File(engine.bootstrap.homeDir, "Downloads")
            )
            val seen = mutableSetOf<String>()
            val items = mutableListOf<DownloadedVideoItem>()
            for (d in dirs) {
                if (!d.exists() || !d.canRead()) continue
                d.listFiles()?.filter { it.isFile && it.extension.lowercase(Locale.US) in exts }?.forEach { f ->
                    if (seen.add(f.absolutePath)) {
                        val ext = f.extension.lowercase(Locale.US)
                        items.add(
                            DownloadedVideoItem(
                                name = f.name,
                                path = f.absolutePath,
                                sizeBytes = f.length(),
                                lastModified = f.lastModified(),
                                isAudio = ext in setOf("mp3", "m4a", "opus")
                            )
                        )
                    }
                }
            }
            items.sortByDescending { it.lastModified }
            _state.value = _state.value.copy(downloadedFiles = items.take(40))
        }
    }

    fun extractUrlFromText(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val match = Regex("""https?://[^\s"'<>]+""").find(raw)
        return match?.value?.trimEnd('.', ',', ')', ']')
    }

    fun isSupportedVideoUrl(url: String): Boolean {
        val u = url.lowercase(Locale.US)
        return u.startsWith("http://") || u.startsWith("https://")
    }

    fun fetchFormats(rawUrl: String) {
        val cleanUrl = extractUrlFromText(rawUrl) ?: rawUrl.trim()
        if (!isSupportedVideoUrl(cleanUrl)) {
            _state.value = _state.value.copy(error = "Enter a valid http(s) video URL.")
            return
        }
        val ytOk = File(engine.bootstrap.rootfsDir, "bin/yt-dlp").exists() ||
            File(engine.bootstrap.rootfsDir, "usr/local/bin/yt-dlp").exists() ||
            File(engine.bootstrap.rootfsDir, "usr/bin/yt-dlp").exists()
        _state.value = _state.value.copy(
            activeUrl = cleanUrl,
            fetchingFormats = true,
            ytdlpReady = ytOk,
            error = null,
            statusText = "Fetching available formats & resolutions via yt-dlp..."
        )
        if (!ytOk) {
            _state.value = _state.value.copy(
                fetchingFormats = false,
                formats = defaultPresets(),
                error = "yt-dlp not installed yet — install/update zx1.tar via Pack Hub.",
                statusText = "Install zx1.tar to unlock real format probing & downloading."
            )
            return
        }

        scope.launch {
            val safeUrl = cleanUrl.replace("'", "'\"'\"'")
            val rawOut = try {
                engine.runCommandOnce(
                    "yt-dlp -J --no-playlist --socket-timeout 15 --no-warnings '$safeUrl' 2>/dev/null",
                    "/home/zx",
                    35
                )
            } catch (e: Exception) {
                ""
            }

            val jsonStart = rawOut.indexOf('{')
            val jsonEnd = rawOut.lastIndexOf('}')
            if (jsonStart >= 0 && jsonEnd > jsonStart) {
                try {
                    val obj = JSONObject(rawOut.substring(jsonStart, jsonEnd + 1))
                    val title = obj.optString("title", "Video").take(90)
                    val durSec = obj.optInt("duration", 0)
                    val durText = if (durSec > 0) {
                        val m = durSec / 60
                        val s = durSec % 60
                        String.format(Locale.US, "%d:%02d", m, s)
                    } else ""
                    val site = obj.optString("extractor_key", obj.optString("extractor", ""))
                    val parsedHeights = linkedMapOf<Int, Long>()
                    val fmts = obj.optJSONArray("formats")
                    if (fmts != null) {
                        for (i in 0 until fmts.length()) {
                            val f = fmts.optJSONObject(i) ?: continue
                            val vcodec = f.optString("vcodec", "none")
                            val h = f.optInt("height", 0)
                            if (vcodec != "none" && h in 144..4320) {
                                val fsize = f.optLong("filesize", f.optLong("filesize_approx", 0L))
                                val prev = parsedHeights[h] ?: 0L
                                if (fsize > prev) parsedHeights[h] = fsize
                            }
                        }
                    }
                    val opts = mutableListOf<VideoFormatOption>()
                    opts.add(
                        VideoFormatOption(
                            id = "best",
                            label = "Best Quality MP4",
                            subLabel = "Auto highest video + audio",
                            formatSelector = "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best",
                            ext = "mp4"
                        )
                    )
                    parsedHeights.keys.sortedDescending().take(6).forEach { h ->
                        val sz = parsedHeights[h] ?: 0L
                        val szTxt = if (sz > 0) formatBytes(sz) else ""
                        val tag = when {
                            h >= 2160 -> "4K UHD"
                            h >= 1440 -> "2K QHD"
                            h >= 1080 -> "Full HD"
                            h >= 720 -> "HD"
                            h >= 480 -> "SD"
                            else -> "Low"
                        }
                        opts.add(
                            VideoFormatOption(
                                id = "${h}p",
                                label = "${h}p $tag (MP4)",
                                subLabel = "Max ${h}p merged MP4",
                                formatSelector = "bestvideo[height<=${h}][ext=mp4]+bestaudio[ext=m4a]/best[height<=${h}][ext=mp4]/best[height<=${h}]",
                                ext = "mp4",
                                sizeText = szTxt
                            )
                        )
                    }
                    opts.add(
                        VideoFormatOption(
                            id = "mp3",
                            label = "MP3 Audio (192k)",
                            subLabel = "Extract audio only",
                            formatSelector = "bestaudio/best",
                            isAudioOnly = true,
                            ext = "mp3"
                        )
                    )
                    opts.add(
                        VideoFormatOption(
                            id = "m4a",
                            label = "M4A Audio",
                            subLabel = "Original mobile audio",
                            formatSelector = "bestaudio[ext=m4a]/bestaudio",
                            isAudioOnly = true,
                            ext = "m4a"
                        )
                    )
                    _state.value = _state.value.copy(
                        videoTitle = title,
                        videoDuration = durText,
                        videoSite = site,
                        formats = opts,
                        fetchingFormats = false,
                        statusText = "Found ${opts.size} formats — tap any resolution to download to /sdcard/Download/ZXVideos/"
                    )
                    return@launch
                } catch (_: Exception) {
                }
            }

            // Fallback presets still execute real yt-dlp cleanly
            _state.value = _state.value.copy(
                fetchingFormats = false,
                formats = defaultPresets(),
                videoTitle = cleanUrl.take(60),
                statusText = "Using quick presets (yt-dlp will auto-select best matching resolution)."
            )
        }
    }

    fun startDownload(rawUrl: String, option: VideoFormatOption) {
        val cleanUrl = extractUrlFromText(rawUrl) ?: rawUrl.trim()
        if (!isSupportedVideoUrl(cleanUrl)) {
            _state.value = _state.value.copy(error = "Invalid video URL.")
            return
        }
        val ytOk = File(engine.bootstrap.rootfsDir, "bin/yt-dlp").exists() ||
            File(engine.bootstrap.rootfsDir, "usr/local/bin/yt-dlp").exists() ||
            File(engine.bootstrap.rootfsDir, "usr/bin/yt-dlp").exists()
        if (!ytOk) {
            _state.value = _state.value.copy(
                error = "yt-dlp not installed yet — update zx1.tar via Pack Hub.",
                ytdlpReady = false
            )
            return
        }

        cancelDownload()
        val (outDir, linuxOutDir) = getTargetDownloadDir()
        val safeUrl = cleanUrl.replace("'", "'\"'\"'")
        val outTemplate = if (option.isAudioOnly) {
            "$linuxOutDir/%(title).80s.%(ext)s"
        } else {
            "$linuxOutDir/%(title).80s [%(height)sp].%(ext)s"
        }
        val cmd = if (option.id == "mp3") {
            "yt-dlp --newline --no-playlist -x --audio-format mp3 --audio-quality 192K -o '$outTemplate' '$safeUrl' 2>&1"
        } else if (option.isAudioOnly) {
            "yt-dlp --newline --no-playlist -f '${option.formatSelector}' -o '$outTemplate' '$safeUrl' 2>&1"
        } else {
            "yt-dlp --newline --no-playlist -f '${option.formatSelector}' --merge-output-format mp4 -o '$outTemplate' '$safeUrl' 2>&1"
        }

        _state.value = _state.value.copy(
            activeUrl = cleanUrl,
            downloading = true,
            progressPct = 0.02f,
            speedText = "",
            etaText = "",
            error = null,
            statusText = "Starting ${option.label} download → $linuxOutDir"
        )
        updateNotification("Downloading (${option.label})", cleanUrl.take(50), 2, ongoing = true)

        val pctRegex = Regex("""\[download\]\s+([0-9]+(?:\.[0-9]+)?)%(?:.*?at\s+([^\s]+))?(?:.*?ETA\s+([^\s]+))?""")
        val destRegex = Regex("""\[(?:download|Merger|ExtractAudio)\]\s+(?:Destination:\s+|Merging formats into\s+"?|Extracting audio.*Destination:\s+)([^\r\n"]+)""")

        downloadJob = scope.launch {
            var savedFilePath = ""
            var lastErrorLine = ""
            try {
                val proc = engine.startRawProotProcess(cmd, "/home/zx")
                activeProcess = proc
                val reader = BufferedReader(InputStreamReader(proc.inputStream))
                while (true) {
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isEmpty()) continue
                    val pm = pctRegex.find(trimmed)
                    if (pm != null) {
                        val pct = (pm.groupValues[1].toFloatOrNull() ?: 0f).coerceIn(0f, 100f)
                        val spd = pm.groupValues.getOrNull(2).orEmpty()
                        val eta = pm.groupValues.getOrNull(3).orEmpty()
                        _state.value = _state.value.copy(
                            progressPct = pct / 100f,
                            speedText = spd,
                            etaText = eta,
                            statusText = "Downloading ${pct.toInt()}% ${if (spd.isNotBlank()) "• $spd" else ""} ${if (eta.isNotBlank()) "• ETA $eta" else ""}".trim()
                        )
                        updateNotification(
                            "ZX Video Download (${pct.toInt()}%)",
                            listOfNotNull(option.label, spd.takeIf { it.isNotBlank() }, eta.takeIf { it.isNotBlank() }?.let { "ETA $it" }).joinToString(" • "),
                            pct.toInt(),
                            ongoing = true
                        )
                    } else {
                        val dm = destRegex.find(trimmed)
                        if (dm != null) {
                            savedFilePath = dm.groupValues[1].trim().trim('"')
                        }
                        if (trimmed.startsWith("ERROR:")) {
                            lastErrorLine = trimmed
                        }
                    }
                }
                val code = proc.waitFor()
                activeProcess = null
                if (code == 0) {
                    // Trigger Android MediaScanner so Gallery / Files see it immediately
                    val scanTarget = if (savedFilePath.startsWith("/sdcard/")) {
                        File(savedFilePath.replaceFirst("/sdcard/", Environment.getExternalStorageDirectory().absolutePath + "/"))
                    } else outDir
                    val toScan = if (scanTarget.isFile) arrayOf(scanTarget.absolutePath) else outDir.listFiles()?.map { it.absolutePath }?.toTypedArray() ?: emptyArray()
                    if (toScan.isNotEmpty()) {
                        try {
                            MediaScannerConnection.scanFile(context, toScan, null, null)
                        } catch (_: Exception) {
                        }
                    }
                    _state.value = _state.value.copy(
                        downloading = false,
                        progressPct = 1f,
                        speedText = "",
                        etaText = "",
                        lastSavedPath = savedFilePath.ifBlank { linuxOutDir },
                        statusText = "Saved to $linuxOutDir!"
                    )
                    updateNotification("Download Complete", "Saved to $linuxOutDir", 100, ongoing = false)
                    refreshDownloadedList()
                } else {
                    val err = lastErrorLine.ifBlank { "Download failed (exit $code). Check URL or update yt-dlp." }
                    _state.value = _state.value.copy(
                        downloading = false,
                        error = err,
                        statusText = err
                    )
                    updateNotification("Download Failed", err.take(80), -1, ongoing = false)
                }
            } catch (e: Exception) {
                activeProcess = null
                val msg = e.message ?: "Download cancelled"
                _state.value = _state.value.copy(
                    downloading = false,
                    statusText = msg,
                    error = if (msg.contains("cancel", true)) null else msg
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        try { activeProcess?.destroyForcibly() } catch (_: Exception) {}
        activeProcess = null
        if (_state.value.downloading) {
            _state.value = _state.value.copy(
                downloading = false,
                statusText = "Download cancelled",
                speedText = "",
                etaText = ""
            )
        }
    }

    companion object {
        const val NOTIF_CHANNEL_ID = "zx_video_downloads"
        const val NOTIF_ID = 4421

        fun defaultPresets(): List<VideoFormatOption> = listOf(
            VideoFormatOption("best", "Best Quality MP4", "Auto highest video + audio", "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best"),
            VideoFormatOption("1080p", "1080p Full HD (MP4)", "Sharp HD video", "bestvideo[height<=1080][ext=mp4]+bestaudio[ext=m4a]/best[height<=1080][ext=mp4]/best[height<=1080]"),
            VideoFormatOption("720p", "720p HD (MP4)", "Balanced size & quality", "bestvideo[height<=720][ext=mp4]+bestaudio[ext=m4a]/best[height<=720][ext=mp4]/best[height<=720]"),
            VideoFormatOption("480p", "480p SD (MP4)", "Data saver video", "bestvideo[height<=480][ext=mp4]+bestaudio[ext=m4a]/best[height<=480][ext=mp4]/best[height<=480]"),
            VideoFormatOption("360p", "360p Compact (MP4)", "Smallest file size", "bestvideo[height<=360][ext=mp4]+bestaudio[ext=m4a]/best[height<=360][ext=mp4]/best[height<=360]"),
            VideoFormatOption("mp3", "MP3 Audio (192k)", "Extract audio only", "bestaudio/best", isAudioOnly = true, ext = "mp3"),
            VideoFormatOption("m4a", "M4A Audio", "Native mobile audio", "bestaudio[ext=m4a]/bestaudio", isAudioOnly = true, ext = "m4a")
        )

        fun formatBytes(bytes: Long): String = when {
            bytes >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", bytes / 1_073_741_824.0)
            bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
            bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
