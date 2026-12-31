# LittleCat Keyboard 0.2.0

An Android keyboard with the LittleCat living on top of it. Its paws stretch to the keys you press.

[فارسی](README.fa.md)

## Install
1. Download the APK (see below) to the phone (Android 8 or newer) and open it. Allow installing from that source.
2. Open the app, enable the keyboard, then select it.

## Get the APK from GitHub
- Every push to `main`: **Actions** tab → latest run → **Artifacts** → `LittleCatKeyboard-apk`.
- A release: `git tag v0.2.0 && git push origin v0.2.0` attaches the APK to a GitHub Release.

### Keep one signing key (recommended)
Without it each build has a different debug key and Android makes you uninstall before updating.

```bash
keytool -genkeypair -keystore release.jks -alias littlecat -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.jks > release.jks.b64      # macOS: base64 -i release.jks
```
In **Settings → Secrets and variables → Actions** add `KEYSTORE_BASE64` (contents of the .b64 file), `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`littlecat`) and `KEY_PASSWORD`. The artifact then also contains `LittleCatKeyboard-release.apk`; install that one. Keep the keystore backed up and never commit it.

## Build
- Android Studio, or `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
- Without Google Maven (Ubuntu): `apt install aapt apksigner zipalign dalvik-exchange android-sdk-platform-23`, a Kotlin compiler in `KOTLIN_HOME`, then `./build.sh`; tests with `./test.sh`.
- Local release signing: set `RELEASE_KEYSTORE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`, then `./gradlew assembleRelease`. Create a key with `keytool -genkeypair -keystore release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias littlecat`. Never commit it.

Debug APKs from different machines have different keys: uninstall the old one before installing another.

## Status
Logic is unit-tested on a PC. It has had a first hands-on try on one phone; no systematic device testing yet.

## New in 0.2.0
- Transparent area around the cat; optional "peeking head" style; drag or slider to move it, size slider.
- Gboard-style Persian layout and bottom row; drawn key icons.
- Emoji panel with categories, recents and skin tones.
- One-screen settings with visible selection and live preview.
- Key sounds: seven built in or your own file, pitch and volume.
- Space-bar cursor slide, double-space full stop, long-press delay, comma long-press for settings.

## Differences from the original specification
- The keyboard engine is written from scratch; AOSP LatinIME is not used.
- Suggestions: frequency lists, one-edit correction, opt-in next-word learning. No grammar-aware prediction.
- Swipe typing is experimental.
- No clipboard history (paste button only), no separate user-dictionary editor.
- No GIF, sticker or emoji search; emoji look like the phone's own emoji font.
- Only these accessories exist (the desktop ones): 5 hats, 3 glasses, 3 neck items, 3 clothes. Seasonal auto-outfits are not ported.
- Not ported: eye/body proportions, more sounds (petting, interaction), rare easter eggs, high-contrast theme, font scaling.
- Missing tests: anything needing Android (input connection, password fields, lifecycle, orientation).
