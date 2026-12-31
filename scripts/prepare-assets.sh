#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# ZX Linux — Offline Asset & PRoot Preparation Script
# Downloads & verifies:
#   1. Termux PRoot + loaders + libtalloc + libandroid-shmem (arm64-v8a / aarch64)
#      Patches DT_SONAME / DT_NEEDED (libtalloc.so.2 -> libtalloc.so) so Android's
#      APK jniLibs packager includes every required shared library cleanly.
#   2. Official Ubuntu 24.04 LTS Base ARM64 rootfs tarball (SHA256 verified)
#      placed at app/src/main/assets/ubuntu/ubuntu-rootfs-arm64.tar.gz
#
# Usage:
#   bash scripts/prepare-assets.sh [standard|minimal]
# ==============================================================================

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JNI_DIR="$ROOT_DIR/app/src/main/jniLibs/arm64-v8a"
ASSET_DIR="$ROOT_DIR/app/src/main/assets/ubuntu"
WORK_DIR="$(mktemp -d -t zxlinux-assets-XXXXXX)"
BUNDLE_MODE="${1:-standard}"

cleanup() {
    rm -rf "$WORK_DIR"
}
trap cleanup EXIT

mkdir -p "$JNI_DIR" "$ASSET_DIR"

echo "==> Checking required host tools (curl, dpkg-deb, patchelf, sha256sum)..."
for tool in curl dpkg-deb sha256sum; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "ERROR: Missing required tool: $tool" >&2
        exit 1
    fi
done

if ! command -v patchelf >/dev/null 2>&1; then
    echo "WARN: patchelf not found; attempting to install via apt-get..."
    sudo apt-get update -qq && sudo apt-get install -y -qq patchelf
fi

# ------------------------------------------------------------------------------
# 1. Fetch Termux PRoot + dependencies for aarch64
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

echo "==> Packaging PRoot runtime libraries into $JNI_DIR..."
cp -f "$PREFIX_DIR/bin/proot" "$JNI_DIR/libproot.so"
cp -f "$PREFIX_DIR/libexec/proot/loader" "$JNI_DIR/libproot-loader.so"
if [[ -f "$PREFIX_DIR/libexec/proot/loader32" ]]; then
    cp -f "$PREFIX_DIR/libexec/proot/loader32" "$JNI_DIR/libproot-loader32.so"
fi

# Resolve libtalloc real file (e.g. libtalloc.so.2.6.0)
TALLOC_REAL="$(readlink -f "$PREFIX_DIR/lib/libtalloc.so.2")"
cp -f "$TALLOC_REAL" "$JNI_DIR/libtalloc.so"
cp -f "$PREFIX_DIR/lib/libandroid-shmem.so" "$JNI_DIR/libandroid-shmem.so"

# Patch SONAME / DT_NEEDED so Android's jniLibs loader finds libtalloc.so (not .so.2)
echo "==> Patching ELF headers for Android Bionic / jniLibs..."
patchelf --set-soname libtalloc.so "$JNI_DIR/libtalloc.so"
if patchelf --print-needed "$JNI_DIR/libproot.so" | grep -q "libtalloc.so.2"; then
    patchelf --replace-needed libtalloc.so.2 libtalloc.so "$JNI_DIR/libproot.so"
fi
patchelf --remove-rpath "$JNI_DIR/libproot.so" || true

chmod 0755 "$JNI_DIR"/*.so

echo "==> Verified PRoot ELF dependencies:"
patchelf --print-needed "$JNI_DIR/libproot.so" || true
ls -lh "$JNI_DIR"

# ------------------------------------------------------------------------------
# 2. Fetch official Ubuntu 24.04 LTS Base ARM64 rootfs tarball
# ------------------------------------------------------------------------------
UBUNTU_BASE_URL="https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release"
SUMS_FILE="$WORK_DIR/SHA256SUMS"
ROOTFS_OUT="$ASSET_DIR/ubuntu-rootfs-arm64.tar.gz"

echo "==> Resolving latest Ubuntu 24.04 LTS ARM64 base release..."
curl -fsSL "$UBUNTU_BASE_URL/SHA256SUMS" -o "$SUMS_FILE"

LATEST_LINE="$(grep 'ubuntu-base-24\.04\.[0-9]*-base-arm64\.tar\.gz' "$SUMS_FILE" | sort -V | tail -n 1)"
if [[ -z "$LATEST_LINE" ]]; then
    echo "ERROR: Could not find ubuntu-base-24.04.x-base-arm64.tar.gz in SHA256SUMS" >&2
    exit 1
fi

EXPECTED_SHA="$(echo "$LATEST_LINE" | awk '{print $1}')"
TARBALL_NAME="$(echo "$LATEST_LINE" | awk '{print $2}' | tr -d '*')"

echo "    Downloading $TARBALL_NAME..."
curl -fsSL "$UBUNTU_BASE_URL/$TARBALL_NAME" -o "$WORK_DIR/$TARBALL_NAME"

echo "    Verifying SHA256 checksum..."
ACTUAL_SHA="$(sha256sum "$WORK_DIR/$TARBALL_NAME" | awk '{print $1}')"
if [[ "$ACTUAL_SHA" != "$EXPECTED_SHA" ]]; then
    echo "ERROR: SHA256 mismatch! Expected $EXPECTED_SHA, got $ACTUAL_SHA" >&2
    exit 1
fi
echo "    SHA256 OK: $ACTUAL_SHA"

cp -f "$WORK_DIR/$TARBALL_NAME" "$ROOTFS_OUT"
echo "$TARBALL_NAME" > "$ASSET_DIR/rootfs-version.txt"
echo "$ACTUAL_SHA" > "$ASSET_DIR/rootfs-sha256.txt"
echo "$BUNDLE_MODE" > "$ASSET_DIR/bundle-mode.txt"

echo "==> Bundled Ubuntu rootfs ready:"
ls -lh "$ASSET_DIR"
echo "==> Done! Ready for ./gradlew assembleDebug"
