# ZX Linux SDK `v8.1.0`

Embed **ZX Termux ARM64**, **PRoot command execution**, **EPERM-safe pack downloading**, and **Cosoc Cloudflare Unified Gateway** into **any Android, Kotlin, or Java app**.

## Included Artifacts
- `zx-linux-sdk-8.1.0.aar` — Android Archive (drop into `app/libs/` and add `implementation(files("libs/zx-linux-sdk-8.1.0.aar"))`)
- `zx-linux-sdk-8.1.0.jar` — Compiled JVM/Android classes JAR
- `zx-linux-sdk-8.1.0.tar` — Full bundle (`.aar`, `.jar`, `consumer-rules.pro`, `README.md`, `sample/MainActivitySample.kt`, `cloudflare-worker/worker.js`)

## Quick Start (Kotlin)
```kotlin
import com.zxlinux.sdk.*

// 1. Initialize once (Application.onCreate or Activity.onCreate)
ZxSdk.init(applicationContext)

// 2. Check environment info
val info = ZxSdk.info()
println("Writable packs dir: ${info.writablePacksDir}")

// 3. Execute command inside embedded Termux ARM64
val res = ZxSdk.exec("python3 --version")
println(res.combinedOutput)

// 4. Download zx-linux.tar / zx-media.tar with real SHA-256 verification
val packs = ZxSdk.packs().fetchPacks().getOrNull().orEmpty()
packs.firstOrNull { it.id == "linux" }?.let { pack ->
    ZxSdk.packs().downloadPack(pack) { done, total ->
        println("Downloaded $done / $total")
    }
}

// 5. Link Backend + Hosting + Storage via Cloudflare Cosoc Gateway
val route = ZxSdk.cosoc().register(
    ZxCosocConfig(
        name = "my-unified-app",
        backendUrl = "https://my-api.onrender.com",
        hostingUrl = "https://my-site.netlify.app",
        storageUrl = "https://res.cloudinary.com/demo"
    )
)
println("Live Unified URL: ${route.getOrNull()?.publicUrl}")
```

## ProGuard / R8
Automatically bundled via `consumer-rules.pro` inside the `.aar`.
