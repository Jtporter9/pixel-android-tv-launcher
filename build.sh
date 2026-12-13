#!/bin/bash
set -e
cd "$(dirname "$0")"
SDK=$HOME/Library/Android/sdk; BT=$SDK/build-tools/34.0.0; AJ=$SDK/platforms/android-30/android.jar
rm -rf build && mkdir -p build/classes build/dex
[ -f debug.keystore ] || keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Debug" >/dev/null 2>&1
$BT/aapt2 link -o build/base.apk -I $AJ --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 30
javac --release 8 -Xlint:-options -cp $AJ -d build/classes src/dev/tanner/dotlauncher/*.java
$BT/d8 --lib $AJ --output build/dex $(find build/classes -name '*.class')
(cd build/dex && zip -q ../base.apk classes.dex)
$BT/zipalign -f 4 build/base.apk build/aligned.apk
$BT/apksigner sign --ks debug.keystore --ks-pass pass:android --out build/dothome.apk build/aligned.apk
ls -la build/dothome.apk
