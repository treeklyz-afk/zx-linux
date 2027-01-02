package com.zxlinux.sdk

import android.content.Context
import android.os.Build
import java.io.File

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
 * Pure Termux ARM64 PRoot runtime helper.
 * Supports custom prefix/home/cache paths (e.g. ZX Linux host app paths) OR standalone SDK paths.
 */
class ZxProotRuntime(
    private val context: Context,
    var prefixDir: File = File(context.filesDir, "termux/usr"),
    var homeDir: File = File(context.filesDir, "termux/home"),
    var cacheDir: File = File(context.filesDir, "termux/cache"),
    var tmpDir: File = File(context.cacheDir, "proot_tmp")
) {
    companion object {
        const val TERMUX_PREFIX = "/data/data/com.termux/files/usr"
        const val TERMUX_HOME = "/data/data/com.termux/files/home"
        const val TERMUX_CACHE = "/data/data/com.termux/cache"
    }

    val nativeLibDir: File get() = File(context.applicationInfo.nativeLibraryDir)

    val prootFile: File?
        get() = listOf("libproot.so", "proot").map { File(nativeLibDir, it) }.firstOrNull { it.exists() }

    val prootLoaderFile: File?
        get() = listOf("libproot-loader.so", "libproot_loader.so", "loader")
            .map { File(nativeLibDir, it) }.firstOrNull { it.exists() }

    fun isProotReady(): Boolean {
        val p = prootFile ?: return false
        return p.exists() && p.canExecute() && File(prefixDir, "bin/bash").exists()
    }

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

        // Clear stale 0-byte apt/dpkg locks
        listOf(
            File(prefixDir, "var/lib/dpkg/lock"),
            File(prefixDir, "var/lib/dpkg/lock-frontend"),
            File(prefixDir, "var/lib/apt/lists/lock"),
            File(cacheDir, "apt/archives/lock")
        ).forEach { lock ->
            if (lock.exists() && lock.length() == 0L) runCatching { lock.delete() }
        }
    }

    fun spawnInteractiveProcess(workingDir: String = TERMUX_HOME): Process {
        ensureDirectories()
        val proot = prootFile
        val hasTermux = proot != null && proot.canExecute() && File(prefixDir, "bin/bash").exists()

        val pb = if (hasTermux) {
            val cmd = mutableListOf(
                proot!!.absolutePath,
                "--link2symlink",
                "-b", "${prefixDir.absolutePath}:$TERMUX_PREFIX",
                "-b", "${homeDir.absolutePath}:$TERMUX_HOME",
                "-b", "${homeDir.absolutePath}:/home/zx",
                "-b", "${cacheDir.absolutePath}:$TERMUX_CACHE",
                "-w", workingDir
            )
            val sdcard = File("/sdcard")
            if (sdcard.exists() && sdcard.isDirectory) {
                cmd.addAll(listOf("-b", "/sdcard:/sdcard"))
            }
            val extraEnv = mutableListOf(
                "$TERMUX_PREFIX/bin/env", "-i",
                "PREFIX=$TERMUX_PREFIX",
                "HOME=$TERMUX_HOME",
                "SHELL=$TERMUX_PREFIX/bin/bash",
                "TERM=xterm-256color",
                "LANG=en_US.UTF-8",
                "TMPDIR=$TERMUX_PREFIX/tmp",
                "LD_LIBRARY_PATH=$TERMUX_PREFIX/lib",
                "PATH=$TERMUX_PREFIX/bin:/system/bin",
                "SSL_CERT_FILE=$TERMUX_PREFIX/etc/tls/cert.pem",
                "CURL_CA_BUNDLE=$TERMUX_PREFIX/etc/tls/cert.pem",
                "DEBIAN_FRONTEND=noninteractive"
            )
            // Automatically inject saved secrets from ~/.zx_env (e.g. BOT_TOKEN, GH_TOKEN)
            val envFile = File(homeDir, ".zx_env")
            if (envFile.exists()) {
                runCatching {
                    envFile.forEachLine { line ->
                        val cleaned = line.trim().removePrefix("export ").trim()
                        val eq = cleaned.indexOf('=')
                        if (eq > 0 && !cleaned.startsWith("#")) {
                            val k = cleaned.substring(0, eq).trim()
                            val v = cleaned.substring(eq + 1).trim().trim('"', '\'')
                            if (k.isNotEmpty() && v.isNotEmpty()) extraEnv.add("$k=$v")
                        }
                    }
                }
            }
            extraEnv.addAll(listOf("$TERMUX_PREFIX/bin/bash", "--norc", "-s"))
            cmd.addAll(extraEnv)
            ProcessBuilder(cmd).apply {
                directory(homeDir)
                environment().apply {
                    put("LD_LIBRARY_PATH", nativeLibDir.absolutePath)
                    prootLoaderFile?.let { put("PROOT_LOADER", it.absolutePath) }
                    val loader32 = File(nativeLibDir, "libproot-loader32.so")
                    if (loader32.exists()) put("PROOT_LOADER_32", loader32.absolutePath)
                    put("PROOT_TMP_DIR", tmpDir.absolutePath)
                    put("PROOT_NO_SECCOMP", "1")
                }
            }
        } else {
            // Works immediately even in host apps without Termux bootstrap yet!
            ProcessBuilder("/system/bin/sh", "-s").apply {
                directory(context.filesDir)
            }
        }
        pb.redirectErrorStream(true)
        return pb.start()
    }

    fun execBlocking(command: String): ZxCommandResult {
        val start = System.currentTimeMillis()
        return try {
            val proc = spawnInteractiveProcess()
            proc.outputStream.bufferedWriter().use { w ->
                w.write(command)
                w.write("\nexit $?\n")
                w.flush()
            }
            val out = proc.inputStream.bufferedReader().use { it.readText() }
            val code = proc.waitFor()
            ZxCommandResult(code, out, "", System.currentTimeMillis() - start)
        } catch (t: Throwable) {
            ZxCommandResult(-1, "", t.message ?: t::class.java.simpleName, System.currentTimeMillis() - start)
        }
    }

    fun abiSummary(): String = Build.SUPPORTED_ABIS.joinToString(", ")
}
