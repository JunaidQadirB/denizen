# Lane J: Java/Kotlin APKs (plan)

Status: J1 done: ART runs dex natively on macOS arm64 ([ART_PORT.md](ART_PORT.md), `art/build-macos.sh`). No Android framework yet. Lane F (Flutter) is what runs apps today.

## What tonight changed about the plan

The fake JVM built for jnigen plugins (`jni/aomjni.m`) is already a small
Java runtime *without bytecode*: an object model, java.lang/java.util,
kotlin.Unit and coroutines, and natively implemented Android classes
(Context, File, Environment). Lane J needs the opposite half, something that
executes `classes.dex`, plus far more of `android.*`.

## Shape

```
classes.dex ──► ART (AOSP, built for darwin-arm64)
                 │  JNI
                 ▼
          android.* framework  ──► thin native layer (Metal, AppKit, AVFoundation …)
          (subset, Java + native)
```

1. **ART on macOS.** AOSP used to build `dalvikvm` for the host. Spike:
   build ART + libcore for darwin-arm64 from a pinned AOSP tag and run a
   hello-world `.dex`. If darwin host support is gone, port the Linux host
   build (ATL runs ART on desktop Linux, which shows the runtime side works
   off-device).
2. **Framework.** Use ATL's approach: reimplement `android.view`,
   `android.widget`, `android.app` and `android.content` in Java on top of a
   native canvas, starting with the classes simple apps touch. Draw through
   Skia/Impeller into the same CAMetalLayer the Flutter lane uses.
3. **Native libraries.** Reuse lane F's substitution (macOS builds by name),
   plus an ELF loader + bionic shim for libs with no macOS build.
4. **Services.** Map binder-backed system services (location, notifications,
   clipboard, camera) onto the macOS stand-ins that already exist for Flutter
   plugins (AOMNotifications, AOMCamera, AOMPermissions).

## Milestones

| # | Pass test |
|---|---|
| J1 | ART runs `HelloWorld.dex` on darwin-arm64 and prints |
| J2 | An Activity with one TextView renders in a Mac window |
| J3 | Buttons, EditText, RecyclerView basics; touch and keyboard |
| J4 | A real F-Droid app (simple, no Play Services) is usable |

## Known hard parts

- Most Play Store apps depend on Google Play Services. Out of scope.
- WebView-based apps need a WebView implementation, which would map to
  WKWebView.
- Compose apps need the full Android UI toolkit plus Skia. That's the
  largest piece and comes after J4.
- Mac.apk's approach (dex → JVM bytecode on HotSpot) works today but costs
  ~17 s of startup. ART-direct should start faster but is more work to bring up.
