#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
android_jar="${ANDROID_JAR:-$sdk/platforms/android-21/android.jar}"
tools="${BUILD_TOOLS:-$sdk/build-tools/36.0.0}"
[[ -f build/classes.jar && -f build/test-signing.jks ]] || { echo "Run build.sh with its local test key first"; exit 1; }
mkdir -p build/test/classes build/test/dex
find test/src -name '*.java' | LC_ALL=C sort > build/test/sources.txt
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$android_jar" -classpath build/classes.jar \
  -d build/test/classes @build/test/sources.txt
jar cf build/test/classes.jar -C build/test/classes .
"$tools/d8" --release --min-api 21 --lib "$android_jar" --classpath build/classes.jar --output build/test/dex build/test/classes.jar
"$tools/aapt2" link -I "$android_jar" --manifest test/AndroidManifest.xml -o build/test/unsigned.apk
(cd build/test/dex && zip -q ../unsigned.apk classes*.dex)
"$tools/zipalign" -f 4 build/test/unsigned.apk build/test/aligned.apk
"$tools/apksigner" sign --ks build/test-signing.jks --ks-key-alias lite21-test --ks-pass pass:android --key-pass pass:android --min-sdk-version 21 --out build/test/runtime-smoke.apk build/test/aligned.apk
"$tools/apksigner" verify --min-sdk-version 21 build/test/runtime-smoke.apk
