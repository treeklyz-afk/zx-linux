#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# ZX Linux v5.0.0 — Build `zx1.tar` Mega Tool Pack (ARM64, XZ-compressed)
# Download target: ~110–185 MB | Unpacked size: ~650 MB – 1 GB of REAL tools!
#
# Bundles:
#   1. Real VS Code (`code-server` ARM64 official release) -> /usr/local/lib/code-server
#   2. Official Cloudflare Local Tunnel (`cloudflared-linux-arm64`)
#   3. Official GitHub CLI (`gh` ARM64 release)
#   4. Full Termux-equivalent Ubuntu 24.04 ARM64 .deb suite:
#      python3, git, curl, wget, jq, zip, unzip, nano, vim-tiny, htop, tmux,
#      tree, file, less, rsync, xz-utils, openssh-client, ca-certificates, make
#   5. Automation scripts: zx-vscode, zx-gh-push, zx-gh-sync, zx-apk-build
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

echo "==> 3/5 Downloading official GitHub CLI (gh ARM64)..."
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

echo "==> 4/5 Downloading Ubuntu 24.04 ARM64 Termux-equivalent .deb packages..."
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
    "python3", "python3-minimal", "libpython3-stdlib",
    "git", "git-man", "liberror-perl",
    "curl", "wget", "jq", "zip", "unzip", "nano", "vim-tiny",
    "htop", "tmux", "tree", "file", "less", "rsync", "xz-utils", "make",
    "openssh-client", "ca-certificates", "libcurl3t64-gnutls",
    "libcurl4t64", "libexpat1", "libssl3t64"
]

selected = {}
queue = list(roots)
visited = set()
MAX_PKGS = 85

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

echo "==> 5/5 Writing ZX automation scripts & wrappers..."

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
mkdir -p "$DIR" /home/zx/.local/share/code-server
exec /usr/local/lib/code-server/bin/code-server \
    --bind-addr "127.0.0.1:${PORT}" \
    --auth none \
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
    echo "  pkg install openjdk-21-jdk aapt apksigner gradle zipalign"
    exit 1
fi
EOF
chmod 0755 "$STAGE/usr/local/bin/zx-apk-build"

cat > "$STAGE/install-zx1.sh" <<'EOF'
#!/bin/bash
set -e
echo "=== Installing ZX Linux Mega Pack (zx1.tar v5.0) ==="
chmod 0755 /usr/local/bin/cloudflared /usr/local/bin/gh /usr/local/bin/code-server /usr/local/bin/zx-vscode /usr/local/bin/zx-gh-push /usr/local/bin/zx-gh-sync /usr/local/bin/zx-apk-build 2>/dev/null || true
chmod 0755 /usr/local/lib/code-server/bin/code-server 2>/dev/null || true
chmod 0755 /usr/local/lib/code-server/lib/node 2>/dev/null || true
dpkg --configure -a 2>/dev/null || true
if [ -d /var/cache/zx1/debs ] && ls /var/cache/zx1/debs/*.deb >/dev/null 2>&1; then
    echo "Installing Termux-compat ARM64 packages..."
    dpkg -i --force-depends --force-overwrite /var/cache/zx1/debs/*.deb 2>&1 || true
    dpkg --configure -a 2>&1 || true
fi
command -v update-ca-certificates >/dev/null 2>&1 && update-ca-certificates >/dev/null 2>&1 || true
for c in code-server gh cloudflared python3 git curl wget jq zip unzip nano ssh htop tmux rsync make; do
    command -v "$c" >/dev/null 2>&1 && echo "[OK] $c ready" || echo "[--] $c missing"
done
echo "zx1=v5.0.0" > /etc/zx1_installed
rm -rf /var/cache/zx1/debs
echo "=== zx1.tar v5.0.0 installed & temp cache cleaned! ==="
EOF
chmod 0755 "$STAGE/install-zx1.sh"

UNPACKED_MB="$(du -sm "$STAGE" | awk '{print $1}')"
echo "Unpacked zx1.tar payload size: ${UNPACKED_MB} MB"

cat > "$STAGE/manifest.txt" <<EOF
pack=zx1
version=5.0.0
arch=arm64
ubuntu=24.04
unpacked_mb=${UNPACKED_MB}
tools=code-server,gh,cloudflared,python3,git,curl,wget,jq,zip,unzip,nano,vim,htop,tmux,tree,file,less,rsync,xz,make,ssh,ca-certificates
built=$(date -u +"%Y-%m-%dT%H:%M:%SZ")
EOF

echo "==> Compressing $OUT_PATH with XZ (-5 -T0) for max ratio & fast download..."
XZ_OPT="-5 -T0" tar -cJf "$OUT_PATH" -C "$STAGE" .
ls -lh "$OUT_PATH"
echo "==> zx1.tar v5.0.0 built! (Unpacked: ~${UNPACKED_MB} MB)"
