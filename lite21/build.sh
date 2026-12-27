#!/usr/bin/env bash
# Reproducible standalone API 21 build; the modern Gradle graph is not used.
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
android_jar="${ANDROID_JAR:-$sdk/platforms/android-21/android.jar}"
tools="${BUILD_TOOLS:-$sdk/build-tools/36.0.0}"
for p in "$android_jar" "$tools/aapt2" "$tools/d8" "$tools/apksigner" "$tools/zipalign"; do
  [[ -e "$p" ]] || { echo "Missing SDK component: $p" >&2; exit 1; }
done
mkdir -p build/classes build/dex dist
rm -rf build/classes build/dex
mkdir -p build/classes build/dex
"$tools/aapt2" compile --dir res -o build/resources.zip
"$tools/aapt2" link -I "$android_jar" --manifest AndroidManifest.xml \
    --min-sdk-version 21 --target-sdk-version 36 build/resources.zip -o build/resources.apk
find src/main/java -name '*.java' | LC_ALL=C sort > build/sources.txt
# Real API-21 compilation: newer platform APIs cannot type-check accidentally.
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$android_jar" \
    -d build/classes @build/sources.txt
jar cf build/classes.jar -C build/classes .
"$tools/d8" --release --min-api 21 --lib "$android_jar" --output build/dex build/classes.jar
cp build/resources.apk build/unsigned.apk
(cd build/dex && zip -q ../unsigned.apk classes*.dex)
"$tools/zipalign" -f 4 build/unsigned.apk build/aligned.apk
if [[ -n "${LITE21_KEYSTORE:-}" ]]; then
  : "${LITE21_KS_PASS:?set LITE21_KS_PASS}" "${LITE21_KEY_PASS:?set LITE21_KEY_PASS}"
  key="$LITE21_KEYSTORE"; alias="${LITE21_KEY_ALIAS:-lite21}"
else
  # Local test signing only. Keep this key private and outside version control.
  key="build/test-signing.jks"; alias="lite21-test"
  export LITE21_KS_PASS=android LITE21_KEY_PASS=android
  if [[ ! -f "$key" ]];then
    keytool -genkeypair -keystore "$key" -storepass "$LITE21_KS_PASS" -keypass "$LITE21_KEY_PASS" \
      -alias "$alias" -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=PixShaft Lite Test" >/dev/null
  fi
fi
output="dist/PixShaft-Lite-Android5-universal.apk"
"$tools/apksigner" sign --ks "$key" --ks-key-alias "$alias" \
  --ks-pass env:LITE21_KS_PASS --key-pass env:LITE21_KEY_PASS \
  --min-sdk-version 21 --v1-signing-enabled true --v2-signing-enabled true \
  --out "$output" build/aligned.apk
"$tools/apksigner" verify --min-sdk-version 21 --verbose "$output"
"$tools/aapt" dump badging "$output" | grep -E '^(package:|sdkVersion:|targetSdkVersion:|native-code:|uses-permission:|launchable-activity:)'
if unzip -Z1 "$output" | grep -q '^lib/';then echo "Unexpected native ABI library" >&2; exit 1; fi
sha256sum "$output"
