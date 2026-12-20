#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
# Disposable API 35 lab only. Never use a USB device or replace installed applications.
set -euo pipefail
cd "$(dirname "$0")/.."
case "${1:-reignlab}" in
    reignlab) avd=reignlab; serial=emulator-5554 ;;
    reignfast) avd=reignfast; serial=emulator-5556 ;;
    *) echo 'Perfil de laboratório inválido.' >&2; exit 2 ;;
esac
emu() { timeout 180 adb -s "$serial" "$@"; }
guard() {
    [[ "$(emu emu avd name | tr -d '\r' | sed -n '1p')" == "$avd" &&
       "$(emu shell getprop ro.kernel.qemu)" == 1 &&
       "$(emu shell getprop ro.build.version.sdk)" == 35 &&
       "$(emu shell getprop ro.product.cpu.abi)" == x86_64 &&
       "$(emu shell getprop sys.boot_completed)" == 1 ]]
}
home() {
    emu shell cmd package resolve-activity --brief --user current -a android.intent.action.MAIN \
        -c android.intent.category.HOME | tr -d '\r' | tail -1
}
capture() {
    local name=$1 package=$2
    for _ in {1..20}; do
        if emu shell dumpsys window displays | grep mCurrentFocus | grep -F "$package/"; then
            sleep 5
            emu exec-out screencap -p > "$dest/$name.png"
            file "$dest/$name.png" | grep 'PNG image data'
            return
        fi
        sleep 2
    done
    return 1
}
guard || { echo 'Esperado AVD descartável do laboratório, Android 35 x86_64 já iniciado.' >&2; exit 1; }
mkdir -p out
dest=$(mktemp -d "$PWD/out/preview.XXXXXXXX")
echo "Capturas em $dest"
for _ in {1..60}; do
    original=$(home)
    if [[ "$original" == com.android.launcher3/* && "$(emu shell settings get secure user_setup_complete)" == 1 ]]; then
        break
    fi
    sleep 2
done
[[ "$(emu shell settings get secure user_setup_complete)" == 1 ]]
[[ "$original" =~ ^com\.android\.launcher3/[a-zA-Z0-9_.]+$ ]] || { echo "HOME inicial inesperada"; exit 1; }
pid=$(emu shell pidof system_server)
[[ "$pid" =~ ^[0-9]+$ ]]
emu shell getprop ro.build.fingerprint > "$dest/fingerprint.txt"
emu shell wm size
emu shell wm density
emu shell settings put system screen_off_timeout 1800000
emu shell input keyevent KEYCODE_WAKEUP
emu shell wm dismiss-keyguard
emu shell pm list packages > "$dest/packages.txt"
if grep -qE '^package:org[.]reignos[.](launcher|monitor)$' "$dest/packages.txt"; then
    echo 'O AVD já contém os aplicativos. Use uma instância nova.' >&2
    exit 1
fi
for app in ReignMonitor ReignLauncher; do
    emu install "out/apps/$app.apk"
done
if [[ -n ${REIGN_LINEAGE_APPS:-} ]]; then
    python3 scripts/lineage_apps.py "$REIGN_LINEAGE_APPS"
    if ! grep -Fxq 'package:com.android.calculator2' "$dest/packages.txt"; then
        emu install "$REIGN_LINEAGE_APPS/ExactCalculator.apk"
    fi
    if ! grep -Fxq 'package:com.android.deskclock' "$dest/packages.txt"; then
        emu install "$REIGN_LINEAGE_APPS/DeskClock.apk"
    fi
fi
emu shell cmd locale set-app-locales org.reignos.launcher --user 0 --locales pt-BR
restore() {
    guard || return 1
    emu shell cmd package set-home-activity --user current "$original" || return 1
    emu shell input keyevent KEYCODE_HOME
    sleep 5
    [[ "$(home)" == "$original" ]]
}
trap 'restore || echo "Verifique a HOME do AVD descartável" >&2' EXIT
emu shell cmd package set-home-activity --user current org.reignos.launcher/.HomeActivity
emu shell input keyevent KEYCODE_HOME
[[ "$(home)" == org.reignos.launcher/* ]]
capture Inicio org.reignos.launcher
emu shell am start -W -n org.reignos.monitor/.MonitorActivity
capture Monitor org.reignos.monitor
for app in launcher monitor; do
    emu shell dumpsys gfxinfo "org.reignos.$app" framestats > "$dest/$app.frames"
done
emu push reign/core/target/x86_64-linux-android/release/reignctl /data/local/tmp/reignctl
emu shell chmod 700 /data/local/tmp/reignctl
emu shell /data/local/tmp/reignctl snapshot > "$dest/snapshot.json"
for file in "$dest"/*.frames; do
    emu shell -T /data/local/tmp/reignctl frames < "$file" > "$file.json"
done
restore
trap - EXIT
capture Original com.android.launcher3
[[ "$(emu shell pidof system_server)" == "$pid" ]]
emu shell logcat -b events -d > "$dest/events.txt"
if grep -E 'am_anr|am_crash|am_watchdog' "$dest/events.txt"; then
    exit 1
fi
emu shell logcat -b crash -d > "$dest/crashes.txt"
if grep -E 'hasReadColorBufferDma|FATAL EXCEPTION|Fatal signal|Abort message' "$dest/crashes.txt"; then
    exit 1
fi
echo "Teste de componentes concluído no AVD. PID do system_server estável."
