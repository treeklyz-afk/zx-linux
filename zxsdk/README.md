# ZX Terminal SDK `v8.2.0` (`.aar` / `.jar` / `.tar`)

Pure, drop-in **Termux Terminal UI + PRoot Engine** for **any Android, Kotlin, or Java app** — **zero Compose dependency!**

## What's Inside
- **`ZxTerminalView`** — Complete working AMOLED `#000000` Termux UI widget (`LinearLayout`):
  - Native selectable ANSI-colored output (long-press any text to Copy / Select All / Share)
  - Pinned always-visible `~ $` command input with Enter/Send & keyboard auto-focus
  - 2-row Flat Termux Extra Keys Bar: `≡`, `ESC`, `COPY`, `PASTE`, `^C`, `↑`, `PGUP`, `CLR` | `TAB`, `CTRL`, `ALT`, `/`, `-`, `↓`, `PGDN`, `|`
  - Multi-session manager (New Session, Switch, Restart, Font Size `−`/`+`, Copy Output, Close)
- **`ZxTerminalSession`** — Interactive session with command queue & real `interrupt()` (`Ctrl+C`)
- **`ZxProotRuntime`** — Termux ARM64 PRoot runner (automatic `/system/bin/sh` fallback if bootstrap not extracted yet)
- **`ZxAnsiRenderer`** — ANSI color code renderer

## Quick Start (3 Lines in Any Activity!)
```kotlin
import com.zxlinux.sdk.ZxTerminalSdk

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ZxTerminalSdk.init(this)
        setContentView(ZxTerminalSdk.createView(this))
    }
}
```

## Jetpack Compose Usage
```kotlin
AndroidView(
    factory = { ctx ->
        ZxTerminalSdk.init(ctx)
        ZxTerminalSdk.createView(ctx)
    },
    modifier = Modifier.fillMaxSize()
)
```

## Drop-in Integration
- **`.aar`:** Copy `zx-terminal-sdk-8.2.0.aar` into `app/libs/` and add `implementation(files("libs/zx-terminal-sdk-8.2.0.aar"))`
- **`.jar`:** Use `zx-terminal-sdk-8.2.0.jar` for JVM / Gradle `compileOnly` / custom builds
- **`.tar`:** Full archive containing `.aar`, `.jar`, `README.md`, `consumer-rules.pro`, and `sample/MainActivitySample.kt`
