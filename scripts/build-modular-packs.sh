#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# ZX Linux v7.0.0 — Modular Termux Packs Builder (NO Ubuntu bloat!)
# Builds ONLY two tiny native Termux ARM64 packs + real-time manifest.json:
#   1. dist/zx-media.tar.xz  -> yt-dlp, ffmpeg, aria2, python (+ Termux deps)
#   2. dist/zx-deploy.tar.xz -> cloudflared, gh, git, python, openssh (+ deps)
#   3. dist/manifest.json    -> Remote Maintenance Mode, feature flags,
#                               pack URLs, SHA256 hashes & update info
# ==============================================================================

OUT_DIR="${1:-dist}"
VERSION="7.0.0"
RELEASE_BASE="https://github.com/treeklyz-afk/zx-linux/releases/latest/download"
TERMUX_BASE="https://packages.termux.dev/apt/termux-main"
WORK_DIR="$(mktemp -d -t zx-modular-XXXXXX)"

cleanup() {
    rm -rf "$WORK_DIR"
}
trap cleanup EXIT

mkdir -p "$OUT_DIR"

echo "==> Fetching Termux aarch64 package index..."
curl -fsSL --retry 3 "$TERMUX_BASE/dists/stable/main/binary-aarch64/Packages" -o "$WORK_DIR/Packages"

# Download yt-dlp once (pure Python zipapp — runs natively on Termux python!)
echo "==> Downloading latest yt-dlp..."
curl -fsSL --retry 4 "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp" -o "$WORK_DIR/yt-dlp"
chmod 0755 "$WORK_DIR/yt-dlp"

# Helper: resolve Termux ARM64 .deb dependencies recursively & download them
resolve_and_fetch_pack() {
    local pack_name="$1"
    shift
    local roots="$*"
    local stage="$WORK_DIR/stage_${pack_name}"
    local debs_dir="$stage/debs"
    mkdir -p "$stage/bin" "$debs_dir"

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

# Core packages already inside Termux bootstrap-aarch64.zip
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
MAX_PKGS = 85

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

    if [[ "$pack_name" == "media" ]]; then
        mkdir -p "$stage/share/zx-media"
        cp -f "$WORK_DIR/yt-dlp" "$stage/share/zx-media/yt-dlp.pyz"
        chmod 0755 "$stage/share/zx-media/yt-dlp.pyz"
        cat > "$stage/bin/yt-dlp" <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
exec python3 /data/data/com.termux/files/usr/share/zx-media/yt-dlp.pyz "$@"
EOF
        chmod 0755 "$stage/bin/yt-dlp"
        cat > "$stage/install.sh" <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
set -e
PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"
PACK_DIR="$(cd "$(dirname "$0")" && pwd)"
echo "=== Installing ZX Media Tools Pack (Termux ARM64) ==="
if [ -d "$PACK_DIR/debs" ] && ls "$PACK_DIR/debs"/*.deb >/dev/null 2>&1; then
    dpkg -i --force-depends --force-overwrite "$PACK_DIR/debs"/*.deb 2>&1 || true
    dpkg --configure -a 2>&1 || true
fi
mkdir -p "$PREFIX/share/zx-media"
if [ -f "$PACK_DIR/share/zx-media/yt-dlp.pyz" ]; then
    cp -f "$PACK_DIR/share/zx-media/yt-dlp.pyz" "$PREFIX/share/zx-media/yt-dlp.pyz"
    chmod 0755 "$PREFIX/share/zx-media/yt-dlp.pyz"
fi
if [ -f "$PACK_DIR/bin/yt-dlp" ]; then
    cp -f "$PACK_DIR/bin/yt-dlp" "$PREFIX/bin/yt-dlp"
    chmod 0755 "$PREFIX/bin/yt-dlp"
fi
mkdir -p "$PREFIX/etc/zx-packs"
echo "media=7.0.0" > "$PREFIX/etc/zx-packs/media.installed"
for c in python3 ffmpeg ffprobe aria2c yt-dlp; do
    command -v "$c" >/dev/null 2>&1 && echo "[OK] $c ready" || echo "[--] $c missing"
done
echo "=== Media Tools installed! ==="
EOF
    else
        cat > "$stage/bin/zx-tunnel" <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
PORT="${1:-8080}"
echo "Starting Cloudflare quick tunnel for http://127.0.0.1:${PORT} ..."
exec cloudflared tunnel --url "http://127.0.0.1:${PORT}"
EOF
        cat > "$stage/bin/zx-gh-push" <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
set -e
MSG="${1:-update}"
git add -A
git commit -m "$MSG" || true
git push
EOF
        chmod 0755 "$stage/bin/zx-tunnel" "$stage/bin/zx-gh-push"
        cat > "$stage/install.sh" <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
set -e
PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"
PACK_DIR="$(cd "$(dirname "$0")" && pwd)"
echo "=== Installing ZX Deploy Tools Pack (Termux ARM64) ==="
if [ -d "$PACK_DIR/debs" ] && ls "$PACK_DIR/debs"/*.deb >/dev/null 2>&1; then
    dpkg -i --force-depends --force-overwrite "$PACK_DIR/debs"/*.deb 2>&1 || true
    dpkg --configure -a 2>&1 || true
fi
cp -f "$PACK_DIR/bin/"* "$PREFIX/bin/" 2>/dev/null || true
chmod 0755 "$PREFIX/bin/zx-tunnel" "$PREFIX/bin/zx-gh-push" 2>/dev/null || true
mkdir -p "$PREFIX/etc/zx-packs"
echo "deploy=7.0.0" > "$PREFIX/etc/zx-packs/deploy.installed"
for c in cloudflared gh git python3 ssh; do
    command -v "$c" >/dev/null 2>&1 && echo "[OK] $c ready" || echo "[--] $c missing"
done
echo "=== Deploy Tools installed! ==="
EOF
    fi
    chmod 0755 "$stage/install.sh"

    local out_file="$OUT_DIR/zx-${pack_name}.tar.xz"
    echo "==> Compressing $out_file..."
    XZ_OPT="-5 -T0" tar -cJf "$out_file" -C "$stage" .
    ls -lh "$out_file"
}

echo "==> 1/2 Building zx-media.tar.xz (yt-dlp + ffmpeg + aria2 + python)..."
resolve_and_fetch_pack "media" python ffmpeg aria2

echo "==> 2/2 Building zx-deploy.tar.xz (cloudflared + gh + git + python + openssh)..."
resolve_and_fetch_pack "deploy" python cloudflared gh git openssh

MEDIA_SIZE=$(stat -c%s "$OUT_DIR/zx-media.tar.xz")
MEDIA_SHA=$(sha256sum "$OUT_DIR/zx-media.tar.xz" | awk '{print $1}')
DEPLOY_SIZE=$(stat -c%s "$OUT_DIR/zx-deploy.tar.xz")
DEPLOY_SHA=$(sha256sum "$OUT_DIR/zx-deploy.tar.xz" | awk '{print $1}')

# Build real-time remote manifest.json (Maintenance Mode, Feature Flags, Packs, Patch Info)
cat > "$OUT_DIR/manifest.json" <<EOF
{
  "schema": 2,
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
    "airgorah": true,
    "code_editor": true,
    "media_pack": true,
    "deploy_pack": true,
    "toolchain": true
  },
  "update": {
    "latest_version_code": 12,
    "latest_version_name": "${VERSION}",
    "apk_url": "${RELEASE_BASE}/ZX-Linux-ARM64-v${VERSION}.apk",
    "changelog": "Pure Termux ARM64 engine, clean Media/Deploy packs, SDCard persistent cache, YouTube thumbnail Home UI, Maintenance Mode & Drawer lock.",
    "force_update": false
  },
  "patch": {
    "enabled": false,
    "version": "1.0.0",
    "script_url": "",
    "sha256": "",
    "note": "Uses SHA-256 verified script/config patches (Android 14+ blocks writable dynamic .dex loading)."
  },
  "packs": [
    {
      "id": "media",
      "name": "Media Tools Pack",
      "subtitle": "yt-dlp • ffmpeg • aria2 • python",
      "version": "${VERSION}",
      "file": "zx-media.tar.xz",
      "url": "${RELEASE_BASE}/zx-media.tar.xz",
      "size_bytes": ${MEDIA_SIZE},
      "sha256": "${MEDIA_SHA}",
      "tools": ["yt-dlp", "ffmpeg", "ffprobe", "aria2c", "python3"]
    },
    {
      "id": "deploy",
      "name": "Deploy Tools Pack",
      "subtitle": "cloudflared • gh • git • openssh • python",
      "version": "${VERSION}",
      "file": "zx-deploy.tar.xz",
      "url": "${RELEASE_BASE}/zx-deploy.tar.xz",
      "size_bytes": ${DEPLOY_SIZE},
      "sha256": "${DEPLOY_SHA}",
      "tools": ["cloudflared", "gh", "git", "ssh", "python3", "zx-tunnel", "zx-gh-push"]
    }
  ]
}
EOF

echo "==> Generated dist/manifest.json:"
cat "$OUT_DIR/manifest.json"
ls -lh "$OUT_DIR"
