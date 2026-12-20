#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
# Configure a trusted kernel source tree. Never build or flash boot images here.
set -euo pipefail
if [[ $# -ne 2 ]]; then
    echo "Uso: $0 DIRETORIO_DO_KERNEL NOVO_DIRETORIO_DE_SAIDA" >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd -P)
source_dir=$(cd -- "$1" && pwd -P)
check="$here/../scripts/kernel.py"
python3 "$check" --kernel-src "$source_dir"
mkdir -- "$2"
out=$(cd -- "$2" && pwd -P)
unset KCONFIG_CONFIG KCONFIG_ALLCONFIG KBUILD_KCONFIG KBUILD_OUTPUT MAKEFLAGS
kmake=(make -j1 -C "$source_dir" O="$out" ARCH=arm64 LLVM=1)
"${kmake[@]}" vendor/holi-qgki_defconfig \
    vendor/ext_config/lineage_moto-holi.config \
    vendor/ext_config/moto-holi-fogos.config
cp "$out/.config" "$out/lineage.config"
(cd "$out" && bash "$source_dir/scripts/kconfig/merge_config.sh" -m .config "$here/reign-fogos.config")
"${kmake[@]}" olddefconfig
python3 "$check" --config "$out/.config" --baseline "$out/lineage.config"
