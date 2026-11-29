# Lane J: Java/Kotlin APKs

Status:
- **J1 done:** ART runs dex natively on macOS arm64 ([ART_PORT.md](ART_PORT.md), `art/build-macos.sh`).
- **J2 done:** an APK's Activity inflates a layout and draws a TextView in a Mac window, as one native process.
- **Real apps:** lane F (Flutter) is still what runs them.

## J2: an Activity in a Mac window

![The J2 test app in its Mac window](images/lane-j2-hello.png)

That is `lanej/testapp`, built into `hello.apk` (12 KB) by the Android SDK
(aapt2, javac against `android-35/android.jar`, d8, apksigner). Its
`MainActivity` calls `setContentView(R.layout.main)` (a `LinearLayout` with two
`TextView`s, a `@string` resource, padding in dp, sizes in sp, colors) and then
`findViewById(R.id.status).setText(...)`. The window title is the app's
`android:label`.

```sh
art/build-macos.sh /Volumes/aom/lanej/art_standalone      # ART + libandroidfw
lanej/build-j2.sh  /Volumes/aom/lanej/art_standalone      # framework, launcher, APK, tests
out-macos/bin/aom-art hello.apk                            # or: aom run hello.apk
aom install hello.apk                                      # ~/Applications/Hello ART.app (needs build-j2.sh --install)
```

**How it runs.** One process: `aom-art` ([lanej/launcher/aom_art.mm](../lanej/launcher/aom_art.mm)).

1. It calls `JNI_CreateJavaVM` with core-oj, core-libart and our framework jar as the boot class path and the APK as the class path.
2. It registers the framework's natives.
3. It calls `android.app.ActivityThread.main` on the main thread, which is also AppKit's.
4. ActivityThread reads `AndroidManifest.xml` from the APK and finds the MAIN/LAUNCHER activity.
5. It creates the `Application` and the `Activity`, then runs `onCreate`, `onStart` and `onResume`.
6. It runs the macOS event loop. Closing the window or pressing Cmd-Q gives `onPause`, `onStop` and `onDestroy`, then a normal return and exit 0.

There is no VM, no zygote and no system_server. `aom install` makes a `.app`
whose executable `exec`s aom-art on the APK, so a launched app is still one
process; verified with `open` and `ps`.

**What exists of the framework.** [lanej/framework](../lanej/framework), 48 classes, a 60 KB dex jar.

- `Application`, `Activity` (with its lifecycle), `Context`, `ContextWrapper`.
- `Resources` and `AssetManager`, on libandroidfw's AssetManager2, reading `resources.arsc` from the APK.
- `XmlResourceParser`, on libandroidfw's ResXMLParser over the APK's binary XML.
- `LayoutInflater`.
- `View`, `ViewGroup`, `LayoutParams`/`MarginLayoutParams` (Android's measure/layout/draw contract and `getChildMeasureSpec`).
- `TextView` (wrapping at spaces), `LinearLayout`, `FrameLayout`.
- `Canvas` and `Paint` over Core Graphics and Core Text.
- `Handler`, `Looper` and `Message` on the main dispatch queue (no timer while idle), plus `Bundle`, `Log`, `TypedValue` and `DisplayMetrics`.
- One Android px is one macOS point (density 1), and the backing store handles Retina.

Not there yet: input, themes and styles, drawables, framework resources
(`@android:`), `layout_weight` and gravity, Window and ActionBar, Intents and
the other components. Those are J3 and later.

**J2 measurements** (M-series Mac, warm, 5 runs; `AOM_QUIT_AFTER_MS` closes the window by the normal path):

| | aom-art hello.apk | empty AppKit window (same size, C) |
|---|---|---|
| Processes | 1 (12 threads) | 1 |
| First frame after exec | 177-207 ms | |
| Max RSS (`/usr/bin/time -l`) | 118 MB | 83 MB |
| Peak memory footprint | 36 MB | 18 MB |
| Idle CPU (window open, 10 s) | 0.00 s CPU | |
| Runtime on disk | 28.5 MB (ART 27 MB + libandroidfw 1.2 MB + framework 60 KB + launcher 92 KB) | |

The first launch after a rebuild took 0.7-1.3 s to the first frame, once.

**The 60 MB RSS budget does not fit a windowed app.**
- An empty 480x800 AppKit window on its own is 83 MB RSS (measured with [lanej/bench/empty_window.m](../lanej/bench/empty_window.m)), most of it shared framework pages.
- What lane J adds on top is 35 MB RSS and 18 MB of footprint.
- ART alone (Hello, no window) is 24.6 MB RSS and 9 MB footprint.
- For comparison, lane F runs Note A Spend at 148 MB RSS.

I suggest the J-lane budget be "under 60 MB above the AppKit floor" or "peak
footprint under 60 MB". Both hold today with room.

**Threads and locks.** With J2 the process has a second thread, and ART's
locks on Darwin are its own futex-based ones (`base/futex_darwin.h`, see
ART_PORT.md). Darwin's writer-preferring `pthread_rwlock` is no longer used
for ART's ReaderWriterMutex. `Smoke`'s threads-gc-stress check runs 8
allocating, locking, class-loading threads against a GC thread; it passed
15/15 runs.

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
