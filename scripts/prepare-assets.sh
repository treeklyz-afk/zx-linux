#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# ZX Linux v7.0.0 — Pure Termux ARM64 Asset Preparation Script
# Downloads & packages:
#   1. Termux PRoot prefix-binder + loaders + libtalloc + libandroid-shmem (arm64-v8a)
#      (Binds app's termux/usr -> /data/data/com.termux/files/usr with ZERO Ubuntu!)
#   2. Official Termux ARM64 bootstrap-aarch64.zip (stored as .bin so AAPT2
#      never alters it) for instant 100% offline native Termux shell!
# ==============================================================================

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JNI_DIR="$ROOT_DIR/app/src/main/jniLibs/arm64-v8a"
ASSET_DIR="$ROOT_DIR/app/src/main/assets/ubuntu"
WORK_DIR="$(mktemp -d -t zxtermux-assets-XXXXXX)"

cleanup() {
    rm -rf "$WORK_DIR"
}
trap cleanup EXIT

mkdir -p "$JNI_DIR" "$ASSET_DIR"

echo "==> Checking host tools (curl, dpkg-deb, patchelf, jq, sha256sum)..."
for tool in curl dpkg-deb jq sha256sum; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "ERROR: Missing required tool: $tool" >&2
        exit 1
    fi
done

if ! command -v patchelf >/dev/null 2>&1; then
    sudo apt-get update -qq && sudo apt-get install -y -qq patchelf
fi

# ------------------------------------------------------------------------------
# 1. Fetch Termux PRoot + runtime libs for prefix-binding /data/data/com.termux
# ------------------------------------------------------------------------------
TERMUX_BASE="https://packages.termux.dev/apt/termux-main"
PACKAGES_INDEX="$WORK_DIR/Packages"

echo "==> Fetching Termux aarch64 package index..."
curl -fsSL "$TERMUX_BASE/dists/stable/main/binary-aarch64/Packages" -o "$PACKAGES_INDEX"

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
    if [[ -z "$rel" ]]; then
        echo "ERROR: Could not locate package '$pkg' in Termux index" >&2
        exit 1
    fi
    local deb="$WORK_DIR/${pkg}.deb"
    echo "    Downloading $pkg ($rel)..."
    curl -fsSL "$TERMUX_BASE/$rel" -o "$deb"
    dpkg-deb -x "$deb" "$WORK_DIR/ext"
}

mkdir -p "$WORK_DIR/ext"
download_and_extract_deb "proot"
download_and_extract_deb "libtalloc"
download_and_extract_deb "libandroid-shmem"

PREFIX_DIR="$WORK_DIR/ext/data/data/com.termux/files/usr"

echo "==> Packaging PRoot prefix-binder libraries into $JNI_DIR..."
cp -f "$PREFIX_DIR/bin/proot" "$JNI_DIR/libproot.so"
cp -f "$PREFIX_DIR/libexec/proot/loader" "$JNI_DIR/libproot-loader.so"
if [[ -f "$PREFIX_DIR/libexec/proot/loader32" ]]; then
    cp -f "$PREFIX_DIR/libexec/proot/loader32" "$JNI_DIR/libproot-loader32.so"
fi

TALLOC_REAL="$(readlink -f "$PREFIX_DIR/lib/libtalloc.so.2")"
cp -f "$TALLOC_REAL" "$JNI_DIR/libtalloc.so"
cp -f "$PREFIX_DIR/lib/libandroid-shmem.so" "$JNI_DIR/libandroid-shmem.so"

patchelf --set-soname libtalloc.so "$JNI_DIR/libtalloc.so"
if patchelf --print-needed "$JNI_DIR/libproot.so" | grep -q "libtalloc.so.2"; then
    patchelf --replace-needed libtalloc.so.2 libtalloc.so "$JNI_DIR/libproot.so"
fi
patchelf --remove-rpath "$JNI_DIR/libproot.so" || true
chmod 0755 "$JNI_DIR"/*.so

echo "==> Verified PRoot ELF dependencies:"
patchelf --print-needed "$JNI_DIR/libproot.so" || true

# ------------------------------------------------------------------------------
# 2. Fetch official Termux bootstrap-aarch64.zip (NO Ubuntu!)
# ------------------------------------------------------------------------------
AUTH_HEADER=()
if [[ -n "${GH_TOKEN:-}" ]]; then
    AUTH_HEADER=(-H "Authorization: Bearer ${GH_TOKEN}" -H "Accept: application/vnd.github+json")
fi

echo "==> Resolving latest official Termux bootstrap-aarch64.zip..."
BOOT_URL="$(curl -fsSL "${AUTH_HEADER[@]}" https://api.github.com/repos/termux/termux-packages/releases/latest 2>/dev/null \
    | jq -r '.assets[] | select(.name == "bootstrap-aarch64.zip") | .browser_download_url' | head -n 1 || true)"

if [[ -z "$BOOT_URL" || "$BOOT_URL" == "null" ]]; then
    BOOT_URL="https://github.com/termux/termux-packages/releases/download/bootstrap-2026.12.27-r1%2Bapt.android-7/bootstrap-aarch64.zip"
fi
echo "    $BOOT_URL"

BOOT_OUT="$ASSET_DIR/termux-bootstrap-aarch64.bin"
rm -f "$ASSET_DIR/ubuntu-rootfs-arm64.bin"
curl -fsSL --retry 3 "$BOOT_URL" -o "$BOOT_OUT"

BOOT_SHA="$(sha256sum "$BOOT_OUT" | awk '{print $1}')"
echo "$BOOT_URL" > "$ASSET_DIR/termux-bootstrap-url.txt"
echo "$BOOT_SHA" > "$ASSET_DIR/termux-bootstrap-sha256.txt"
echo "termux-aarch64" > "$ASSET_DIR/bundle-mode.txt"

echo "==> Bundled Termux bootstrap ready:"
ls -lh "$ASSET_DIR"
echo "    SHA256: $BOOT_SHA"
echo "==> Done! Ready for Gradle assembleDebug"
