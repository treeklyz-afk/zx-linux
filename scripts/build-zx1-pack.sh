#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# ZX Linux v4.0.0 — Build `zx1.tar` Termux-Power Tool Pack (ARM64, gzip-packed)
# Bundles:
#   - Official Cloudflare Local Tunnel (`usr/local/bin/cloudflared`)
#   - Ubuntu 24.04 ARM64 .debs: python3, git, curl, wget, nano, vim-tiny,
#     jq, zip, unzip, openssh-client, ca-certificates & core dependencies
#   - `install-zx1.sh` offline installer with /etc/zx1_installed marker & cleanup
# ==============================================================================

OUT_PATH="${1:-dist/zx1.tar}"
WORK_DIR="$(mktemp -d -t zx1-pack-XXXXXX)"
STAGE="$WORK_DIR/stage"
DEBS="$STAGE/debs"
mkdir -p "$STAGE/usr/local/bin" "$DEBS" "$(dirname "$OUT_PATH")"

cleanup() {
    rm -rf "$WORK_DIR"
}
trap cleanup EXIT

echo "==> Downloading official cloudflared-linux-arm64..."
curl -fsSL "https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-arm64" \
    -o "$STAGE/usr/local/bin/cloudflared"
chmod 0755 "$STAGE/usr/local/bin/cloudflared"

echo "==> Downloading Ubuntu 24.04 (noble) ARM64 package index..."
PORTS_BASE="http://ports.ubuntu.com/ubuntu-ports"
curl -fsSL -A "Debian APT-HTTP/1.3 (2.8.0)" "$PORTS_BASE/dists/noble/main/binary-arm64/Packages.gz" -o "$WORK_DIR/Packages-main.gz"
curl -fsSL -A "Debian APT-HTTP/1.3 (2.8.0)" "$PORTS_BASE/dists/noble-updates/main/binary-arm64/Packages.gz" -o "$WORK_DIR/Packages-upd.gz"
curl -fsSL -A "Debian APT-HTTP/1.3 (2.8.0)" "$PORTS_BASE/dists/noble/universe/binary-arm64/Packages.gz" -o "$WORK_DIR/Packages-uni.gz"

echo "==> Resolving popular Termux-equivalent ARM64 .deb dependencies..."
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
    "openssh-client", "ca-certificates", "libcurl3t64-gnutls",
    "libcurl4t64", "libexpat1", "libssl3t64"
]

selected = {}
queue = list(roots)
visited = set()
MAX_PKGS = 75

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

print(f"Selected {len(selected)} ARM64 packages for zx1.tar:")
ok_count = 0
for name, rel in sorted(selected.items()):
    url = f"{base}/{rel}"
    dst = os.path.join(debs_dir, os.path.basename(rel))
    res = subprocess.run(["curl", "-fsSL", "--retry", "2", "-A", "Debian APT-HTTP/1.3 (2.8.0)", url, "-o", dst])
    if res.returncode == 0 and os.path.exists(dst) and os.path.getsize(dst) > 0:
        ok_count += 1
        print(f"  [OK] {name} ({os.path.getsize(dst)} bytes)")
    else:
        print(f"  WARN: skipped {name}")
print(f"Downloaded {ok_count}/{len(selected)} ARM64 .deb packages.")
if ok_count < 15:
    raise SystemExit(f"Too few .deb packages downloaded ({ok_count})!")
PY

cat > "$STAGE/install-zx1.sh" <<'EOF'
#!/bin/bash
set -e
echo "=== Installing ZX Linux Tool Pack (zx1.tar v4.0) ==="
if [ -f /usr/local/bin/cloudflared ]; then
    chmod 0755 /usr/local/bin/cloudflared
    echo "[OK] cloudflared: $(/usr/local/bin/cloudflared --version 2>&1 | head -n 1)"
fi
dpkg --configure -a 2>/dev/null || true
if [ -d /var/cache/zx1/debs ] && ls /var/cache/zx1/debs/*.deb >/dev/null 2>&1; then
    echo "Installing Termux-compat ARM64 packages..."
    dpkg -i --force-depends --force-overwrite /var/cache/zx1/debs/*.deb 2>&1 || true
    dpkg --configure -a 2>&1 || true
fi
command -v update-ca-certificates >/dev/null 2>&1 && update-ca-certificates >/dev/null 2>&1 || true
for c in python3 git curl wget jq zip unzip nano ssh cloudflared; do
    command -v "$c" >/dev/null 2>&1 && echo "[OK] $c ready" || echo "[--] $c missing"
done
echo "zx1=v4.0.0" > /etc/zx1_installed
rm -rf /var/cache/zx1/debs
echo "=== zx1.tar installed once & temp cache cleaned! ==="
EOF
chmod 0755 "$STAGE/install-zx1.sh"

cat > "$STAGE/manifest.txt" <<EOF
pack=zx1
version=4.0.0
arch=arm64
ubuntu=24.04
tools=python3,git,curl,wget,jq,zip,unzip,nano,vim,openssh-client,ca-certificates,cloudflared
built=$(date -u +"%Y-%m-%dT%H:%M:%SZ")
EOF

echo "==> Packing gzip-compressed $OUT_PATH (auto-detected by ZxPackManager)..."
tar -czf "$OUT_PATH" -C "$STAGE" .
ls -lh "$OUT_PATH"
echo "==> zx1.tar v4.0.0 built successfully!"
