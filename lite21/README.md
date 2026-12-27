# PixShaft Lite · Android 5.0

A separate lightweight Android 5.0 compatibility module within the Pixiv-Shaft fork. It is **not** a minSdk override or a downgraded copy of the modern app. The normal upstream app remains unchanged.

## Scope

- Existing Pixiv account login through the upstream OAuth PKCE protocol and the system browser. Users may alternatively enter their own refresh token locally.
- Artwork recommendations, daily ranking, tag/keyword search, public bookmarks, paging, artwork detail, multi-page still-image browsing, bookmark add/remove and saving original images through Android's file picker.
- A small native Android UI, bounded image loading and an API 21-compatible encrypted token vault. All network connections use HTTPS with the system's normal certificate checks.
- Default display is ordinary non-restricted artwork.

Not included: AI inference, Cronet/HTTP3 or proxy routing, MMKV, Hilt, Room, analytics/crash-reporting SDKs, upstream community or donation services, novels, Ugoira animation, widgets, background queues and cloud sync. The modern upstream layout is not reproduced.

## Architecture and compatibility

- Compiles directly against the official Android API 21 platform JAR; no newer Android platform symbols, manifest-only compatibility flags or Gradle dependency overrides.
- Manifest minSdk 21, targetSdk 36; Java 8 bytecode converted by D8 with min API 21, v1 APK signing for Android 5.
- No JNI or native libraries. The APK is ABI-neutral: it uses Android's managed runtime on 32-bit ARM (including armeabi-v7a), as well as other Android 5-compatible architectures.
- App ID `ceui.pixiv.lite21`, distinct from the normal upstream installation.
- OAuth client protocol values come from upstream's public MIT-licensed `pixiv-login` v1.4.1; no personal account credentials, private service endpoints or proprietary premium-session sharing are included. All user tokens stay local and go only to the official Pixiv API as appropriate.
- An old Android installation may lack modern WebView functionality or current CA certificates. Browser/OAuth and network availability depend on the device's network, browser and trust store. TLS validation is not disabled. Prefer an updated, compatible browser and OS where possible.

## Build

Install a full JDK 21, Android SDK Platform 21, Android Build Tools 36.0.0 and the standard `zip`/`unzip` utilities.

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
./lite21/build.sh
```

The build also accepts explicit `ANDROID_JAR` and `BUILD_TOOLS` paths. Output is `lite21/dist/PixShaft-Lite-Android5-universal.apk`.

The default build creates a local test signing key under `lite21/build/`. For real distribution or future in-place updates, use a persistent private signing key:

```bash
export LITE21_KEYSTORE=/secure/path/release.jks
export LITE21_KEY_ALIAS=release
# Set LITE21_KS_PASS and LITE21_KEY_PASS securely; don't commit them.
./lite21/build.sh
```

The test key and production credentials are not included in source or APK downloads.

## Validation

```bash
./lite21/build-test.sh
adb install -r lite21/dist/PixShaft-Lite-Android5-universal.apk
adb install -r lite21/build/test/runtime-smoke.apk
adb shell am instrument -w ceui.pixiv.lite21.test/android.test.InstrumentationTestRunner
```

Run the instrumentation on an isolated Android 5.0 test device with no personal account. Tests cover activity startup, encrypted vault/PKCE and URL/model validation without contacting Pixiv.

**Validation of 0.1.0:** the APK installed on an official API 21 x86 emulator; all 3 runtime smoke tests passed. The ARMv7 system image was available, but the current host emulator does not support the legacy ARM32 engine. ARM compatibility is established by the API 21 build and the absence of native libraries, not an ARM hardware run. A real authenticated Pixiv session and ARM-device test remain to be verified.

## Provenance

- [Pixiv-Shaft upstream](https://github.com/CeuiLiSA/Pixiv-Shaft), classic commit `994c5a850a9aaac3661f7fa422c40c4a68922548`, GPL-2.0. Reused `ImageUrlsBean` and `TagsBean` sources; the API routes are based on `app/src/main/java/ceui/pixiv/api/API.kt`.
- [pixiv-login v1.4.1](https://github.com/SoxiaLiSA/pixiv-login/tree/1.4.1), MIT, commit `a4113ef768001122c5cc306d62f6fd0dadae0db0`. OAuth protocol details are adapted to API 21 platform JCA and HTTPS.
- The module is distributed under the upstream GPL-2.0 license; see [LICENSE](LICENSE). Pixiv artwork remains subject to its creators' rights and Pixiv's terms. This is an unofficial client, not affiliated with Pixiv.
