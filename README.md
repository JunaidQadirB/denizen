# apk-on-mac

Run Android APKs as native macOS processes on Apple Silicon. No VM, no
emulator, no desktop JVM.

For a Flutter app, the whole program is the Dart AOT snapshot in
`lib/arm64-v8a/libapp.so`. `aom` loads that snapshot straight into a Flutter
engine built for macOS (compressed pointers on, Android snapshots accepted).
A small Objective-C host answers the platform channels the app's Android
plugins expect. No Java runs at all. See [ARCHITECTURE.md](ARCHITECTURE.md).

## Layout

| Path | What |
|---|---|
| `Sources/` | `aom` CLI (Swift): `probe`, `run` |
| `host/` | `aom-host`: window, Metal, input, platform channels (Obj-C) |
| `engine/build.sh` | builds the patched `FlutterEmbedder.framework` |

## Build

Prerequisites: Xcode with the Metal toolchain (`xcodebuild -downloadComponent MetalToolchain`), `ninja` (`brew install ninja`), depot_tools.

```sh
# 1. Engine (once per Flutter version; ~15 GB checkout, needs a case-sensitive APFS volume)
engine/build.sh /Volumes/aom/flutter
# 2. Host + runtime staging
host/build.sh /Volumes/aom/flutter/engine/src/out/mac_release_arm64_aom
# 3. CLI
swift build -c release
```

## Use

```sh
aom probe app.apk     # lane, Flutter version, native libs, channels
aom run app.apk       # launch it
aom install app.apk   # make ~/Applications/<Name>.app (double-click, Spotlight, Dock)
aom list              # installed apps
aom upgrade           # refresh installed apps after updating aom
aom setup             # APK Installer.app: double-click any .apk to install it
```

Keys: Esc is Android Back. Clicks and drags are touches.

## Tests

```sh
tests/e2e.sh app.apk "wait;28,28;wait" out.png   # scripted input + screenshot
swift test                                    # probe (AOM_TEST_APK=app.apk adds a real-APK check)
clang -fobjc-arc -Ihost host/AOMCodec.m host/tests/codec_test.m -framework Foundation -o /tmp/codec_test && /tmp/codec_test
```
