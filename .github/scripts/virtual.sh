#!/usr/bin/env bash
# Executar apenas em runner descartável do GitHub. Nenhum dispositivo USB é alvo.
set -euo pipefail
[[ ${GITHUB_ACTIONS:-} == true && ${RUNNER_ENVIRONMENT:-} == github-hosted ]] ||
    { echo "Exige runner hospedado do GitHub Actions." >&2; exit 1; }
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
export ANDROID_AVD_HOME="$RUNNER_TEMP/avds"
mkdir -p "$ANDROID_AVD_HOME" out/virtual
case "$REIGN_API" in
    35) ram=4096; platform=android-35; tag=default; rev=2; gpu=swangle ;;
    37) ram=3072; platform=android-37.2; tag=default; rev=8; gpu=swiftshader
        ;;
    *) exit 2 ;;
esac
image="system-images;$platform;$tag;x86_64"
sdkmanager --install emulator "$image"
props="$ANDROID_HOME/system-images/$platform/$tag/x86_64/source.properties"
cat "$props"
grep -Eq "^Pkg.Revision[[:space:]]*=[[:space:]]*${rev}([.]0)*[[:space:]]*$" "$props"
if [[ "$REIGN_API" == 37 && "${REIGN_CANARY:-false}" == true ]]; then
    archive="$RUNNER_TEMP/emulator.zip"
    curl -fsSL --retry 3 https://dl.google.com/android/repository/emulator-linux_x64-17187113.zip -o "$archive"
    echo "93826f2dc759cae027405858ead08001ddbd2180b95ff1cddf9d1a7bb6c95a5a  $archive" | sha256sum -c -
    unzip -q "$archive" -d "$RUNNER_TEMP/pinned"
    export PATH="$RUNNER_TEMP/pinned/emulator:$PATH"
fi
# Pre-build before boot, so tool installation does not distort in-guest sampling.
if [[ "${REIGN_CONTROL:-false}" != true ]]; then
    # O AVD não emula o chipset ARM. Compilar a mesma CLI para seu ABI x86_64.
    export RUSTUP_TOOLCHAIN=1.89.0
    rustup toolchain install "$RUSTUP_TOOLCHAIN" --profile minimal --target x86_64-linux-android
    ndk="$ANDROID_HOME/ndk/29.0.14206865"
    if [[ ! -d $ndk ]]; then sdkmanager --install "ndk;29.0.14206865"; fi
    export ANDROID_NDK_HOME="$ndk"
    bash scripts/rust-android.sh x86_64-linux-android
    cli=/data/local/tmp/reignctl
fi
emulator -version
emulator -accel-check
avd="reign_${GITHUB_RUN_ID}_${GITHUB_RUN_ATTEMPT}"
echo no | avdmanager create avd -n "$avd" -k "$image" -d pixel_6
emu() { timeout 60 adb -s emulator-5554 "$@"; }
adb start-server
emulator -avd "$avd" -port 5554 -no-snapshot -no-window -no-audio -no-boot-anim \
    -gpu "$gpu" -accel on -partition-size 6144 -memory "$ram" -cores 2 >"$RUNNER_TEMP/avd.log" 2>&1 &
pid=$!
verified=no
changed_home=no
cleanup() {
    local status=$?
    trap - EXIT
    if [[ $status -ne 0 ]]; then
        tail -100 "$RUNNER_TEMP/avd.log" | grep -iE 'error|signal|fault|renderer|crash|fatal' | cut -c1-200 || true
    fi
    if [[ $verified == yes && $status -ne 0 ]]; then
        emu shell logcat -b events -d | grep -E 'am_anr|am_crash|am_watchdog' >out/virtual/failure-events.txt || true
        if [[ $changed_home == yes ]]; then
            emu shell cmd package set-home-activity --user current "$original" || true
            emu shell input keyevent KEYCODE_HOME || true
        fi
    fi
    kill "$pid" 2>/dev/null || true
    exit "$status"
}
trap cleanup EXIT
for _ in {1..120}; do
    kill -0 "$pid" || { tail -30 "$RUNNER_TEMP/avd.log"; exit 1; }
    if [[ $(emu shell getprop sys.boot_completed 2>/dev/null | tr -d '\r') == 1 ]]; then
        break
    fi
    sleep 3
done
[[ $(emu shell getprop sys.boot_completed | tr -d '\r') == 1 ]]
[[ $(emu shell getprop ro.kernel.qemu | tr -d '\r') == 1 ]]
emu emu avd name | tr -d '\r' | grep -Fx "$avd"
sdk=$(emu shell getprop ro.build.version.sdk | tr -d '\r')
echo "SDK: $sdk"
[[ "$sdk" == "$REIGN_API" ]]
verified=yes
emu shell settings put system screen_off_timeout 600000
emu shell wm dismiss-keyguard
emu shell getprop ro.hardware.egl
server=$(emu shell pidof system_server)
test -n "$server"
emu shell getprop ro.build.fingerprint | tee out/virtual/fingerprint.txt
emu shell getenforce | tr -d '\r' | grep -Fx 'Enforcing'
emu shell cat /proc/meminfo | grep -E 'MemTotal|MemAvailable'
emu shell df -h /data
check_events() {
    emu shell logcat -b events -d > "$RUNNER_TEMP/events.txt"
    if grep -E 'am_anr|am_crash|am_watchdog' "$RUNNER_TEMP/events.txt"; then
        return 1
    fi
}
if [[ "${REIGN_CONTROL:-false}" == true ]]; then
    echo "AOSP control: launching Settings and returning HOME without ReignOS"
    emu shell am start -W -a android.settings.SETTINGS
    sleep 4
    emu shell dumpsys window displays | grep 'mCurrentFocus' | grep 'com.android.settings/'
    emu shell input keyevent KEYCODE_HOME
    sleep 12
    emu shell logcat -b crash -d > out/virtual/control.log
    grep -E 'Abort message|Fatal signal|TaskSnapshot|mapper.ranchu' out/virtual/control.log || true
    test "$(emu shell pidof system_server)" = "$server"
    if grep -qE 'hasReadColorBufferDma|FATAL EXCEPTION|Fatal signal|Abort message' out/virtual/control.log; then
        exit 1
    fi
    check_events
    echo "Control completed. No ReignOS binaries tested."
    exit 0
fi
emu push reign/core/target/x86_64-linux-android/release/reignctl "$cli"
emu shell chmod 700 "$cli"
emu shell "$cli" snapshot | tee "out/virtual/snapshot.json"
jq -e '.schema == 1 and (.mem_total_kib | type == "number") and .mem_total_kib > 0' "out/virtual/snapshot.json"
home_test=packages/apps/ReignLauncher/tests/virtual.py
if [[ "$REIGN_API" == 35 ]]; then
    original=$(python3 "$home_test" original)
    echo "Initial HOME $original" | tee out/virtual/home.log
    python3 "$home_test" baseline "$original"
fi
for app in ReignLauncher ReignMonitor; do
    emu install "out/apps/$app.apk"
done
for package in org.reignos.launcher org.reignos.monitor; do
    emu shell cmd locale set-app-locales "$package" --user 0 --locales pt-BR
done
if [[ "$REIGN_API" == 35 ]]; then changed_home=yes; fi
emu shell cmd package set-home-activity --user current org.reignos.launcher/.HomeActivity
sleep 10
emu shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME \
    -n org.reignos.launcher/.HomeActivity | tee "$RUNNER_TEMP/start.txt"
grep -q 'Status: ok' "$RUNNER_TEMP/start.txt"
if [[ "$REIGN_API" == 35 ]]; then
    python3 "$home_test" active | tee -a out/virtual/home.log
    bash .github/scripts/screenshot.sh FirstDraw
    emu shell logcat -b crash -d | grep -E 'FATAL EXCEPTION|Fatal signal|Abort message' || true
fi
python3 "$home_test"
if [[ "$REIGN_API" == 35 ]]; then
    python3 "$home_test" restore "$original" | tee -a out/virtual/home.log
    changed_home=no
    [[ $(wc -l < out/virtual/memory/summary.jsonl) == 8 ]]
fi
for dump in out/virtual/Reign{Launcher,Monitor}.frames; do
    emu shell -T "$cli" frames < "$dump" | tee "$dump.json"
    jq -e '.source == "hwui" and .frames > 0' "$dump.json"
done
# A successful activity launch alone does not exclude a subsequent system crash.
sleep 5
test "$(emu shell pidof system_server)" = "$server"
emu shell logcat -d -b crash > "$RUNNER_TEMP/crashes.txt"
if grep -E 'hasReadColorBufferDma|FATAL EXCEPTION|Fatal signal|Abort message' "$RUNNER_TEMP/crashes.txt"; then
    exit 1
fi
check_events
echo "Stable system_server throughout the test"
