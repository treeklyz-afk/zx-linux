package com.zxlinux.app.core

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class SavedBackend(
    val id: String,
    val provider: String, // "render", "railway", "fly", "custom"
    val name: String,
    val token: String = "",
    val baseUrl: String = "",
    val ownerId: String = "",
    val extraJson: String = ""
)

data class RenderServiceInfo(
    val id: String,
    val name: String,
    val type: String,
    val url: String,
    val status: String,
    val repo: String,
    val branch: String,
    val updatedAt: String
)

data class SavedHosting(
    val id: String,
    val provider: String, // "infinityfree", "google", "netlify", "vercel", "cpanel", "custom"
    val name: String,
    val siteUrl: String,
    val token: String = "",
    val hostOrAccount: String = "",
    val username: String = "",
    val phpMyAdminUrl: String = "",
    val dbHost: String = "",
    val dbName: String = "",
    val dbUser: String = "",
    val dbPass: String = "",
    val notes: String = ""
)

data class HostingSiteInfo(
    val id: String,
    val name: String,
    val url: String,
    val provider: String,
    val state: String
)

data class SavedStorage(
    val id: String,
    val provider: String, // "b2", "cloudinary", "supabase", "r2"
    val name: String,
    val endpointOrCloud: String,
    val keyIdOrApiKey: String,
    val secretOrPreset: String,
    val bucketName: String = "",
    val publicBaseUrl: String = ""
)

data class StorageRemoteItem(
    val name: String,
    val url: String,
    val sizeText: String = "",
    val provider: String = ""
)

data class SavedCosocProject(
    val id: String,
    val name: String,
    val slug: String,
    val backendLabel: String,
    val backendUrl: String,
    val hostingLabel: String,
    val hostingUrl: String,
    val storageLabel: String,
    val storageUrl: String,
    val publicUrl: String,
    val apiUrl: String,
    val mediaUrl: String,
    val configUrl: String,
    val adminKey: String,
    val updatedAt: String
)

data class VideoBookmark(
    val title: String,
    val url: String,
    val addedAt: Long = System.currentTimeMillis()
)

class CloudHubManager(private val context: Context) {
    private val sp = context.getSharedPreferences("zx_cloud_hub", Context.MODE_PRIVATE)

    companion object {
        // Internal edge gateway URL — intentionally NOT displayed in app UI
        internal const val INTERNAL_GATEWAY = "https://zx-cosoc-gateway.treeklyz.workers.dev"
    }

    private val _backends = MutableStateFlow(loadBackends())
    val backends: StateFlow<List<SavedBackend>> = _backends.asStateFlow()

    private val _renderServices = MutableStateFlow<List<RenderServiceInfo>>(emptyList())
    val renderServices: StateFlow<List<RenderServiceInfo>> = _renderServices.asStateFlow()

    private val _hostings = MutableStateFlow(loadHostings())
    val hostings: StateFlow<List<SavedHosting>> = _hostings.asStateFlow()

    private val _hostingSites = MutableStateFlow<List<HostingSiteInfo>>(emptyList())
    val hostingSites: StateFlow<List<HostingSiteInfo>> = _hostingSites.asStateFlow()

    private val _storages = MutableStateFlow(loadStorages())
    val storages: StateFlow<List<SavedStorage>> = _storages.asStateFlow()

    private val _storageItems = MutableStateFlow<List<StorageRemoteItem>>(emptyList())
    val storageItems: StateFlow<List<StorageRemoteItem>> = _storageItems.asStateFlow()

    private val _cosocProjects = MutableStateFlow(loadCosocProjects())
    val cosocProjects: StateFlow<List<SavedCosocProject>> = _cosocProjects.asStateFlow()

    private val _videoBookmarks = MutableStateFlow(loadVideoBookmarks())
    val videoBookmarks: StateFlow<List<VideoBookmark>> = _videoBookmarks.asStateFlow()

    private val _cfGatewayUrl = MutableStateFlow(INTERNAL_GATEWAY)
    val cfGatewayUrl: StateFlow<String> = _cfGatewayUrl.asStateFlow()

    private val _cfStatus = MutableStateFlow("Cloud Sync Active")
    val cfStatus: StateFlow<String> = _cfStatus.asStateFlow()

    // ---------------- VIDEO BOOKMARKS ----------------
    fun addVideoBookmark(title: String, url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        val next = listOf(VideoBookmark(title.ifBlank { cleanUrl.substringAfterLast('/').take(32) }, cleanUrl)) +
            _videoBookmarks.value.filterNot { it.url == cleanUrl }
        val trimmed = next.take(30)
        _videoBookmarks.value = trimmed
        val arr = JSONArray()
        trimmed.forEach {
            arr.put(JSONObject().put("title", it.title).put("url", it.url).put("addedAt", it.addedAt))
        }
        sp.edit().putString("video_bookmarks", arr.toString()).apply()
    }

    fun removeVideoBookmark(url: String) {
        val next = _videoBookmarks.value.filterNot { it.url == url }
        _videoBookmarks.value = next
        val arr = JSONArray()
        next.forEach {
            arr.put(JSONObject().put("title", it.title).put("url", it.url).put("addedAt", it.addedAt))
        }
        sp.edit().putString("video_bookmarks", arr.toString()).apply()
    }

    private fun loadVideoBookmarks(): List<VideoBookmark> {
        val raw = sp.getString("video_bookmarks", null) ?: return listOf(
            VideoBookmark("Big Buck Bunny (MP4 Test)", "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"),
            VideoBookmark("Tears of Steel (HLS/MP4)", "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4")
        )
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(VideoBookmark(o.optString("title"), o.optString("url"), o.optLong("addedAt")))
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun inspectDirectVideo(url: String): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val enc = URLEncoder.encode(url.trim(), "UTF-8")
            val body = httpGet("${_cfGatewayUrl.value.trimEnd('/')}/api/cosoc/video-meta?url=$enc")
            JSONObject(body)
        }
    }

    // ---------------- BACKEND HOSTS (Render + Custom) ----------------
    fun saveBackend(item: SavedBackend) {
        val next = listOf(item) + _backends.value.filterNot { it.id == item.id }
        _backends.value = next
        persistBackends(next)
    }

    fun removeBackend(id: String) {
        val next = _backends.value.filterNot { it.id == id }
        _backends.value = next
        persistBackends(next)
    }

    private fun persistBackends(list: List<SavedBackend>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("provider", it.provider)
                    .put("name", it.name)
                    .put("token", it.token)
                    .put("baseUrl", it.baseUrl)
                    .put("ownerId", it.ownerId)
                    .put("extraJson", it.extraJson)
            )
        }
        sp.edit().putString("backends", arr.toString()).apply()
    }

    private fun loadBackends(): List<SavedBackend> {
        val raw = sp.getString("backends", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SavedBackend(
                            id = o.optString("id"),
                            provider = o.optString("provider", "custom"),
                            name = o.optString("name"),
                            token = o.optString("token"),
                            baseUrl = o.optString("baseUrl"),
                            ownerId = o.optString("ownerId"),
                            extraJson = o.optString("extraJson")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchRenderServices(token: String): Result<List<RenderServiceInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val headers = mapOf("Authorization" to "Bearer ${token.trim()}", "Accept" to "application/json")
            val body = httpGet("https://api.render.com/v1/services?limit=25", headers)
            val arr = JSONArray(body)
            val parsed = buildList {
                for (i in 0 until arr.length()) {
                    val wrapper = arr.getJSONObject(i)
                    val s = wrapper.optJSONObject("service") ?: wrapper
                    val sd = s.optJSONObject("serviceDetails")
                    add(
                        RenderServiceInfo(
                            id = s.optString("id"),
                            name = s.optString("name"),
                            type = s.optString("type", "web_service"),
                            url = sd?.optString("url").orEmpty(),
                            status = if (s.optString("suspended") == "suspended") "suspended" else "live",
                            repo = s.optString("repo"),
                            branch = s.optString("branch", "main"),
                            updatedAt = s.optString("updatedAt")
                        )
                    )
                }
            }
            _renderServices.value = parsed
            parsed
        }
    }

    suspend fun fetchRenderOwnerId(token: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val headers = mapOf("Authorization" to "Bearer ${token.trim()}", "Accept" to "application/json")
            val body = httpGet("https://api.render.com/v1/owners?limit=1", headers)
            val arr = JSONArray(body)
            check(arr.length() > 0) { "No Render workspace/owner found for this token" }
            val owner = arr.getJSONObject(0).optJSONObject("owner") ?: arr.getJSONObject(0)
            owner.getString("id")
        }
    }

    suspend fun renderAction(token: String, serviceId: String, action: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val headers = mapOf("Authorization" to "Bearer ${token.trim()}", "Accept" to "application/json")
                val url = when (action) {
                    "deploy" -> "https://api.render.com/v1/services/$serviceId/deploys"
                    "restart" -> "https://api.render.com/v1/services/$serviceId/restart"
                    "suspend" -> "https://api.render.com/v1/services/$serviceId/suspend"
                    "resume" -> "https://api.render.com/v1/services/$serviceId/resume"
                    else -> error("Unknown action: $action")
                }
                httpPostJson(url, "{}", headers)
                "Action '$action' triggered successfully!"
            }
        }

    suspend fun createRenderWebService(
        token: String,
        name: String,
        repoUrl: String,
        branch: String,
        buildCmd: String,
        startCmd: String,
        runtime: String = "node"
    ): Result<RenderServiceInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val ownerId = fetchRenderOwnerId(token).getOrThrow()
            val payload = JSONObject().apply {
                put("type", "web_service")
                put("name", name.trim())
                put("ownerId", ownerId)
                put("repo", repoUrl.trim())
                put("branch", branch.ifBlank { "main" })
                put("autoDeploy", "yes")
                put("serviceDetails", JSONObject().apply {
                    put("runtime", runtime)
                    put("plan", "free")
                    put("region", "oregon")
                    put("envSpecificDetails", JSONObject().apply {
                        put("buildCommand", buildCmd)
                        put("startCommand", startCmd)
                    })
                })
            }
            val headers = mapOf("Authorization" to "Bearer ${token.trim()}", "Accept" to "application/json")
            val body = httpPostJson("https://api.render.com/v1/services", payload.toString(), headers)
            val obj = JSONObject(body)
            val s = obj.optJSONObject("service") ?: obj
            val sd = s.optJSONObject("serviceDetails")
            RenderServiceInfo(
                id = s.optString("id"),
                name = s.optString("name", name),
                type = s.optString("type", "web_service"),
                url = sd?.optString("url").orEmpty(),
                status = "creating",
                repo = s.optString("repo", repoUrl),
                branch = s.optString("branch", branch),
                updatedAt = s.optString("updatedAt")
            )
        }
    }

    // ---------------- WEB HOSTING ----------------
    fun saveHosting(item: SavedHosting) {
        val next = listOf(item) + _hostings.value.filterNot { it.id == item.id }
        _hostings.value = next
        persistHostings(next)
    }

    fun removeHosting(id: String) {
        val next = _hostings.value.filterNot { it.id == id }
        _hostings.value = next
        persistHostings(next)
    }

    private fun persistHostings(list: List<SavedHosting>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("provider", it.provider)
                    .put("name", it.name)
                    .put("siteUrl", it.siteUrl)
                    .put("token", it.token)
                    .put("hostOrAccount", it.hostOrAccount)
                    .put("username", it.username)
                    .put("phpMyAdminUrl", it.phpMyAdminUrl)
                    .put("dbHost", it.dbHost)
                    .put("dbName", it.dbName)
                    .put("dbUser", it.dbUser)
                    .put("dbPass", it.dbPass)
                    .put("notes", it.notes)
            )
        }
        sp.edit().putString("hostings", arr.toString()).apply()
    }

    private fun loadHostings(): List<SavedHosting> {
        val raw = sp.getString("hostings", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SavedHosting(
                            id = o.optString("id"),
                            provider = o.optString("provider", "infinityfree"),
                            name = o.optString("name"),
                            siteUrl = o.optString("siteUrl"),
                            token = o.optString("token"),
                            hostOrAccount = o.optString("hostOrAccount"),
                            username = o.optString("username"),
                            phpMyAdminUrl = o.optString("phpMyAdminUrl"),
                            dbHost = o.optString("dbHost"),
                            dbName = o.optString("dbName"),
                            dbUser = o.optString("dbUser"),
                            dbPass = o.optString("dbPass"),
                            notes = o.optString("notes")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchNetlifySites(token: String): Result<List<HostingSiteInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = httpGet("https://api.netlify.com/api/v1/sites", mapOf("Authorization" to "Bearer ${token.trim()}"))
            val arr = JSONArray(body)
            val sites = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        HostingSiteInfo(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            url = o.optString("ssl_url").ifBlank { o.optString("url") },
                            provider = "netlify",
                            state = o.optString("state", "live")
                        )
                    )
                }
            }
            _hostingSites.value = sites
            sites
        }
    }

    suspend fun fetchVercelProjects(token: String): Result<List<HostingSiteInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = httpGet("https://api.vercel.com/v9/projects", mapOf("Authorization" to "Bearer ${token.trim()}"))
            val arr = JSONObject(body).optJSONArray("projects") ?: JSONArray()
            val sites = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val alias = o.optString("name")
                    add(
                        HostingSiteInfo(
                            id = o.optString("id"),
                            name = alias,
                            url = "https://$alias.vercel.app",
                            provider = "vercel",
                            state = "live"
                        )
                    )
                }
            }
            _hostingSites.value = sites
            sites
        }
    }

    suspend fun pingUrl(url: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val start = System.currentTimeMillis()
            val conn = (URL(url.trim()).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            conn.disconnect()
            "HTTP $code • ${System.currentTimeMillis() - start} ms"
        }
    }

    // ---------------- CLOUD STORAGE (B2, Cloudinary, Supabase, R2) ----------------
    fun saveStorage(item: SavedStorage) {
        val next = listOf(item) + _storages.value.filterNot { it.id == item.id }
        _storages.value = next
        persistStorages(next)
    }

    fun removeStorage(id: String) {
        val next = _storages.value.filterNot { it.id == id }
        _storages.value = next
        persistStorages(next)
    }

    private fun persistStorages(list: List<SavedStorage>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("provider", it.provider)
                    .put("name", it.name)
                    .put("endpointOrCloud", it.endpointOrCloud)
                    .put("keyIdOrApiKey", it.keyIdOrApiKey)
                    .put("secretOrPreset", it.secretOrPreset)
                    .put("bucketName", it.bucketName)
                    .put("publicBaseUrl", it.publicBaseUrl)
            )
        }
        sp.edit().putString("storages", arr.toString()).apply()
    }

    private fun loadStorages(): List<SavedStorage> {
        val raw = sp.getString("storages", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SavedStorage(
                            id = o.optString("id"),
                            provider = o.optString("provider", "cloudinary"),
                            name = o.optString("name"),
                            endpointOrCloud = o.optString("endpointOrCloud"),
                            keyIdOrApiKey = o.optString("keyIdOrApiKey"),
                            secretOrPreset = o.optString("secretOrPreset"),
                            bucketName = o.optString("bucketName"),
                            publicBaseUrl = o.optString("publicBaseUrl")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun testBackblazeB2(storage: SavedStorage): Result<List<StorageRemoteItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val creds = Base64.encodeToString(
                    "${storage.keyIdOrApiKey.trim()}:${storage.secretOrPreset.trim()}".toByteArray(),
                    Base64.NO_WRAP
                )
                val authBody = httpGet(
                    "https://api.backblazeb2.com/b2api/v2/b2_authorize_account",
                    mapOf("Authorization" to "Basic $creds")
                )
                val auth = JSONObject(authBody)
                val apiUrl = auth.getString("apiUrl")
                val authToken = auth.getString("authorizationToken")
                val accountId = auth.getString("accountId")
                val dlUrl = auth.optString("downloadUrl")

                val bucketPayload = JSONObject().put("accountId", accountId).toString()
                val bucketsBody = httpPostJson(
                    "$apiUrl/b2api/v2/b2_list_buckets",
                    bucketPayload,
                    mapOf("Authorization" to authToken)
                )
                val buckets = JSONObject(bucketsBody).optJSONArray("buckets") ?: JSONArray()
                val list = buildList {
                    for (i in 0 until buckets.length()) {
                        val b = buckets.getJSONObject(i)
                        val bName = b.optString("bucketName")
                        add(
                            StorageRemoteItem(
                                name = bName,
                                url = "$dlUrl/file/$bName",
                                sizeText = b.optString("bucketType", "bucket"),
                                provider = "b2"
                            )
                        )
                    }
                }
                _storageItems.value = list
                list
            }
        }

    suspend fun fetchSupabaseBuckets(storage: SavedStorage): Result<List<StorageRemoteItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = storage.endpointOrCloud.trim().trimEnd('/')
                val key = storage.secretOrPreset.trim().ifBlank { storage.keyIdOrApiKey.trim() }
                val headers = mapOf("apikey" to key, "Authorization" to "Bearer $key")
                val body = httpGet("$base/storage/v1/bucket", headers)
                val arr = JSONArray(body)
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val b = arr.getJSONObject(i)
                        val bName = b.optString("name")
                        add(
                            StorageRemoteItem(
                                name = bName,
                                url = "$base/storage/v1/object/public/$bName",
                                sizeText = if (b.optBoolean("public")) "public" else "private",
                                provider = "supabase"
                            )
                        )
                    }
                }
                _storageItems.value = list
                list
            }
        }

    suspend fun uploadToCloudinaryBytes(
        storage: SavedStorage,
        filename: String,
        bytes: ByteArray,
        mimeType: String = "application/octet-stream"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cloud = storage.endpointOrCloud.trim()
            check(cloud.isNotBlank()) { "Enter Cloudinary Cloud Name" }
            val url = "https://api.cloudinary.com/v1_1/$cloud/auto/upload"
            val boundary = "----ZXBoundary${System.currentTimeMillis()}"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 45_000
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            DataOutputStream(conn.outputStream).use { out ->
                fun writeField(k: String, v: String) {
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"$k\"\r\n\r\n")
                    out.writeBytes("$v\r\n")
                }
                if (storage.keyIdOrApiKey.isNotBlank() && storage.secretOrPreset.isNotBlank() && !storage.secretOrPreset.startsWith("unsigned:")) {
                    val ts = (System.currentTimeMillis() / 1000L).toString()
                    val sigRaw = "timestamp=$ts${storage.secretOrPreset.trim()}"
                    val sha1 = MessageDigest.getInstance("SHA-1").digest(sigRaw.toByteArray())
                        .joinToString("") { "%02x".format(it) }
                    writeField("api_key", storage.keyIdOrApiKey.trim())
                    writeField("timestamp", ts)
                    writeField("signature", sha1)
                } else {
                    val preset = storage.secretOrPreset.removePrefix("unsigned:").trim()
                    check(preset.isNotBlank()) { "Provide Upload Preset (unsigned) or API Key + Secret" }
                    writeField("upload_preset", preset)
                }
                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"$filename\"\r\n")
                out.writeBytes("Content-Type: $mimeType\r\n\r\n")
                out.write(bytes)
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
            }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val code = conn.responseCode
            conn.disconnect()
            val json = JSONObject(resp)
            check(code in 200..299) { json.optJSONObject("error")?.optString("message") ?: "Cloudinary HTTP $code" }
            val secureUrl = json.optString("secure_url")
            _storageItems.value = listOf(StorageRemoteItem(filename, secureUrl, "${bytes.size / 1024} KB", "cloudinary")) + _storageItems.value
            secureUrl
        }
    }

    suspend fun uploadToSupabaseBytes(
        storage: SavedStorage,
        objectPath: String,
        bytes: ByteArray,
        mimeType: String = "application/octet-stream"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = storage.endpointOrCloud.trim().trimEnd('/')
            val bucket = storage.bucketName.trim().ifBlank { error("Set bucket name first") }
            val key = storage.secretOrPreset.trim().ifBlank { storage.keyIdOrApiKey.trim() }
            val url = "$base/storage/v1/object/$bucket/${objectPath.trimStart('/')}"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 45_000
                setRequestProperty("apikey", key)
                setRequestProperty("Authorization", "Bearer $key")
                setRequestProperty("Content-Type", mimeType)
                setRequestProperty("x-upsert", "true")
            }
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            check(code in 200..299) { "Supabase HTTP $code: $resp" }
            val pubUrl = "$base/storage/v1/object/public/$bucket/${objectPath.trimStart('/')}"
            _storageItems.value = listOf(StorageRemoteItem(objectPath, pubUrl, "${bytes.size / 1024} KB", "supabase")) + _storageItems.value
            pubUrl
        }
    }

    // ---------------- COSOC UNIFIED GATEWAY (CLOUDFLARE) ----------------
    fun setCloudflareGatewayUrl(url: String) {
        val clean = url.trim().ifBlank { INTERNAL_GATEWAY }.trimEnd('/')
        _cfGatewayUrl.value = clean
    }

    suspend fun checkCloudflareGateway(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = httpGet("${_cfGatewayUrl.value}/api/cosoc/health")
            val res = JSONObject(body)
            val edge = res.optString("edge", "global")
            val msg = "Online • Edge $edge"
            _cfStatus.value = msg
            msg
        }.onFailure {
            _cfStatus.value = "Sync Offline"
        }
    }

    suspend fun createCosocUnifiedServer(
        name: String,
        slug: String,
        backendLabel: String,
        backendUrl: String,
        hostingLabel: String,
        hostingUrl: String,
        storageLabel: String,
        storageUrl: String,
        existingAdminKey: String = ""
    ): Result<SavedCosocProject> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", name.trim())
                if (slug.isNotBlank()) put("slug", slug.trim())
                put("backendLabel", backendLabel)
                put("backendUrl", backendUrl.trim())
                put("hostingLabel", hostingLabel)
                put("hostingUrl", hostingUrl.trim())
                put("storageLabel", storageLabel)
                put("storageUrl", storageUrl.trim())
                if (existingAdminKey.isNotBlank()) put("adminKey", existingAdminKey)
            }
            val headers = if (existingAdminKey.isNotBlank()) mapOf("X-Cosoc-Key" to existingAdminKey) else emptyMap()
            val body = httpPostJson("${_cfGatewayUrl.value}/api/cosoc/register", payload.toString(), headers)
            val json = JSONObject(body)
            check(json.optBoolean("ok", false)) { json.optString("error", "Gateway registration failed") }
            val proj = SavedCosocProject(
                id = json.optString("slug"),
                name = name.trim().ifBlank { json.optString("slug") },
                slug = json.optString("slug"),
                backendLabel = backendLabel,
                backendUrl = backendUrl.trim(),
                hostingLabel = hostingLabel,
                hostingUrl = hostingUrl.trim(),
                storageLabel = storageLabel,
                storageUrl = storageUrl.trim(),
                publicUrl = json.optString("publicUrl"),
                apiUrl = json.optString("apiUrl"),
                mediaUrl = json.optString("mediaUrl"),
                configUrl = json.optString("configUrl"),
                adminKey = json.optString("adminKey"),
                updatedAt = System.currentTimeMillis().toString()
            )
            val next = listOf(proj) + _cosocProjects.value.filterNot { it.slug == proj.slug }
            _cosocProjects.value = next
            persistCosocProjects(next)
            proj
        }
    }

    fun removeCosocProject(slug: String) {
        val next = _cosocProjects.value.filterNot { it.slug == slug }
        _cosocProjects.value = next
        persistCosocProjects(next)
    }

    private fun persistCosocProjects(list: List<SavedCosocProject>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("slug", it.slug)
                    .put("backendLabel", it.backendLabel)
                    .put("backendUrl", it.backendUrl)
                    .put("hostingLabel", it.hostingLabel)
                    .put("hostingUrl", it.hostingUrl)
                    .put("storageLabel", it.storageLabel)
                    .put("storageUrl", it.storageUrl)
                    .put("publicUrl", it.publicUrl)
                    .put("apiUrl", it.apiUrl)
                    .put("mediaUrl", it.mediaUrl)
                    .put("configUrl", it.configUrl)
                    .put("adminKey", it.adminKey)
                    .put("updatedAt", it.updatedAt)
            )
        }
        sp.edit().putString("cosoc_projects", arr.toString()).apply()
    }

    private fun loadCosocProjects(): List<SavedCosocProject> {
        val raw = sp.getString("cosoc_projects", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SavedCosocProject(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            slug = o.optString("slug"),
                            backendLabel = o.optString("backendLabel"),
                            backendUrl = o.optString("backendUrl"),
                            hostingLabel = o.optString("hostingLabel"),
                            hostingUrl = o.optString("hostingUrl"),
                            storageLabel = o.optString("storageLabel"),
                            storageUrl = o.optString("storageUrl"),
                            publicUrl = o.optString("publicUrl"),
                            apiUrl = o.optString("apiUrl"),
                            mediaUrl = o.optString("mediaUrl"),
                            configUrl = o.optString("configUrl"),
                            adminKey = o.optString("adminKey"),
                            updatedAt = o.optString("updatedAt")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun readUriBytes(uri: android.net.Uri): Pair<String, ByteArray> {
        val name = runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
            }
        }.getOrNull() ?: "upload_${System.currentTimeMillis()}"
        val bytes = context.contentResolver.openInputStream(uri)?.use { ins -> readAll(ins) }
            ?: error("Could not read file")
        return name to bytes
    }

    private fun readAll(ins: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = ins.read(buf)
            if (n <= 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun httpGet(url: String, headers: Map<String, String> = emptyMap()): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()
        if (code !in 200..299) error("HTTP $code: ${body.take(240)}")
        return body
    }

    private fun httpPostJson(url: String, jsonBody: String, headers: Map<String, String> = emptyMap()): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("Content-Type", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        OutputStreamWriter(conn.outputStream).use { it.write(jsonBody) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()
        if (code !in 200..299) error("HTTP $code: ${body.take(240)}")
        return body
    }
}
