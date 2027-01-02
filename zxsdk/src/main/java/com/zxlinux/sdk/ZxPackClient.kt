package com.zxlinux.sdk

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads ZX Linux packs (`zx-linux.tar`, `zx-media.tar`) and fetches `manifest.json`
 * with automatic EPERM-safe storage fallback and SHA-256 verification.
 */
class ZxPackClient(private val runtime: ZxProotRuntime) {

    companion object {
        const val DEFAULT_MANIFEST_URL =
            "https://github.com/treeklyz-afk/zx-linux/releases/latest/download/manifest.json"
    }

    suspend fun fetchPacks(manifestUrl: String = DEFAULT_MANIFEST_URL): Result<List<ZxPackInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(manifestUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12_000
                    readTimeout = 15_000
                    setRequestProperty("User-Agent", "ZX-Linux-SDK/${ZxSdk.VERSION}")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val json = JSONObject(body)
                val arr = json.optJSONArray("packs") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        add(
                            ZxPackInfo(
                                id = obj.optString("id"),
                                filename = obj.optString("filename"),
                                url = obj.optString("url"),
                                sizeBytes = obj.optLong("size", 0L),
                                sha256 = obj.optString("sha256")
                            )
                        )
                    }
                }
            }
        }

    suspend fun downloadPack(
        pack: ZxPackInfo,
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val targetDir = runtime.resolveWritablePacksDir()
            val outFile = File(targetDir, pack.filename)
            val tmpFile = File(targetDir, "${pack.filename}.part")

            val conn = (URL(pack.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "ZX-Linux-SDK/${ZxSdk.VERSION}")
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: pack.sizeBytes
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        downloaded += n
                        onProgress(downloaded, total)
                    }
                }
            }
            conn.disconnect()

            if (pack.sha256.isNotBlank()) {
                val actual = sha256Hex(tmpFile)
                check(actual.equals(pack.sha256, ignoreCase = true)) {
                    "SHA-256 mismatch for ${pack.filename}: expected ${pack.sha256.take(12)}, got ${actual.take(12)}"
                }
            }
            if (outFile.exists()) outFile.delete()
            check(tmpFile.renameTo(outFile)) { "Failed to finalize ${outFile.absolutePath}" }
            outFile
        }
    }

    private fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { ins ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
