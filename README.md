<p align="center">
  <img src="assets/logo/denizen-mark.svg" width="140" alt="Denizen logo: a ribbon D with the Android robot peeking out">
</p>

# Denizen

*Android apps, living on your Mac as locals.*

> **Early and experimental.** Flutter apps work (see [docs/COMPAT.md](docs/COMPAT.md)); Java/Kotlin
> apps don't yet. As a test runner it doesn't replace a real device: run your tests there too
> before a release.

Denizen runs Android apps (APKs) as real native macOS apps on Apple
Silicon. No emulator, no VM, no Android underneath. Like Wine, it answers
what an app expects from its home platform with the Mac's own frameworks,
so each app gets its own icon, Dock entry, menu bar and Spotlight entry.

## A lightweight test runner for Flutter

`denizen test` runs a Flutter project's integration tests on your Mac with no emulator to boot.
Each test app is a plain Mac process, so there is nothing to start first or keep warm.
Local benchmarks, from one run on one Mac (M4 Pro, 24 GB, macOS 26) against a booted
Android Emulator with host GPU, medians of 3 runs:

| | Denizen | Android Emulator |
|---|---|---|
| Boot before the first test | none | 10.2 s cold boot |
| Memory per app | 78–104 MB | 2.6–3.0 GB for the VM |
| Idle CPU (one core = 100%) | about 1% | 9–10% |
| Disk | 31 MB runtime | 5.5 GB emulator and system image, plus the AVD |

Every run starts from a fresh install. Test apps open without taking focus from what you're
typing in (or stay off screen with `-H`), and a narrow panel at the screen's edge shows progress,
each failure, and a screenshot from just before it failed. Denizen is also an adb device, so
`flutter run -d denizen` gives you hot reload the same way. These are local numbers, not
a lab result, so your machine will differ. The method, the raw output and where the emulator wins
(it launches an app faster once booted) are in [docs/BENCHMARKS.md](docs/BENCHMARKS.md), and
`bench/run.sh` reproduces them.
See [Integration tests](#integration-tests) and
[As a device for `flutter run`](#as-a-device-for-flutter-run).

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

## Install

```sh
brew install junaidqadirb/denizen/denizen
```

You need an Apple Silicon Mac on macOS 15 or later, and the Android SDK build-tools (Denizen
reads APK manifests and icons with their `aapt2`; Android Studio or a Flutter setup already has
them). The release carries the runtimes for Flutter 3.50.0, in debug and release builds, so
`flutter run -d denizen` and `denizen test` work with that SDK. Release APKs from other Flutter
versions run when their Dart version matches; anything else needs a runtime built from source
(below). The first `denizen` command copies the runtimes to `~/Library/Application Support/Denizen`.
After `brew upgrade denizen`, run `denizen upgrade` to refresh installed apps.

## Use

```sh
denizen setup             # once: Denizen Installer.app, then double-click any .apk
denizen install app.apk   # or from the terminal: ~/Applications/<Name>.app
denizen run app.apk       # run without installing
denizen list              # installed apps
denizen upgrade           # refresh installed apps after updating denizen
denizen probe app.apk     # what's inside: lane, Flutter version, native libs, plugins
denizen device            # an adb device for `flutter run -d denizen` (see below)
denizen test              # a Flutter project's integration tests, with a results panel (see below)
denizen -v | --version    # version, build time, source commit (and whether to rebuild)
```

Short forms: `ls`, `u`, `s`, `rls` `rsdk` `rb` (runtime list, sdk, build), `d` (device), `t` (test), `ln` (link), and
`-f -j -i -u -b -v -h` for `--force --json --install --uninstall --build --version --help`.
The full names work as well.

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
Each Flutter version needs its engine's runtimes (debug for `flutter run`, release for
`--release`). `denizen runtime sdk` says whether the SDK on your PATH has them, and
`denizen runtime sdk --build` builds the missing ones in the background. If you run first anyway,
the device starts the build itself and `flutter run` says so.
Installed packages and their data live in `~/Library/Application Support/Denizen/device/`.

### Integration tests

```sh
denizen test                                  # every integration_test/*_test.dart
denizen test integration_test/goals_test.dart --dart-define=X=1   # some files, flutter test options
```

<img src="docs/images/denizen-test-panel.png" width="332" alt="The denizen test panel: one file passed, one running, two waiting, with time left">

From a Flutter project, `denizen test` runs `flutter test -d <device> --reporter json` on a
device of its own (`Denizen-test.local:5597`, so a running `denizen device` is left alone), and
shows a narrow panel at the screen's right edge. The panel lists each file, opening to its tests
as they run, with the time left, and each failure's message and a screenshot of the app taken
just before it failed. It has Stop and Rerun failed buttons. The terminal gets the same lines,
and the command exits 1 if anything failed. Test apps open without taking focus from the app
you're typing in, and every run starts from a fresh install. Turn the panel off with
`-n`/`--no-window`, or `DENIZEN_TEST_WINDOW=0` in your environment or the project's `.env`; it is
off when `CI` is set, and `-w`/`--window` turns it back on. `-H`/`--headless` keeps the test apps
off screen. The log and screenshots go to
`build/denizen-test/`.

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
- **Other Flutter versions.** A release APK runs on any staged runtime with the same Dart snapshot version. Otherwise `denizen run` names the engine it needs and `denizen runtime build app.apk` builds it in the background (about an hour and ~4 GB each, from the engine checkout). Built so far: Flutter 3.50 (`371f772`).
- Plugins with no stand-in fail the way a missing plugin does. Most apps cope; some, like Wonderous before its display-mode plugin was added, don't.

## Build from source

Only needed to change Denizen, or to build runtimes for other Flutter versions: the Homebrew
release above is prebuilt (ad-hoc signed, not notarized). You build the engine, the host and
the CLI on your own Mac, once.

### Prerequisites

- An Apple Silicon Mac, Xcode with the Metal toolchain (`xcodebuild -downloadComponent MetalToolchain`), and `ninja` (`brew install ninja`).
- A Flutter SDK and the Android SDK build-tools. Denizen reads APK manifests and icons with `aapt2` (from `$ANDROID_HOME`, else `~/Library/Android/sdk`) and recompiles app shaders with the Flutter SDK's `impellerc` (from `$FLUTTER_ROOT` or your PATH).
- A case-sensitive APFS volume for the Flutter engine checkout: ~20 GB for one version, plus ~4 GB for each extra version. The scripts default to `/Volumes/denizen-src`; pass another path (or set `DENIZEN_ENGINE_ROOT`) to use your own.

### 1. The engine checkout

```sh
diskutil apfs addVolume disk3 "Case-sensitive APFS" denizen-src      # your container may differ: diskutil list
cd /Volumes/denizen-src
git clone https://chromium.googlesource.com/chromium/tools/depot_tools.git
git clone https://github.com/flutter/flutter.git && cd flutter
git checkout <engine revision>                                 # `denizen probe app.apk` prints it; 371f772 is Flutter 3.50
cp engine/scripts/standard.gclient .gclient                    # set download_android_deps to False
PATH=/Volumes/denizen-src/depot_tools:$PATH gclient sync -D --no-history --shallow
```

### 2. Engine, host, JNI and CLI

```sh
engine/build.sh /Volumes/denizen-src/flutter                                     # patched FlutterEmbedder.framework (release)
host/build.sh /Volumes/denizen-src/flutter/engine/src/out/mac_release_arm64_denizen  # denizen-host, staged as a runtime
jni/build.sh                                                             # libdartjni on denizenjni (fake JVM)
swift build -c release                                                   # the denizen CLI
.build/release/denizen link                                              # put `denizen` on your PATH
denizen setup                                                            # optional: Denizen Installer.app
```

For `flutter run -d denizen` with your Flutter SDK (debug and release runtimes for its engine):

```sh
denizen runtime sdk --build     # or engine/build-for.sh --modes release,debug <engine revision>
```

APKs built with another Flutter version need that version's runtime:
`denizen runtime build app.apk` checks the revision out in the same checkout,
builds it in the background and puts the checkout back.

### 3. Optional: Java/Kotlin apps (lane J)

Lane J needs ART built for macOS from android_translation_layer's
`art_standalone` (pinned at `381138f5`), plus cmake, a JDK 17+, Android
build-tools `d8` and Homebrew `lz4 xz icu4c openssl@3`. See
[docs/ART_PORT.md](docs/ART_PORT.md) and [docs/LANE_J.md](docs/LANE_J.md).

```sh
art/build-macos.sh /Volumes/denizen-src/lanej/art_standalone              # ART + libandroidfw
lanej/build-j2.sh  /Volumes/denizen-src/lanej/art_standalone --install    # framework, launcher, tests; installs the runtime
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

## License

Apache License 2.0, see [LICENSE](LICENSE). Bundled third-party code keeps its own license, listed in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
