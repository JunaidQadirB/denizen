# Overnight run, 2026-11-29 (from 03:47 PKT, principal back ~12:00)

Goal: lane F (Flutter APKs) feature-complete and stable. Lane J (Java/Kotlin) stays a
documented plan unless there is time left.

## Queue (done items get a commit hash)
- [x] Notifications: flutter_local_notifications -> UNUserNotificationCenter (show, schedule, cancel)
- [x] App menu bar: Quit, Hide, Edit (Cut/Copy/Paste/Select All), Window; Cmd-Q works
- [x] Lifecycle: flutter/lifecycle resumed/inactive/hidden/paused on focus/minimize/quit
- [x] url_launcher (open links in the browser)
- [x] share_plus (macOS share sheet)
- [x] file_picker -> NSOpenPanel / NSSavePanel
- [x] Quiet plugins: receive_sharing_intent etc. answer "nothing" instead of throwing
- [x] Mouse: hover, right-click, trackpad pan/zoom, mouse back button = Android Back
- [x] Window size/position remembered per app
- [~] llama.cpp substitution (llamadart): wired (macOS dylib from the app's own desktop build + NativeAssetsManifest macos_arm64 mirror); not verified end to end (needs the 400 MB model download in-app)
- [x] Double-click .apk installs it (APK Installer.app + file association)
- [x] Compatibility sweep: Material 3 demo, Animations, Wonderous all run (docs/COMPAT.md)
- [~] Stability: logs to ~/Library/Logs/Denizen, `denizen upgrade`, graceful quit (crash guard pending)
- [x] Lane J plan (ART on darwin) written up: docs/LANE_J.md

## Log
- 04:10 Notifications plugin (plugin registry, DZNotifications). Delivery needs an installed .app.
- 04:10 FOUND: current path_provider_android / shared_preferences_android call Java over JNI
  (package:jni / jnigen, pigeon native interop) instead of channels. Built denizenjni: a fake
  JavaVM/JNIEnv (Java object model, java.lang/util, kotlin.Unit, coroutines, Android Context/File/
  Environment) behind the app's own libdartjni source compiled for macOS. Pigeon-over-JNI calls are
  routed to the existing channel handlers (denizen_pigeon_invoke); byte[] buffers via the host codec.
- 04:10 FOUND: Android vs Apple arm64 varargs ABI broke jnigen's variadic calls (crash). Fixed with
  register-based shims (jni/denizenjni_abi.c) + patched GlobalJniEnv struct.
- 04:10 plugins_test: package_info, shared_preferences (JNI), path_provider (JNI), permissions,
  url_launcher, notifications all ok.
- 04:15 Menu bar, lifecycle, window frame, SIGTERM quit; file_picker (NSOpenPanel sheet verified), share sheet, quiet plugins.
- 04:20 Mouse/trackpad (pan scroll verified on About page). FOUND+FIXED: covered windows get no CADisplayLink ticks -> frames stalled; vsync now falls back to a 20 ms timer.
- 04:30 denizen list/upgrade/setup; APK Installer.app verified end to end; menu bar verified. (Left ~/Applications/aom_counter.app from that test; removal was blocked.)
- 04:30 Dart native assets: engine looks up macos_arm64 in NativeAssetsManifest.json; unpack now mirrors android_arm64 entries. llamadart staged.
- 04:35 SAFETY: e2e tests were sharing the installed apps' data folders. Now isolated via DENIZEN_APPS_DIR (/tmp/denizen-test-apps).
  NOTE FOR JQ: the installed Note A Spend data folder holds test data from tonight (a "Coffee 350" spend). Not deleted.
- 04:40 engine/build-for.sh <rev>: runtime for other Flutter versions (not run; ~1h each). Lane J plan written.
- 04:35 Compat sweep: 3 real apps run. ShaderFix now proves each shader's source by byte-identical recompile (handles packages/material_ui shaders). flutter_display_mode answered. Log redirect only for installed .apps.
- 04:45 Data plugins: sqflite (system SQLite, serial queue), flutter_secure_storage (login keychain; data-protection keychain needs a signed entitlement), connectivity_plus, device_info_plus, vibration. All checks pass.
- 04:55 geolocator (CoreLocation, position stream) and image_picker (gallery panel, camera still) pass.
- 05:05 video_player on AVPlayer (texture registry shared with camera). Network video plays + loops; camera still OK.
