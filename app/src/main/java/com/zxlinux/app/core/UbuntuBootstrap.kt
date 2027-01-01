package com.zxlinux.app.core

import android.content.Context
import android.os.Build
import android.system.ErrnoException
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Handles offline extraction of the bundled Ubuntu 24.04 LTS ARM64 rootfs tarball
 * from APK assets into app internal storage, preserving symlinks and Unix permissions
 * without requiring any external tar binary or internet connection.
 */
class UbuntuBootstrap(private val context: Context) {

    val ubuntuRoot: File = File(context.filesDir, "ubuntu")
    val rootfsDir: File = File(ubuntuRoot, "rootfs")
    val homeDir: File = File(rootfsDir, "home/zx")
    val projectsDir: File = File(homeDir, "Projects")
    val prootTmpDir: File = File(context.cacheDir, "proot_tmp")
    private val readyMarker: File = File(ubuntuRoot, ".zx_ready")

    private val _status = MutableStateFlow(ExtractionStatus())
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

    private fun findRootfsAssetName(): String? {
        val candidates = listOf(ROOTFS_ASSET_NAME, "ubuntu-rootfs-arm64.tar.gz", "ubuntu-rootfs-arm64.tar")
        for (name in candidates) {
            if (canOpenAsset("ubuntu/$name")) return name
        }
        val list = try {
            context.assets.list("ubuntu")?.toSet() ?: emptySet()
        } catch (_: IOException) {
            emptySet()
        }
        return candidates.firstOrNull { it in list }
    }

    fun hasBundledRootfs(): Boolean = findRootfsAssetName() != null

    fun readBundledVersion(): String {
        return try {
            context.assets.open("ubuntu/rootfs-version.txt")
                .bufferedReader()
                .use { it.readText().trim() }
                .replace("Ubuntu", "ZX Linux", ignoreCase = true)
                .ifEmpty { "ZX Linux 24.04 ARM64" }
        } catch (_: Exception) {
            "ZX Linux 24.04 ARM64"
        }
    }

    fun isProotAvailable(): Boolean {
        return prootBinary.exists() && prootBinary.canExecute() && prootLoader.exists()
    }

    fun isExtracted(): Boolean {
        val hasShell = File(rootfsDir, "usr/bin/bash").exists() ||
            File(rootfsDir, "bin/bash").exists() ||
            File(rootfsDir, "bin/sh").exists()
        val hasEnv = File(rootfsDir, "usr/bin/env").exists() || File(rootfsDir, "bin/env").exists()
        return readyMarker.exists() && hasShell && hasEnv
    }

    fun checkState() {
        val prootOk = isProotAvailable()
        val version = readBundledVersion()
        val archLabel = when {
            Build.SUPPORTED_ABIS.any { it.contains("arm64") } -> "ARM64 (aarch64)"
            else -> Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
        }

        if (isExtracted()) {
            ensureZxSkeleton()
            _status.value = ExtractionStatus(
                state = UbuntuState.READY,
                progress = 1f,
                statusText = if (prootOk) "Connected to ZX Linux" else "ZX Linux Files Ready",
                detailText = if (prootOk) "ZX Linux • Ready (Offline)" else "PRoot missing for ${Build.SUPPORTED_ABIS.firstOrNull()}",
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
                statusText = "Ready to Extract ZX Linux",
                detailText = "Bundled offline archive detected",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )
        } else {
            ensureZxSkeleton()
            _status.value = ExtractionStatus(
                state = UbuntuState.MISSING_BUNDLE,
                progress = 1f,
                statusText = "ZX Linux Workspace Ready",
                detailText = "Core bundle missing (use GitHub Actions CI build)",
                rootfsVersion = "ZX Linux (No Bundle)",
                arch = archLabel,
                prootAvailable = prootOk
            )
        }
    }

    suspend fun extractIfNeeded(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        if (!force && isExtracted()) {
            ensureZxSkeleton()
            checkState()
            return@withContext true
        }

        val assetName = findRootfsAssetName()
        if (assetName == null) {
            ensureZxSkeleton()
            checkState()
            return@withContext false
        }

        val version = readBundledVersion()
        val prootOk = isProotAvailable()
        val archLabel = if (Build.SUPPORTED_ABIS.any { it.contains("arm64") }) {
            "ARM64 (aarch64)"
        } else {
            Build.SUPPORTED_ABIS.firstOrNull() ?: "ARM64"
        }

        try {
            _status.value = ExtractionStatus(
                state = UbuntuState.EXTRACTING,
                progress = 0.02f,
                statusText = "Preparing ZX Linux Core...",
                detailText = "Clearing previous environment",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )

            if (force && rootfsDir.exists()) {
                deleteRecursively(rootfsDir)
            }
            readyMarker.delete()
            ubuntuRoot.mkdirs()
            rootfsDir.mkdirs()
            prootTmpDir.mkdirs()

            val assetFd = try {
                context.assets.openFd("ubuntu/$assetName")
            } catch (_: Exception) {
                null
            }
            val totalAssetBytes = assetFd?.length ?: 35L * 1024L * 1024L
            assetFd?.close()

            val countingStream = CountingInputStream(
                BufferedInputStream(context.assets.open("ubuntu/$assetName"), 64 * 1024)
            )
            val bufferedForMagic = BufferedInputStream(countingStream, 8)
            bufferedForMagic.mark(4)
            val b0 = bufferedForMagic.read()
            val b1 = bufferedForMagic.read()
            bufferedForMagic.reset()
            val isGzip = (b0 == 0x1F && b1 == 0x8B)
            val tarSourceStream: java.io.InputStream = if (isGzip) {
                GzipCompressorInputStream(bufferedForMagic, true)
            } else {
                bufferedForMagic
            }

            val deferredHardLinks = mutableListOf<Pair<File, File>>()
            val deferredModes = mutableListOf<Pair<File, Int>>()
            var entryCount = 0
            var lastUiUpdate = 0L

            tarSourceStream.use { unpackedIn ->
                TarArchiveInputStream(unpackedIn).use { tarIn ->
                    var entry: TarArchiveEntry? = tarIn.nextEntry
                    while (entry != null) {
                        val cleanName = entry.name.removePrefix("./").removePrefix("/")
                        if (cleanName.isNotEmpty() && !cleanName.contains("..")) {
                            val outFile = File(rootfsDir, cleanName)
                            val mode = entry.mode and 0b111111111111

                            when {
                                entry.isDirectory -> {
                                    outFile.mkdirs()
                                    if (mode != 0) {
                                        deferredModes.add(outFile to (mode or 0b111000000))
                                    }
                                }
                                entry.isSymbolicLink -> {
                                    outFile.parentFile?.mkdirs()
                                    if (outFile.exists() || isSymlink(outFile)) {
                                        outFile.delete()
                                    }
                                    try {
                                        Os.symlink(entry.linkName, outFile.absolutePath)
                                    } catch (_: ErrnoException) {
                                        // Ignore duplicate/unsupported symlinks
                                    }
                                }
                                entry.isLink -> {
                                    val targetClean = entry.linkName.removePrefix("./").removePrefix("/")
                                    val target = File(rootfsDir, targetClean)
                                    deferredHardLinks.add(target to outFile)
                                }
                                entry.isFile -> {
                                    outFile.parentFile?.mkdirs()
                                    if (outFile.exists() || isSymlink(outFile)) {
                                        outFile.delete()
                                    }
                                    FileOutputStream(outFile).use { fos ->
                                        val buf = ByteArray(32 * 1024)
                                        var len: Int
                                        while (tarIn.read(buf).also { len = it } != -1) {
                                            fos.write(buf, 0, len)
                                        }
                                    }
                                    if (mode != 0) {
                                        try {
                                            Os.chmod(outFile.absolutePath, mode or 0b110000000)
                                        } catch (_: ErrnoException) {
                                        }
                                    }
                                }
                                // Skip device nodes (block/char/fifo) — PRoot bind-mounts host /dev
                            }
                            entryCount++
                        }

                        val now = System.currentTimeMillis()
                        if (now - lastUiUpdate > 120L) {
                            lastUiUpdate = now
                            val frac = (countingStream.bytesRead.toFloat() / totalAssetBytes.toFloat())
                                .coerceIn(0.03f, 0.90f)
                            _status.value = ExtractionStatus(
                                state = UbuntuState.EXTRACTING,
                                progress = frac,
                                statusText = "Extracting ZX Linux ARM64...",
                                detailText = "$entryCount files unpacked • ${(frac * 100).toInt()}%",
                                rootfsVersion = version,
                                arch = archLabel,
                                prootAvailable = prootOk
                            )
                        }
                        entry = tarIn.nextEntry
                    }
                }
            }

            _status.value = ExtractionStatus(
                state = UbuntuState.EXTRACTING,
                progress = 0.93f,
                statusText = "Configuring links & permissions...",
                detailText = "Linking ${deferredHardLinks.size} system entries",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )

            // Resolve hardlinks (copy fallback if FS rejects hardlinks)
            for ((target, link) in deferredHardLinks) {
                try {
                    link.parentFile?.mkdirs()
                    if (link.exists() || isSymlink(link)) link.delete()
                    if (target.exists()) {
                        try {
                            Os.link(target.absolutePath, link.absolutePath)
                        } catch (_: ErrnoException) {
                            target.copyTo(link, overwrite = true)
                        }
                    }
                } catch (_: Exception) {
                }
            }

            // Apply directory modes last (so read-only dirs don't block unpacking children)
            for ((dir, mode) in deferredModes.asReversed()) {
                try {
                    Os.chmod(dir.absolutePath, mode)
                } catch (_: ErrnoException) {
                }
            }

            _status.value = ExtractionStatus(
                state = UbuntuState.EXTRACTING,
                progress = 0.97f,
                statusText = "Setting up ZX Linux environment...",
                detailText = "Creating /home/zx, starter projects & neofetch",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )

            configureUbuntuSystem()
            ensureZxSkeleton()

            readyMarker.writeText("$version\n${System.currentTimeMillis()}\n$entryCount files\n")

            _status.value = ExtractionStatus(
                state = UbuntuState.READY,
                progress = 1f,
                statusText = if (prootOk) "Connected to ZX Linux" else "ZX Linux Ready",
                detailText = "ZX Linux • Ready (Offline)",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )
            true
        } catch (e: Exception) {
            ErrorLogManager.logThrowable("UbuntuBootstrap", e)
            _status.value = ExtractionStatus(
                state = UbuntuState.ERROR,
                progress = 0f,
                statusText = "Extraction Failed",
                detailText = e.localizedMessage ?: "Unknown error",
                errorMessage = e.stackTraceToString().take(600),
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )
            false
        }
    }

    private fun configureUbuntuSystem() {
        // Ensure essential dirs exist (including X11 & runtime dirs for XFCE/VNC)
        listOf(
            "tmp", "tmp/.X11-unix", "var/tmp", "dev/shm", "proc", "sys", "dev",
            "run", "var/run", "root/.vnc", "home/zx/.vnc", "sdcard",
            "usr/local/bin", "etc/apt/apt.conf.d"
        ).forEach { File(rootfsDir, it).mkdirs() }

        // Ensure critical binaries are executable on Android ext4/f2fs
        listOf("usr/bin/bash", "bin/bash", "usr/bin/sh", "bin/sh", "usr/bin/env", "usr/bin/dash")
            .map { File(rootfsDir, it) }
            .filter { it.exists() }
            .forEach { makeExecutable(it) }

        // Sticky perms for /tmp/.X11-unix
        try {
            Os.chmod(File(rootfsDir, "tmp").absolutePath, 1023) // 01777
            Os.chmod(File(rootfsDir, "tmp/.X11-unix").absolutePath, 1023)
        } catch (_: ErrnoException) {
        }

        // DNS & hosts for when internet IS available (apt/pkg/curl/pip/git downloads)
        val resolv = File(rootfsDir, "etc/resolv.conf")
        if (isSymlink(resolv)) resolv.delete()
        resolv.writeText("nameserver 8.8.8.8\nnameserver 1.1.1.1\nnameserver 2001:4860:4860::8888\n")

        File(rootfsDir, "etc/hosts").writeText("127.0.0.1 localhost zx-linux\n::1 localhost ip6-localhost\n")
        File(rootfsDir, "etc/hostname").writeText("zx-linux\n")

        // Critical PRoot fix: disable apt sandbox user switching + stronger download retries
        File(rootfsDir, "etc/apt/apt.conf.d/99zx-proot").writeText(
            """
            APT::Sandbox::User "root";
            Acquire::Retries "5";
            Acquire::http::Timeout "30";
            Acquire::https::Timeout "30";
            Dpkg::Options:: "--force-confdef";
            Dpkg::Options:: "--force-confold";
            """.trimIndent() + "\n"
        )

        // Add 'zx' user entry if missing in /etc/passwd & /etc/group
        val passwd = File(rootfsDir, "etc/passwd")
        if (passwd.exists() && !passwd.readText().contains("\nzx:") && !passwd.readText().startsWith("zx:")) {
            passwd.appendText("zx:x:1000:1000:ZX User:/home/zx:/bin/bash\n")
        }
        val group = File(rootfsDir, "etc/group")
        if (group.exists() && !group.readText().contains("\nzx:") && !group.readText().startsWith("zx:")) {
            group.appendText("zx:x:1000:\n")
        }

        ensureRuntimeHelpers()
    }

    /**
     * Safely refreshes DNS, apt PRoot config, neofetch, zx-info, zx-desktop, zx-get,
     * and the supercharged Termux++ `pkg` command (also upgrades existing installs automatically!).
     */
    fun ensureRuntimeHelpers() {
        try {
            File(rootfsDir, "usr/local/bin").mkdirs()
            File(rootfsDir, "etc/apt/apt.conf.d").mkdirs()

            val resolv = File(rootfsDir, "etc/resolv.conf")
            if (isSymlink(resolv)) resolv.delete()
            if (!resolv.exists() || resolv.length() < 10L) {
                resolv.writeText("nameserver 8.8.8.8\nnameserver 1.1.1.1\nnameserver 2001:4860:4860::8888\n")
            }

            File(rootfsDir, "etc/hosts").writeText("127.0.0.1 localhost zx-linux\n::1 localhost ip6-localhost\n")
            File(rootfsDir, "etc/hostname").writeText("zx-linux\n")

            File(rootfsDir, "etc/apt/apt.conf.d/99zx-proot").writeText(
                """
                APT::Sandbox::User "root";
                Acquire::Retries "5";
                Acquire::http::Timeout "30";
                Acquire::https::Timeout "30";
                Dpkg::Options:: "--force-confdef";
                Dpkg::Options:: "--force-confold";
                """.trimIndent() + "\n"
            )

            val neofetchFile = File(rootfsDir, "usr/local/bin/neofetch")
            neofetchFile.writeText(NEOFETCH_SCRIPT)
            makeExecutable(neofetchFile)

            val zxInfo = File(rootfsDir, "usr/local/bin/zx-info")
            zxInfo.writeText(ZX_INFO_SCRIPT)
            makeExecutable(zxInfo)

            val zxDesktop = File(rootfsDir, "usr/local/bin/zx-desktop")
            zxDesktop.writeText(ZX_DESKTOP_SCRIPT)
            makeExecutable(zxDesktop)

            val zxGet = File(rootfsDir, "usr/local/bin/zx-get")
            zxGet.writeText(ZX_GET_SCRIPT)
            makeExecutable(zxGet)

            val pkgWrapper = File(rootfsDir, "usr/local/bin/pkg")
            pkgWrapper.writeText(TERMUX_PKG_SCRIPT)
            makeExecutable(pkgWrapper)

            // Case-insensitive wrappers so typing "PKG install python" on a mobile keyboard WORKS seamlessly!
            mapOf(
                "PKG" to "#!/bin/bash\nexec /usr/local/bin/pkg \"${'$'}@\"\n",
                "Pkg" to "#!/bin/bash\nexec /usr/local/bin/pkg \"${'$'}@\"\n",
                "APT" to "#!/bin/bash\nexec apt-get \"${'$'}@\"\n",
                "Apt" to "#!/bin/bash\nexec apt-get \"${'$'}@\"\n",
                "PIP" to "#!/bin/bash\nexec pip3 --break-system-packages \"${'$'}@\"\n",
                "PYTHON" to "#!/bin/bash\nexec python3 \"${'$'}@\"\n",
                "Python" to "#!/bin/bash\nexec python3 \"${'$'}@\"\n",
                "zx-video" to ZX_VIDEO_SCRIPT,
                "zx-bg-dl" to ZX_BG_DL_SCRIPT,
                "termux-setup-storage" to SETUP_STORAGE_SCRIPT,
                "zx-setup-storage" to SETUP_STORAGE_SCRIPT
            ).forEach { (name, body) ->
                val f = File(rootfsDir, "usr/local/bin/$name")
                f.writeText(body)
                makeExecutable(f)
            }

            // Deploy bundled ZX Studio backend & offline localhost dashboard from APK assets
            val studioShare = File(rootfsDir, "usr/local/share/zx-studio")
            studioShare.mkdirs()
            try {
                context.assets.open("studio/index.html").use { inp ->
                    File(studioShare, "index.html").outputStream().use { out -> inp.copyTo(out) }
                }
            } catch (_: Exception) {
            }
            listOf("zx-studio", "zx-hyperframes", "zx-whisper", "zx-blender", "zx-workflow").forEach { sName ->
                try {
                    val dst = File(rootfsDir, "usr/local/bin/$sName")
                    context.assets.open("studio/$sName").use { inp ->
                        dst.outputStream().use { out -> inp.copyTo(out) }
                    }
                    makeExecutable(dst)
                } catch (_: Exception) {
                }
            }
            try {
                val agDst = File(rootfsDir, "usr/local/bin/zx-airgorah")
                context.assets.open("airgorah/zx-airgorah").use { inp ->
                    agDst.outputStream().use { out -> inp.copyTo(out) }
                }
                makeExecutable(agDst)
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
    }

    fun ensureZxSkeleton() {
        val dirs = listOf(
            "Desktop", "Documents", "Downloads", "Music", "Pictures", "Projects", "Videos"
        )
        dirs.forEach { File(homeDir, it).mkdirs() }

        // Ensure .bashrc has crisp Root/Kali-style colored prompt & colors
        val bashrc = File(homeDir, ".bashrc")
        if (!bashrc.exists()) {
            bashrc.writeText(
                """
                # ZX Linux v6.2 Default Shell Config
                export TERM=xterm-256color
                export LANG=C.UTF-8
                export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
                alias ll='ls -alF --color=auto'
                alias la='ls -A --color=auto'
                alias ls='ls --color=auto'
                alias grep='grep --color=auto'
                alias code='code-server'
                alias gh-push='zx-gh-push'
                alias apk-build='zx-apk-build'
                alias dl='zx-get'
                alias bgdl='zx-bg-dl'
                alias PKG='pkg'
                alias Pkg='pkg'
                alias python='python3'
                alias Python='python3'
                alias pip='pip3'
                alias PIP='pip3'
                [ -f ~/.zx_github_env ] && source ~/.zx_github_env
                PS1='\[\e[1;31m\]┌──(\[\e[1;37m\]\u@zx-linux\[\e[1;31m\])-[\[\e[1;33m\]\w\[\e[1;31m\]]\n└─\$ \[\e[0m\]'
                """.trimIndent() + "\n"
            )
        }

        // Welcome docs
        val welcomeDoc = File(homeDir, "Documents/Welcome.md")
        if (!welcomeDoc.exists()) {
            welcomeDoc.writeText(
                """
                # Welcome to ZX Linux
                
                Your offline-ready **ZX Linux ARM64** environment bundled directly inside Android!
                
                ## Quick Commands (Termux++)
                - `neofetch` — Show system stats & ZX Linux banner
                - `zx-info` — Inspect core, memory & installed toolchains
                - `pkg install python node ffmpeg git` — Smart package installer with Termux aliases
                - `pkg pip requests python-telegram-bot` — Install Python packages fast
                - `pkg npm pm2 express` — Install global Node.js tools
                - `zx-get <url> [filename]` — Resume-capable downloader to `/home/zx/Downloads`
                - `pkg clone <repo-url>` — Clone straight into `/home/zx/Projects`
                - `pkg fix` — Repair broken dpkg/apt locks & DNS
                
                ## Folders
                - `/home/zx/Projects` — Your code projects
                - `/home/zx/Downloads` — Imported & downloaded files
                """.trimIndent() + "\n"
            )
        }

        val guideNote = File(homeDir, "Documents/OfflineGuide.txt")
        if (!guideNote.exists()) {
            guideNote.writeText(
                "ZX Linux runs ARM64 Linux via PRoot completely offline.\n" +
                    "Use File Manager → PKGs to uninstall dependencies safely,\n" +
                    "Projects to build apps, and Terminal (pkg / pip / npm / zx-get) for any downloads.\n"
            )
        }

        // Seed the starter projects if Projects directory is empty
        ProjectRepository.seedStarterProjects(projectsDir)
    }

    private fun makeExecutable(file: File) {
        try {
            Os.chmod(file.absolutePath, 493) // 0755
        } catch (_: ErrnoException) {
            file.setExecutable(true, false)
        }
    }

    private fun isSymlink(file: File): Boolean {
        return try {
            val lstat = Os.lstat(file.absolutePath)
            (lstat.st_mode and android.system.OsConstants.S_IFMT) == android.system.OsConstants.S_IFLNK
        } catch (_: Exception) {
            false
        }
    }

    fun deleteRecursively(file: File) {
        if (isSymlink(file)) {
            file.delete()
            return
        }
        if (file.isDirectory) {
            file.listFiles()?.forEach { deleteRecursively(it) }
        }
        file.delete()
    }

    private class CountingInputStream(private val delegate: java.io.InputStream) : java.io.InputStream() {
        var bytesRead: Long = 0L
            private set

        override fun read(): Int {
            val b = delegate.read()
            if (b >= 0) bytesRead++
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = delegate.read(b, off, len)
            if (n > 0) bytesRead += n
            return n
        }

        override fun close() = delegate.close()
    }

    companion object {
        const val ROOTFS_ASSET_NAME = "ubuntu-rootfs-arm64.bin"

        private val NEOFETCH_SCRIPT = """
#!/bin/bash
OS="ZX Linux 24.04 ARM64"
ARCH=$(uname -m 2>/dev/null || echo "aarch64")
KERNEL=$(uname -r 2>/dev/null || echo "6.x-android")
UP_RAW=$(cut -d. -f1 /proc/uptime 2>/dev/null || echo "60")
UP_H=$((UP_RAW / 3600))
UP_M=$(((UP_RAW % 3600) / 60))
if [ "${'$'}UP_H" -gt 0 ]; then UPTIME="${'$'}{UP_H}h ${'$'}{UP_M}m"; else UPTIME="${'$'}{UP_M}m"; fi
BASH_VER=$(echo "${'$'}BASH_VERSION" | cut -d'(' -f1)
MEM_TOTAL=$(awk '/MemTotal/ {printf "%.1fG", ${'$'}2/1048576}' /proc/meminfo 2>/dev/null || echo "N/A")
MEM_USED=$(awk '/MemTotal/{t=${'$'}2} /MemAvailable/{a=${'$'}2} END{if(t>0) printf "%.1fG", (t-a)/1048576; else print "N/A"}' /proc/meminfo 2>/dev/null)
DE="ZX Built-in / XFCE"
command -v xfce4-session >/dev/null 2>&1 && DE="XFCE 4.18"

R="\033[1;31m"
O="\033[1;38;5;208m"
W="\033[1;37m"
G="\033[1;32m"
N="\033[0m"

printf "${'$'}O  ███████╗██╗  ██╗${'$'}N   ${'$'}WOS:${'$'}N %s\n" "${'$'}OS"
printf "${'$'}O  ╚══███╔╝╚██╗██╔╝${'$'}N   ${'$'}WArch:${'$'}N %s\n" "${'$'}ARCH"
printf "${'$'}R    ███╔╝  ╚███╔╝${'$'}N    ${'$'}WKernel:${'$'}N %s\n" "${'$'}KERNEL"
printf "${'$'}R   ███╔╝   ██╔██╗${'$'}N    ${'$'}WUptime:${'$'}N %s\n" "${'$'}UPTIME"
printf "${'$'}O  ███████╗██╔╝ ██╗${'$'}N   ${'$'}WShell:${'$'}N bash %s\n" "${'$'}BASH_VER"
printf "${'$'}O  ╚══════╝╚═╝  ╚═╝${'$'}N   ${'$'}WDE:${'$'}N %s\n" "${'$'}DE"
printf "   ${'$'}GZX Linux Termux++${'$'}N   ${'$'}WMemory:${'$'}N %s / %s\n" "${'$'}MEM_USED" "${'$'}MEM_TOTAL"
printf "   ${'$'}WType 'pkg help' for supercharged installs & downloads${'$'}N\n"
        """.trimIndent() + "\n"

        private val ZX_GET_SCRIPT = """
#!/bin/bash
URL="${'$'}1"
OUT_NAME="${'$'}2"
if [ -z "${'$'}URL" ]; then
    echo "Usage: zx-get <url> [filename]"
    echo "Downloads with resume + progress bar into /home/zx/Downloads"
    exit 1
fi
mkdir -p /home/zx/Downloads
if [ -n "${'$'}OUT_NAME" ]; then
    DEST="/home/zx/Downloads/${'$'}OUT_NAME"
else
    BASE=$(basename "${'$'}URL" | cut -d'?' -f1)
    [ -z "${'$'}BASE" ] && BASE="download_$(date +%s)"
    DEST="/home/zx/Downloads/${'$'}BASE"
fi
echo "==> Downloading to ${'$'}DEST ..."
if command -v curl >/dev/null 2>&1; then
    curl -fSL -C - --retry 3 --progress-bar "${'$'}URL" -o "${'$'}DEST"
elif command -v wget >/dev/null 2>&1; then
    wget -c --show-progress "${'$'}URL" -O "${'$'}DEST"
else
    python3 -c "import urllib.request, sys; urllib.request.urlretrieve(sys.argv[1], sys.argv[2])" "${'$'}URL" "${'$'}DEST"
fi
echo "[OK] Saved: ${'$'}DEST ($(du -h "${'$'}DEST" | cut -f1))"
        """.trimIndent() + "\n"

        private val ZX_VIDEO_SCRIPT = """
#!/bin/bash
URL="${'$'}1"
MODE="${'$'}{2:-best}"
if [ -z "${'$'}URL" ]; then
    echo "Usage: zx-video <url> [best|720|mp3]"
    echo "Saves downloaded media directly into /home/zx/Downloads (and /sdcard/Download if granted)"
    exit 1
fi
mkdir -p /home/zx/Downloads
OUT="/home/zx/Downloads/%(title).80s.%(ext)s"
if ! command -v yt-dlp >/dev/null 2>&1; then
    echo "==> Installing yt-dlp first..."
    pkg install yt-dlp
fi
case "${'$'}{MODE,,}" in
    mp3|audio) yt-dlp -x --audio-format mp3 -o "${'$'}OUT" "${'$'}URL" ;;
    720|hd) yt-dlp -f "bestvideo[height<=720]+bestaudio/best[height<=720]/best" -o "${'$'}OUT" "${'$'}URL" ;;
    *) yt-dlp -f "bestvideo+bestaudio/best" --merge-output-format mp4 -o "${'$'}OUT" "${'$'}URL" || yt-dlp -o "${'$'}OUT" "${'$'}URL" ;;
esac
echo "[OK] Saved inside /home/zx/Downloads"
        """.trimIndent() + "\n"

        private val ZX_BG_DL_SCRIPT = """
#!/bin/bash
URL="${'$'}1"
NAME="${'$'}2"
if [ -z "${'$'}URL" ]; then
    echo "Usage: zx-bg-dl <url> [filename]"
    echo "Runs download in background even if you close terminal!"
    exit 1
fi
mkdir -p /home/zx/Downloads
LOG="/home/zx/Downloads/.zx-dl.log"
if [[ "${'$'}URL" == *"youtube.com"* || "${'$'}URL" == *"youtu.be"* || "${'$'}URL" == *"instagram.com"* || "${'$'}URL" == *"tiktok.com"* || "${'$'}URL" == *"x.com"* ]]; then
    nohup zx-video "${'$'}URL" "${'$'}{NAME:-best}" >> "${'$'}LOG" 2>&1 &
else
    nohup zx-get "${'$'}URL" "${'$'}NAME" >> "${'$'}LOG" 2>&1 &
fi
echo "[BG] Started PID ${'$'}! • Log: ${'$'}LOG"
        """.trimIndent() + "\n"

        private val SETUP_STORAGE_SCRIPT = """
#!/bin/bash
mkdir -p /home/zx/storage
if [ -d /sdcard ]; then
    ln -sfn /sdcard /home/zx/storage/shared
    [ -d /sdcard/Download ] && ln -sfn /sdcard/Download /home/zx/storage/downloads
    [ -d /sdcard/DCIM ] && ln -sfn /sdcard/DCIM /home/zx/storage/dcim
    [ -d /sdcard/Movies ] && ln -sfn /sdcard/Movies /home/zx/storage/movies
    [ -d /sdcard/Music ] && ln -sfn /sdcard/Music /home/zx/storage/music
    [ -d /sdcard/Pictures ] && ln -sfn /sdcard/Pictures /home/zx/storage/pictures
    [ -d /sdcard/Documents ] && ln -sfn /sdcard/Documents /home/zx/storage/documents
    echo "[OK] Phone storage linked at ~/storage/shared (and /sdcard)"
    echo "Note: Tap 'Phone' inside File Manager if Android asks for All Files Access."
else
    echo "[!] /sdcard not mounted yet. Grant All Files Access in File Manager -> Phone."
fi
        """.trimIndent() + "\n"

        private val TERMUX_PKG_SCRIPT = """
#!/bin/bash
CMD="${'$'}{1:-help}"
CMD="${'$'}{CMD,,}"
shift 2>/dev/null || true

fix_apt() {
    rm -f /var/lib/dpkg/lock-frontend /var/lib/dpkg/lock /var/lib/apt/lists/lock /var/cache/apt/archives/lock 2>/dev/null || true
    dpkg --configure -a 2>/dev/null || true
    if [ ! -s /etc/resolv.conf ]; then
        printf "nameserver 8.8.8.8\nnameserver 1.1.1.1\n" > /etc/resolv.conf
    fi
}

expand_aliases() {
    OUT=()
    for raw_p in "${'$'}@"; do
        p="${'$'}{raw_p,,}"
        case "${'$'}p" in
            python|python3|py) OUT+=(python3 python3-pip python3-venv python3-requests) ;;
            node|nodejs|npm) OUT+=(nodejs npm) ;;
            clang|gcc|c++|g++) OUT+=(build-essential gcc g++) ;;
            java|jdk|openjdk) OUT+=(openjdk-21-jdk) ;;
            android|apk) OUT+=(openjdk-21-jdk aapt apksigner gradle zipalign) ;;
            golang|go) OUT+=(golang-go) ;;
            rust) OUT+=(rustc cargo) ;;
            php) OUT+=(php-cli php-curl php-mbstring php-xml) ;;
            ruby) OUT+=(ruby-full) ;;
            sqlite) OUT+=(sqlite3) ;;
            aria2|aria2c) OUT+=(aria2) ;;
            openssh|ssh) OUT+=(openssh-client) ;;
            video|media)
                OUT+=(ffmpeg aria2 python3 python3-pip python3-requests)
                install_ytdlp ;;
            yt-dlp|ytdlp|youtube-dl)
                install_ytdlp
                continue ;;
            gallery-dl|streamlink|spotdl|instaloader)
                if ! command -v pip3 >/dev/null 2>&1; then
                    fix_apt && apt-get update && apt-get install -y python3-pip
                fi
                echo "==> Installing ${'$'}p via pip3..."
                pip3 install -U --break-system-packages "${'$'}p"
                continue ;;
            termux-tools|utils) OUT+=(curl wget jq zip unzip nano vim-tiny htop tmux tree file less rsync xz-utils make aria2) ;;
            *) OUT+=("${'$'}raw_p") ;;
        esac
    done
    echo "${'$'}{OUT[@]}"
}

install_ytdlp() {
    echo "==> Installing yt-dlp (latest standalone ARM64-safe)..."
    mkdir -p /usr/local/bin
    if command -v curl >/dev/null 2>&1; then
        curl -fSL --retry 4 "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp" -o /usr/local/bin/yt-dlp && chmod 0755 /usr/local/bin/yt-dlp
    elif command -v pip3 >/dev/null 2>&1; then
        pip3 install -U --break-system-packages yt-dlp
    fi
    command -v yt-dlp >/dev/null 2>&1 && echo "[OK] yt-dlp ready: $(yt-dlp --version)"
}

case "${'$'}CMD" in
    install|i|add)
        [ ${'$'}# -eq 0 ] && { echo "Usage: pkg install <package...>"; exit 1; }
        fix_apt
        PKGS=( $(expand_aliases "${'$'}@") )
        if [ ${'$'}{#PKGS[@]} -gt 0 ]; then
            if [ -z "$(ls -A /var/lib/apt/lists 2>/dev/null)" ]; then
                apt-get update -o Acquire::Retries=5
            fi
            echo "==> Installing: ${'$'}{PKGS[*]}"
            apt-get install -y --fix-missing "${'$'}{PKGS[@]}" || { apt-get update && apt-get install -y --fix-missing "${'$'}{PKGS[@]}"; }
        fi
        ;;
    pip)
        [ ${'$'}# -eq 0 ] && { echo "Usage: pkg pip <python-pkg...>"; exit 1; }
        if ! command -v pip3 >/dev/null 2>&1; then
            fix_apt && apt-get update && apt-get install -y python3-pip
        fi
        pip3 install --break-system-packages -U "${'$'}@"
        ;;
    npm)
        [ ${'$'}# -eq 0 ] && { echo "Usage: pkg npm <npm-pkg...>"; exit 1; }
        if ! command -v npm >/dev/null 2>&1; then
            fix_apt && apt-get update && apt-get install -y nodejs npm
        fi
        npm install -g "${'$'}@"
        ;;
    dl|get|download)
        zx-get "${'$'}@"
        ;;
    video|yt|ytdl)
        zx-video "${'$'}@"
        ;;
    bgdl|bg)
        zx-bg-dl "${'$'}@"
        ;;
    clone)
        [ -z "${'$'}1" ] && { echo "Usage: pkg clone <git-url>"; exit 1; }
        mkdir -p /home/zx/Projects && cd /home/zx/Projects && git clone "${'$'}@"
        ;;
    storage)
        termux-setup-storage
        ;;
    update|up)
        fix_apt && apt-get update -o Acquire::Retries=5 "${'$'}@"
        ;;
    upgrade|ug)
        fix_apt && apt-get update -o Acquire::Retries=5 && apt-get upgrade -y "${'$'}@"
        ;;
    uninstall|remove|rm)
        echo "Note: You can also uninstall safely inside File Manager -> PKGs!"
        fix_apt && apt-get remove -y "${'$'}@"
        ;;
    search|s)
        apt-cache search "${'$'}@"
        ;;
    show|info)
        apt-cache show "${'$'}@"
        ;;
    list-installed|list)
        dpkg -l | grep '^ii' | awk '{printf "%-28s %s\n", ${'$'}2, ${'$'}3}'
        ;;
    fix|repair)
        fix_apt
        echo "nameserver 8.8.8.8" > /etc/resolv.conf
        echo "nameserver 1.1.1.1" >> /etc/resolv.conf
        apt-get update && apt-get -f install -y
        echo "[OK] Package system & DNS repaired!"
        ;;
    clean)
        apt-get clean && apt-get autoremove -y && rm -rf /tmp/* /var/cache/apt/archives/*.deb
        echo "[OK] Cache cleaned!"
        ;;
    *)
        echo "=== ZX Linux Termux++ Package & Download Manager ==="
        echo "  pkg install <pkg...>    Install any package (case-insensitive: PKG / pkg!)"
        echo "  pkg pip <pkg...>        Install Python packages (pip3)"
        echo "  pkg npm <pkg...>        Install global Node.js packages"
        echo "  pkg video <url> [mp3]   Download video/audio via yt-dlp + ffmpeg"
        echo "  pkg dl <url> [name]     Download any file to /home/zx/Downloads"
        echo "  pkg bgdl <url>          Background download (keeps running!)"
        echo "  pkg clone <git-url>     Clone repo into /home/zx/Projects"
        echo "  pkg storage             Link Phone Storage (~/storage/shared)"
        echo "  pkg fix / clean         Repair dpkg/apt/DNS or free cache"
        echo "  Aliases: python, node, gcc, java, android, go, rust, php, ffmpeg, yt-dlp, aria2, video, gallery-dl"
        ;;
esac
        """.trimIndent() + "\n"

        private val ZX_INFO_SCRIPT = """
#!/bin/bash
echo "=== ZX Linux Environment ==="
[ -f /etc/os-release ] && grep -E '^(PRETTY_NAME|VERSION_ID)=' /etc/os-release
echo "Arch: $(uname -m)"
echo "Kernel: $(uname -r)"
echo "Home: ${'$'}HOME"
echo "Shell: ${'$'}SHELL"
echo "--- Installed Tools ---"
for cmd in gcc g++ python3 node java git cmake rustc code-server nano vim curl xfce4-session vncserver; do
    if command -v "${'$'}cmd" >/dev/null 2>&1; then
        printf "  [OK] %-14s %s\n" "${'$'}cmd" "$(command -v ${'$'}cmd)"
    else
        printf "  [--] %-14s not installed\n" "${'$'}cmd"
    fi
done
        """.trimIndent() + "\n"

        private val ZX_DESKTOP_SCRIPT = """
#!/bin/bash
ACTION="${'$'}{1:-status}"
DISPLAY_NUM=":1"
VNC_PORT=5901
NOVNC_PORT=6080
RES="${'$'}{2:-1280x720}"

case "${'$'}ACTION" in
  start)
    if ! command -v vncserver >/dev/null 2>&1 || ! command -v xfce4-session >/dev/null 2>&1; then
      echo "DESKTOP_NOT_INSTALLED"
      exit 2
    fi
    mkdir -p /home/zx/.vnc
    if [ ! -f /home/zx/.vnc/xstartup ]; then
      cat > /home/zx/.vnc/xstartup <<'EOF'
#!/bin/sh
unset SESSION_MANAGER
unset DBUS_SESSION_BUS_ADDRESS
export XKL_XMODMAP_DISABLE=1
exec startxfce4
EOF
      chmod +x /home/zx/.vnc/xstartup
    fi
    vncserver -kill "${'$'}DISPLAY_NUM" >/dev/null 2>&1 || true
    vncserver "${'$'}DISPLAY_NUM" -geometry "${'$'}RES" -depth 24 -SecurityTypes None -localhost yes
    if command -v websockify >/dev/null 2>&1; then
      NOVNC_DIR="/usr/share/novnc"
      pkill -f "websockify.*${'$'}NOVNC_PORT" >/dev/null 2>&1 || true
      nohup websockify --web="${'$'}NOVNC_DIR" "127.0.0.1:${'$'}NOVNC_PORT" "127.0.0.1:${'$'}VNC_PORT" >/tmp/novnc.log 2>&1 &
    fi
    echo "DESKTOP_STARTED:http://127.0.0.1:${'$'}NOVNC_PORT/vnc.html?autoconnect=true&resize=scale"
    ;;
  stop)
    command -v vncserver >/dev/null 2>&1 && vncserver -kill "${'$'}DISPLAY_NUM" >/dev/null 2>&1 || true
    pkill -f "websockify.*${'$'}NOVNC_PORT" >/dev/null 2>&1 || true
    echo "DESKTOP_STOPPED"
    ;;
  status)
    if command -v vncserver >/dev/null 2>&1 && command -v xfce4-session >/dev/null 2>&1; then
      echo "X11_INSTALLED"
    else
      echo "X11_MISSING"
    fi
    ;;
esac
        """.trimIndent() + "\n"
    }
}
