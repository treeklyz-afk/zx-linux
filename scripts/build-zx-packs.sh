#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# ZX Linux v8.0.0 — Clean Two-Pack Builder (Zero Bloat, 100% Native Termux ARM64)
# Builds:
#   1. dist/zx-linux.tar -> Official Termux bootstrap-aarch64.zip + ALL core
#                           Linux & deploy tools (python, git, openssh, cloudflared,
#                           gh, jq, nano, curl, zx-tunnel, zx-gh-push, zx-fix, zx-pack)
#   2. dist/zx-media.tar -> Latest media tools (yt-dlp, ffmpeg, ffprobe, aria2, python)
#   3. dist/manifest.json -> Real-time Maintenance Mode, feature flags, update info & SHA256
# ==============================================================================

OUT_DIR="${1:-dist}"
VERSION="8.0.0"
RELEASE_BASE="https://github.com/treeklyz-afk/zx-linux/releases/latest/download"
TERMUX_BASE="https://packages.termux.dev/apt/termux-main"
WORK_DIR="$(mktemp -d -t zx-v8-packs-XXXXXX)"

cleanup() {
    rm -rf "$WORK_DIR"
}
trap cleanup EXIT

mkdir -p "$OUT_DIR"

AUTH_HEADER=()
if [[ -n "${GH_TOKEN:-}" ]]; then
    AUTH_HEADER=(-H "Authorization: Bearer ${GH_TOKEN}" -H "Accept: application/vnd.github+json")
fi

echo "==> Fetching Termux aarch64 package index..."
curl -fsSL --retry 3 "$TERMUX_BASE/dists/stable/main/binary-aarch64/Packages" -o "$WORK_DIR/Packages"

echo "==> Resolving latest official Termux bootstrap-aarch64.zip..."
BOOT_URL="$(curl -fsSL "${AUTH_HEADER[@]}" https://api.github.com/repos/termux/termux-packages/releases/latest 2>/dev/null \
    | jq -r '.assets[] | select(.name == "bootstrap-aarch64.zip") | .browser_download_url' | head -n 1 || true)"
if [[ -z "$BOOT_URL" || "$BOOT_URL" == "null" ]]; then
    BOOT_URL="https://github.com/termux/termux-packages/releases/download/bootstrap-2026.12.27-r1%2Bapt.android-7/bootstrap-aarch64.zip"
fi
echo "    $BOOT_URL"
curl -fsSL --retry 3 "$BOOT_URL" -o "$WORK_DIR/bootstrap-aarch64.zip"

echo "==> Downloading latest yt-dlp..."
curl -fsSL --retry 4 "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp" -o "$WORK_DIR/yt-dlp"
chmod 0755 "$WORK_DIR/yt-dlp"

fetch_termux_debs() {
    local pack_name="$1"
    local debs_dir="$2"
    shift 2
    local roots="$*"
    mkdir -p "$debs_dir"

    python3 - "$TERMUX_BASE" "$WORK_DIR/Packages" "$debs_dir" "$pack_name" $roots <<'PY'
import os, re, subprocess, sys

base, idx_path, debs_dir, pack_name = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
roots = sys.argv[5:]

packages = {}
with open(idx_path, "r", encoding="utf-8", errors="ignore") as f:
    block = {}
    for line in f:
        line = line.rstrip("\n")
        if not line:
            p = block.get("Package")
            if p:
                packages[p] = block
            block = {}
        elif ":" in line and not line[0].isspace():
            k, v = line.split(":", 1)
            block[k.strip()] = v.strip()

skip = {
    "libc++", "libandroid-support", "ncurses", "readline", "bash", "coreutils",
    "dash", "dpkg", "apt", "tar", "gzip", "bzip2", "xz-utils", "zstd", "zlib",
    "sed", "grep", "gawk", "findutils", "diffutils", "termux-tools", "ca-certificates",
    "curl", "libcurl", "openssl", "libnghttp2", "libnghttp3", "libssh2", "pcre2",
    "gpgv", "libgcrypt", "libgpg-error", "libassuan", "libiconv", "liblzma", "libbz2"
}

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

selected = {}
queue = list(roots)
visited = set()
MAX_PKGS = 95

while queue and len(selected) < MAX_PKGS:
    pkg = queue.pop(0)
    if pkg in visited or (pkg in skip and pkg not in roots):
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

ok = 0
for name, rel in sorted(selected.items()):
    url = f"{base}/{rel}"
    dst = os.path.join(debs_dir, os.path.basename(rel))
    res = subprocess.run(["curl", "-fsSL", "--retry", "2", url, "-o", dst])
    if res.returncode == 0 and os.path.exists(dst) and os.path.getsize(dst) > 0:
        ok += 1
    else:
        print(f"  WARN [{pack_name}]: skipped {name}")
print(f"[{pack_name}] Downloaded {ok}/{len(selected)} Termux ARM64 .deb packages.")
if ok == 0:
    raise SystemExit(f"ERROR: No .deb packages downloaded for {pack_name}!")
PY
}

# ------------------------------------------------------------------------------
# 1. Build zx-linux.tar (Complete Termux ARM64 Core + Deploy + Linux CLI tools)
# ------------------------------------------------------------------------------
echo "==> 1/2 Building zx-linux.tar (Termux Core + python, git, openssh, cloudflared, gh, jq, nano, zip, unzip, htop)..."
L_STAGE="$WORK_DIR/stage_linux"
mkdir -p "$L_STAGE/bin" "$L_STAGE/debs"
cp -f "$WORK_DIR/bootstrap-aarch64.zip" "$L_STAGE/bootstrap-aarch64.zip"
fetch_termux_debs "linux" "$L_STAGE/debs" python git openssh cloudflared gh jq nano zip unzip htop

cat > "$L_STAGE/bin/zx-tunnel" <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
PORT="${1:-8080}"
echo "Starting Cloudflare quick tunnel for http://127.0.0.1:${PORT} ..."
exec cloudflared tunnel --url "http://127.0.0.1:${PORT}"
EOF

cat > "$L_STAGE/bin/zx-gh-push" <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
set -e
MSG="${1:-update}"
git add -A
git commit -m "$MSG" || true
git push
EOF

cat > "$L_STAGE/bin/zx-fix" <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
PREFIX="/data/data/com.termux/files/usr"
CACHE="/data/data/com.termux/cache"
mkdir -p "$CACHE/apt/archives/partial" "$PREFIX/var/lib/apt/lists/partial" "$PREFIX/var/lib/dpkg/updates" "$PREFIX/var/lib/dpkg/info" "$PREFIX/tmp"
if ! pgrep -x apt >/dev/null 2>&1 && ! pgrep -x apt-get >/dev/null 2>&1 && ! pgrep -x dpkg >/dev/null 2>&1; then
    rm -f "$PREFIX/var/lib/apt/lists/lock" "$CACHE/apt/archives/lock" "$PREFIX/var/lib/dpkg/lock" "$PREFIX/var/lib/dpkg/lock-frontend" 2>/dev/null || true
fi
dpkg --configure -a 2>/dev/null || true
echo "[OK] Termux cache dirs & locks repaired!"
EOF

chmod 0755 "$L_STAGE/bin/zx-tunnel" "$L_STAGE/bin/zx-gh-push" "$L_STAGE/bin/zx-fix"

cat > "$L_STAGE/install.sh" <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
set -e
PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"
CACHE="/data/data/com.termux/cache"
PACK_DIR="$(cd "$(dirname "$0")" && pwd)"
echo "=== Installing ZX Linux Core Tools (v8.0.0 Termux ARM64) ==="
mkdir -p "$CACHE/apt/archives/partial" "$PREFIX/var/lib/apt/lists/partial" "$PREFIX/var/lib/dpkg/updates" "$PREFIX/var/lib/dpkg/info" "$PREFIX/tmp" "$PREFIX/etc/zx-packs"
rm -f "$PREFIX/var/lib/apt/lists/lock" "$CACHE/apt/archives/lock" "$PREFIX/var/lib/dpkg/lock" "$PREFIX/var/lib/dpkg/lock-frontend" 2>/dev/null || true
if [ -d "$PACK_DIR/debs" ] && ls "$PACK_DIR/debs"/*.deb >/dev/null 2>&1; then
    dpkg -i --force-depends --force-overwrite "$PACK_DIR/debs"/*.deb 2>&1 || true
    dpkg --configure -a 2>&1 || true
fi
cp -f "$PACK_DIR/bin/"* "$PREFIX/bin/" 2>/dev/null || true
chmod 0755 "$PREFIX/bin/zx-tunnel" "$PREFIX/bin/zx-gh-push" "$PREFIX/bin/zx-fix" 2>/dev/null || true
echo "linux=8.0.0" > "$PREFIX/etc/zx-packs/linux.installed"
for c in python3 git ssh cloudflared gh jq nano zip unzip htop zx-fix; do
    command -v "$c" >/dev/null 2>&1 && echo "[OK] $c ready" || echo "[--] $c missing"
done
echo "=== zx-linux.tar v8.0.0 Ready! ==="
EOF
chmod 0755 "$L_STAGE/install.sh"

XZ_OPT="-5 -T0" tar -cJf "$OUT_DIR/zx-linux.tar" -C "$L_STAGE" .
ls -lh "$OUT_DIR/zx-linux.tar"

# ------------------------------------------------------------------------------
# 2. Build zx-media.tar (Latest Media Tools: yt-dlp, ffmpeg, ffprobe, aria2, python)
# ------------------------------------------------------------------------------
echo "==> 2/2 Building zx-media.tar (yt-dlp latest + ffmpeg + ffprobe + aria2 + python)..."
M_STAGE="$WORK_DIR/stage_media"
mkdir -p "$M_STAGE/bin" "$M_STAGE/share/zx-media" "$M_STAGE/debs"
fetch_termux_debs "media" "$M_STAGE/debs" python ffmpeg aria2

cp -f "$WORK_DIR/yt-dlp" "$M_STAGE/share/zx-media/yt-dlp.pyz"
chmod 0755 "$M_STAGE/share/zx-media/yt-dlp.pyz"
cat > "$M_STAGE/bin/yt-dlp" <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
exec python3 /data/data/com.termux/files/usr/share/zx-media/yt-dlp.pyz "$@"
EOF
chmod 0755 "$M_STAGE/bin/yt-dlp"

cat > "$M_STAGE/install.sh" <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
set -e
PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"
CACHE="/data/data/com.termux/cache"
PACK_DIR="$(cd "$(dirname "$0")" && pwd)"
echo "=== Installing ZX Media Tools (v8.0.0 Latest) ==="
mkdir -p "$CACHE/apt/archives/partial" "$PREFIX/var/lib/apt/lists/partial" "$PREFIX/share/zx-media" "$PREFIX/etc/zx-packs"
if [ -d "$PACK_DIR/debs" ] && ls "$PACK_DIR/debs"/*.deb >/dev/null 2>&1; then
    dpkg -i --force-depends --force-overwrite "$PACK_DIR/debs"/*.deb 2>&1 || true
    dpkg --configure -a 2>&1 || true
fi
cp -f "$PACK_DIR/share/zx-media/yt-dlp.pyz" "$PREFIX/share/zx-media/yt-dlp.pyz"
chmod 0755 "$PREFIX/share/zx-media/yt-dlp.pyz"
cp -f "$PACK_DIR/bin/yt-dlp" "$PREFIX/bin/yt-dlp"
chmod 0755 "$PREFIX/bin/yt-dlp"
echo "media=8.0.0" > "$PREFIX/etc/zx-packs/media.installed"
for c in python3 ffmpeg ffprobe aria2c yt-dlp; do
    command -v "$c" >/dev/null 2>&1 && echo "[OK] $c ready" || echo "[--] $c missing"
done
echo "=== zx-media.tar v8.0.0 Ready! ==="
EOF
chmod 0755 "$M_STAGE/install.sh"

XZ_OPT="-5 -T0" tar -cJf "$OUT_DIR/zx-media.tar" -C "$M_STAGE" .
ls -lh "$OUT_DIR/zx-media.tar"

LINUX_SIZE=$(stat -c%s "$OUT_DIR/zx-linux.tar")
LINUX_SHA=$(sha256sum "$OUT_DIR/zx-linux.tar" | awk '{print $1}')
MEDIA_SIZE=$(stat -c%s "$OUT_DIR/zx-media.tar")
MEDIA_SHA=$(sha256sum "$OUT_DIR/zx-media.tar" | awk '{print $1}')

cat > "$OUT_DIR/manifest.json" <<EOF
{
  "schema": 3,
  "version": "${VERSION}",
  "engine": "termux-aarch64",
  "built": "$(date -u +"%Y-%m-%dT%H:%M:%SZ")",
  "maintenance": {
    "enabled": false,
    "title": "ZX Linux Maintenance",
    "message": "We are upgrading packs and services. Please check back shortly.",
    "eta": "",
    "allow_terminal": true
  },
  "announcement": {
    "enabled": false,
    "text": "",
    "action_url": ""
  },
  "features": {
    "video_downloader": true,
    "code_editor": true,
    "linux_pack": true,
    "media_pack": true,
    "toolchain": true
  },
  "update": {
    "latest_version_code": 14,
    "latest_version_name": "${VERSION}",
    "apk_url": "${RELEASE_BASE}/ZX-Linux-ARM64-v${VERSION}.apk",
    "changelog": "Ultra-light APK (~15-20MB), real card images, full Termux cache bind fix, EPERM fallback fix, zx-linux.tar + zx-media.tar, Airgorah removed, Video Downloader moved to Settings.",
    "force_update": false
  },
  "patch": {
    "enabled": false,
    "version": "1.0.0",
    "script_url": "",
    "sha256": ""
  },
  "packs": [
    {
      "id": "linux",
      "name": "ZX Linux Core Pack",
      "subtitle": "Termux ARM64 • python • git • ssh • cloudflared • gh",
      "version": "${VERSION}",
      "file": "zx-linux.tar",
      "url": "${RELEASE_BASE}/zx-linux.tar",
      "size_bytes": ${LINUX_SIZE},
      "sha256": "${LINUX_SHA}",
      "tools": ["bash", "pkg", "apt", "python3", "git", "ssh", "cloudflared", "gh", "jq", "nano", "zip", "unzip", "htop", "zx-fix"]
    },
    {
      "id": "media",
      "name": "ZX Media Tools Pack",
      "subtitle": "Latest yt-dlp • ffmpeg • ffprobe • aria2 • python",
      "version": "${VERSION}",
      "file": "zx-media.tar",
      "url": "${RELEASE_BASE}/zx-media.tar",
      "size_bytes": ${MEDIA_SIZE},
      "sha256": "${MEDIA_SHA}",
      "tools": ["yt-dlp", "ffmpeg", "ffprobe", "aria2c", "python3"]
    }
  ]
}
EOF

echo "==> Generated dist/manifest.json:"
cat "$OUT_DIR/manifest.json"
ls -lh "$OUT_DIR"
