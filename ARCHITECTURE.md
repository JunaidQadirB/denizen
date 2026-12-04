# Denizen — architecture

The thinnest layer that runs Android APKs as native macOS processes on Apple
Silicon. No VM, no Linux kernel, no emulator, no desktop JVM.

## Status (2026-11-28)

Lane F works. Note A Spend 1.0.24, the unmodified Play release APK, runs
as `~/Applications/Note A Spend.app`.

| # | Milestone | Result |
|---|---|---|
| M0 | Probe | ✅ `denizen probe` reads lane, snapshot, engine rev, libs, channels in <1 s |
| M1 | Custom engine | ✅ FlutterEmbedder.framework, rev 371f772, compressed pointers, 2 patches |
| M2 | Android-built hello world | ✅ counter APK renders, 3 scripted taps → 3 |
| M3 | Channels | ✅ shared_preferences, path_provider, local_auth (stub), package_info, clipboard, textinput, mousecursor |
| M4 | Note A Spend boots | ✅ first frame 300–520 ms (Mac.apk ~17 s); **drawer opens with every item** |
| M5 | Native libs | ✅ TFLite via substitution: "Milk 220" → Grocery · Food at 0.998. ⏳ llama.cpp not yet |
| M6 | Packaging | ✅ `denizen install` → signed .app with APK icon, launches via LaunchServices, in Spotlight |
| M7 | Lane J spike (ART) | not started |

Size: runtime 21 MB framework + 124 KB host (Mac.apk: 164 MB runtime).

### What we learned building it

- **Snapshot hash:** Dart's snapshot version is an md5 over VM source
  files, `dart.cc` included. Patching `dart.cc` changed the hash, and every
  stock snapshot was then rejected ("Wrong full snapshot version"). Fix:
  `engine/patch_make_version.py` hashes `dart.cc` as if unpatched.
- `Platform.isAndroid` is a compile-time constant in an Android AOT
  snapshot, so apps choose their Android plugin code by themselves.
- Release APKs obfuscate resource names (`res/BW.xml`). The launcher icon
  is resolved through aapt2's resource table.

### Known gaps

- Unanswered channels (the app copes): local_notifications,
  receive_sharing_intent, file_picker, the app's own
  `com.jerboahq.noteaspend/*` Java channels.
- llama.cpp (`libllamadart`) has no substitute yet, so smart titles are off.
- Keyboard: done. Hardware keys go to Flutter first (FlutterEngineSendKeyEvent,
  with keymaps vendored from Flutter's macOS embedding); unhandled keys go
  through NSTextInputClient, so IMEs, accents, dead keys and the emoji
  picker work, with composing text. Cmd-C/V/X/A are handled by the host,
  because an Android snapshot maps copy and paste to Ctrl.
- Rendering: Impeller (Metal) when every app shader can be recompiled for
  Metal (framework shaders always can), otherwise Skia. Frames are paced by
  a CADisplayLink at up to 120 Hz.
- No hover or right-click yet.
- Camera: preview works (CameraX stand-in, docs/camerax-0.7.6-wire-spec.md);
  photo capture and video recording are not built yet.
- The engine tree lives on the `denizen` disk image
  (`/Volumes/JQ128GB/denizen-src.sparsebundle`). It's only needed to rebuild the
  engine; installed apps run without it.

## Why another one

Mac.apk (github.com/kksimp/Mac.apk, AGPL-3.0, alpha) already runs APKs
without a VM. We tested it with Note A Spend (Flutter) on 2026-11-28:

| Finding | Evidence (Mac.apk boot-clock log) |
|---|---|
| ~17 s to interactive | 4.5 s before `main()`, JVM create 2.4 s, bionic shim 1.5 s, Resources→AWT ~5.8 s |
| Drawer opens but its contents never paint | screenshot: panel + scrim drawn, panel empty; no Flutter error logged |
| TFLite dead | `dlsym(RTLD_DEFAULT, __macapk_arm64_TfLiteModelCreate): symbol not found` |
| Input and frame rate fine | taps land at correct coords, ~120 fps |

Its cost comes from the stack, not from bugs: DEX → JVM bytecode → HotSpot,
plus a reimplemented Android framework drawn through AWT. For a Flutter app
almost none of that is needed, because the framework, rendering and
business logic all live in native code.

We study Mac.apk's behaviour and logs. We never copy its code, so our license
stays our own choice.

## The core idea: two lanes, Flutter first

```
             ┌──────────── APK ────────────┐
             │                              │
   Flutter app (libapp.so)        Java/Kotlin View app (classes.dex)
             │                              │
   Lane F: Dart AOT snapshot      Lane J: real ART + libcore
   in our own macOS Flutter       + thin android.* framework
   engine. No Java at all.        (later, ATL-style)
             │                              │
             └──── shared: ELF loader, bionic→libSystem shim,
                   lib substitution, Metal/ANGLE, .app wrapper
```

### Lane F: the Flutter fast path (v1)

A Flutter APK's real program is `lib/arm64-v8a/libapp.so`, an ELF file
holding the Dart AOT snapshot: machine code plus a heap image.
`libflutter.so` is the engine, and the Java side is a thin embedding that
mostly forwards platform channels.

So Lane F throws away `libflutter.so` and all the Java, and loads `libapp.so`
straight into **our own build of the macOS Flutter engine at the same
revision**. Plugins that talked to Java get native macOS handlers on the
same channel names.

**Verified tonight** (Note A Spend 1.0.24, Flutter 3.50.0, engine 371f772):

- `libapp.so`: `ELF 64-bit LSB shared object, ARM aarch64`, snapshot hash
  `6b959e9909a17b8e29b0663a6d99e646`, features
  `product … arm64 android compressed-pointers`.
- The stock macOS release engine (`FlutterMacOS`, same SDK) carries the
  **same snapshot hash** `6b959e99…`, so it's the same Dart VM version.
- But it's built **`no-compressed-pointers`**, so the stock engine will reject
  the Android snapshot. Hence our own engine build.

**What the custom engine needs** (unverified until M1):

1. Same engine revision as the APK's Flutter version. We read the snapshot
   hash from `libapp.so` and keep one engine build per hash.
2. `dart_use_compressed_pointers = true` for macOS arm64.
3. Snapshot features check: accept the `android` OS tag (a patch in
   `runtime/vm` snapshot verification).
4. Load an ELF snapshot on Darwin through Dart's own ELF loader
   (`runtime/bin/elf_loader.cc`, used by the precompiled runtime), not `dlopen`.
5. `Platform.operatingSystem` must report `android`. Federated plugin
   registration (`DartPluginRegistrant`) picks implementations by platform at
   runtime, and only the Android ones are compiled into the snapshot.

**ABI risks** (unverified):

- Dart reserves x18 on arm64, so Apple's platform register is safe as far as
  Dart code goes. Needs confirming at this revision.
- FFI trampolines are compiled for Android AAPCS64. Apple's arm64 ABI packs
  stack arguments differently and passes variadics on the stack. Calls with
  ≤8 integer/float args and no variadics should match. Anything else needs a
  thunk.

### Native libraries: substitute first, load second

Note A Spend ships TFLite (`libtensorflowlite_jni.so`), llama.cpp (`libllama*.so`,
`libggml*.so`) and a datastore lib, all Android ELF objects.

1. **Substitution (thinnest):** map a known Android lib to a macOS build of
   the same library. When Dart FFI calls `DynamicLibrary.open("libtensorflowlite_jni.so")`,
   it gets `libtensorflowlite_c.dylib`, built for macOS. Symbols resolve by
   name, with zero emulation. This is exactly where Mac.apk failed.
2. **ELF loading (fallback):** for libs without a macOS build, an ELF loader
   plus a bionic→libSystem shim: TLS slot layout, `errno`, `pthread`, a syscall
   subset, `/proc/self/*` remaps. This is shared with Lane J.

### Platform channels

Each Android plugin in the snapshot speaks a channel. Pigeon names are
visible in `libapp.so` strings, for example
`dev.flutter.pigeon.shared_preferences_android.SharedPreferencesApi.remove`.
We implement each one natively on macOS (Swift), keeping the Android wire
format. Start with the set Note A Spend uses: shared_preferences,
path_provider, url_launcher, plus whatever the M3 scan finds.

### Lane J: Java/Kotlin apps (v2)

Real ART (from AOSP) built for darwin-arm64, with libcore, plus a thin
reimplementation of `android.*` that draws through the same Metal/ANGLE
surface. ATL (Android Translation Layer, Linux) proves the ART+libcore model
works; its GTK framework does not port as-is. Unverified: whether AOSP still
builds ART for a darwin host (it historically did). That's the first spike of
Lane J. Out of scope until Lane F ships.

## Packaging

Each APK becomes `/Applications/<Name>.app`: icon and name from the APK, a
small launcher, our shared runtime in `~/Library/Application Support/Denizen/`,
and app data in the usual Mac places. Double-click an `.apk` to install.

## Milestones

Each one has a pass test. Stop and rethink if a test fails.

| # | Milestone | Pass test |
|---|---|---|
| M0 | Snapshot probe tool | `denizen probe app.apk` prints lane (F/J), snapshot hash, features, Flutter version, native libs, plugin channels. Correct on Note A Spend. |
| M1 | Custom engine builds | macOS engine at rev 371f772 with compressed pointers + ELF snapshot loading, built and linked into a bare macOS runner. |
| M2 | Hello world, Android-built | A counter app built with `flutter build apk` runs on macOS in our runner from its `libapp.so`. Taps work. |
| M3 | Channels | shared_preferences + path_provider + url_launcher work for that app. Unhandled channels log by name. |
| M4 | Note A Spend boots | Home screen renders. **Drawer opens with all items.** Time to first frame < 2 s (Mac.apk: ~17 s). |
| M5 | Native libs | TFLite via substitution: auto-categorise works. llama via substitution or ELF loader. |
| M6 | Packaging | Double-click APK → `.app` in /Applications with icon, appears in Spotlight, launches. |
| M7 | Lane J spike | ART runs a hello-world `.dex` on darwin-arm64. |

## Known constraints

- **Disk:** an engine checkout plus build needs roughly 30–40 GB (estimate).
  This Mac had 42 GB free on 2026-11-28 (96% full). Free space first, or
  use an external disk for the engine tree.
- **Engine per Flutter version:** each APK's snapshot needs its exact engine
  revision. v1 supports the versions we build. A cache of prebuilt engines
  comes later.
- **Obfuscated or split-AOT apps:** expect breakage. v1 targets plain release
  builds.
- **Out of scope for v1:** Google Play Services, Play Billing, DRM, games
  with custom Vulkan engines, 32-bit-only APKs.
