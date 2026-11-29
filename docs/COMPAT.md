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
