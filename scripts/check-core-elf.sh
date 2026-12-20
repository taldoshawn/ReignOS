#!/usr/bin/env bash
# Inspect reignctl without executing the target binary.
set -euo pipefail
export LC_ALL=C
bin=${1:?Android reignctl path required}
case "${2:?Android target required}" in
  aarch64-linux-android) machine=AArch64 ;;
  x86_64-linux-android) machine='Advanced Micro Devices X86-64' ;;
  *) exit 2 ;;
esac
header=$(readelf -hW "$bin")
segments=$(readelf -lW "$bin")
dynamic=$(readelf -dW "$bin")
grep -E "Machine: +$machine$" <<< "$header"
grep -F 'Requesting program interpreter: /system/bin/linker64' <<< "$segments"
grep -E 'GNU_STACK +.* RW +0x?[0-9a-f]*$' <<< "$segments"
grep -F 'GNU_RELRO' <<< "$segments"
grep -E '\(FLAGS_1\).*NOW.*PIE' <<< "$dynamic"
grep -F 'Shared library: [libc.so]' <<< "$dynamic"
if grep -Eq '\((TEXTREL|RPATH|RUNPATH)\)' <<< "$dynamic"; then
    echo "Unexpected relocation or library path" >&2
    exit 1
fi
loads=0
while read -r segment rest; do
    [[ "$segment" == LOAD ]] || continue
    alignment=${rest##* }
    [[ "$alignment" =~ ^0x[0-9a-fA-F]+$ && "$rest" != *W*E* ]] || exit 1
    (( alignment >= 16384 && (alignment & (alignment - 1)) == 0 )) || exit 1
    loads=$((loads + 1))
done <<< "$segments"
(( loads > 0 ))
sha256sum "$bin"
