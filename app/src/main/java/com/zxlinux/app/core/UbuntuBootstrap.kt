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
                .ifEmpty { "Ubuntu 24.04 LTS ARM64" }
        } catch (_: Exception) {
            "Ubuntu 24.04 LTS ARM64"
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
                statusText = if (prootOk) "Connected to Ubuntu" else "Ubuntu Files Ready",
                detailText = if (prootOk) "Detected • Ready (Offline)" else "PRoot missing for ${Build.SUPPORTED_ABIS.firstOrNull()}",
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
                statusText = "Ready to Extract Ubuntu",
                detailText = "Bundled offline archive detected",
                rootfsVersion = version,
                arch = archLabel,
                prootAvailable = prootOk
            )
        } else {
            // Still create /home/zx workspace so Files, Projects, Storage work even in dev builds without rootfs asset
            ensureZxSkeleton()
            _status.value = ExtractionStatus(
                state = UbuntuState.MISSING_BUNDLE,
                progress = 1f,
                statusText = "Ubuntu Workspace Ready",
                detailText = "Rootfs bundle missing (use GitHub Actions CI build)",
                rootfsVersion = "Ubuntu 24.04 LTS (No Bundle)",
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
                statusText = "Preparing Ubuntu 24.04 LTS...",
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
                                statusText = "Extracting Ubuntu ARM64...",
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
                statusText = if (prootOk) "Connected to Ubuntu" else "Ubuntu Ready",
                detailText = "Detected • Ready (Offline)",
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

        // DNS & hosts for when internet IS available (apt update/install)
        val resolv = File(rootfsDir, "etc/resolv.conf")
        if (isSymlink(resolv)) resolv.delete()
        resolv.writeText("nameserver 8.8.8.8\nnameserver 1.1.1.1\nnameserver 2001:4860:4860::8888\n")

        File(rootfsDir, "etc/hosts").writeText("127.0.0.1 localhost ubuntu zx-linux\n::1 localhost ip6-localhost\n")
        File(rootfsDir, "etc/hostname").writeText("ubuntu\n")

        // Critical PRoot fix: disable apt sandbox user switching inside fake-root PRoot
        File(rootfsDir, "etc/apt/apt.conf.d/99zx-proot").writeText(
            """
            APT::Sandbox::User "root";
            Acquire::Retries "3";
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

        // Write offline /usr/local/bin/neofetch (renders exact Ubuntu ASCII swirl + real stats!)
        val neofetchFile = File(rootfsDir, "usr/local/bin/neofetch")
        neofetchFile.writeText(NEOFETCH_SCRIPT)
        makeExecutable(neofetchFile)

        // Write /usr/local/bin/zx-info
        val zxInfo = File(rootfsDir, "usr/local/bin/zx-info")
        zxInfo.writeText(ZX_INFO_SCRIPT)
        makeExecutable(zxInfo)

        // Write /usr/local/bin/zx-desktop (helper to launch XFCE4 + TigerVNC + noVNC when installed)
        val zxDesktop = File(rootfsDir, "usr/local/bin/zx-desktop")
        zxDesktop.writeText(ZX_DESKTOP_SCRIPT)
        makeExecutable(zxDesktop)

        // Write /usr/local/bin/pkg (Termux-compatible wrapper mapping pkg -> apt-get)
        val pkgWrapper = File(rootfsDir, "usr/local/bin/pkg")
        pkgWrapper.writeText(
            """
            #!/bin/bash
            CMD="${'$'}{1:-help}"
            shift 2>/dev/null || true
            case "${'$'}CMD" in
              install|i) apt-get update && apt-get install -y "${'$'}@" ;;
              update|up) apt-get update "${'$'}@" ;;
              upgrade|ug) apt-get update && apt-get upgrade -y "${'$'}@" ;;
              uninstall|remove|rm) apt-get remove -y "${'$'}@" ;;
              search|s) apt-cache search "${'$'}@" ;;
              show) apt-cache show "${'$'}@" ;;
              list-installed) dpkg -l | grep '^ii' ;;
              clean) apt-get clean && rm -rf /tmp/* ;;
              *) echo "ZX Linux Termux-compat pkg: pkg install|update|upgrade|remove|search|list-installed|clean <pkg>" ;;
            esac
            """.trimIndent() + "\n"
        )
        makeExecutable(pkgWrapper)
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
                # ZX Linux v5.0 Default Shell Config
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
                
                Your offline-ready **Ubuntu 24.04 LTS ARM64** environment bundled directly inside Android!
                
                ## Quick Commands
                - `neofetch` — Show system stats & Ubuntu banner
                - `zx-info` — Inspect rootfs, memory & installed toolchains
                - `apt update && apt install python3` — Install packages (when online)
                - `zx-desktop start` — Start full X11 XFCE4 + noVNC desktop (after installing desktop packages)
                
                ## Folders
                - `/home/zx/Projects` — Your code projects
                - `/home/zx/Downloads` — Imported & downloaded files
                """.trimIndent() + "\n"
            )
        }

        val guideNote = File(homeDir, "Documents/OfflineGuide.txt")
        if (!guideNote.exists()) {
            guideNote.writeText(
                "ZX Linux runs Ubuntu 24.04 LTS ARM64 via PRoot completely offline.\n" +
                    "Use the Files screen to upload/edit files, Projects to build apps,\n" +
                    "and Toolchain Manager to install GCC, Python, Node.js, Java 21, and Git.\n"
            )
        }

        // Seed the 4 starter projects matching the mockup if Projects directory is empty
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
OS="Ubuntu 24.04 LTS"
[ -f /etc/os-release ] && OS=$(. /etc/os-release && echo "${'$'}PRETTY_NAME")
ARCH=$(uname -m 2>/dev/null || echo "aarch64")
KERNEL=$(uname -r 2>/dev/null || echo "6.x-android")
UP_RAW=$(cut -d. -f1 /proc/uptime 2>/dev/null || echo "60")
UP_H=$((UP_RAW / 3600))
UP_M=$(((UP_RAW % 3600) / 60))
if [ "${'$'}UP_H" -gt 0 ]; then UPTIME="${'$'}{UP_H}h ${'$'}{UP_M}m"; else UPTIME="${'$'}{UP_M}m"; fi
BASH_VER=$(echo "${'$'}BASH_VERSION" | cut -d'(' -f1)
MEM_TOTAL=$(awk '/MemTotal/ {printf "%.1fG", ${'$'}2/1048576}' /proc/meminfo 2>/dev/null || echo "N/A")
MEM_AVAIL=$(awk '/MemAvailable/ {printf "%.1fG", ${'$'}2/1048576}' /proc/meminfo 2>/dev/null || echo "0.0G")
MEM_USED=$(awk '/MemTotal/{t=${'$'}2} /MemAvailable/{a=${'$'}2} END{if(t>0) printf "%.1fG", (t-a)/1048576; else print "N/A"}' /proc/meminfo 2>/dev/null)
DE="ZX Built-in / XFCE"
command -v xfce4-session >/dev/null 2>&1 && DE="XFCE 4.18"

R="\033[1;31m"
O="\033[38;5;208m"
W="\033[1;37m"
G="\033[1;32m"
N="\033[0m"

printf "${'$'}R            .-/+oossssoo+/-.${'$'}N          ${'$'}WOS:${'$'}N %s\n" "${'$'}OS"
printf "${'$'}R        \`:+ssssssssssssssssss+:\`${'$'}N      ${'$'}WArch:${'$'}N %s\n" "${'$'}ARCH"
printf "${'$'}R      -+ssssssssssssssssssyyssss+-\`${'$'}N   ${'$'}WKernel:${'$'}N %s\n" "${'$'}KERNEL"
printf "${'$'}R    .ossssssssssssssssssd${'$'}WMMMNy${'$'}Rsssso.${'$'}N  ${'$'}WUptime:${'$'}N %s\n" "${'$'}UPTIME"
printf "${'$'}R   /sssssssssss${'$'}WhdmmNNmmyNMMMMh${'$'}Rssssss\\${'$'}N ${'$'}WShell:${'$'}N bash %s\n" "${'$'}BASH_VER"
printf "${'$'}R  +sssssssss${'$'}Whm${'$'}Ry${'$'}WMMNmdyyyyydmN${'$'}Rsssssss+${'$'}N ${'$'}WDE:${'$'}N %s\n" "${'$'}DE"
printf "${'$'}R /ssssssss${'$'}Whm${'$'}Ryd${'$'}WMMMMMMMmh${'$'}Rss${'$'}Wdm${'$'}Rsssssss\\${'$'}N ${'$'}WWM:${'$'}N Xfwm4 / ZX\n"
printf "${'$'}R.ossssssss${'$'}Wmy${'$'}Rsss${'$'}WMMM${'$'}Rssssssss${'$'}WhN${'$'}Rssssso.${'$'}N ${'$'}WMemory:${'$'}N %s / %s\n" "${'$'}MEM_USED" "${'$'}MEM_TOTAL"
printf "${'$'}R+ssssssss${'$'}WmN${'$'}Rssss${'$'}WMMM${'$'}Rssssssss${'$'}WNm${'$'}Rssssss+${'$'}N\n"
printf "${'$'}R.ossssssss${'$'}Wmy${'$'}Rsss${'$'}WMMM${'$'}Rssssssss${'$'}WhN${'$'}Rssssso.${'$'}N\n"
printf "${'$'}R \\ssssssss${'$'}Whm${'$'}Ryd${'$'}WMMMMMMMmh${'$'}Rss${'$'}Wdm${'$'}Rsssssss/${'$'}N\n"
printf "${'$'}R  +sssssssss${'$'}Whm${'$'}Ry${'$'}WMMNmdyyyyydmN${'$'}Rsssssss+${'$'}N\n"
printf "${'$'}R   \\sssssssssss${'$'}WhdmmNNmmyNMMMMh${'$'}Rssssss/${'$'}N\n"
printf "${'$'}R    .ossssssssssssssssssd${'$'}WMMMNy${'$'}Rsssso.${'$'}N\n"
printf "${'$'}R      -+sssssssssssssssssyyyssss+-\`${'$'}N\n"
printf "${'$'}R        \`:+ssssssssssssssssss+:\`${'$'}N\n"
printf "${'$'}R            .-/+oossssoo+/-.${'$'}N\n"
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
