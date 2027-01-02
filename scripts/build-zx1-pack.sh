#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# ZX Linux v6.1.0 — Build `zx1.tar` Hot-Update Mega Pack (ARM64, XZ-compressed)
# Download target: ~110–200 MB | Unpacked size: ~650 MB – 1 GB of REAL tools!
#
# Bundles:
#   1. Real VS Code (`code-server` ARM64 official release) -> /usr/local/lib/code-server
#   2. Official Cloudflare Local Tunnel (`cloudflared-linux-arm64`)
#   3. Official GitHub CLI (`gh` ARM64 release)
#   4. Full Termux-equivalent Ubuntu 24.04 ARM64 .deb suite:
#      python3, git, curl, wget, jq, zip, unzip, nano, vim-tiny, htop, tmux,
#      tree, file, less, rsync, xz-utils, openssh-client, ca-certificates, make
#   5. Automation scripts: zx-vscode (Dark Mobile), zx-gh-push, zx-gh-sync, zx-apk-build
#   6. Hot-update `manifest.json` with dynamic module cards for Pack Hub!
# ==============================================================================

OUT_PATH="${1:-dist/zx1.tar}"
WORK_DIR="$(mktemp -d -t zx1-mega-XXXXXX)"
STAGE="$WORK_DIR/stage"
DEBS="$STAGE/debs"
mkdir -p "$STAGE/usr/local/bin" "$STAGE/usr/local/lib" "$DEBS" "$(dirname "$OUT_PATH")"

cleanup() {
    rm -rf "$WORK_DIR"
}
trap cleanup EXIT

AUTH_HEADER=()
if [[ -n "${GH_TOKEN:-}" ]]; then
    AUTH_HEADER=(-H "Authorization: Bearer ${GH_TOKEN}" -H "Accept: application/vnd.github+json")
fi

echo "==> 1/5 Downloading official code-server (Real VS Code ARM64)..."
CS_URL="$(curl -fsSL "${AUTH_HEADER[@]}" https://api.github.com/repos/coder/code-server/releases/latest 2>/dev/null \
    | jq -r '.assets[] | select(.name | test("linux-arm64\\.tar\\.gz$")) | .browser_download_url' | head -n 1 || true)"
if [[ -z "$CS_URL" || "$CS_URL" == "null" ]]; then
    CS_URL="https://github.com/coder/code-server/releases/download/v4.151.0/code-server-4.151.0-linux-arm64.tar.gz"
fi
echo "    $CS_URL"
curl -fsSL --retry 3 "$CS_URL" -o "$WORK_DIR/code-server.tar.gz"
tar -xzf "$WORK_DIR/code-server.tar.gz" -C "$WORK_DIR"
CS_DIR="$(find "$WORK_DIR" -maxdepth 1 -type d -name 'code-server-*-linux-arm64' | head -n 1)"
mv "$CS_DIR" "$STAGE/usr/local/lib/code-server"
# Trim non-essential sourcemaps so download stays compact while keeping 100% functionality
find "$STAGE/usr/local/lib/code-server" -type f -name '*.map' -delete 2>/dev/null || true
chmod 0755 "$STAGE/usr/local/lib/code-server/bin/code-server"
rm -f "$WORK_DIR/code-server.tar.gz"

echo "==> 2/5 Downloading official cloudflared-linux-arm64..."
curl -fsSL --retry 3 "https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-arm64" \
    -o "$STAGE/usr/local/bin/cloudflared"
chmod 0755 "$STAGE/usr/local/bin/cloudflared"

echo "==> 3/6 Downloading official GitHub CLI (gh ARM64)..."
GH_URL="$(curl -fsSL "${AUTH_HEADER[@]}" https://api.github.com/repos/cli/cli/releases/latest 2>/dev/null \
    | jq -r '.assets[] | select(.name | test("linux_arm64\\.tar\\.gz$")) | .browser_download_url' | head -n 1 || true)"
if [[ -z "$GH_URL" || "$GH_URL" == "null" ]]; then
    GH_URL="https://github.com/cli/cli/releases/download/v2.108.0/gh_2.108.0_linux_arm64.tar.gz"
fi
echo "    $GH_URL"
curl -fsSL --retry 3 "$GH_URL" -o "$WORK_DIR/gh.tar.gz"
tar -xzf "$WORK_DIR/gh.tar.gz" -C "$WORK_DIR"
GH_BIN="$(find "$WORK_DIR" -type f -path '*/bin/gh' | head -n 1)"
if [[ -n "$GH_BIN" ]]; then
    cp -f "$GH_BIN" "$STAGE/usr/local/bin/gh"
    chmod 0755 "$STAGE/usr/local/bin/gh"
fi
rm -f "$WORK_DIR/gh.tar.gz"

echo "==> 4/6 Downloading official yt-dlp + static ARM64 ffmpeg/ffprobe..."
curl -fsSL --retry 4 "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp" \
    -o "$STAGE/usr/local/bin/yt-dlp"
chmod 0755 "$STAGE/usr/local/bin/yt-dlp"

FF_URL="https://johnvansickle.com/ffmpeg/releases/ffmpeg-release-arm64-static.tar.xz"
FF_OK=0
if curl -fsSL --retry 3 --max-time 90 "$FF_URL" -o "$WORK_DIR/ffmpeg.tar.xz" 2>/dev/null; then
    if tar -tJf "$WORK_DIR/ffmpeg.tar.xz" >/dev/null 2>&1; then
        tar -xJf "$WORK_DIR/ffmpeg.tar.xz" -C "$WORK_DIR"
        FF_BIN="$(find "$WORK_DIR" -type f -name 'ffmpeg' | head -n 1)"
        FP_BIN="$(find "$WORK_DIR" -type f -name 'ffprobe' | head -n 1)"
        if [[ -n "$FF_BIN" ]]; then cp -f "$FF_BIN" "$STAGE/usr/local/bin/ffmpeg" && chmod 0755 "$STAGE/usr/local/bin/ffmpeg" && FF_OK=1; fi
        if [[ -n "$FP_BIN" ]]; then cp -f "$FP_BIN" "$STAGE/usr/local/bin/ffprobe" && chmod 0755 "$STAGE/usr/local/bin/ffprobe"; fi
    else
        echo "    WARN: johnvansickle returned non-xz content (likely rate-limit/HTML), falling back to BtbN GitHub..."
    fi
    rm -f "$WORK_DIR/ffmpeg.tar.xz"
else
    echo "    WARN: johnvansickle unreachable, trying BtbN GitHub ffmpeg-arm64..."
fi
if [[ "$FF_OK" -eq 0 ]]; then
    FF_GH="$(curl -fsSL "${AUTH_HEADER[@]}" https://api.github.com/repos/BtbN/FFmpeg-Builds/releases/latest 2>/dev/null \
        | jq -r '.assets[] | select(.name | test("linuxarm64-gpl\\.tar\\.xz$")) | .browser_download_url' | head -n 1 || true)"
    if [[ -n "$FF_GH" && "$FF_GH" != "null" ]]; then
        echo "    $FF_GH"
        curl -fsSL --retry 3 "$FF_GH" -o "$WORK_DIR/ffmpeg.tar.xz"
        tar -xJf "$WORK_DIR/ffmpeg.tar.xz" -C "$WORK_DIR"
        FF_BIN="$(find "$WORK_DIR" -type f -path '*/bin/ffmpeg' | head -n 1)"
        FP_BIN="$(find "$WORK_DIR" -type f -path '*/bin/ffprobe' | head -n 1)"
        if [[ -n "$FF_BIN" ]]; then cp -f "$FF_BIN" "$STAGE/usr/local/bin/ffmpeg" && chmod 0755 "$STAGE/usr/local/bin/ffmpeg"; fi
        if [[ -n "$FP_BIN" ]]; then cp -f "$FP_BIN" "$STAGE/usr/local/bin/ffprobe" && chmod 0755 "$STAGE/usr/local/bin/ffprobe"; fi
        rm -f "$WORK_DIR/ffmpeg.tar.xz"
    fi
fi
ls -lh "$STAGE/usr/local/bin/yt-dlp" "$STAGE/usr/local/bin/ffmpeg" 2>/dev/null || true

echo "==> 5/6 Downloading Ubuntu 24.04 ARM64 Termux-equivalent .deb packages..."
PORTS_BASE="http://ports.ubuntu.com/ubuntu-ports"
curl -fsSL -A "Debian APT-HTTP/1.3 (2.8.0)" "$PORTS_BASE/dists/noble/main/binary-arm64/Packages.gz" -o "$WORK_DIR/Packages-main.gz"
curl -fsSL -A "Debian APT-HTTP/1.3 (2.8.0)" "$PORTS_BASE/dists/noble-updates/main/binary-arm64/Packages.gz" -o "$WORK_DIR/Packages-upd.gz"
curl -fsSL -A "Debian APT-HTTP/1.3 (2.8.0)" "$PORTS_BASE/dists/noble/universe/binary-arm64/Packages.gz" -o "$WORK_DIR/Packages-uni.gz"

python3 - "$PORTS_BASE" "$DEBS" "$WORK_DIR/Packages-main.gz" "$WORK_DIR/Packages-upd.gz" "$WORK_DIR/Packages-uni.gz" <<'PY'
import gzip, os, re, subprocess, sys

base, debs_dir = sys.argv[1], sys.argv[2]
indices = sys.argv[3:]

packages = {}
for idx_path in indices:
    with gzip.open(idx_path, "rt", encoding="utf-8", errors="ignore") as f:
        block = {}
        for line in f:
            line = line.rstrip("\n")
            if not line:
                name = block.get("Package")
                if name:
                    packages[name] = block
                block = {}
            elif ":" in line and not line[0].isspace():
                k, v = line.split(":", 1)
                block[k.strip()] = v.strip()

skip = {
    "libc6", "libgcc-s1", "libstdc++6", "zlib1g", "debconf", "dpkg", "tar",
    "coreutils", "base-files", "bash", "dash", "sed", "grep", "perl-base",
    "adduser", "sensible-utils", "ca-certificates-java", "systemd", "dbus",
    "perl", "perl-modules-5.38"
}
roots = [
    "python3", "python3-minimal", "libpython3-stdlib", "python3-pip", "python3-pil", "python3-requests", "python3-urllib3", "python3-certifi",
    "git", "git-man", "liberror-perl",
    "curl", "wget", "aria2", "jq", "zip", "unzip", "nano", "vim-tiny",
    "htop", "tmux", "tree", "file", "less", "rsync", "xz-utils", "make",
    "openssh-client", "ca-certificates", "libcurl3t64-gnutls",
    "libcurl4t64", "libexpat1", "libssl3t64",
    "iw", "iproute2", "macchanger", "crunch", "wireless-tools"
]

selected = {}
queue = list(roots)
visited = set()
MAX_PKGS = 135

def parse_deps(raw):
    out = []
    if not raw:
        return out
    for group in raw.split(","):
        first = group.split("|")[0].strip()
        name = re.split(r"[\s(:<>=]", first)[0].strip()
        if name:
            out.append(name)
    return out

while queue and len(selected) < MAX_PKGS:
    pkg = queue.pop(0)
    if pkg in visited or pkg in skip:
        continue
    visited.add(pkg)
    info = packages.get(pkg)
    if not info:
        continue
    fname = info.get("Filename")
    if fname:
        selected[pkg] = fname
    for dep in parse_deps(info.get("Pre-Depends", "")) + parse_deps(info.get("Depends", "")):
        if dep not in visited and dep not in skip and dep in packages:
            queue.append(dep)

ok_count = 0
for name, rel in sorted(selected.items()):
    url = f"{base}/{rel}"
    dst = os.path.join(debs_dir, os.path.basename(rel))
    res = subprocess.run(["curl", "-fsSL", "--retry", "2", "-A", "Debian APT-HTTP/1.3 (2.8.0)", url, "-o", dst])
    if res.returncode == 0 and os.path.exists(dst) and os.path.getsize(dst) > 0:
        ok_count += 1
    else:
        print(f"  WARN: skipped {name}")
print(f"Downloaded {ok_count}/{len(selected)} ARM64 .deb packages.")
if ok_count < 20:
    raise SystemExit(f"Too few .deb packages downloaded ({ok_count})!")
PY

echo "==> 6/6 Writing ZX Studio, automation scripts, Dark Mobile VS Code config & manifest.json..."

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
mkdir -p "$STAGE/usr/local/share/zx-studio" "$STAGE/usr/share/doc/airgorah"
cp -f "$REPO_ROOT/scripts/studio/"* "$STAGE/usr/local/bin/"
chmod 0755 "$STAGE/usr/local/bin/zx-studio" "$STAGE/usr/local/bin/zx-hyperframes" "$STAGE/usr/local/bin/zx-whisper" "$STAGE/usr/local/bin/zx-blender" "$STAGE/usr/local/bin/zx-workflow"
cp -f "$REPO_ROOT/app/src/main/assets/studio/index.html" "$STAGE/usr/local/share/zx-studio/index.html"

cp -f "$REPO_ROOT/scripts/airgorah/zx-airgorah" "$STAGE/usr/local/bin/zx-airgorah"
chmod 0755 "$STAGE/usr/local/bin/zx-airgorah"

echo "==> Bundling official Airgorah v0.9.0 ARM64 agent (MIT, stripped, no GTK4 bloat)..."
AG_URL="https://github.com/martin-olivier/airgorah/releases/download/v0.9.0/airgorah_0.9.0_aarch64.deb"
curl -fsSL --retry 3 "$AG_URL" -o "$WORK_DIR/airgorah.deb"
mkdir -p "$WORK_DIR/airgorah_x"
dpkg-deb -x "$WORK_DIR/airgorah.deb" "$WORK_DIR/airgorah_x"
AG_BIN="$(find "$WORK_DIR/airgorah_x" -type f -name 'airgorah-agent' | head -n 1)"
if [[ -z "$AG_BIN" ]]; then
    echo "ERROR: airgorah-agent not found inside airgorah_0.9.0_aarch64.deb"
    exit 1
fi
cp -f "$AG_BIN" "$STAGE/usr/local/bin/airgorah-agent"
if command -v aarch64-linux-gnu-strip >/dev/null 2>&1; then
    aarch64-linux-gnu-strip --strip-unneeded "$STAGE/usr/local/bin/airgorah-agent" || true
fi
chmod 0755 "$STAGE/usr/local/bin/airgorah-agent"
cp -f "$WORK_DIR/airgorah_x/LICENSE" "$STAGE/usr/share/doc/airgorah/LICENSE" 2>/dev/null || true
cp -f "$WORK_DIR/airgorah_x/README.md" "$STAGE/usr/share/doc/airgorah/README.md" 2>/dev/null || true
ls -lh "$STAGE/usr/local/bin/airgorah-agent" "$STAGE/usr/local/bin/zx-airgorah"
rm -rf "$WORK_DIR/airgorah.deb" "$WORK_DIR/airgorah_x"

cat > "$STAGE/usr/local/bin/code-server" <<'EOF'
#!/bin/bash
exec /usr/local/lib/code-server/bin/code-server "$@"
EOF
chmod 0755 "$STAGE/usr/local/bin/code-server"

cat > "$STAGE/usr/local/bin/zx-vscode" <<'EOF'
#!/bin/bash
PORT="${1:-8443}"
DIR="${2:-/home/zx}"
pkill -f "code-server.*$PORT" >/dev/null 2>&1 || true
mkdir -p "$DIR" /home/zx/.local/share/code-server/User
exec /usr/local/lib/code-server/bin/code-server \
    --bind-addr "127.0.0.1:${PORT}" \
    --auth none \
    --disable-workspace-trust \
    --disable-telemetry \
    --disable-update-check \
    "$DIR"
EOF
chmod 0755 "$STAGE/usr/local/bin/zx-vscode"

cat > "$STAGE/usr/local/bin/zx-gh-push" <<'EOF'
#!/bin/bash
set -e
MSG="${1:-Update from ZX Linux}"
git add -A
if git diff --cached --quiet; then
    echo "Nothing new to commit."
else
    git commit -m "$MSG"
fi
BRANCH="$(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo main)"
git push -u origin "$BRANCH"
echo "[OK] Pushed to origin/$BRANCH!"
EOF
chmod 0755 "$STAGE/usr/local/bin/zx-gh-push"

cat > "$STAGE/usr/local/bin/zx-gh-sync" <<'EOF'
#!/bin/bash
cd /home/zx/Projects || exit 1
for d in */; do
    if [ -d "$d/.git" ]; then
        echo "=== Syncing $d ==="
        (cd "$d" && git pull --rebase 2>&1 || echo "Skipped $d")
    fi
done
EOF
chmod 0755 "$STAGE/usr/local/bin/zx-gh-sync"

cat > "$STAGE/usr/local/bin/zx-apk-build" <<'EOF'
#!/bin/bash
set -e
PROJ="${1:-.}"
cd "$PROJ"
echo "=== ZX Linux APK Builder ==="
if [ -f "build.sh" ]; then
    bash build.sh
elif [ -f "gradlew" ]; then
    chmod +x gradlew && ./gradlew assembleDebug
elif command -v gradle >/dev/null 2>&1 && [ -f "build.gradle" -o -f "build.gradle.kts" ]; then
    gradle assembleDebug
else
    echo "No Gradle project found. Install Android Build Kit from Toolchain Manager:"
    echo "  pkg install android"
    exit 1
fi
EOF
chmod 0755 "$STAGE/usr/local/bin/zx-apk-build"

cat > "$STAGE/install-zx1.sh" <<'EOF'
#!/bin/bash
set -e
echo "=== Installing ZX Linux Hot-Update Mega Pack (zx1.tar v6.4.0) ==="
chmod 0755 /usr/local/bin/cloudflared /usr/local/bin/gh /usr/local/bin/yt-dlp /usr/local/bin/ffmpeg /usr/local/bin/ffprobe /usr/local/bin/code-server /usr/local/bin/zx-vscode /usr/local/bin/zx-studio /usr/local/bin/zx-hyperframes /usr/local/bin/zx-whisper /usr/local/bin/zx-blender /usr/local/bin/zx-workflow /usr/local/bin/airgorah-agent /usr/local/bin/zx-airgorah /usr/local/bin/zx-gh-push /usr/local/bin/zx-gh-sync /usr/local/bin/zx-apk-build 2>/dev/null || true
chmod 0755 /usr/local/lib/code-server/bin/code-server 2>/dev/null || true
chmod 0755 /usr/local/lib/code-server/lib/node 2>/dev/null || true
dpkg --configure -a 2>/dev/null || true
if [ -d /var/cache/zx1/debs ] && ls /var/cache/zx1/debs/*.deb >/dev/null 2>&1; then
    echo "Installing Termux-compat ARM64 packages..."
    dpkg -i --force-depends --force-overwrite /var/cache/zx1/debs/*.deb 2>&1 || true
    dpkg --configure -a 2>&1 || true
fi
command -v update-ca-certificates >/dev/null 2>&1 && update-ca-certificates >/dev/null 2>&1 || true

# Seed pure OLED Dark Mobile VS Code settings.json
mkdir -p /home/zx/.local/share/code-server/User /home/zx/.config/code-server
cat > /home/zx/.local/share/code-server/User/settings.json <<'JSON'
{
  "workbench.colorTheme": "Default Dark Modern",
  "workbench.preferredDarkColorTheme": "Default Dark Modern",
  "window.autoDetectColorScheme": false,
  "window.zoomLevel": 0,
  "editor.fontSize": 14,
  "editor.lineHeight": 21,
  "editor.wordWrap": "on",
  "editor.minimap.enabled": false,
  "editor.tabSize": 4,
  "editor.lineNumbers": "on",
  "editor.smoothScrolling": true,
  "editor.cursorBlinking": "smooth",
  "editor.bracketPairColorization.enabled": true,
  "files.autoSave": "afterDelay",
  "files.autoSaveDelay": 800,
  "security.workspace.trust.enabled": false,
  "security.workspace.trust.startupPrompt": "never",
  "security.workspace.trust.banner": "never",
  "workbench.secondarySideBar.defaultVisibility": "hidden",
  "workbench.startupEditor": "none",
  "workbench.layoutControl.enabled": false,
  "workbench.tips.enabled": false,
  "workbench.welcomePage.walkthroughs.openOnInstall": false,
  "chat.disableAIFeatures": true,
  "breadcrumbs.enabled": false,
  "terminal.integrated.fontSize": 13,
  "terminal.integrated.defaultProfile.linux": "bash",
  "git.enableSmartCommit": true,
  "git.autofetch": false,
  "workbench.colorCustomizations": {
    "editor.background": "#0A0A0E",
    "sideBar.background": "#0D0D12",
    "activityBar.background": "#08080C",
    "activityBar.activeBorder": "#F97316",
    "activityBarBadge.background": "#F97316",
    "statusBar.background": "#101016",
    "statusBar.foreground": "#FAFAFA",
    "titleBar.activeBackground": "#0B0B10",
    "tab.activeBorderTop": "#F97316",
    "panel.background": "#08080B",
    "button.background": "#F97316",
    "focusBorder": "#F97316"
  }
}
JSON

if [ -f /var/cache/zx1/manifest.json ]; then
    cp -f /var/cache/zx1/manifest.json /etc/zx1_manifest.json
fi

for c in code-server gh cloudflared yt-dlp ffmpeg aria2c airgorah-agent zx-airgorah iw ip macchanger crunch zx-studio zx-hyperframes zx-whisper zx-workflow python3 git curl wget jq zip unzip nano ssh htop tmux rsync make; do
    command -v "$c" >/dev/null 2>&1 && echo "[OK] $c ready" || echo "[--] $c missing"
done
echo "zx1=v6.4.0" > /etc/zx1_installed
rm -rf /var/cache/zx1/debs
echo "=== zx1.tar v6.4.0 installed, Airgorah/ZX Studio/HyperFrames/Whisper ready & temp cache cleaned! ==="
EOF
chmod 0755 "$STAGE/install-zx1.sh"

UNPACKED_MB="$(du -sm "$STAGE" | awk '{print $1}')"
echo "Unpacked zx1.tar payload size: ${UNPACKED_MB} MB"

cat > "$STAGE/manifest.json" <<EOF
{
  "pack": "zx1",
  "version": "6.5.0",
  "arch": "arm64",
  "ubuntu": "24.04",
  "unpacked_mb": ${UNPACKED_MB},
  "built": "$(date -u +"%Y-%m-%dT%H:%M:%SZ")",
  "modules": [
    {
      "id": "airgorah",
      "name": "Airgorah WiFi Audit (v0.9.0)",
      "description": "Native WiFi scanner, Connect & security report + airgorah-agent ARM64",
      "command": "zx-airgorah status",
      "category": "Security"
    },
    {
      "id": "video",
      "name": "Floating Video Downloader",
      "description": "yt-dlp + ffmpeg + aria2c — YouTube, IG, Reels → /sdcard/Download/ZXVideos",
      "command": "yt-dlp --version && ffmpeg -version | head -n 1 && command -v aria2c",
      "category": "Media"
    },
    {
      "id": "studio",
      "name": "Media & Python Deps (Pillow/Workflow)",
      "description": "Background CLI dependencies kept ready (no 3D UI clutter)",
      "command": "python3 -c 'import PIL; print(\"Pillow OK\")' && command -v zx-workflow ffmpeg",
      "category": "Deps"
    },
    {
      "id": "vscode",
      "name": "Real VS Code (Dark Mobile)",
      "description": "OLED dark code-server tuned for phones with quick shortcut bar",
      "command": "zx-vscode 8443 /home/zx",
      "category": "IDE"
    },
    {
      "id": "hyperframes",
      "name": "HyperFrames + Whisper + Workflow",
      "description": "Render animated MP4 scenes & SRT voice captions offline",
      "command": "zx-whisper --help | head -n 5 && command -v zx-hyperframes zx-workflow",
      "category": "Video"
    },
    {
      "id": "blender",
      "name": "Blender 3D (ARM64 CLI/GUI)",
      "description": "Check status or 1-tap install Blender 4.0 ARM64 (~248 MB)",
      "command": "zx-blender version",
      "category": "3D"
    },
    {
      "id": "python",
      "name": "Python 3.12 + pip + Pillow",
      "description": "Run scripts, video bots, HyperFrames, APIs & Telegram polling bots",
      "command": "python3 --version && pip3 --version",
      "category": "Runtime"
    },
    {
      "id": "git",
      "name": "Git & GitHub CLI (gh)",
      "description": "Clone, commit, push & automate GitHub repositories",
      "command": "git --version && gh --version",
      "category": "Git"
    },
    {
      "id": "cloudflared",
      "name": "Cloudflared Tunnel",
      "description": "Expose any localhost port to a free trycloudflare.com URL",
      "command": "cloudflared --version",
      "category": "Deploy"
    },
    {
      "id": "apk_build",
      "name": "Android APK Builder",
      "description": "Compile Android Gradle projects directly inside ZX Linux",
      "command": "zx-apk-build /home/zx/Projects/MyAndroidApp",
      "category": "Build"
    },
    {
      "id": "termux_check",
      "name": "Termux-Compat Toolkit",
      "description": "Verify airgorah-agent, iw, yt-dlp, ffmpeg, aria2c, curl, wget, jq, nano, ssh, htop",
      "command": "for c in airgorah-agent zx-airgorah iw ip macchanger crunch zx-studio zx-hyperframes zx-whisper zx-workflow yt-dlp ffmpeg aria2c python3 git gh cloudflared curl wget jq zip unzip nano vim.tiny htop tmux tree file less rsync xz make ssh; do command -v \$c >/dev/null && echo \"[OK] \$c\" || echo \"[--] \$c\"; done",
      "category": "System"
    }
  ]
}
EOF

cat > "$STAGE/manifest.txt" <<EOF
pack=zx1
version=6.4.0
arch=arm64
ubuntu=24.04
unpacked_mb=${UNPACKED_MB}
tools=airgorah-agent,zx-airgorah,iw,iproute2,macchanger,crunch,wireless-tools,zx-studio,zx-hyperframes,zx-whisper,zx-blender,zx-workflow,code-server,yt-dlp,ffmpeg,ffprobe,aria2c,gh,cloudflared,python3,pip3,python3-pil,git,curl,wget,jq,zip,unzip,nano,vim,htop,tmux,tree,file,less,rsync,xz,make,ssh,ca-certificates
built=$(date -u +"%Y-%m-%dT%H:%M:%SZ")
EOF

echo "==> Compressing $OUT_PATH with XZ (-5 -T0) for max ratio & fast download..."
XZ_OPT="-5 -T0" tar -cJf "$OUT_PATH" -C "$STAGE" .
ls -lh "$OUT_PATH"
echo "==> zx1.tar v6.4.0 built! (Unpacked: ~${UNPACKED_MB} MB)"
