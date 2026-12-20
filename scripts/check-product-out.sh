#!/usr/bin/env bash
# Read-only checks in the uncompressed product output, before creating images.
set -euo pipefail
out=${1:?ANDROID_PRODUCT_OUT required}
target=${2:?Android Rust target required}
here=$(cd "$(dirname "$0")" && pwd -P)
for app in ReignLauncher ReignMonitor; do
    bash "$here/check-app.sh" "$app" "$out/product/app/$app/$app.apk"
done
bash "$here/check-core-elf.sh" "$out/system/bin/reignctl" "$target"
