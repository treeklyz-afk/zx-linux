This directory holds the bundled Ubuntu 24.04 LTS ARM64 rootfs archive:
  ubuntu-rootfs-arm64.bin (gzip-compressed tar, named .bin so AAPT2 does not auto-gunzip it)

It is automatically downloaded, SHA256-verified, and bundled during GitHub Actions
APK builds by scripts/prepare-assets.sh. You can also run scripts/prepare-assets.sh
locally before building with gradle assembleDebug.
