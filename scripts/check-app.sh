#!/usr/bin/env bash
# Validate the compiled manifest, including after product packaging.
set -euo pipefail
app=${1:?application name}
apk=${2:?apk path}
tools="${ANDROID_HOME:?Android SDK required}/build-tools/35.0.0"
case "$app" in
  ReignLauncher)
    pkg=org.reignos.launcher
    activity=HomeActivity
    expected="package: $pkg"$'\n'"uses-permission: name='android.permission.REQUEST_DELETE_PACKAGES'"$'\n'"uses-permission: name='android.permission.MODIFY_AUDIO_SETTINGS'"
    ;;
  ReignMonitor)
    pkg=org.reignos.monitor
    activity=MonitorActivity
    expected="package: $pkg"
    ;;
  *) exit 2 ;;
esac
"$tools/apksigner" verify --verbose "$apk"
"$tools/zipalign" -c -p 4 "$apk"
badging=$("$tools/aapt" dump badging "$apk")
permissions=$("$tools/aapt" dump permissions "$apk")
manifest=$("$tools/aapt" dump xmltree "$apk" AndroidManifest.xml)
[[ "$permissions" == "$expected" ]] || { echo "Unexpected package or permissions for $app" >&2; exit 1; }
grep -Fx "sdkVersion:'29'" <<< "$badging"
grep -Fx "targetSdkVersion:'35'" <<< "$badging"
grep -F "launchable-activity: name='$pkg.$activity'" <<< "$badging"
if [[ "$app" == ReignLauncher ]]; then
    grep -F '"android.intent.category.HOME"' <<< "$manifest"
    # An implicit default can lose to the system's secondary English locale.
    grep -E "^locales: .*'pt(-BR)?'" <<< "$badging"
elif grep -Fq '"android.intent.category.HOME"' <<< "$manifest"; then
    exit 1
fi
