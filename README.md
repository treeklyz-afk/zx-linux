# ZX Linux — Bundled Ubuntu 24.04 LTS ARM64 for Android

**Cloud • Code • Create**

ZX Linux is a sleek dark-indigo & neon-purple Android app built with **Kotlin + Jetpack Compose** that bundles **Ubuntu 24.04 LTS ARM64** and **Termux PRoot** directly inside the APK for **offline extraction and direct execution** without root.

## Features

- **Offline Bundled Ubuntu 24.04 LTS ARM64**: First-launch automatic extraction with progress bar (pure-Kotlin Apache Commons Compress preserving symlinks & Unix permissions).
- **Android-Safe PRoot Engine**: Bundles Termux `proot`, `loader`, `loader32`, `libtalloc.so`, and `libandroid-shmem.so` with `patchelf` (`libtalloc.so.2` → `libtalloc.so`) and `extractNativeLibs="true"` for Android 8–16 W^X compliance.
- **Home Dashboard**: Hero banner, live Ubuntu status pill, `Ubuntu ARM64 • Detected • Ready` card, quick actions (`Terminal`, `Desktop`, `Files`, `Toolchain`), and `Quick Tools` (`VS Code`, `Python`, `GCC`, `Node.js`).
- **Interactive Terminal**: Shell switcher (`Ubuntu Shell`, `sh`, `Root Shell`), live ANSI color rendering (16/256/truecolor) with built-in offline `neofetch` and `zx-info`, command input bar, `Clear`, `History`, `Resize`, `Ctrl+C`, Copy output, and Restart.
- **Desktop Workspace**: Interactive built-in **Offline XFCE-style Desktop** (draggable windows, real `/home/zx` files & JS-bridged shell) + seamless support for full **X11 XFCE4 + TigerVNC + noVNC** (`zx-desktop start`). Includes **Fullscreen** and **Connect/Disconnect** controls.
- **File Manager**: Browse `/home/zx` or `/`, breadcrumb bar, search, hidden files toggle, built-in code/text editor dialog, rename, delete, copy path, open in Terminal, **Upload** (Android SAF), and **New Folder / File**.
- **Toolchain Manager**: Category chips (`All`, `Dev Tools`, `Languages`), real binary probing & version check inside Ubuntu, install/remove (`GCC/G++`, `Python 3`, `Node.js`, `Java 21`, `Git`, `VS Code`, `CMake`, `Rust`, `Nano/Vim`, `XFCE4 Desktop`).
- **Projects**: Pre-seeded starter projects (`MyCppProject`, `PyScript`, `ZXGame`, `WebApp`), `+ Create Project` template generator (C++, Python, Game, WebApp, Node.js, Bash), one-tap Run in Terminal.
- **Storage Analyzer**: Real recursive disk usage donut chart (`Projects`, `Downloads`, `Tools`, `Others`), device free space banner, cleanup dialog (`apt` cache, `/tmp`, Downloads), and ZIP backup toggle.
- **Settings & Backup**: Editable profile, live `Ubuntu Info` inspector, App Settings (terminal font size, keep screen awake, auto-start shell), ZIP Backup & Restore of `/home/zx`, About, Help, and Session Reset.

## Building via GitHub Actions

Push to `main` (or trigger **Actions → Build ZX Linux APK → Run workflow**). GitHub Actions automatically:
1. Downloads and SHA256-verifies the latest official `ubuntu-base-24.04.x-base-arm64.tar.gz`.
2. Downloads Termux `proot`, `libtalloc`, and `libandroid-shmem` for `aarch64` and patches `DT_SONAME` / `DT_NEEDED` with `patchelf`.
3. Builds `ZX-Linux-Ubuntu-ARM64-v1.0.0.apk` with Gradle 8.9 & JDK 17.
4. Uploads the APK as both a **Workflow Artifact** and a **GitHub Release**.

## Local Asset Prep & Build

```bash
chmod +x scripts/prepare-assets.sh
bash scripts/prepare-assets.sh standard
gradle assembleDebug
```

## License & Credits

- Ubuntu Base rootfs © Canonical Ltd.
- PRoot & Termux packaging (GPL-2.0)
- Apache Commons Compress (Apache-2.0)
