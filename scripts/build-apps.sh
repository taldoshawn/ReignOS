#!/usr/bin/env bash
# APKs independentes para emulador. A chave efêmera é destruída a cada execução.
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ -z "${ANDROID_HOME:-}" ]]; then
  export ANDROID_HOME="$PWD/.sdk" JAVA_HOME="$PWD/.sdk/jdk"
  export PATH="$JAVA_HOME/bin:$PATH"
fi
tools="$ANDROID_HOME/build-tools/35.0.0"
android="$ANDROID_HOME/platforms/android-35/android.jar"
test -x "$tools/aapt2" && test -f "$android" || { echo 'Execute scripts/setup-android.sh ou configure ANDROID_HOME' >&2; exit 1; }
umask 077
mkdir -p out/apps
work=$(mktemp -d "$PWD/out/build.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
export REIGN_TEMP_PASS
REIGN_TEMP_PASS=$(openssl rand -hex 24)
keytool -genkeypair -keystore "$work/preview.p12" -storetype PKCS12 -alias preview \
  -storepass:env REIGN_TEMP_PASS -keyalg RSA -keysize 3072 -validity 30 -dname 'CN=ReignOS Emulator'
if (( $# == 0 )); then set -- ReignLauncher ReignMonitor; fi
for app in "$@"; do
  case "$app" in ReignLauncher|ReignMonitor) ;; *) echo 'Aplicativo desconhecido' >&2; exit 2;; esac
  src="packages/apps/$app"
  dest="$work/$app"
  mkdir -p "$dest"/{gen,classes,dex}
  "$tools/aapt2" compile --dir "$src/res" -o "$dest/res.zip"
  "$tools/aapt2" link -o "$dest/base.apk" -I "$android" --manifest "$src/AndroidManifest.xml" \
    --java "$dest/gen" --min-sdk-version 29 --target-sdk-version 35 "$dest/res.zip"
  mapfile -d '' sources < <(find "$src/src" "$dest/gen" -name '*.java' -print0 | sort -z)
  javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$android:$tools/core-lambda-stubs.jar" \
    -d "$dest/classes" "${sources[@]}"
  jar cf "$dest/classes.jar" -C "$dest/classes" .
  "$tools/d8" --release --min-api 29 --lib "$android" --output "$dest/dex" "$dest/classes.jar"
  (cd "$dest/dex" && zip -q -X ../base.apk classes*.dex)
  "$tools/zipalign" -f -p 4 "$dest/base.apk" "$dest/aligned.apk"
  "$tools/apksigner" sign --ks "$work/preview.p12" --ks-pass env:REIGN_TEMP_PASS \
    --v4-signing-enabled false --out "$dest/$app.apk" "$dest/aligned.apk"
  "$tools/apksigner" verify --verbose "$dest/$app.apk"
  "$tools/zipalign" -c -p 4 "$dest/$app.apk"
  "$tools/aapt" dump badging "$dest/$app.apk" | grep -E '^(package:|launchable-activity:|sdkVersion:|targetSdkVersion:)'
  mv "$dest/$app.apk" out/apps/
done
