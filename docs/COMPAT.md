# Compatibility log

Unmodified release APKs (arm64) built with Flutter 3.50 (engine 371f772),
run with `denizen` on an M-series MacBook Pro. ✅ = runs and is usable.

| App | Source | Result | Notes |
|---|---|---|---|
| Note A Spend 1.0.24 | Play release APK | ✅ | Impeller; TFLite via substitution; drawer, typing, IME, About; first frame ~300 ms |
| Material 3 demo | flutter/samples | ✅ | Impeller (3 shaders proven + recompiled, incl. material_ui's); first frame 158 ms |
| Animation samples | flutter/samples | ✅ | Impeller; first frame 153 ms |
| Wonderous | gskinnerTeam/flutter-wonderous-app | ✅ | Intro swipes, main screen art; uses libdartjni (fake JVM). Needed flutter_displaymode answered |
| Counter | flutter create | ✅ | |
| aom_camera (camera plugin) | test app | ✅ | Live preview + photo capture (CameraX stand-in) |
| aom_plugins | test app | ✅ | package_info, shared_preferences (JNI), path_provider (JNI), permissions, url_launcher, notifications, file_picker, share, sqflite, flutter_secure_storage (Keychain), connectivity_plus, device_info_plus, geolocator, image_picker (camera + gallery) |
| aom_video (video_player) | test app | ✅ | Network MP4 streams and loops (AVPlayer -> external texture) |
| aom_bench | test app | ✅ | ~120 fps render test on Impeller |

Building the samples needed a fresh `android/` (`flutter create .`) because
their checked-in Gradle setup predates this Flutter. That's unrelated to Denizen.

## F-Droid sweep (2026-12-01)

Every Flutter app on F-Droid with arm64 code: 529 found by reading only each APK's zip
directory over HTTP (`bench/fdroid-flutter/find_flutter.py`), 390 downloaded and probed (under
80 MB), each run headless for 6 s (`run_sweep.sh`). Two runtimes were staged: Flutter 3.50
(engine 371f772) and 3.47.9 (89c39ed). "Draws" means a first frame within 6 s; it does not mean
the app is usable (see the spot checks below).

| | Apps | Share |
|---|---|---|
| Probed | 390 | |
| Exact engine staged | 27 | 7% |
| Same Dart version as a staged engine (new fallback, see below) | 114 | 29% |
| No engine with that Dart version | 249 | 64% |
| Draws a first frame, exact engine | 23 of 27 | |
| Draws a first frame, same-Dart engine | 97 of 114 (76 with no unhandled Dart exception) | |

**Engine versions are the first wall.** The 390 apps use 34 Dart snapshot versions; the most
common 8 cover 74% of apps. Each needs a runtime build (about 20 to 60 min and about 2.8 GB of
build output).

**Same-Dart fallback.** `denizen run` and `install` now use a staged runtime whose Dart VM
has the app's snapshot hash when the exact engine revision isn't staged (the hash is a string
in the engine binary). Flutter patch releases often change the engine but not the Dart VM. It
says so on stderr ("no runtime for engine X; using Y, which has the same Dart version").
Spot checks: Pocket Sense renders its themed UI correctly on the fallback engine, then stops at
an unsupported plugin (sqflite_sqlcipher); Night Drop is blank because its Rust library has no
macOS build.

**What stops apps after they draw**, by count: plugins Denizen has no stand-in for (each app's
own mix: sqflite_sqlcipher, flutter_background_service, home_widget, flutter_fgbg, ...), and
native libraries with no macOS build (Isar, Rust bridges, ffmpeg/mpv, onnxruntime). AndroidX's
`libdatastore_shared_counter.so` ships in 197 apps but is never loaded by the Dart side.

**Fixed from this sweep.**
- shared_preferences on its newest Android plugin: newer pigeon fetches the API object with
  `Registrar().getInstance(suffix)` and wants java.util collections back, not encoded byte[];
  the fake JVM's method lookup now walks interfaces of interfaces (HashSet -> Iterable).
  5 of the 7 exact-engine failures were this.
- `SharedPreferencesAsync` / `SharedPreferencesWithCache` (shared_preferences 2.3+, 19 apps):
  the host answers `SharedPreferencesAsyncApi`, with DataStore as its own store like Android.
