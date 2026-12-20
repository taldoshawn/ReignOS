#!/usr/bin/env bash
# Build only from the reviewed checkout previously configured by configure.sh.
set -euo pipefail
src=$(realpath "${1:?kernel source}")
out=$(realpath "${2:?config output}")
here=$(cd "$(dirname "$0")" && pwd -P)
test "$(realpath "$out/source")" = "$src"
python3 "$here/../scripts/kernel.py" --kernel-src "$src"
verify() {
  python3 "$here/../scripts/kernel.py" --config "$out/.config" --baseline "$out/lineage.config"
}
verify
export KBUILD_BUILD_USER=reignos KBUILD_BUILD_HOST=builder KBUILD_BUILD_VERSION=1
KBUILD_BUILD_TIMESTAMP=$(git -C "$src" show -s --format=%cD HEAD)
export KBUILD_BUILD_TIMESTAMP
build=(make -C "$src" O="$out" ARCH=arm64 LLVM=1 LLVM_IAS=1 -j"$(nproc)")
"${build[@]}" kernel/sched/psi.o drivers/block/zram/zram_drv.o fs/f2fs/super.o
file "$out"/{kernel/sched/psi,drivers/block/zram/zram_drv,fs/f2fs/super}.o
verify
if [[ ${3:-} == image ]]; then
  "${build[@]}" Image modules
  verify
  image="$out/arch/arm64/boot/Image"
  test -s "$image"
  readelf -h "$out/vmlinux" | grep -E 'Machine: +AArch64'
  sha256sum "$image"
  find "$out" -name '*.ko' -printf '%f\n' | sort > "$out/compiled-modules.txt"
  wc -l "$out/compiled-modules.txt"
fi
