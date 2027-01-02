package com.zxlinux.sdk

import android.content.Context
import android.os.Build
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

/**
 * Core Termux ARM64 PRoot runtime helper.
 * Properly binds `/data/data/com.termux/files/usr` AND `/data/data/com.termux/cache`
 * (preventing the `apt/archives/partial is missing` error) without UID 0 spoofing.
 */
class ZxProotRuntime(private val context: Context) {

    val rootDir: File get() = File(context.filesDir, "termux_env")
    val prefixDir: File get() = File(rootDir, "usr")
    val homeDir: File get() = File(rootDir, "home")
    val cacheDir: File get() = File(rootDir, "cache")
    val tmpDir: File get() = File(rootDir, "tmp")

    val prootFile: File?
        get() {
            val libDir = File(context.applicationInfo.nativeLibraryDir)
            return listOf("libproot.so", "proot").map { File(libDir, it) }.firstOrNull { it.exists() }
        }

    val prootLoaderFile: File?
        get() {
            val libDir = File(context.applicationInfo.nativeLibraryDir)
            return listOf("libproot_loader.so", "loader").map { File(libDir, it) }.firstOrNull { it.exists() }
        }

    fun isCoreInstalled(): Boolean {
        val bash = File(prefixDir, "bin/bash")
        val sh = File(prefixDir, "bin/sh")
        return (bash.exists() && bash.canExecute()) || (sh.exists() && sh.canExecute())
    }

    /**
     * Ensures required Termux directories (including apt cache/archives/partial) exist
     * and cleans stale 0-byte dpkg/apt locks before running commands.
     */
    fun ensureDirectories() {
        listOf(
            prefixDir,
            homeDir,
            tmpDir,
            File(cacheDir, "apt/archives/partial"),
            File(prefixDir, "var/lib/apt/lists/partial"),
            File(prefixDir, "var/lib/dpkg/updates"),
            File(prefixDir, "var/lib/dpkg/info"),
            File(prefixDir, "tmp")
        ).forEach { it.mkdirs() }

        listOf(
            File(prefixDir, "var/lib/dpkg/lock"),
            File(prefixDir, "var/lib/dpkg/lock-frontend"),
            File(prefixDir, "var/lib/apt/lists/lock"),
            File(cacheDir, "apt/archives/lock")
        ).forEach { lock ->
            if (lock.exists() && lock.length() == 0L) {
                runCatching { lock.delete() }
            }
        }
    }

    /**
     * Real 1-byte write test to avoid Android 11+/FuntouchOS `File.canWrite()` false positives
     * that cause EPERM on `/sdcard/ZXLinux/packs/`.
     */
    fun canReallyWrite(dir: File): Boolean {
        return try {
            if (!dir.exists()) dir.mkdirs()
            if (!dir.isDirectory) return false
            val probe = File(dir, ".zx_probe_${System.nanoTime()}")
            probe.writeText("1")
            val ok = probe.exists() && probe.length() > 0L
            probe.delete()
            ok
        } catch (_: Throwable) {
            false
        }
    }

    fun resolveWritablePacksDir(): File {
        val sdPacks = File(Environment.getExternalStorageDirectory(), "ZXLinux/packs")
        if (canReallyWrite(sdPacks)) return sdPacks
        val extPacks = context.getExternalFilesDir("packs")
        if (extPacks != null && canReallyWrite(extPacks)) return extPacks
        val intPacks = File(context.filesDir, "packs_cache")
        intPacks.mkdirs()
        return intPacks
    }

    fun getEnvironmentInfo(): ZxEnvironmentInfo {
        val proot = prootFile
        return ZxEnvironmentInfo(
            sdkVersion = ZxSdk.VERSION,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            androidVersion = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
            hostAbi = Build.SUPPORTED_ABIS.joinToString(", "),
            prootPath = proot?.absolutePath.orEmpty(),
            prootAvailable = proot != null && proot.canExecute(),
            prefixDir = prefixDir.absolutePath,
            homeDir = homeDir.absolutePath,
            cacheDir = cacheDir.absolutePath,
            writablePacksDir = resolveWritablePacksDir().absolutePath,
            coreInstalled = isCoreInstalled()
        )
    }

    fun buildProotCommand(shellCmd: String): List<String> {
        ensureDirectories()
        val proot = prootFile ?: error("PRoot binary (libproot.so) not found in nativeLibraryDir")
        val cmd = mutableListOf(
            proot.absolutePath,
            "--link2symlink",
            "-r", "/",
            "-b", "/dev",
            "-b", "/proc",
            "-b", "/sys",
            "-b", "${prefixDir.absolutePath}:/data/data/com.termux/files/usr",
            "-b", "${homeDir.absolutePath}:/data/data/com.termux/files/home",
            "-b", "${cacheDir.absolutePath}:/data/data/com.termux/cache",
            "-b", "${tmpDir.absolutePath}:/tmp",
            "-w", "/data/data/com.termux/files/home",
            "/data/data/com.termux/files/usr/bin/env",
            "-i",
            "HOME=/data/data/com.termux/files/home",
            "PREFIX=/data/data/com.termux/files/usr",
            "TMPDIR=/data/data/com.termux/files/usr/tmp",
            "TERM=xterm-256color",
            "LANG=en_US.UTF-8",
            "PATH=/data/data/com.termux/files/usr/bin:/system/bin",
            "LD_LIBRARY_PATH=/data/data/com.termux/files/usr/lib",
            "/data/data/com.termux/files/usr/bin/bash",
            "-lc", shellCmd
        )
        return cmd
    }

    suspend fun exec(command: String): ZxCommandResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            val pb = if (prootFile != null && isCoreInstalled()) {
                ProcessBuilder(buildProotCommand(command))
            } else {
                // Fallback to system sh for lightweight checks when Termux core isn't extracted yet
                ProcessBuilder("/system/bin/sh", "-c", command)
            }
            val env = pb.environment()
            prootLoaderFile?.let { env["PROOT_LOADER"] = it.absolutePath }
            env["PROOT_TMP_DIR"] = tmpDir.absolutePath
            pb.redirectErrorStream(false)

            val proc = pb.start()
            val outBuf = StringBuilder()
            val errBuf = StringBuilder()

            val tOut = Thread {
                BufferedReader(InputStreamReader(proc.inputStream)).use { r ->
                    r.forEachLine { outBuf.append(it).append('\n') }
                }
            }
            val tErr = Thread {
                BufferedReader(InputStreamReader(proc.errorStream)).use { r ->
                    r.forEachLine { errBuf.append(it).append('\n') }
                }
            }
            tOut.start(); tErr.start()
            val code = proc.waitFor()
            tOut.join(); tErr.join()

            ZxCommandResult(code, outBuf.toString(), errBuf.toString(), System.currentTimeMillis() - start)
        } catch (t: Throwable) {
            ZxCommandResult(-1, "", t.message ?: t::class.java.simpleName, System.currentTimeMillis() - start)
        }
    }
}
