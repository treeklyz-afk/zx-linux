package com.zxlinux.app.core

import android.content.Context
import android.os.Build
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

/**
 * Pure Termux ARM64 Bootstrap Engine (v7.0.0 — NO Ubuntu bloat!).
 *
 * Extracts official Termux `bootstrap-aarch64.zip` (bundled inside APK as
 * `assets/ubuntu/termux-bootstrap-aarch64.bin` so AAPT2 leaves it untouched),
 * recreates every symlink from `SYMLINKS.txt`, sets executable permissions,
 * and prepares persistent `/sdcard/ZXLinux/` storage so packs survive uninstall.
 *
 * Keeps legacy property names (`rootfsDir`, `homeDir`, `projectsDir`) so every
 * existing screen continues working with zero breakage.
 */
class UbuntuBootstrap(private val context: Context) {

    val ubuntuRoot: File = File(context.filesDir, "termux")
    val rootfsDir: File = File(ubuntuRoot, "usr")   // Termux $PREFIX
    val homeDir: File = File(ubuntuRoot, "home")    // Termux $HOME
    val projectsDir: File = File(homeDir, "Projects")
    val prootTmpDir: File = File(context.cacheDir, "proot_tmp")
    val persistentSdDir: File = File("/sdcard/ZXLinux")
    val persistentPacksDir: File = File(persistentSdDir, "packs")
    private val readyMarker: File = File(ubuntuRoot, ".zx_termux_ready")

    private val _status = MutableStateFlow(ExtractionStatus(rootfsVersion = "Termux ARM64"))
    val status: StateFlow<ExtractionStatus> = _status.asStateFlow()

    val nativeLibDir: File
        get() = File(context.applicationInfo.nativeLibraryDir)

    val prootBinary: File
        get() = File(nativeLibDir, "libproot.so")

    val prootLoader: File
        get() = File(nativeLibDir, "libproot-loader.so")

    val prootLoader32: File
        get() = File(nativeLibDir, "libproot-loader32.so")

    private fun canOpenAsset(path: String): Boolean {
        return try {
            context.assets.open(path).use { true }
        } catch (_: Exception) {
            false
        }
    }

    private fun findBootstrapAssetName(): String? {
        val candidates = listOf(BOOTSTRAP_ASSET_NAME, "bootstrap-aarch64.zip")
        candidates.forEach { name ->
            if (canOpenAsset("$ASSET_FOLDER/$name")) return name
        }
        val list = try {
            context.assets.list(ASSET_FOLDER)?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        return list.firstOrNull { it.contains("termux") || it.endsWith(".zip") || it.endsWith(".bin") }
    }

    fun hasBundledRootfs(): Boolean = findBootstrapAssetName() != null

    fun readBundledVersion(): String = "Termux ARM64 (Native)"

    fun isProotAvailable(): Boolean {
        return prootBinary.exists() && prootBinary.canExecute()
    }

    fun isExtracted(): Boolean {
        val hasBash = File(rootfsDir, "bin/bash").exists()
        val hasPkg = File(rootfsDir, "bin/pkg").exists()
        return readyMarker.exists() && hasBash && hasPkg
    }

    fun checkState() {
        val prootOk = isProotAvailable()
        val version = readBundledVersion()
        val archLabel = when {
            Build.SUPPORTED_ABIS.any { it.contains("arm64") } -> "ARM64 (aarch64)"
            else -> Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
        }

        // Reclaim disk space from old Ubuntu rootfs if upgrading from v6.x
        try {
            val legacyUbuntu = File(context.filesDir, "ubuntu")
            if (legacyUbuntu.exists()) {
                legacyUbuntu.deleteRecursively()
            }
        } catch (_: Exception) {
        }

        if (isExtracted()) {
            ensureRuntimeHelpers()
            _status.value = ExtractionStatus(
                state = UbuntuState.READY,
                progress = 1f,
                statusText = "Termux ARM64 Ready",
                detailText = if (prootOk) "Native Bionic Engine • Online" else "Files Ready",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )
            return
        }

        if (hasBundledRootfs()) {
            _status.value = ExtractionStatus(
                state = UbuntuState.NOT_EXTRACTED,
                progress = 0f,
                statusText = "Ready to extract Termux ARM64 (~35 MB)",
                detailText = "Fast native shell • Zero Ubuntu bloat • Offline ready",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )
        } else {
            _status.value = ExtractionStatus(
                state = UbuntuState.MISSING_BUNDLE,
                progress = 0f,
                statusText = "Termux bootstrap missing from APK",
                detailText = "Run scripts/prepare-assets.sh via GitHub Actions.",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )
        }
    }

    suspend fun extractIfNeeded(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        if (!force && isExtracted()) {
            ensureRuntimeHelpers()
            checkState()
            return@withContext true
        }

        val assetName = findBootstrapAssetName()
        if (assetName == null) {
            checkState()
            return@withContext false
        }

        val version = readBundledVersion()
        val prootOk = isProotAvailable()
        val archLabel = if (Build.SUPPORTED_ABIS.any { it.contains("arm64") }) "ARM64 (aarch64)" else Build.SUPPORTED_ABIS.firstOrNull().orEmpty()

        try {
            if (force && ubuntuRoot.exists()) {
                _status.value = ExtractionStatus(
                    state = UbuntuState.EXTRACTING,
                    progress = 0.04f,
                    statusText = "Cleaning old Termux files...",
                    detailText = "Preparing clean native prefix",
                    rootfsVersion = version,
                    arch = archLabel,
                    prootAvailable = prootOk
                )
                ubuntuRoot.deleteRecursively()
            }

            rootfsDir.mkdirs()
            homeDir.mkdirs()
            projectsDir.mkdirs()
            prootTmpDir.mkdirs()
            File(rootfsDir, "tmp").mkdirs()

            _status.value = ExtractionStatus(
                state = UbuntuState.EXTRACTING,
                progress = 0.1f,
                statusText = "Extracting Termux ARM64 bootstrap...",
                detailText = "Unpacking native Bionic binaries (~35 MB)",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )

            val symlinksContent = StringBuilder()
            val buf = ByteArray(64 * 1024)
            var count = 0

            context.assets.open("$ASSET_FOLDER/$assetName").use { raw ->
                ZipInputStream(BufferedInputStream(raw, 64 * 1024)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name.trimStart('/')
                        if (name == "SYMLINKS.txt") {
                            symlinksContent.append(zis.readBytes().toString(Charsets.UTF_8))
                        } else if (name.isNotEmpty() && !name.contains("..")) {
                            val outFile = File(rootfsDir, name)
                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else {
                                outFile.parentFile?.mkdirs()
                                if (outFile.exists()) outFile.delete()
                                FileOutputStream(outFile).use { fos ->
                                    var read = zis.read(buf)
                                    while (read != -1) {
                                        fos.write(buf, 0, read)
                                        read = zis.read(buf)
                                    }
                                }
                                if (name.startsWith("bin/") || name.startsWith("libexec/") || name.startsWith("lib/apt/methods/")) {
                                    makeExecutable(outFile)
                                }
                            }
                        }
                        count++
                        if (count % 180 == 0) {
                            val frac = (0.12f + (count / 4200f) * 0.68f).coerceIn(0.12f, 0.80f)
                            _status.value = _status.value.copy(
                                progress = frac,
                                statusText = "Extracting Termux ($count files)...",
                                detailText = "No internet needed"
                            )
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            // Apply every symlink from SYMLINKS.txt (format: "target←./link/path")
            _status.value = _status.value.copy(
                progress = 0.86f,
                statusText = "Linking Termux binaries & libraries...",
                detailText = "Creating symlinks"
            )
            symlinksContent.toString().lineSequence().forEach { line ->
                if (line.isBlank()) return@forEach
                val parts = line.split("\u2190", limit = 2)
                if (parts.size == 2) {
                    val target = parts[0]
                    val relLink = parts[1].removePrefix("./").trimStart('/')
                    if (relLink.isNotEmpty() && !relLink.contains("..")) {
                        val linkFile = File(rootfsDir, relLink)
                        linkFile.parentFile?.mkdirs()
                        try {
                            if (linkFile.exists() || isSymlink(linkFile)) linkFile.delete()
                            Os.symlink(target, linkFile.absolutePath)
                        } catch (_: Exception) {
                        }
                    }
                }
            }

            // Ensure all bin/ files are executable
            File(rootfsDir, "bin").listFiles()?.forEach { makeExecutable(it) }
            File(rootfsDir, "libexec").walkTopDown().maxDepth(3).forEach { if (it.isFile) makeExecutable(it) }

            _status.value = _status.value.copy(
                progress = 0.94f,
                statusText = "Configuring Termux shell & SDCard storage...",
                detailText = "Installing zx-pack, aliases & helpers"
            )

            ensureRuntimeHelpers()
            readyMarker.writeText("termux=bootstrap-arm64\nversion=7.0.0\n")

            _status.value = ExtractionStatus(
                state = UbuntuState.READY,
                progress = 1f,
                statusText = "Termux ARM64 Ready!",
                detailText = "Native shell ready • $count entries",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )
            true
        } catch (e: Exception) {
            ErrorLogManager.log("TermuxBootstrap", "Extraction failed", e.stackTraceToString())
            _status.value = ExtractionStatus(
                state = UbuntuState.ERROR,
                progress = 0f,
                statusText = "Extraction failed",
                detailText = e.message ?: "Unknown error",
                errorMessage = e.stackTraceToString(),
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )
            false
        }
    }

    fun ensureRuntimeHelpers() {
        try {
            val binDir = File(rootfsDir, "bin").apply { mkdirs() }
            File(rootfsDir, "tmp").mkdirs()
            File(rootfsDir, "etc/zx-packs").mkdirs()
            homeDir.mkdirs()
            projectsDir.mkdirs()
            File(homeDir, "Downloads").mkdirs()

            // Persistent SDCard folders (survive app uninstall & reinstall!)
            try {
                persistentPacksDir.mkdirs()
                File(persistentSdDir, "patches").mkdirs()
                File(persistentSdDir, "backups").mkdirs()
            } catch (_: Exception) {
            }

            // Write neofetch (ZX Termux banner)
            val neofetch = File(binDir, "neofetch")
            neofetch.writeText(TERMUX_NEOFETCH_SCRIPT)
            makeExecutable(neofetch)

            // Write zx-pack CLI for modular Media & Deploy packs (checks SDCard cache first!)
            val zxPack = File(binDir, "zx-pack")
            zxPack.writeText(ZX_PACK_SCRIPT)
            makeExecutable(zxPack)

            // Write zx-info & zx-setup-storage
            val zxInfo = File(binDir, "zx-info")
            zxInfo.writeText(ZX_INFO_SCRIPT)
            makeExecutable(zxInfo)

            val setupStorage = File(binDir, "zx-setup-storage")
            setupStorage.writeText(ZX_STORAGE_SCRIPT)
            makeExecutable(setupStorage)

            // Deploy zx-airgorah with Termux bash shebang
            try {
                val agRaw = context.assets.open("airgorah/zx-airgorah").bufferedReader().readText()
                    .replaceFirst("#!/bin/bash", "#!/data/data/com.termux/files/usr/bin/bash")
                val agDst = File(binDir, "zx-airgorah")
                agDst.writeText(agRaw)
                makeExecutable(agDst)
            } catch (_: Exception) {
            }

            // Clean .bashrc with orange/red Termux prompt + handy aliases
            val bashrc = File(homeDir, ".bashrc")
            bashrc.writeText(TERMUX_BASHRC)

            // Ensure .bash_profile sources .bashrc
            val profile = File(homeDir, ".bash_profile")
            profile.writeText("[ -f \"\$HOME/.bashrc\" ] && source \"\$HOME/.bashrc\"\n")

            // Ensure /sdcard/Download symlink inside $HOME/downloads
            val dlLink = File(homeDir, "storage")
            if (!dlLink.exists() && !isSymlink(dlLink)) {
                try { Os.symlink("/sdcard", dlLink.absolutePath) } catch (_: Exception) {}
            }
        } catch (_: Exception) {
        }
    }

    private fun isSymlink(file: File): Boolean {
        return try {
            val st = Os.lstat(file.absolutePath)
            android.system.OsConstants.S_ISLNK(st.st_mode)
        } catch (_: Exception) {
            false
        }
    }

    fun deleteRecursively(file: File): Boolean {
        if (!file.exists() && !isSymlink(file)) return true
        return try {
            if (!isSymlink(file) && file.isDirectory) {
                file.listFiles()?.forEach { deleteRecursively(it) }
            }
            file.delete()
        } catch (_: Exception) {
            false
        }
    }

    private fun makeExecutable(file: File) {
        try {
            if (!isSymlink(file)) {
                Os.chmod(file.absolutePath, 493) // 0755
            }
        } catch (_: Exception) {
            file.setExecutable(true, false)
        }
    }

    companion object {
        const val ASSET_FOLDER = "ubuntu"
        const val BOOTSTRAP_ASSET_NAME = "termux-bootstrap-aarch64.bin"
        const val TERMUX_PREFIX = "/data/data/com.termux/files/usr"
        const val TERMUX_HOME = "/data/data/com.termux/files/home"

        private val TERMUX_NEOFETCH_SCRIPT = """
            #!/data/data/com.termux/files/usr/bin/bash
            echo -e "\033[38;5;208m  ███████╗██╗  ██╗\033[0m  \033[1;37mZX Linux v7.0\033[0m"
            echo -e "\033[38;5;208m  ╚══███╔╝╚██╗██╔╝\033[0m  \033[38;5;208mEngine:\033[0m Termux ARM64 (Native)"
            echo -e "\033[38;5;202m    ███╔╝  ╚███╔╝ \033[0m  \033[38;5;208mArch:\033[0m   $(uname -m)"
            echo -e "\033[38;5;196m   ███╔╝   ██╔██╗ \033[0m  \033[38;5;208mShell:\033[0m  bash ${'$'}{BASH_VERSION%%(*}"
            echo -e "\033[38;5;196m  ███████╗██╔╝ ██╗\033[0m  \033[38;5;208mCache:\033[0m  /sdcard/ZXLinux/packs"
            echo -e "\033[38;5;240m  --------------------------------------\033[0m"
            echo -e "  \033[32mpkg install <name>\033[0m  |  \033[36mzx-pack install media\033[0m"
            echo -e "  \033[33mzx-pack install deploy\033[0m | \033[35mzx-info\033[0m"
        """.trimIndent() + "\n"

        private val ZX_PACK_SCRIPT = """
            #!/data/data/com.termux/files/usr/bin/bash
            set -u
            PREFIX="/data/data/com.termux/files/usr"
            SD_PACKS="/sdcard/ZXLinux/packs"
            BASE_URL="https://github.com/treeklyz-afk/zx-linux/releases/latest/download"
            CMD="${'$'}{1:-list}"
            TARGET="${'$'}{2:-}"

            mkdir -p "${'$'}SD_PACKS" "${'$'}PREFIX/etc/zx-packs"

            install_one() {
                local id="${'$'}1"
                local archive="${'$'}SD_PACKS/zx-${'$'}id.tar.xz"
                if [ -f "${'$'}PREFIX/etc/zx-packs/${'$'}id.installed" ]; then
                    echo "[OK] ${'$'}id pack is already installed! (Use File Manager or zx-pack force ${'$'}id)"
                    return 0
                fi
                if [ -f "${'$'}archive" ] && [ -s "${'$'}archive" ]; then
                    echo "[CACHE] Found ${'$'}archive on SDCard! Installing offline (0 MB download)..."
                else
                    echo "[DL] Downloading zx-${'$'}id.tar.xz to ${'$'}SD_PACKS ..."
                    curl -fL --progress-bar "${'$'}BASE_URL/zx-${'$'}id.tar.xz" -o "${'$'}archive.tmp" || {
                        rm -f "${'$'}archive.tmp"
                        echo "[!] Download failed for zx-${'$'}id.tar.xz"
                        return 1
                    }
                    mv -f "${'$'}archive.tmp" "${'$'}archive"
                fi
                local work
                work="$(mktemp -d "${'$'}PREFIX/tmp/zxpack-XXXXXX")"
                echo "[EXTRACT] Unpacking zx-${'$'}id.tar.xz ..."
                tar -xJf "${'$'}archive" -C "${'$'}work"
                chmod +x "${'$'}work/install.sh" 2>/dev/null || true
                bash "${'$'}work/install.sh"
                rm -rf "${'$'}work"
            }

            case "${'$'}CMD" in
                install)
                    case "${'$'}TARGET" in
                        media|deploy) install_one "${'$'}TARGET" ;;
                        all) install_one media; install_one deploy ;;
                        *) echo "Usage: zx-pack install <media|deploy|all>" ;;
                    esac
                    ;;
                force)
                    rm -f "${'$'}PREFIX/etc/zx-packs/${'$'}TARGET.installed"
                    install_one "${'$'}TARGET"
                    ;;
                status|list|*)
                    echo "=== ZX Modular Packs (Cached at ${'$'}SD_PACKS) ==="
                    for p in media deploy; do
                        st="Not Installed"
                        [ -f "${'$'}PREFIX/etc/zx-packs/${'$'}p.installed" ] && st="INSTALLED"
                        cache="no cache"
                        [ -f "${'$'}SD_PACKS/zx-${'$'}p.tar.xz" ] && cache="SDCard cached"
                        echo "  - ${'$'}p : ${'$'}st (${'$'}cache)"
                    done
                    echo ""
                    echo "Commands:"
                    echo "  zx-pack install media    (yt-dlp, ffmpeg, aria2, python)"
                    echo "  zx-pack install deploy   (cloudflared, gh, git, openssh, python)"
                    echo "  pkg install <package>    (official Termux repo!)"
                    ;;
            esac
        """.trimIndent() + "\n"

        private val ZX_INFO_SCRIPT = """
            #!/data/data/com.termux/files/usr/bin/bash
            echo "=== ZX Linux v7.0 (Termux Native ARM64) ==="
            echo "PREFIX:  /data/data/com.termux/files/usr"
            echo "HOME:    ${'$'}HOME"
            echo "PACKS:   /sdcard/ZXLinux/packs"
            echo "ARCH:    $(uname -m)"
            echo ""
            for c in bash pkg apt curl git python3 ffmpeg aria2c yt-dlp cloudflared gh ssh; do
                if command -v "${'$'}c" >/dev/null 2>&1; then
                    echo "  [OK] ${'$'}c"
                else
                    echo "  [--] ${'$'}c"
                fi
            done
        """.trimIndent() + "\n"

        private val ZX_STORAGE_SCRIPT = """
            #!/data/data/com.termux/files/usr/bin/bash
            mkdir -p /sdcard/ZXLinux/packs /sdcard/Download/ZXVideos
            ln -sfn /sdcard "${'$'}HOME/storage"
            ln -sfn /sdcard/Download "${'$'}HOME/downloads"
            echo "[OK] Linked ~/storage -> /sdcard & ~/downloads -> /sdcard/Download"
        """.trimIndent() + "\n"

        private val TERMUX_BASHRC = """
            export PREFIX="/data/data/com.termux/files/usr"
            export TMPDIR="${'$'}PREFIX/tmp"
            export PATH="${'$'}PREFIX/bin:/system/bin"
            export TERM="xterm-256color"
            export LANG="en_US.UTF-8"
            alias PKG='pkg'
            alias Pkg='pkg'
            alias APT='apt'
            alias ll='ls -lah --color=auto'
            alias ls='ls --color=auto'
            alias cls='clear'
            alias media='zx-pack install media'
            alias deploy='zx-pack install deploy'
            PS1='\[\033[1;38;5;208m\]zx@termux\[\033[0m\]:\[\033[1;36m\]\w\[\033[0m\]\[\033[1;31m\]\$\[\033[0m\] '
        """.trimIndent() + "\n"
    }
}
