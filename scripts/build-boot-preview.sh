#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
# Standalone test fixture without permissions. Nothing is installed here.
set -euo pipefail
cd "$(dirname "$0")/.."
umask 077
mkdir -p out/virtual
work=$(mktemp -d "$PWD/out/preview.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
tools="${ANDROID_HOME:?}/build-tools/35.0.0"
android="$ANDROID_HOME/platforms/android-35/android.jar"
mkdir "$work"/{assets,classes,dex}
java -Xmx256m -Djava.awt.headless=true scripts/BootAnimation.java "$work/assets/bootanimation.zip"
cat > "$work/AndroidManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="org.reignos.bootpreview">
    <application android:theme="@android:style/Theme.Material.NoActionBar.Fullscreen"
        android:allowBackup="false" android:usesCleartextTraffic="false">
        <activity android:name=".BootPreview" android:exported="true" android:excludeFromRecents="true"/>
    </application>
</manifest>
XML
"$tools/aapt2" link -I "$android" --manifest "$work/AndroidManifest.xml" --min-sdk-version 35 \
  --target-sdk-version 35 -A "$work/assets" -o "$work/base.apk"
javac -source 8 -target 8 -bootclasspath "$android:$tools/core-lambda-stubs.jar" -d "$work/classes" scripts/BootPreview.java
jar cf "$work/classes.jar" -C "$work/classes" .
"$tools/d8" --release --min-api 35 --lib "$android" --output "$work/dex" "$work/classes.jar"
(cd "$work/dex" && zip -q -X ../base.apk classes.dex)
"$tools/zipalign" -f -p 4 "$work/base.apk" "$work/aligned.apk"
export REIGN_PREVIEW_PASS
REIGN_PREVIEW_PASS=$(openssl rand -hex 24)
keytool -genkeypair -keystore "$work/temp.p12" -storetype PKCS12 -alias preview \
  -storepass:env REIGN_PREVIEW_PASS -keyalg RSA -keysize 3072 -validity 2 -dname 'CN=ReignOS Boot Test'
"$tools/apksigner" sign --ks "$work/temp.p12" --ks-pass env:REIGN_PREVIEW_PASS \
  --v4-signing-enabled false --out "$work/preview.apk" "$work/aligned.apk"
"$tools/apksigner" verify "$work/preview.apk"
unzip -p "$work/preview.apk" assets/bootanimation.zip | cmp - "$work/assets/bootanimation.zip"
mv "$work/assets/bootanimation.zip" out/virtual/bootanimation.zip
mv "$work/preview.apk" out/boot-preview.apk
