#!/bin/bash
set -e
cd "$(dirname "$0")"; BT=$HOME/tools/android-14; AJ=$HOME/tools/android-34/android.jar; J=$HOME/tools/jdk/bin; export PATH=$J:$PATH
rm -rf out && mkdir -p out/classes out/dex
$BT/aapt2 link -o out/base.apk --manifest AndroidManifest.xml -I $AJ -A assets --min-sdk-version 26 --target-sdk-version 34
$J/javac -nowarn -source 8 -target 8 -encoding UTF-8 -cp $AJ -d out/classes $(find src -name '*.java') 2>&1 | grep -v -i "warning" || true
$BT/d8 --min-api 26 --lib $AJ --output out/dex $(find out/classes -name '*.class')
cp out/base.apk out/unsigned.apk && (cd out/dex && $J/jar uf ../unsigned.apk classes.dex)
$BT/zipalign -f -p 4 out/unsigned.apk out/aligned.apk
[ -f debug.keystore ] || $J/keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Crib Sonar debug" >/dev/null 2>&1
$BT/apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out out/cribsonar.apk out/aligned.apk
ls -l out/cribsonar.apk
