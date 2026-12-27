# PixShaft Lite · Android 5.0 · V3 compatibility port

A separate lightweight Android 5.0 compatibility module within the Pixiv-Shaft fork. It is **not** a minSdk override or a downgraded copy of the modern app. The normal upstream app remains unchanged.

## Scope (0.3.0)
 
- Existing Pixiv account login through upstream OAuth PKCE and the system browser; optional local refresh-token import.
- Illustration recommendations, daily ranking, search, public and private bookmark shelves, server bookmark-tag lists with pagination, tag-filtered collections, bookmark detail/edit/delete with explicit visibility and preserved registered tags.
- Advanced illustration search: sort, match target, illustration/manga/ugoira type, aspect ratio, resolution, dates, bookmark ranges and Xusers入り tags, AI modes, exclude bookmarked, tool/language and potential-violation switch. Numeric/AI/type restrictions also have a client fallback. Popular sorting remains subject to the user's actual account entitlement; no premium-account borrowing.
- API21 port of the upstream V3 content recipe: edge-to-edge image-first detail, scrolling overlay toolbar, floating download/bookmark capsule, page count and multi-page controls, secondary immersive viewer with swipe navigation and pinch zoom. Older devices use the upstream design's opaque/translucent scrim fallback instead of unsupported real-time glass/blur. Private collection screens use FLAG_SECURE.
- Static artwork previews, original-image save via the system file picker, bounded images, encrypted local session. No TLS validation bypass. Age filtering defaults to all ages on every fresh launch and logout. The rating control is available on recommendations, ranking, search and bookmark shelves, and in V3 advanced filters. It follows the official x_restrict classification (all ages, all account-visible works, R-18, R-18G, both restricted categories) and marks each result with its category. The same selection is checked again when opening details. It does not modify the account age settings or request otherwise inaccessible works.
 
This is an API21 V3-compatible port, not the complete modern upstream UI or feature set. Still not included: novels, Ugoira playback (static previews only), comments/social/community, author hub, offline bookmark mirror, advanced local library management, premium community features, analytics, AI inference, widgets, background queues, proxy/Cronet/HTTP3, Room/Hilt/MMKV and new hardware glass effects. Live authenticated workflows still require a user account and actual target-device validation.
 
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

Run the instrumentation on an isolated Android 5.0 test device with no personal account. Tests cover activity startup, encrypted vault/PKCE, URL/model validation, private shelf query/tag form, filter mapping/fallback, detail/filter UI startup and classification metadata mapping without contacting Pixiv.

**Validation of 0.3.0:** API 21 compilation, v1 signature and ABI-neutral package verified; installed on the official Android 5.0 x86 emulator with all 7 offline instrumentation tests passing, including age metadata and account-visibility checks. A new local test signing key was used, so builds signed by the previous key require reinstall. Real ARM hardware and authenticated account behavior remain unverified.

**Validation of 0.2.0:** rebuilt against the official API 21 platform JAR, v1-signature and no native libraries verified, installed on official API 21 x86 emulator, all 6 offline instrumentation tests passed. Actual Pixiv account calls, ARM hardware, and full modern V3 visual parity remain unverified.

**Validation of 0.1.0:** the APK installed on an official API 21 x86 emulator; all 3 runtime smoke tests passed. The ARMv7 system image was available, but the current host emulator does not support the legacy ARM32 engine. ARM compatibility is established by the API 21 build and the absence of native libraries, not an ARM hardware run. A real authenticated Pixiv session and ARM-device test remain to be verified.

## Provenance

- [Pixiv-Shaft upstream](https://github.com/CeuiLiSA/Pixiv-Shaft), classic commit `994c5a850a9aaac3661f7fa422c40c4a68922548`, GPL-2.0. Reused `ImageUrlsBean` and `TagsBean` sources; the API routes are based on `app/src/main/java/ceui/pixiv/api/API.kt`.
- [pixiv-login v1.4.1](https://github.com/SoxiaLiSA/pixiv-login/tree/1.4.1), MIT, commit `a4113ef768001122c5cc306d62f6fd0dadae0db0`. OAuth protocol details are adapted to API 21 platform JCA and HTTPS.
- The V3 compatibility UI follows docs/v3-design-philosophy.md, fragment_artwork_v3.xml, view_v3_fab_bar.xml, SearchFilterV3.kt and Pixiv API mappings in API.kt.
- The module is distributed under the upstream GPL-2.0 license; see [LICENSE](LICENSE). Pixiv artwork remains subject to its creators' rights and Pixiv's terms. This is an unofficial client, not affiliated with Pixiv.
