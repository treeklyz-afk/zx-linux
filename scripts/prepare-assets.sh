#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# ZX Linux v8.3.0 — Official Termux ARM64 Bootstrap BUNDLED Directly in APK!
# Bundles:
#   1. PRoot prefix-binder libs (libproot.so, libproot-loader.so, libtalloc.so, libandroid-shmem.so)
#   2. Official Termux ARM64 `bootstrap-aarch64.zip` -> assets/ubuntu/termux-bootstrap-aarch64.bin
# Zero tar download needed! Termux works 100% OFFLINE immediately on first launch.
# ==============================================================================

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JNI_DIR="$ROOT_DIR/app/src/main/jniLibs/arm64-v8a"
ASSET_DIR="$ROOT_DIR/app/src/main/assets/ubuntu"
WORK_DIR="$(mktemp -d -t zx-bundled-termux-XXXXXX)"

cleanup() {
    rm -rf "$WORK_DIR"
}
trap cleanup EXIT

mkdir -p "$JNI_DIR" "$ASSET_DIR"
rm -f "$ASSET_DIR/ubuntu-rootfs-arm64.bin" "$ASSET_DIR"/*.tar* "$ASSET_DIR"/*.zip

echo "==> Checking host tools (curl, dpkg-deb, patchelf, python3)..."
for tool in curl dpkg-deb python3; do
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

echo "==> Downloading latest official Termux ARM64 bootstrap-aarch64.zip directly into APK assets..."
GH_API="https://api.github.com/repos/termux/termux-packages/releases/latest"
AUTH_HEADER=()
if [[ -n "${GH_TOKEN:-}" ]]; then
    AUTH_HEADER=(-H "Authorization: Bearer ${GH_TOKEN}")
fi
BOOT_URL="$(curl -fsSL "${AUTH_HEADER[@]}" -H "Accept: application/vnd.github+json" "$GH_API" \
    | python3 -c 'import json,sys; d=json.load(sys.stdin); print(next(a["browser_download_url"] for a in d.get("assets",[]) if a["name"]=="bootstrap-aarch64.zip"))')"
echo "    $BOOT_URL"
curl -fsSL --retry 3 -L "$BOOT_URL" -o "$ASSET_DIR/termux-bootstrap-aarch64.bin"

# Verify valid ZIP containing bin/bash and bin/pkg
python3 - <<PY
import zipfile
path = "$ASSET_DIR/termux-bootstrap-aarch64.bin"
with zipfile.ZipFile(path) as z:
    names = set(z.namelist())
    assert "bin/bash" in names, "bootstrap missing bin/bash!"
    assert "bin/pkg" in names or "bin/apt" in names, "bootstrap missing pkg/apt!"
    print(f"Verified Termux bootstrap ZIP: {len(names)} entries OK!")
PY

echo "termux-bundled-v8.3" > "$ASSET_DIR/bundle-mode.txt"
echo "==> Done! Bundled Termux ARM64 bootstrap & PRoot libs ready inside APK:"
ls -lh "$JNI_DIR" "$ASSET_DIR"
