package com.zxlinux.sdk

/**
 * Result of executing a command inside the embedded ZX Termux ARM64 runtime.
 */
data class ZxCommandResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val durationMs: Long
) {
    val isSuccess: Boolean get() = exitCode == 0
    val combinedOutput: String
        get() = buildString {
            if (stdout.isNotBlank()) append(stdout.trimEnd())
            if (stderr.isNotBlank()) {
                if (isNotEmpty()) append('\n')
                append(stderr.trimEnd())
            }
        }
}

/**
 * Diagnostic summary of the host device and embedded ZX Termux runtime.
 */
data class ZxEnvironmentInfo(
    val sdkVersion: String,
    val deviceModel: String,
    val androidVersion: String,
    val hostAbi: String,
    val prootPath: String,
    val prootAvailable: Boolean,
    val prefixDir: String,
    val homeDir: String,
    val cacheDir: String,
    val writablePacksDir: String,
    val coreInstalled: Boolean
)

/**
 * Pack metadata fetched from the ZX Linux manifest.
 */
data class ZxPackInfo(
    val id: String,
    val filename: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String
)

/**
 * Request payload for registering a unified Cosoc Gateway route on Cloudflare Workers.
 */
data class ZxCosocConfig(
    val name: String,
    val slug: String = "",
    val backendUrl: String = "",
    val backendLabel: String = "Backend",
    val hostingUrl: String = "",
    val hostingLabel: String = "Hosting",
    val storageUrl: String = "",
    val storageLabel: String = "Storage",
    val apiPrefix: String = "/api",
    val mediaPrefix: String = "/media",
    val adminKey: String = ""
)

/**
 * Response returned after registering a unified Cosoc Gateway route.
 */
data class ZxCosocRoute(
    val ok: Boolean,
    val slug: String,
    val adminKey: String,
    val publicUrl: String,
    val apiUrl: String,
    val mediaUrl: String,
    val configUrl: String,
    val error: String = ""
)
