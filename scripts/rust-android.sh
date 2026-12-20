#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
set -euo pipefail
cd "$(dirname "$0")/../reign/core"
export CARGO_TARGET_DIR="$PWD/target"
export LC_ALL=C
ndk="${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to a Linux Android NDK r29 installation}"
target="${1:-aarch64-linux-android}"
case "$target" in
  aarch64-linux-android)
    export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/${target}30-clang"
    compiler="$CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER"
    machine=AArch64
    ;;
  x86_64-linux-android)
    export CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/${target}30-clang"
    compiler="$CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER"
    machine="Advanced Micro Devices X86-64"
    ;;
  *) echo "Unsupported target: $target" >&2; exit 2 ;;
esac
"$compiler" --version
cargo build --offline --locked --release --target "$target"
bin="target/$target/release/reignctl"
readelf -h "$bin" | grep -E "Machine: +$machine"
readelf -lW "$bin" | grep -F 'Requesting program interpreter: /system/bin/linker64'
readelf -d "$bin" | grep -F 'Shared library: [libc.so]'
sha256sum "$bin"
