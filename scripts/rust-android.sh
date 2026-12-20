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
    ;;
  x86_64-linux-android)
    export CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/${target}30-clang"
    compiler="$CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER"
    ;;
  *) echo "Unsupported target: $target" >&2; exit 2 ;;
esac
"$compiler" --version
cargo build --offline --locked --release --target "$target"
bin="target/$target/release/reignctl"
bash ../../scripts/check-core-elf.sh "$bin" "$target"
# Exercise the Android.bp source entry without Cargo build scripts or generated inputs.
standalone="target/$target/reignctl-rustc"
rustc --edition=2021 --crate-name reignctl --target "$target" -D warnings \
  -C linker="$compiler" -C panic=abort -C opt-level=s src/main.rs -o "$standalone"
bash ../../scripts/check-core-elf.sh "$standalone" "$target"
