package com.zxlinux.app.core

import android.content.Context
import android.os.Build
import android.system.Os
import android.system.OsConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * ZX Linux v8.0.0 — Ultra-Light APK + Full Termux ARM64 Core (`zx-linux.tar`).
 *
 * Keeps APK size ~15–20 MB by fetching `zx-linux.tar` (official Termux ARM64
 * bootstrap + python, git, openssh, cloudflared, gh, jq, nano, zip, unzip, htop)
 * once on first launch, with EPERM-proof persistent caching!
 *
 * Also binds `/data/data/com.termux/cache` & repairs `apt/archives/partial` +
 * stale locks automatically so `pkg`/`apt` work smoothly without errors.
 */
class UbuntuBootstrap(private val context: Context) {

    val ubuntuRoot: File = File(context.filesDir, "termux")
    val rootfsDir: File = File(ubuntuRoot, "usr")     // Termux $PREFIX
    val homeDir: File = File(ubuntuRoot, "home")      // Termux $HOME
    val cacheDir: File = File(ubuntuRoot, "cache")    // Termux /data/data/com.termux/cache
    val projectsDir: File = File(homeDir, "Projects")
    val prootTmpDir: File = File(context.cacheDir, "proot_tmp")
    val persistentSdDir: File = File("/sdcard/ZXLinux")
    val persistentPacksDir: File = File(persistentSdDir, "packs")

    private val _status = MutableStateFlow(ExtractionStatus(rootfsVersion = "Termux ARM64 (v8.3)"))
    val status: StateFlow<ExtractionStatus> = _status.asStateFlow()

    val nativeLibDir: File
        get() = File(context.applicationInfo.nativeLibraryDir)

    val prootBinary: File
        get() = File(nativeLibDir, "libproot.so")

    val prootLoader: File
        get() = File(nativeLibDir, "libproot-loader.so")

    val prootLoader32: File
        get() = File(nativeLibDir, "libproot-loader32.so")

    fun canReallyWrite(dir: File): Boolean {
        return try {
            if (!dir.exists()) dir.mkdirs()
            if (!dir.exists() || !dir.isDirectory) return false
            val probe = File(dir, ".zx_probe_${System.currentTimeMillis()}")
            FileOutputStream(probe).use { it.write(byteArrayOf(1)) }
            val ok = probe.exists() && probe.length() == 1L
            probe.delete()
            ok
        } catch (_: Exception) {
            false
        }
    }

    /**
     * EPERM-proof writable cache dir picker.
     * Prefers `/sdcard/ZXLinux/packs` (survives reinstall when All Files Access granted),
     * otherwise cleanly falls back to app external dir or internal files dir.
     */
    fun resolveWritablePackDir(): File {
        if (canReallyWrite(persistentPacksDir)) return persistentPacksDir
        val ext = context.getExternalFilesDir("packs")
        if (ext != null && canReallyWrite(ext)) return ext
        val internal = File(context.filesDir, "packs_cache")
        internal.mkdirs()
        return internal
    }

    fun findCachedArchive(fileName: String): File? {
        val candidates = listOfNotNull(
            File(persistentPacksDir, fileName),
            context.getExternalFilesDir("packs")?.let { File(it, fileName) },
            File(context.filesDir, "packs_cache/$fileName")
        )
        return candidates.firstOrNull { it.exists() && it.length() > 500_000L }
    }

    private val readyMarker: File = File(ubuntuRoot, ".zx_v83_ready")

    fun hasBundledRootfs(): Boolean {
        return try {
            context.assets.open("ubuntu/termux-bootstrap-aarch64.bin").use { true }
        } catch (_: Exception) {
            false
        }
    }

    fun readBundledVersion(): String = "ZX Linux v8.3 (Bundled Termux ARM64)"

    fun isProotAvailable(): Boolean {
        return prootBinary.exists() && prootBinary.canExecute()
    }

    fun isExtracted(): Boolean {
        val hasBash = File(rootfsDir, "bin/bash").exists()
        val hasPkg = File(rootfsDir, "bin/pkg").exists() || File(rootfsDir, "bin/apt").exists()
        return readyMarker.exists() && hasBash && hasPkg
    }

    fun checkState() {
        val prootOk = isProotAvailable()
        val version = readBundledVersion()
        val archLabel = if (Build.SUPPORTED_ABIS.any { it.contains("arm64") }) "ARM64 (aarch64)" else Build.SUPPORTED_ABIS.firstOrNull().orEmpty()

        try {
            val legacyUbuntu = File(context.filesDir, "ubuntu")
            if (legacyUbuntu.exists()) legacyUbuntu.deleteRecursively()
        } catch (_: Exception) {}

        if (isExtracted()) {
            ensureRuntimeHelpers()
            _status.value = ExtractionStatus(
                state = UbuntuState.READY,
                progress = 1f,
                statusText = "Termux ARM64 Ready (Offline)",
                detailText = if (prootOk) "Bundled Bootstrap • PRoot Active" else "Files Ready",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )
            return
        }

        _status.value = ExtractionStatus(
            state = UbuntuState.NOT_EXTRACTED,
            progress = 0f,
            statusText = "Ready to unpack bundled Termux ARM64 (Offline)",
            detailText = "100% offline setup • No tar download required",
            rootfsVersion = version,
            arch = archLabel,
            prootAvailable = prootOk
        )
    }

    suspend fun extractIfNeeded(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        if (!force && isExtracted()) {
            ensureRuntimeHelpers()
            checkState()
            return@withContext true
        }

        val prootOk = isProotAvailable()
        val version = readBundledVersion()
        val archLabel = if (Build.SUPPORTED_ABIS.any { it.contains("arm64") }) "ARM64 (aarch64)" else Build.SUPPORTED_ABIS.firstOrNull().orEmpty()

        try {
            if (force && ubuntuRoot.exists()) {
                ubuntuRoot.deleteRecursively()
            }
            rootfsDir.mkdirs()
            homeDir.mkdirs()
            cacheDir.mkdirs()
            projectsDir.mkdirs()
            prootTmpDir.mkdirs()

            // 1. Copy bundled Termux bootstrap directly from APK assets (100% OFFLINE!)
            val stagedZip = File(context.cacheDir, "termux_bundled_boot.zip")
            var extractedFromApk = false
            if (hasBundledRootfs()) {
                _status.value = ExtractionStatus(
                    state = UbuntuState.EXTRACTING,
                    progress = 0.08f,
                    statusText = "Unpacking bundled Termux ARM64...",
                    detailText = "100% Offline • Installing from APK",
                    rootfsVersion = version,
                    arch = archLabel,
                    prootAvailable = prootOk
                )
                context.assets.open("ubuntu/termux-bootstrap-aarch64.bin").use { inp ->
                    FileOutputStream(stagedZip).use { out ->
                        inp.copyTo(out, 64 * 1024)
                    }
                }
                extractTermuxBootstrapZip(stagedZip)
                stagedZip.delete()
                extractedFromApk = true
            }

            // 2. Fallback to cached or remote zx-linux.tar only if asset missing
            if (!extractedFromApk) {
                var archiveFile = findCachedArchive("zx-linux.tar")
                if (archiveFile == null) {
                    val targetDir = resolveWritablePackDir()
                    val dst = File(targetDir, "zx-linux.tar")
                    val tmp = File(targetDir, "zx-linux.tar.part")
                    _status.value = ExtractionStatus(
                        state = UbuntuState.EXTRACTING,
                        progress = 0.08f,
                        statusText = "Downloading Termux bootstrap...",
                        detailText = "Saving to ${targetDir.absolutePath}",
                        rootfsVersion = version,
                        arch = archLabel,
                        prootAvailable = prootOk
                    )
                    val conn = (URL(ZX_LINUX_TAR_URL).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15000
                        readTimeout = 45000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "ZXLinux/8.3")
                    }
                    if (conn.responseCode !in 200..299) {
                        throw IllegalStateException("HTTP ${conn.responseCode} downloading bootstrap")
                    }
                    conn.inputStream.use { inp ->
                        FileOutputStream(tmp).use { out -> inp.copyTo(out, 64 * 1024) }
                    }
                    conn.disconnect()
                    if (dst.exists()) dst.delete()
                    tmp.renameTo(dst)
                    archiveFile = dst
                }
                val stageDir = File(context.cacheDir, "zx_linux_stage")
                if (stageDir.exists()) stageDir.deleteRecursively()
                stageDir.mkdirs()
                extractTarXz(archiveFile, stageDir)
                val bootZip = File(stageDir, "bootstrap-aarch64.zip")
                if (bootZip.exists()) extractTermuxBootstrapZip(bootZip)
                stageDir.deleteRecursively()
            }

            ensureRuntimeHelpers()
            readyMarker.writeText("zx-linux=8.3.0\ntermux=bundled-arm64\n")

            _status.value = ExtractionStatus(
                state = UbuntuState.READY,
                progress = 1f,
                statusText = "Termux ARM64 Ready!",
                detailText = "Offline bundled bootstrap installed",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )
            true
        } catch (e: Exception) {
            ErrorLogManager.log("TermuxBootstrap", "Termux setup failed", e.stackTraceToString())
            _status.value = ExtractionStatus(
                state = UbuntuState.ERROR,
                progress = 0f,
                statusText = "Setup failed",
                detailText = e.message ?: "Unknown error",
                errorMessage = e.stackTraceToString(),
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )
            false
        }
    }

    private fun extractTarXz(archive: File, dest: File) {
        val buf = ByteArray(64 * 1024)
        FileInputStream(archive).use { fis ->
            XZCompressorInputStream(BufferedInputStream(fis, 64 * 1024)).use { xz ->
                TarArchiveInputStream(xz).use { tar ->
                    var entry: TarArchiveEntry? = tar.nextEntry
                    while (entry != null) {
                        val rel = entry.name.removePrefix("./").trimStart('/')
                        if (rel.isNotEmpty() && !rel.contains("..")) {
                            val outFile = File(dest, rel)
                            when {
                                entry.isDirectory -> outFile.mkdirs()
                                entry.isSymbolicLink -> {
                                    outFile.parentFile?.mkdirs()
                                    try {
                                        if (outFile.exists() || isSymlink(outFile)) outFile.delete()
                                        Os.symlink(entry.linkName, outFile.absolutePath)
                                    } catch (_: Exception) {}
                                }
                                else -> {
                                    outFile.parentFile?.mkdirs()
                                    FileOutputStream(outFile).use { fos ->
                                        var r = tar.read(buf)
                                        while (r != -1) {
                                            fos.write(buf, 0, r)
                                            r = tar.read(buf)
                                        }
                                    }
                                    if ((entry.mode and 0x49) != 0 || rel.endsWith(".sh") || rel.startsWith("bin/")) {
                                        makeExecutable(outFile)
                                    }
                                }
                            }
                        }
                        entry = tar.nextEntry
                    }
                }
            }
        }
    }

    private fun extractTermuxBootstrapZip(zipFile: File) {
        val symlinks = StringBuilder()
        val buf = ByteArray(64 * 1024)
        var count = 0
        FileInputStream(zipFile).use { raw ->
            ZipInputStream(BufferedInputStream(raw, 64 * 1024)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name.trimStart('/')
                    if (name == "SYMLINKS.txt") {
                        symlinks.append(zis.readBytes().toString(Charsets.UTF_8))
                    } else if (name.isNotEmpty() && !name.contains("..")) {
                        val outFile = File(rootfsDir, name)
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            if (outFile.exists()) outFile.delete()
                            FileOutputStream(outFile).use { fos ->
                                var r = zis.read(buf)
                                while (r != -1) {
                                    fos.write(buf, 0, r)
                                    r = zis.read(buf)
                                }
                            }
                            if (name.startsWith("bin/") || name.startsWith("libexec/") || name.startsWith("lib/apt/methods/")) {
                                makeExecutable(outFile)
                            }
                        }
                    }
                    count++
                    if (count % 220 == 0) {
                        val p = (0.58f + (count / 4200f) * 0.25f).coerceIn(0.58f, 0.83f)
                        _status.value = _status.value.copy(
                            progress = p,
                            statusText = "Extracting Termux ($count files)...",
                            detailText = "Linking native ARM64 binaries"
                        )
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
        symlinks.toString().lineSequence().forEach { line ->
            if (line.isBlank()) return@forEach
            val parts = line.split("\u2190", limit = 2)
            if (parts.size == 2) {
                val target = parts[0]
                val rel = parts[1].removePrefix("./").trimStart('/')
                if (rel.isNotEmpty() && !rel.contains("..")) {
                    val linkFile = File(rootfsDir, rel)
                    linkFile.parentFile?.mkdirs()
                    try {
                        if (linkFile.exists() || isSymlink(linkFile)) linkFile.delete()
                        Os.symlink(target, linkFile.absolutePath)
                    } catch (_: Exception) {}
                }
            }
        }
        File(rootfsDir, "bin").listFiles()?.forEach { makeExecutable(it) }
        File(rootfsDir, "libexec").walkTopDown().maxDepth(3).forEach { if (it.isFile) makeExecutable(it) }
    }

    private fun runInstallScriptDirect(scriptFile: File) {
        if (!scriptFile.exists() || !isProotAvailable()) return
        makeExecutable(scriptFile)
        try {
            val cmd = listOf(
                prootBinary.absolutePath,
                "--link2symlink",
                "-b", "${rootfsDir.absolutePath}:$TERMUX_PREFIX",
                "-b", "${homeDir.absolutePath}:$TERMUX_HOME",
                "-b", "${homeDir.absolutePath}:/home/zx",
                "-b", "${cacheDir.absolutePath}:$TERMUX_CACHE",
                "-w", TERMUX_HOME,
                "$TERMUX_PREFIX/bin/env", "-i",
                "PREFIX=$TERMUX_PREFIX",
                "HOME=$TERMUX_HOME",
                "TMPDIR=$TERMUX_PREFIX/tmp",
                "LD_LIBRARY_PATH=$TERMUX_PREFIX/lib",
                "PATH=$TERMUX_PREFIX/bin:/system/bin",
                "TERM=xterm-256color",
                "$TERMUX_PREFIX/bin/bash", "$TERMUX_PREFIX/tmp/zxpack_linux/install.sh"
            )
            val pb = ProcessBuilder(cmd).apply {
                redirectErrorStream(true)
                directory(homeDir)
                environment().apply {
                    put("LD_LIBRARY_PATH", nativeLibDir.absolutePath)
                    put("PROOT_LOADER", prootLoader.absolutePath)
                    if (prootLoader32.exists()) put("PROOT_LOADER_32", prootLoader32.absolutePath)
                    put("PROOT_TMP_DIR", prootTmpDir.absolutePath)
                    put("PROOT_NO_SECCOMP", "1")
                }
            }
            val p = pb.start()
            p.inputStream.bufferedReader().readText()
            p.waitFor()
        } catch (_: Exception) {
        }
    }

    fun ensureRuntimeHelpers() {
        try {
            val binDir = File(rootfsDir, "bin").apply { mkdirs() }
            File(rootfsDir, "tmp").mkdirs()
            File(rootfsDir, "etc/zx-packs").mkdirs()
            File(rootfsDir, "var/lib/apt/lists/partial").mkdirs()
            File(rootfsDir, "var/lib/dpkg/updates").mkdirs()
            File(rootfsDir, "var/lib/dpkg/info").mkdirs()
            File(cacheDir, "apt/archives/partial").mkdirs()
            homeDir.mkdirs()
            projectsDir.mkdirs()
            File(homeDir, "Downloads").mkdirs()
            File(homeDir, ".zx-packs").mkdirs()

            // Remove stale apt/dpkg locks safely on startup
            listOf(
                File(rootfsDir, "var/lib/apt/lists/lock"),
                File(cacheDir, "apt/archives/lock"),
                File(rootfsDir, "var/lib/dpkg/lock"),
                File(rootfsDir, "var/lib/dpkg/lock-frontend")
            ).forEach { lk ->
                if (lk.exists() && lk.length() == 0L) {
                    try { lk.delete() } catch (_: Exception) {}
                }
            }

            // Write EPERM-proof zx-pack CLI
            val zxPack = File(binDir, "zx-pack")
            zxPack.writeText(ZX_PACK_SCRIPT)
            makeExecutable(zxPack)

            // Write zx-fix repair script
            val zxFix = File(binDir, "zx-fix")
            zxFix.writeText(ZX_FIX_SCRIPT)
            makeExecutable(zxFix)

            // Write neofetch & zx-info
            File(binDir, "neofetch").apply { writeText(NEOFETCH_SCRIPT); makeExecutable(this) }
            File(binDir, "zx-info").apply { writeText(ZX_INFO_SCRIPT); makeExecutable(this) }

            // Configure reliable DNS & official Termux apt mirror so `pkg`/`apt` never hang at 0% [Working]!
            val etcDir = File(rootfsDir, "etc").apply { mkdirs() }
            val resolv = File(etcDir, "resolv.conf")
            if (!resolv.exists() || resolv.length() < 8L) {
                resolv.writeText("nameserver 8.8.8.8\nnameserver 1.1.1.1\nnameserver 8.8.4.4\n")
            }
            val aptDir = File(etcDir, "apt").apply { mkdirs() }
            val sourcesList = File(aptDir, "sources.list")
            if (!sourcesList.exists() || sourcesList.readText().isBlank()) {
                sourcesList.writeText("deb https://packages.termux.dev/apt/termux-main stable main\n")
            }

            // Write clean Termux .bashrc (auto-sources ~/.zx_env for BOT_TOKEN & GH_TOKEN!)
            File(homeDir, ".bashrc").writeText(TERMUX_BASHRC)
            File(homeDir, ".bash_profile").writeText("[ -f \"\$HOME/.bashrc\" ] && source \"\$HOME/.bashrc\"\n")

            val storageLink = File(homeDir, "storage")
            if (!storageLink.exists() && !isSymlink(storageLink)) {
                try { Os.symlink("/sdcard", storageLink.absolutePath) } catch (_: Exception) {}
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Syncs saved Settings secrets (`BOT_TOKEN`, `GH_TOKEN`) directly into:
     *  - `~/.zx_env` (auto-loaded by Termux bash & ZxProotRuntime)
     *  - `/home/zx/Projects/TelegramBot/.env` (auto-loaded by bot.py!)
     */
    fun syncEnvSecrets(botToken: String, ghToken: String) {
        try {
            homeDir.mkdirs()
            val safeBot = botToken.trim().replace("\"", "\\\"")
            val safeGh = ghToken.trim().replace("\"", "\\\"")
            val lines = buildString {
                if (safeBot.isNotEmpty()) {
                    appendLine("export BOT_TOKEN=\"$safeBot\"")
                    appendLine("export TELEGRAM_BOT_TOKEN=\"$safeBot\"")
                }
                if (safeGh.isNotEmpty()) {
                    appendLine("export GH_TOKEN=\"$safeGh\"")
                    appendLine("export GITHUB_TOKEN=\"$safeGh\"")
                }
            }
            File(homeDir, ".zx_env").writeText(lines)

            val botDir = File(projectsDir, "TelegramBot")
            if (safeBot.isNotEmpty() && botDir.exists()) {
                File(botDir, ".env").writeText("BOT_TOKEN=$safeBot\nTELEGRAM_BOT_TOKEN=$safeBot\n")
            }
        } catch (_: Exception) {
        }
    }

    private fun isSymlink(file: File): Boolean {
        return try {
            OsConstants.S_ISLNK(Os.lstat(file.absolutePath).st_mode)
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
            if (!isSymlink(file)) Os.chmod(file.absolutePath, 493)
        } catch (_: Exception) {
            file.setExecutable(true, false)
        }
    }

    private fun fmtMb(bytes: Long): String = String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))

    companion object {
        const val TERMUX_PREFIX = "/data/data/com.termux/files/usr"
        const val TERMUX_HOME = "/data/data/com.termux/files/home"
        const val TERMUX_CACHE = "/data/data/com.termux/cache"
        const val ZX_LINUX_TAR_URL =
            "https://github.com/treeklyz-afk/zx-linux/releases/latest/download/zx-linux.tar"

        private val ZX_FIX_SCRIPT = """
            #!/data/data/com.termux/files/usr/bin/bash
            PREFIX="/data/data/com.termux/files/usr"
            CACHE="/data/data/com.termux/cache"
            mkdir -p "${'$'}CACHE/apt/archives/partial" "${'$'}PREFIX/var/lib/apt/lists/partial" "${'$'}PREFIX/var/lib/dpkg/updates" "${'$'}PREFIX/var/lib/dpkg/info" "${'$'}PREFIX/tmp"
            rm -f "${'$'}PREFIX/var/lib/apt/lists/lock" "${'$'}CACHE/apt/archives/lock" "${'$'}PREFIX/var/lib/dpkg/lock" "${'$'}PREFIX/var/lib/dpkg/lock-frontend" 2>/dev/null || true
            dpkg --configure -a 2>/dev/null || true
            echo "[OK] Termux cache dirs & apt locks fixed!"
        """.trimIndent() + "\n"

        private val ZX_PACK_SCRIPT = """
            #!/data/data/com.termux/files/usr/bin/bash
            set -u
            PREFIX="/data/data/com.termux/files/usr"
            BASE_URL="https://github.com/treeklyz-afk/zx-linux/releases/latest/download"
            CMD="${'$'}{1:-list}"
            TARGET="${'$'}{2:-}"

            pick_cache_dir() {
                local sd="/sdcard/ZXLinux/packs"
                if mkdir -p "${'$'}sd" 2>/dev/null && (echo 1 > "${'$'}sd/.wtest") 2>/dev/null; then
                    rm -f "${'$'}sd/.wtest" 2>/dev/null || true
                    echo "${'$'}sd"
                    return 0
                fi
                local fallback="${'$'}HOME/.zx-packs"
                mkdir -p "${'$'}fallback"
                echo "${'$'}fallback"
            }

            CACHE_DIR="$(pick_cache_dir)"
            mkdir -p "${'$'}PREFIX/etc/zx-packs"

            install_one() {
                local id="${'$'}1"
                local archive="${'$'}CACHE_DIR/zx-${'$'}id.tar"
                if [ -f "${'$'}PREFIX/etc/zx-packs/${'$'}id.installed" ]; then
                    echo "[OK] zx-${'$'}id.tar is already installed!"
                    return 0
                fi
                if [ ! -f "${'$'}archive" ] && [ -f "/sdcard/ZXLinux/packs/zx-${'$'}id.tar" ]; then
                    archive="/sdcard/ZXLinux/packs/zx-${'$'}id.tar"
                fi
                if [ -f "${'$'}archive" ] && [ -s "${'$'}archive" ]; then
                    echo "[CACHE] Using ${'$'}archive offline (0 MB download)..."
                else
                    echo "[DL] Downloading zx-${'$'}id.tar -> ${'$'}archive ..."
                    curl -fL --progress-bar "${'$'}BASE_URL/zx-${'$'}id.tar" -o "${'$'}archive.tmp" || {
                        rm -f "${'$'}archive.tmp"
                        echo "[!] Download failed for zx-${'$'}id.tar"
                        return 1
                    }
                    mv -f "${'$'}archive.tmp" "${'$'}archive"
                fi
                local work
                work="$(mktemp -d "${'$'}PREFIX/tmp/zxpack-XXXXXX")"
                echo "[EXTRACT] Unpacking zx-${'$'}id.tar ..."
                tar -xJf "${'$'}archive" -C "${'$'}work"
                chmod +x "${'$'}work/install.sh" 2>/dev/null || true
                bash "${'$'}work/install.sh"
                rm -rf "${'$'}work"
            }

            case "${'$'}CMD" in
                install)
                    case "${'$'}TARGET" in
                        linux|media) install_one "${'$'}TARGET" ;;
                        all) install_one linux; install_one media ;;
                        *) echo "Usage: zx-pack install <linux|media|all>" ;;
                    esac
                    ;;
                force)
                    rm -f "${'$'}PREFIX/etc/zx-packs/${'$'}TARGET.installed"
                    install_one "${'$'}TARGET"
                    ;;
                *)
                    echo "=== ZX Linux Packs (Cache: ${'$'}CACHE_DIR) ==="
                    for p in linux media; do
                        st="Not Installed"
                        [ -f "${'$'}PREFIX/etc/zx-packs/${'$'}p.installed" ] && st="INSTALLED"
                        echo "  - zx-${'$'}p.tar : ${'$'}st"
                    done
                    echo ""
                    echo "Commands:"
                    echo "  zx-pack install linux    (Termux core, python, git, ssh, cloudflared, gh)"
                    echo "  zx-pack install media    (latest yt-dlp, ffmpeg, ffprobe, aria2)"
                    echo "  zx-fix                   (repair apt cache/locks)"
                    echo "  pkg install <package>    (official Termux repo)"
                    ;;
            esac
        """.trimIndent() + "\n"

        private val NEOFETCH_SCRIPT = """
            #!/data/data/com.termux/files/usr/bin/bash
            echo -e "\033[1;32m  ███████╗██╗  ██╗\033[0m  \033[1;37mZX Linux v8.0\033[0m"
            echo -e "\033[1;32m  ╚══███╔╝╚██╗██╔╝\033[0m  \033[32mEngine:\033[0m Termux ARM64"
            echo -e "\033[32m    ███╔╝  ╚███╔╝ \033[0m  \033[32mArch:\033[0m   $(uname -m)"
            echo -e "\033[32m   ███╔╝   ██╔██╗ \033[0m  \033[32mPacks:\033[0m  zx-linux.tar / zx-media.tar"
            echo -e "\033[90m  ----------------------------------------\033[0m"
            echo -e "  \033[36mzx-pack install media\033[0m  |  \033[33mzx-fix\033[0m"
        """.trimIndent() + "\n"

        private val ZX_INFO_SCRIPT = """
            #!/data/data/com.termux/files/usr/bin/bash
            echo "=== ZX Linux v8.0 (Termux ARM64) ==="
            for c in bash pkg apt curl python3 git ssh cloudflared gh jq nano ffmpeg aria2c yt-dlp zx-fix; do
                command -v "${'$'}c" >/dev/null 2>&1 && echo "  [OK] ${'$'}c" || echo "  [--] ${'$'}c"
            done
        """.trimIndent() + "\n"

        private val TERMUX_BASHRC = """
            export PREFIX="/data/data/com.termux/files/usr"
            export TMPDIR="${'$'}PREFIX/tmp"
            export PATH="${'$'}PREFIX/bin:/system/bin"
            export TERM="xterm-256color"
            export LANG="en_US.UTF-8"
            export SSL_CERT_FILE="${'$'}PREFIX/etc/tls/cert.pem"
            export CURL_CA_BUNDLE="${'$'}PREFIX/etc/tls/cert.pem"
            [ -f "${'$'}HOME/.zx_env" ] && source "${'$'}HOME/.zx_env"
            alias PKG='pkg'
            alias Pkg='pkg'
            alias APT='apt'
            alias ll='ls -lah --color=auto'
            alias ls='ls --color=auto'
            alias cls='clear'
            alias media='zx-pack install media'
            alias fix='zx-fix'
            PS1='\[\033[1;32m\]~\[\033[0m\] \[\033[1;37m\]\$\[\033[0m\] '
        """.trimIndent() + "\n"
    }
}
