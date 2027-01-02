package com.zxlinux.app.core

import java.io.File

class ProjectRepository(private val bootstrap: UbuntuBootstrap) {

    fun listProjects(): List<ProjectItem> {
        bootstrap.projectsDir.mkdirs()
        val dirs = bootstrap.projectsDir.listFiles()?.filter { it.isDirectory } ?: return emptyList()
        return dirs.sortedBy { it.name.lowercase() }.map { dir ->
            val meta = detectProjectMeta(dir)
            val bytes = folderSize(dir)
            ProjectItem(
                name = dir.name,
                path = dir.absolutePath,
                templateType = meta.typeLabel,
                sizeLabel = formatSize(bytes),
                sizeBytes = bytes,
                runCmd = meta.runCmd,
                mainFile = meta.mainFile,
                colorHex = meta.colorHex,
                iconKey = meta.iconKey
            )
        }
    }

    fun createProject(rawName: String, template: ProjectTemplate): ProjectItem {
        val safeName = rawName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").ifEmpty { template.folderHint }
        var targetDir = File(bootstrap.projectsDir, safeName)
        var counter = 2
        while (targetDir.exists()) {
            targetDir = File(bootstrap.projectsDir, "${safeName}_$counter")
            counter++
        }
        targetDir.mkdirs()
        populateTemplate(targetDir, template)
        val bytes = folderSize(targetDir)
        val meta = detectProjectMeta(targetDir)
        return ProjectItem(
            name = targetDir.name,
            path = targetDir.absolutePath,
            templateType = meta.typeLabel,
            sizeLabel = formatSize(bytes),
            sizeBytes = bytes,
            runCmd = meta.runCmd,
            mainFile = meta.mainFile,
            colorHex = meta.colorHex,
            iconKey = meta.iconKey
        )
    }

    fun deleteProject(project: ProjectItem): Boolean {
        val f = File(project.path)
        return if (f.exists() && f.canonicalPath.startsWith(bootstrap.projectsDir.canonicalPath)) {
            bootstrap.deleteRecursively(f)
            true
        } else {
            false
        }
    }

    private data class ProjectMeta(
        val typeLabel: String,
        val runCmd: String,
        val mainFile: String,
        val colorHex: Long,
        val iconKey: String
    )

    private fun detectProjectMeta(dir: File): ProjectMeta {
        val files = dir.listFiles()?.map { it.name.lowercase() }?.toSet() ?: emptySet()
        return when {
            files.any { it.endsWith(".cpp") || it.endsWith(".cc") } -> {
                val main = dir.listFiles()?.firstOrNull { it.name.endsWith(".cpp") }?.name ?: "main.cpp"
                ProjectMeta("C++ Project", "g++ -O2 $main -o app && ./app", main, 0xFF3B82F6, "cpp")
            }
            files.any { it.endsWith(".c") } -> {
                val main = dir.listFiles()?.firstOrNull { it.name.endsWith(".c") }?.name ?: "main.c"
                ProjectMeta("C Project", "gcc -O2 $main -o app && ./app", main, 0xFF3B82F6, "cpp")
            }
            dir.name.lowercase().contains("game") || files.contains("game.html") -> {
                val main = if (files.contains("game.html")) "game.html" else "index.html"
                ProjectMeta("Game Project", "python3 -m http.server 8081", main, 0xFF38BDF8, "game")
            }
            files.any { it.endsWith(".py") } -> {
                val main = if (files.contains("main.py")) "main.py" else dir.listFiles()?.firstOrNull { it.name.endsWith(".py") }?.name ?: "main.py"
                ProjectMeta("Python", "python3 $main", main, 0xFFFACC15, "python")
            }
            files.contains("index.js") || files.contains("package.json") -> {
                ProjectMeta("Node.js", "node index.js", "index.js", 0xFF22C55E, "node")
            }
            files.contains("index.html") -> {
                ProjectMeta("HTML", "python3 -m http.server 8080", "index.html", 0xFF0EA5E9, "web")
            }
            files.any { it.endsWith(".sh") } -> {
                val main = dir.listFiles()?.firstOrNull { it.name.endsWith(".sh") }?.name ?: "run.sh"
                ProjectMeta("Shell Script", "bash $main", main, 0xFFA855F7, "bash")
            }
            else -> {
                val main = dir.listFiles()?.firstOrNull { it.isFile }?.name ?: "README.md"
                ProjectMeta("Workspace", "ls -la", main, 0xFF8B5CF6, "web")
            }
        }
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        var sum = 0L
        dir.walkTopDown().maxDepth(5).forEach { f ->
            if (f.isFile) sum += f.length()
        }
        return sum
    }

    companion object {
        fun formatSize(bytes: Long): String {
            return when {
                bytes >= 1024L * 1024L * 1024L -> String.format("%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
                bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
                bytes >= 1024L -> String.format("%.1f KB", bytes / 1024.0)
                else -> "$bytes B"
            }
        }

        fun seedStarterProjects(projectsDir: File) {
            projectsDir.mkdirs()
            val cppDir = File(projectsDir, "MyCppProject")
            if (!cppDir.exists()) {
                cppDir.mkdirs()
                populateTemplate(cppDir, ProjectTemplate.CPP)
            }
            val pyDir = File(projectsDir, "PyScript")
            if (!pyDir.exists()) {
                pyDir.mkdirs()
                populateTemplate(pyDir, ProjectTemplate.PYTHON)
            }
            val gameDir = File(projectsDir, "ZXGame")
            if (!gameDir.exists()) {
                gameDir.mkdirs()
                populateTemplate(gameDir, ProjectTemplate.GAME)
            }
            val webDir = File(projectsDir, "WebApp")
            if (!webDir.exists()) {
                webDir.mkdirs()
                populateTemplate(webDir, ProjectTemplate.WEB)
            }
            val botDir = File(projectsDir, "TelegramBot")
            if (!botDir.exists()) {
                botDir.mkdirs()
                populateTemplate(botDir, ProjectTemplate.TELEGRAM_BOT)
            }
            val androidDir = File(projectsDir, "MyAndroidApp")
            if (!androidDir.exists()) {
                androidDir.mkdirs()
                populateTemplate(androidDir, ProjectTemplate.ANDROID_APP)
            }
        }

        fun populateTemplate(dir: File, template: ProjectTemplate) {
            when (template) {
                ProjectTemplate.ANDROID_APP -> {
                    File(dir, "app/src/main/java/com/example/zxapp").mkdirs()
                    File(dir, "app/src/main/res/values").mkdirs()
                    File(dir, "settings.gradle").writeText("rootProject.name = 'MyAndroidApp'\ninclude ':app'\n")
                    File(dir, "build.gradle").writeText(
                        """
                        plugins {
                            id 'com.android.application' version '8.5.2' apply false
                        }
                        """.trimIndent() + "\n"
                    )
                    File(dir, "app/build.gradle").writeText(
                        """
                        plugins { id 'com.android.application' }
                        android {
                            namespace 'com.example.zxapp'
                            compileSdk 34
                            defaultConfig {
                                applicationId 'com.example.zxapp'
                                minSdk 24
                                targetSdk 34
                                versionCode 1
                                versionName '1.0'
                            }
                        }
                        """.trimIndent() + "\n"
                    )
                    File(dir, "app/src/main/AndroidManifest.xml").writeText(
                        """
                        <?xml version="1.0" encoding="utf-8"?>
                        <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                            <application android:label="ZX App">
                                <activity android:name=".MainActivity" android:exported="true">
                                    <intent-filter>
                                        <action android:name="android.intent.action.MAIN" />
                                        <category android:name="android.intent.category.LAUNCHER" />
                                    </intent-filter>
                                </activity>
                            </application>
                        </manifest>
                        """.trimIndent() + "\n"
                    )
                    File(dir, "app/src/main/java/com/example/zxapp/MainActivity.java").writeText(
                        """
                        package com.example.zxapp;

                        import android.app.Activity;
                        import android.os.Bundle;
                        import android.widget.TextView;

                        public class MainActivity extends Activity {
                            @Override
                            protected void onCreate(Bundle savedInstanceState) {
                                super.onCreate(savedInstanceState);
                                TextView tv = new TextView(this);
                                tv.setText("Built inside ZX Linux!");
                                setContentView(tv);
                            }
                        }
                        """.trimIndent() + "\n"
                    )
                    File(dir, "build.sh").writeText(
                        """
                        #!/bin/bash
                        echo "=== ZX Linux Android Build Studio ==="
                        command -v java >/dev/null 2>&1 && java -version || echo "Install 'Java 21' & 'Android Build Kit' from Toolchain Manager!"
                        command -v gradle >/dev/null 2>&1 && gradle --version | head -n 3 || echo "Tip: run 'pkg install openjdk-21-jdk aapt apksigner gradle'"
                        if command -v gradle >/dev/null 2>&1 && [ -n "${'$'}ANDROID_HOME" ]; then
                            gradle assembleDebug
                        else
                            echo "Project ready! Open app/src/main/java/com/example/zxapp/MainActivity.java in VS Code Editor."
                        fi
                        """.trimIndent() + "\n"
                    )
                }
                ProjectTemplate.TELEGRAM_BOT -> {
                    File(dir, "bot.py").writeText(
                        """
                        #!/usr/bin/env python3
                        \"\"\"
                        ZX Linux Telegram Bot Polling Runner
                        Works out-of-the-box using Python standard library (zero pip required!).
                        You can also replace this with python-telegram-bot, aiogram, or pyTelegramBotAPI.
                        \"\"\"
                        import json
                        import os
                        import platform
                        import time
                        import urllib.request

                        def _load_env_file(path):
                            try:
                                if os.path.isfile(path):
                                    with open(path, "r", encoding="utf-8") as f:
                                        for raw in f:
                                            line = raw.strip()
                                            if not line or line.startswith("#") or "=" not in line:
                                                continue
                                            if line.startswith("export "):
                                                line = line[7:].strip()
                                            k, v = line.split("=", 1)
                                            k = k.strip()
                                            v = v.strip().strip('"').strip("'")
                                            if k and k not in os.environ and v:
                                                os.environ[k] = v
                            except Exception:
                                pass

                        _load_env_file(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".env"))
                        _load_env_file(os.path.expanduser("~/.zx_env"))
                        TOKEN = (os.environ.get("BOT_TOKEN") or os.environ.get("TELEGRAM_BOT_TOKEN") or "").strip()

                        def tg_api(method, payload=None):
                            url = f"https://api.telegram.org/bot{TOKEN}/{method}"
                            data = json.dumps(payload or {}).encode("utf-8")
                            req = urllib.request.Request(url, data=data, headers={"Content-Type": "application/json"})
                            with urllib.request.urlopen(req, timeout=35) as resp:
                                return json.loads(resp.read().decode("utf-8"))

                        def main():
                            if not TOKEN:
                                print("ERROR: BOT_TOKEN is empty!")
                                print("Fix: Save your token in ZX Linux -> Settings -> Telegram Bot Polling, OR run:")
                                print('  echo "BOT_TOKEN=YOUR_TOKEN" > .env && python3 bot.py')
                                time.sleep(2)
                                return
                            print("Starting Telegram polling on ZX Linux (" + platform.machine() + ")...")
                            me = tg_api("getMe")
                            print("Connected as @" + me.get("result", {}).get("username", "bot"))
                            offset = 0
                            while True:
                                try:
                                    updates = tg_api("getUpdates", {"offset": offset, "timeout": 25})
                                    for u in updates.get("result", []):
                                        offset = u["update_id"] + 1
                                        msg = u.get("message") or {}
                                        chat_id = (msg.get("chat") or {}).get("id")
                                        text = (msg.get("text") or "").strip()
                                        if not chat_id or not text:
                                            continue
                                        if text == "/start":
                                            reply = "ZX Linux Bot is LIVE on Ubuntu ARM64!"
                                        elif text == "/status":
                                            reply = f"Host: {platform.system()} {platform.machine()} | Python {platform.python_version()}"
                                        elif text == "/ping":
                                            reply = "Pong!"
                                        else:
                                            reply = f"Echo from ZX Linux: {text}"
                                        tg_api("sendMessage", {"chat_id": chat_id, "text": reply})
                                        print(f"[{chat_id}] {text} -> replied")
                                except Exception as exc:
                                    print("Polling error:", exc)
                                    time.sleep(3)

                        if __name__ == "__main__":
                            main()
                        """.trimIndent() + "\n"
                    )
                }
                ProjectTemplate.CPP -> {
                    File(dir, "main.cpp").writeText(
                        """
                        #include <iostream>
                        #include <vector>

                        int main() {
                            std::cout << "Hello from ZX Linux (Ubuntu 24.04 ARM64)!" << std::endl;
                            std::vector<int> nums = {10, 20, 30, 40, 50};
                            int sum = 0;
                            for (int n : nums) sum += n;
                            std::cout << "Sum of sample vector = " << sum << std::endl;
                            return 0;
                        }
                        """.trimIndent() + "\n"
                    )
                    File(dir, "Makefile").writeText(
                        """
                        all:
                        	g++ -O2 main.cpp -o app
                        run: all
                        	./app
                        clean:
                        	rm -f app
                        """.trimIndent() + "\n"
                    )
                }
                ProjectTemplate.PYTHON -> {
                    File(dir, "main.py").writeText(
                        """
                        import platform
                        import datetime

                        def main():
                            print("=== ZX Linux Python Runner ===")
                            print(f"Python: {platform.python_version()}")
                            print(f"Arch:   {platform.machine()}")
                            print(f"Time:   {datetime.datetime.now().strftime('%Y-%m-%d %H:%M:%S')}")
                            squares = [x * x for x in range(1, 8)]
                            print("Squares:", squares)

                        if __name__ == "__main__":
                            main()
                        """.trimIndent() + "\n"
                    )
                }
                ProjectTemplate.GAME -> {
                    File(dir, "game.html").writeText(
                        """
                        <!DOCTYPE html>
                        <html lang="en">
                        <head>
                          <meta charset="UTF-8" />
                          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                          <title>ZXGame — Star Dodge</title>
                          <style>
                            body { margin:0; background:#090914; color:#fff; font-family:sans-serif; display:flex; flex-direction:column; align-items:center; justify-content:center; height:100vh; }
                            canvas { border:2px solid #7c3aed; border-radius:12px; background:#0f1024; }
                            h3 { margin:0 0 8px; color:#c084fc; }
                          </style>
                        </head>
                        <body>
                          <h3>ZXGame — Star Dodge (Score: <span id="score">0</span>)</h3>
                          <canvas id="c" width="320" height="420"></canvas>
                          <script>
                            const c = document.getElementById('c'), ctx = c.getContext('2d');
                            let px = 160, score = 0, stars = [];
                            c.addEventListener('pointermove', e => { const r = c.getBoundingClientRect(); px = e.clientX - r.left; });
                            function loop() {
                              ctx.clearRect(0, 0, c.width, c.height);
                              if (Math.random() < 0.08) stars.push({x: Math.random()*300+10, y: 0, s: 2+Math.random()*3});
                              ctx.fillStyle = '#38bdf8';
                              ctx.fillRect(px-18, 390, 36, 10);
                              ctx.fillStyle = '#facc15';
                              stars = stars.filter(st => { st.y += st.s; ctx.beginPath(); ctx.arc(st.x, st.y, 4, 0, 6.28); ctx.fill(); if (st.y > 420) { score++; document.getElementById('score').textContent = score; return false; } return true; });
                              requestAnimationFrame(loop);
                            }
                            loop();
                          </script>
                        </body>
                        </html>
                        """.trimIndent() + "\n"
                    )
                    File(dir, "run.sh").writeText(
                        """
                        #!/bin/bash
                        echo "ZXGame ready at game.html — open in Files preview or run python3 -m http.server 8081"
                        ls -lh
                        """.trimIndent() + "\n"
                    )
                }
                ProjectTemplate.WEB -> {
                    File(dir, "index.html").writeText(
                        """
                        <!DOCTYPE html>
                        <html lang="en">
                        <head>
                          <meta charset="UTF-8" />
                          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                          <title>ZX Linux WebApp</title>
                          <style>
                            body { margin:0; font-family:system-ui,sans-serif; background:radial-gradient(circle at top,#1e1b4b,#090914); color:#f8fafc; min-height:100vh; display:flex; align-items:center; justify-content:center; }
                            .card { background:#12122a; border:1px solid #4c1d95; padding:28px; border-radius:20px; text-align:center; max-width:340px; box-shadow:0 0 40px rgba(124,58,237,.25); }
                            h1 { color:#c084fc; margin-top:0; }
                            button { background:#7c3aed; color:#fff; border:none; padding:12px 24px; border-radius:12px; font-weight:600; cursor:pointer; }
                          </style>
                        </head>
                        <body>
                          <div class="card">
                            <h1>ZX Linux WebApp</h1>
                            <p>Served straight from Ubuntu 24.04 LTS ARM64.</p>
                            <button onclick="this.textContent='Clicked! ('+new Date().toLocaleTimeString()+')'">Test Action</button>
                          </div>
                        </body>
                        </html>
                        """.trimIndent() + "\n"
                    )
                }
                ProjectTemplate.NODE -> {
                    File(dir, "index.js").writeText(
                        """
                        const os = require('os');
                        console.log('ZX Linux Node.js Runner');
                        console.log('Node:', process.version);
                        console.log('Arch:', os.arch(), '| Platform:', os.platform());
                        """.trimIndent() + "\n"
                    )
                    File(dir, "package.json").writeText(
                        """
                        {
                          "name": "zx-node-app",
                          "version": "1.0.0",
                          "main": "index.js",
                          "scripts": { "start": "node index.js" }
                        }
                        """.trimIndent() + "\n"
                    )
                }
                ProjectTemplate.BASH -> {
                    File(dir, "run.sh").writeText(
                        """
                        #!/bin/bash
                        echo "=== ZX Linux Shell Script ==="
                        date
                        uname -a
                        echo "Current directory: $(pwd)"
                        ls -la
                        """.trimIndent() + "\n"
                    )
                }
            }
        }
    }
}
