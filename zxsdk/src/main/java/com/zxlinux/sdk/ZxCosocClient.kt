package com.zxlinux.sdk

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Client for the ZX Linux Cosoc Unified Gateway deployed on Cloudflare Workers.
 */
class ZxCosocClient(
    val gatewayBaseUrl: String = DEFAULT_GATEWAY_URL
) {
    companion object {
        const val DEFAULT_GATEWAY_URL = "https://zx-cosoc-gateway.treeklyz.workers.dev"
    }

    suspend fun health(): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "${gatewayBaseUrl.trimEnd('/')}/api/cosoc/health"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            JSONObject(text)
        }
    }

    suspend fun register(config: ZxCosocConfig): Result<ZxCosocRoute> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "${gatewayBaseUrl.trimEnd('/')}/api/cosoc/register"
            val payload = JSONObject().apply {
                put("name", config.name)
                if (config.slug.isNotBlank()) put("slug", config.slug)
                put("backendUrl", config.backendUrl)
                put("backendLabel", config.backendLabel)
                put("hostingUrl", config.hostingUrl)
                put("hostingLabel", config.hostingLabel)
                put("storageUrl", config.storageUrl)
                put("storageLabel", config.storageLabel)
                put("apiPrefix", config.apiPrefix)
                put("mediaPrefix", config.mediaPrefix)
                if (config.adminKey.isNotBlank()) put("adminKey", config.adminKey)
            }
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Content-Type", "application/json")
                if (config.adminKey.isNotBlank()) setRequestProperty("X-Cosoc-Key", config.adminKey)
            }
            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            val json = JSONObject(text)
            ZxCosocRoute(
                ok = json.optBoolean("ok", false),
                slug = json.optString("slug"),
                adminKey = json.optString("adminKey"),
                publicUrl = json.optString("publicUrl"),
                apiUrl = json.optString("apiUrl"),
                mediaUrl = json.optString("mediaUrl"),
                configUrl = json.optString("configUrl"),
                error = json.optString("error")
            )
        }
    }
}
