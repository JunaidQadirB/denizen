# Denizen

*Android apps, living on your Mac as locals.*

Denizen runs Android apps (APKs) as real native macOS apps on Apple
Silicon. No emulator, no VM, no Android underneath. Like Wine, it answers
what an app expects from its home platform with the Mac's own frameworks,
so each app gets its own icon, Dock entry, menu bar and Spotlight entry.

## How it works

A Flutter APK's real program is the compiled Dart code in
`lib/arm64-v8a/libapp.so`. Denizen loads that code into a Flutter engine
built for macOS. A small native host answers what the app expects from
Android: plugins, permissions, camera, files, keyboard, lifecycle. To you
it's a normal Mac app with its own icon, Dock entry, menu bar and Spotlight
entry.

**Status:** Flutter apps (lane F) work, including your own Note A Spend
release APK and real open-source apps (see [docs/COMPAT.md](docs/COMPAT.md)).
Java/Kotlin apps (lane J) are in progress, running Android's own runtime
(ART) natively on macOS; see [docs/LANE_J.md](docs/LANE_J.md).

## Use

```sh
denizen setup             # once: Denizen Installer.app, then double-click any .apk
denizen install app.apk   # or from the terminal: ~/Applications/<Name>.app
denizen run app.apk       # run without installing
denizen list              # installed apps
denizen upgrade           # refresh installed apps after updating denizen
denizen probe app.apk     # what's inside: lane, Flutter version, native libs, plugins
```

Logs from installed apps go to `~/Library/Logs/Denizen/<package>.log`.
App data lives in `~/Library/Application Support/Denizen/apps/<package>/data`.

### As a device for `flutter run`

```sh
denizen device            # leave running (or `denizen device --install` to start it at login)
flutter run -d denizen    # from your Flutter project, as with an Android emulator
```

`denizen device` speaks adb's device protocol on localhost, so adb lists it (`model:Denizen`) and
`flutter run` treats it as an Android 14 arm64 phone: it builds the APK, `adb install`s it, starts
it, and reads its logcat. Debug builds run in the JIT VM with the VM service on, so hot reload
(`r`), hot restart (`R`), screenshots (`s`) and DevTools work; `--release` runs the AOT build.
Debug needs the debug runtime: `engine/build.sh --debug`, then `host/build.sh <out>/mac_debug_arm64_aom`.
Installed packages and their data live in `~/Library/Application Support/Denizen/device/`.

## What works

| Area | How |
|---|---|
| Rendering | Impeller on Metal (~120 fps on a ProMotion display), Skia fallback. App shaders are recompiled for Metal when their source can be proven byte-identical |
| Speed | First frame ~150–300 ms. Runtime 21 MB framework + small host per app |
| Input | Clicks and drags as touch; trackpad pan/zoom with Flutter's own physics; hover; right-click = long press; mouse Back button and Esc = Android Back |
| Keyboard | Hardware keys to Flutter first, then the macOS input system: IMEs, accents, emoji picker, Cmd-C/V/X/A |
| Mac app | Menu bar (Quit, Hide, Edit, Go Back, Window), Dock icon from the APK, remembered window frame, light/dark mode, Android lifecycle events, clean quit |
| Plugins | shared_preferences, path_provider, sqflite, flutter_secure_storage, package_info, device_info, connectivity, url_launcher, share, file_picker, image_picker, camera (preview + photo), video_player, geolocator, local notifications, permission_handler |
| Modern plugins | jnigen / pigeon "native interop" plugins that call Android Java over JNI run on **denizenjni**, a fake JVM with the Java and Android classes they use |
| Native libraries | Substituted with macOS builds by name (TFLite, llama.cpp); Dart native assets are remapped to macOS |
| Permissions | Real macOS prompts for camera, mic, location, contacts, photos, calendar, notifications |

## What doesn't (yet)

- **Java/Kotlin apps.** Lane J runs them on ART in a Mac window ([docs/LANE_J.md](docs/LANE_J.md)): 330 of 400 small F-Droid apps start (AppCompat, Material, preferences, menus, WebView/Cordova/Capacitor, audio, HTTPS). Apps with Android native libraries (`.so`) don't run, and video frames and GL aren't drawn.
- **Platform views:** WebView, Google Maps and other embedded native views.
- **Google Play Services:** Firebase Auth/Messaging, Play Billing, Maps SDK.
- **Other Flutter versions** need their own engine build (`engine/build-for.sh <rev>`, about an hour each). `denizen probe` shows the revision an APK needs. Built so far: Flutter 3.50 (`371f772`).
- Plugins with no stand-in fail the way a missing plugin does. Most apps cope; some, like Wonderous before its display-mode plugin was added, don't.

## Build from source

Prerequisites: Xcode with the Metal toolchain (`xcodebuild -downloadComponent
MetalToolchain`), `ninja` (`brew install ninja`), and a case-sensitive APFS
volume with ~20 GB for the engine checkout.

```sh
engine/build.sh /Volumes/aom/flutter                                 # patched FlutterEmbedder.framework (once per Flutter version)
host/build.sh /Volumes/aom/flutter/engine/src/out/mac_release_arm64_aom  # host + runtime staging
jni/build.sh                                                         # libdartjni on denizenjni (fake JVM)
swift build -c release                                               # the denizen CLI
```

## Layout

| Path | What |
|---|---|
| `Sources/` | `denizen` CLI (Swift): probe, run, install, upgrade, setup; shader proving; library substitution |
| `host/` | `denizen-host` (Obj-C): window, Metal, vsync, input, keyboard/IME, lifecycle, menu, and the plugin stand-ins |
| `jni/` | denizenjni: a JavaVM/JNIEnv with no Java behind it, plus Android-ABI vararg shims |
| `engine/` | Engine build scripts and the two Dart VM patches |
| `tests/e2e.sh` | Launch an APK, play scripted input, screenshot (isolated test data) |
| `docs/` | Architecture, compatibility log, benchmarks, CameraX wire spec, lane J plan, overnight log |

## Tests

```sh
swift test
clang -fobjc-arc -Ihost host/DZCodec.m host/tests/codec_test.m -framework Foundation -o /tmp/codec_test && /tmp/codec_test
tests/e2e.sh app.apk "wait;28,28;keys:Milk 220;enter" out.png   # taps, drags, keys, IME, trackpad pan
```

Test steps for `--test-input`: `x,y` tap · `x,y>x2,y2` drag · `pan:x,y,dx,dy`
trackpad · `rclick:x,y` · `keys:text` · `backspace` · `marked:text` (IME) ·
`type:text` · `enter` · `esc` · `wait`.
