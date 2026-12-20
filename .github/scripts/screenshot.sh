#!/usr/bin/env bash
# API 37 r6 can abort guest screencap in the emulator's DMA color buffer.
set -euo pipefail
[[ ${GITHUB_ACTIONS:-} == true && ${RUNNER_ENVIRONMENT:-} == github-hosted ]]
[[ $1 =~ ^[A-Za-z]+$ ]]
adb_emu() { timeout 20 adb -s emulator-5554 "$@"; }
adb_emu emu avd name | tr -d '\r' | grep -Fx "reign_${GITHUB_RUN_ID}_${GITHUB_RUN_ATTEMPT}"
path="$PWD/out/virtual/$1.png"
if [[ "$REIGN_API" == 37 ]]; then
    adb_emu emu screenrecord screenshot "$path" || true
else
    adb_emu exec-out screencap -p > "$path"
fi
if ! file "$path" | grep 'PNG image data'; then
    echo "::warning::Captura indisponível no emulador API $REIGN_API. Verifique o relatório funcional."
    if [[ -e "$path" ]]; then mv "$path" "$RUNNER_TEMP/$1.invalid"; fi
fi
