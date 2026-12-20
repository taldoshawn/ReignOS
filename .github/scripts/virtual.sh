#!/usr/bin/env bash
# Executar apenas em runner descartável do GitHub. Nenhum dispositivo USB é alvo.
set -euo pipefail
[[ ${GITHUB_ACTIONS:-} == true && ${RUNNER_ENVIRONMENT:-} == github-hosted ]] ||
    { echo "Exige runner hospedado do GitHub Actions." >&2; exit 1; }
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
export ANDROID_AVD_HOME="$RUNNER_TEMP/avds"
mkdir -p "$ANDROID_AVD_HOME" out/virtual
case "$REIGN_API" in
    35) platform=android-35; tag=default; rev=2; gpu=swiftshader ;;
    37) platform=android-37.2; tag=default; rev=8; gpu=swiftshader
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
emulator -version
emulator -accel-check
avd="reign_${GITHUB_RUN_ID}_${GITHUB_RUN_ATTEMPT}"
echo no | avdmanager create avd -n "$avd" -k "$image" -d pixel_6
emu() { timeout 60 adb -s emulator-5554 "$@"; }
adb start-server
emulator -avd "$avd" -port 5554 -no-snapshot -no-window -no-audio -no-boot-anim \
    -gpu "$gpu" -accel on -partition-size 6144 -memory 3072 -cores 2 >"$RUNNER_TEMP/avd.log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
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
emu shell settings put system screen_off_timeout 600000
emu shell wm dismiss-keyguard
emu shell getprop ro.hardware.egl
server=$(emu shell pidof system_server)
test -n "$server"
emu shell getprop ro.build.fingerprint
emu shell df -h /data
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
    echo "Control completed. No ReignOS binaries tested."
    exit 0
fi
home_test=packages/apps/ReignLauncher/tests/virtual.py
if [[ "$REIGN_API" == 35 ]]; then
    original=$(python3 "$home_test" original)
    echo "Initial HOME $original" | tee out/virtual/home.log
fi
for app in ReignLauncher ReignMonitor; do
    emu install "out/apps/$app.apk"
done
if [[ "$REIGN_API" == 35 ]]; then
    emu shell cmd locale set-app-locales org.reignos.launcher --user 0 --locales pt-BR
    emu shell cmd locale set-app-locales org.reignos.monitor --user 0 --locales pt-BR
fi
smoke() {
    local app=$1 component=$2
    local package=${component%/*}
    if [[ "$app" == ReignLauncher ]]; then
        emu shell cmd package set-home-activity "$component"
        sleep 10
        emu shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n "$component" | tee "$RUNNER_TEMP/start.txt"
    else
        emu shell am start -W -n "$component" | tee "$RUNNER_TEMP/start.txt"
    fi
    grep -q 'Status: ok' "$RUNNER_TEMP/start.txt"
    sleep 3
    if ! emu shell dumpsys window displays | grep 'mCurrentFocus' | grep -F "$package/"; then
        emu shell logcat -d -b crash -t 40
        return 1
    fi
    emu shell pidof "$package"
    bash .github/scripts/screenshot.sh "$app"
    emu shell dumpsys gfxinfo "$package" framestats > "out/virtual/$app.frames"
    grep -E 'Total frames rendered|Janky frames|percentile:' "out/virtual/$app.frames" || true
    emu shell dumpsys meminfo "$package" | grep -E 'TOTAL PSS|TOTAL RSS'
}
smoke ReignLauncher org.reignos.launcher/.HomeActivity
if [[ "$REIGN_API" == 35 ]]; then
    python3 "$home_test" active | tee -a out/virtual/home.log
fi
python3 "$home_test"
smoke ReignMonitor org.reignos.monitor/.MonitorActivity

# O AVD não emula o chipset ARM. Compilar a mesma CLI para seu ABI x86_64.
export RUSTUP_TOOLCHAIN=1.89.0
rustup toolchain install "$RUSTUP_TOOLCHAIN" --profile minimal --target x86_64-linux-android
ndk="$ANDROID_HOME/ndk/29.0.14206865"
if [[ ! -d $ndk ]]; then sdkmanager --install "ndk;29.0.14206865"; fi
export ANDROID_NDK_HOME="$ndk"
bash scripts/rust-android.sh x86_64-linux-android
cli=/data/local/tmp/reignctl
emu push reign/core/target/x86_64-linux-android/release/reignctl "$cli"
emu shell chmod 700 "$cli"
emu shell "$cli" snapshot | tee "$RUNNER_TEMP/snapshot.json"
jq -e '.schema == 1 and (.mem_total_kib | type == "number") and .mem_total_kib > 0' "$RUNNER_TEMP/snapshot.json"
for dump in out/virtual/*.frames; do
    emu shell -T "$cli" frames < "$dump" | tee "$dump.json"
    jq -e '.source == "hwui" and .frames > 0' "$dump.json"
done
if [[ "$REIGN_API" == 35 ]]; then
    python3 "$home_test" restore "$original" | tee -a out/virtual/home.log
    bash .github/scripts/screenshot.sh RestoredHome
fi
# A successful activity launch alone does not exclude a subsequent system crash.
sleep 5
test "$(emu shell pidof system_server)" = "$server"
emu shell logcat -d -b crash > "$RUNNER_TEMP/crashes.txt"
if grep -E 'hasReadColorBufferDma|FATAL EXCEPTION|Fatal signal|Abort message' "$RUNNER_TEMP/crashes.txt"; then
    exit 1
fi
emu shell logcat -b events -d > "$RUNNER_TEMP/events.txt"
if grep -E 'am_anr|am_crash|am_watchdog' "$RUNNER_TEMP/events.txt"; then
    exit 1
fi
echo "Stable system_server throughout the test"
