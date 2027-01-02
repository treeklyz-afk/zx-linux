#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# ZX Linux v8.0.0 — Ultra-Light APK Asset Prep (~15-20 MB APK Target!)
# Packages ONLY the tiny Termux PRoot prefix-binder libs (~1 MB) into jniLibs.
# The full Termux ARM64 bootstrap + Linux tools live in `zx-linux.tar`
# (downloaded once on first launch & cached on storage so APK stays ~15-20 MB!).
# ==============================================================================

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JNI_DIR="$ROOT_DIR/app/src/main/jniLibs/arm64-v8a"
ASSET_DIR="$ROOT_DIR/app/src/main/assets/ubuntu"
WORK_DIR="$(mktemp -d -t zx-lite-assets-XXXXXX)"

cleanup() {
    rm -rf "$WORK_DIR"
}
trap cleanup EXIT

mkdir -p "$JNI_DIR" "$ASSET_DIR"
# Ensure zero heavy rootfs tarballs remain inside APK assets!
rm -f "$ASSET_DIR/termux-bootstrap-aarch64.bin" "$ASSET_DIR/ubuntu-rootfs-arm64.bin" "$ASSET_DIR"/*.tar* "$ASSET_DIR"/*.zip

echo "==> Checking host tools (curl, dpkg-deb, patchelf)..."
for tool in curl dpkg-deb; do
    command -v "$tool" >/dev/null 2>&1 || { echo "ERROR: Missing $tool" >&2; exit 1; }
done
if ! command -v patchelf >/dev/null 2>&1; then
    sudo apt-get update -qq && sudo apt-get install -y -qq patchelf
fi

TERMUX_BASE="https://packages.termux.dev/apt/termux-main"
PACKAGES_INDEX="$WORK_DIR/Packages"

echo "==> Fetching Termux aarch64 package index..."
curl -fsSL --retry 3 "$TERMUX_BASE/dists/stable/main/binary-aarch64/Packages" -o "$PACKAGES_INDEX"

get_pkg_filename() {
    local pkg="$1"
    awk -v target="$pkg" '
        $0 == "Package: " target { found=1; next }
        found && /^Filename: / { print $2; exit }
        found && /^$/ { found=0 }
    ' "$PACKAGES_INDEX"
}

download_and_extract_deb() {
    local pkg="$1"
    local rel
    rel="$(get_pkg_filename "$pkg")"
    [[ -n "$rel" ]] || { echo "ERROR: Missing package $pkg" >&2; exit 1; }
    curl -fsSL --retry 3 "$TERMUX_BASE/$rel" -o "$WORK_DIR/${pkg}.deb"
    dpkg-deb -x "$WORK_DIR/${pkg}.deb" "$WORK_DIR/ext"
}

mkdir -p "$WORK_DIR/ext"
download_and_extract_deb "proot"
download_and_extract_deb "libtalloc"
download_and_extract_deb "libandroid-shmem"

PREFIX_DIR="$WORK_DIR/ext/data/data/com.termux/files/usr"

echo "==> Copying PRoot runtime libs into $JNI_DIR..."
cp -f "$PREFIX_DIR/bin/proot" "$JNI_DIR/libproot.so"
cp -f "$PREFIX_DIR/libexec/proot/loader" "$JNI_DIR/libproot-loader.so"
[[ -f "$PREFIX_DIR/libexec/proot/loader32" ]] && cp -f "$PREFIX_DIR/libexec/proot/loader32" "$JNI_DIR/libproot-loader32.so"

TALLOC_REAL="$(readlink -f "$PREFIX_DIR/lib/libtalloc.so.2")"
cp -f "$TALLOC_REAL" "$JNI_DIR/libtalloc.so"
cp -f "$PREFIX_DIR/lib/libandroid-shmem.so" "$JNI_DIR/libandroid-shmem.so"

patchelf --set-soname libtalloc.so "$JNI_DIR/libtalloc.so"
patchelf --print-needed "$JNI_DIR/libproot.so" | grep -q "libtalloc.so.2" && \
    patchelf --replace-needed libtalloc.so.2 libtalloc.so "$JNI_DIR/libproot.so"
patchelf --remove-rpath "$JNI_DIR/libproot.so" || true
chmod 0755 "$JNI_DIR"/*.so

echo "termux-remote-v8" > "$ASSET_DIR/bundle-mode.txt"
echo "==> Done! Lightweight PRoot libs ready (no rootfs inside APK):"
ls -lh "$JNI_DIR"
