# Lane J: Java/Kotlin APKs

Status:
- **J1 done:** ART runs dex natively on macOS arm64 ([ART_PORT.md](ART_PORT.md), `art/build-macos.sh`).
- **J2 done:** an APK's Activity inflates a layout and draws a TextView in a Mac window, as one native process.
- **J3 done:** an unmodified F-Droid APK (DadosD) runs: mouse clicks, Toasts, a second Activity and Back. Our test app adds typing into an EditText, OnTouchListener, `layout_weight`, shape drawables and an Intent extra.
- **Real apps:** apps built on AndroidX/AppCompat do not run yet. That is J4; the sizing is at the end of this page.

**Budgets, per app** (enforced by `lanej/build-j2.sh` on both APKs):
- peak memory footprint under 60 MB (the number Activity Monitor shows);
- first frame under 300 ms after exec (median of 3 warm launches);
- idle CPU under 1%;
- one process;
- runtime under 100 MB on disk.

```sh
art/build-macos.sh /Volumes/aom/lanej/art_standalone      # ART + libandroidfw
lanej/build-j2.sh  /Volumes/aom/lanej/art_standalone      # framework, resources, launcher, test APK, tests, budgets
out-macos/bin/aom-art app.apk                              # or: aom run app.apk
aom install app.apk                                        # a .app in ~/Applications (needs build-j2.sh --install)
```

## J3: a real F-Droid app, with input

![DadosD before and after: launch, "Gerar dados" (new number, Toast), "Sobre" (second Activity, Toast), Back](images/lane-j3-dadosd-sequence.png)

That is **DadosD** 20160914_V4 (`com.tmendes.dadosd_4.apk`), the APK exactly as
F-Droid serves it. Its SHA-256 matches F-Droid's index, and the build script
checks it on every run. The four frames are window-server captures of the real
window, taken by the build test:
1. at launch;
2. after a click on **Gerar dados**: a new CPF number, copied to the clipboard, with a Toast;
3. after a click on the monster (a random Toast) and on **Sobre**: the second Activity;
4. after Back (Esc): the first Activity again.

**Why DadosD.** I filtered F-Droid's index for small APKs whose dex has no
`androidx` or `android.support` classes. DadosD is the smallest that is a
normal app exercising J3:
- 45 KB, 3 classes, minSdk 17, targetSdk 24, no theme of its own (so it gets the platform default);
- a RelativeLayout with an ImageView (mipmap PNG), TextViews (one with `?android:attr/textAppearanceMedium`) and Buttons wired with `android:onClick`;
- Toasts (one with `setGravity`), the clipboard, `getStringArray` and `getString(id, args)`;
- an explicit Intent to a second Activity: a ScrollView with `fillViewport`, `layout_gravity` and `?android:attr/listDivider`.

The smaller candidates were not:
- Signboard (30 KB) has no layouts and draws itself;
- Clock 31 (40 KB) is a home-screen widget, with no launcher Activity;
- PhoneFoneFun (40 KB) needs TextToSpeech, ToneGenerator and sensors.

![The test app: before, Next pressed (ripple state), the second Activity, after Back](images/lane-j3-hello-sequence.png)

`lanej/testapp` covers what DadosD does not. The build test drives it with
scripted input and checks the app's own log lines:
- a click into the EditText, typing "Ada", Left, Backspace and "d" ("Ada" again), then **Greet** (`android:onClick`), which sets "Hello, Ada!";
- a drag on the peach pad, an `OnTouchListener` that moves the dot and prints down/move/up coordinates;
- **Next screen** held down (frame 2 shows its pressed ripple), then released: `startActivity` with an extra;
- Back (Esc), then Next again and the second screen's **Back** button (`finish()`).

Also covered:
- two Buttons at `layout_weight` 1:2 next to an EditText at weight 1;
- `gravity` and `layout_gravity`;
- a shape drawable (rounded corners, stroke, padding), an oval shape, a color drawable and a PNG in `drawable-xhdpi`.

**Numbers** (M-series Mac, macOS 26, Retina; `/usr/bin/time -l`; from two full `build-j2.sh` runs):

| | hello.apk (test app) | DadosD (F-Droid) | budget |
|---|---|---|---|
| First frame after exec, median of 3 warm | 187-196 ms | 186-189 ms | 300 ms |
| Peak footprint, scripted run with 4 window captures | 43.4-43.7 MB | 43.3-43.5 MB | 60 MB |
| Peak footprint, same input, no captures | 41.5 MB | 35.5 MB | 60 MB |
| Peak footprint, launch and 2 s idle | 29.2 MB | 29.1 MB | 60 MB |
| Max RSS (scripted run) | 126.5 MB | 126.5 MB | |
| CPU from 2 s to 5 s after launch | 0.00 s | 0.00 s | 0.03 s |
| Processes | 1 | 1 | 1 |
| Runtime on disk (bin + lib) | 62 MB | | 100 MB |

On disk: ART 27 MB, framework resources 33 MB (below), libandroidfw 1.2 MB,
framework jar 207 KB, launcher about 150 KB. The first launch after a rebuild
pays dyld and code-signature checks once (0.7-1.3 s); the build discards one
warm-up launch before it measures.

### What it took

**Framework resources and themes.** `@android:` references need the platform's
own resources. The build takes `resources.arsc` and `res/` from the SDK's
`android-35/android.jar` and packs them as `lib/java/res/aom-framework-res.apk`:
- `resources.arsc` is stored, not deflated, so libandroidfw maps its 17 MB instead of inflating it;
- watch, car, TV and ldpi variants are left out;
- libandroidfw loads it as the system package (0x01), with the app's APK after it.

The configuration is:
- density from the screen (320 dpi on Retina, one dp per point);
- SDK 28, which is `Build.VERSION.SDK_INT`;
- 480x800 dp, portrait, touchscreen, QWERTY, the Mac's first preferred language.

An app without a theme gets Android's default for its targetSdk
(`Resources.selectDefaultTheme`): Theme, Holo, DeviceDefault, or
DeviceDefault.Light.DarkActionBar from 24 up. `obtainStyledAttributes` is
libandroidfw's own `ApplyStyle`, so values follow Android's order: the
element's attributes, its `style=`, the default style attribute (`buttonStyle`
etc.), then the theme. One gotcha: values carry Android's *Java* cookies
(the APK index + 1), not AssetManager2's.

**Widgets and layouts.** [lanej/framework](../lanej/framework) grew from 36 to 83 source files (3.0k to 10.8k lines of Java); the launcher from 640 to 1,440 lines.

- `View`:
  - attributes through the theme, background drawables with their padding;
  - drawable state (enabled, pressed, focused, selected, activated);
  - clickable/focusable, `android:onClick` resolved by reflection on the context, as Android does;
  - `OnClickListener`, `OnTouchListener`, `OnKeyListener`, `OnFocusChangeListener`;
  - scrolling, translation, tags, `post`.
- `ViewGroup` dispatches touches as Android does: `onInterceptTouchEvent`, one touch target per gesture, cancel on intercept.
- `TextView`:
  - textAppearance then direct attributes, a ColorStateList textColor, hint, gravity, allCaps, lines/maxLines;
  - inputType (password dots, number filters), `OnEditorActionListener`, `TextWatcher`.
- `EditText`:
  - a caret, typing, Backspace/Delete, arrows, Home/End;
  - Return: an editor action on single-line fields, a newline otherwise;
  - Cmd-V pastes, and Cmd-C/X copy or cut the whole field (there is no selection yet).
  - The caret does not blink, which keeps an idle window at 0% CPU.
- `Button` and `ImageView` (every scaleType except custom matrices, `adjustViewBounds`, `tint`).
- Layouts:
  - `LinearLayout` with weights, `weightSum`, the 0dp-plus-weight rule and gravity;
  - `FrameLayout` with `layout_gravity`;
  - `RelativeLayout` with all of its rules, in Android's two-pass order (baseline alignment is approximated from each view's first baseline);
  - `ScrollView` (wheel, trackpad and drag; `fillViewport`).
- `Toast`, drawn over the window.
- Drawables: color, bitmap (PNG/JPEG/WebP through ImageIO, density-scaled), nine-patch (from aapt2's `npTc` chunk), shape, inset, layer-list, selector and ripple (pressed highlight, no animation).
- Vector drawables are not done yet. They draw empty, keep their size and log once.

**Activities and Intents.** All Activities share the app's one window; the top
of the stack shows its decor. The decor holds:
- the theme's `windowBackground`;
- a Material action bar (`actionBarSize`, the `actionBarStyle` background, the title in `titleTextStyle` through the `actionBarTheme` overlay);
- the content frame.

The lifecycle runs in Android's order:
- start: A.onPause, B.onCreate/onStart/onResume, A.onStop;
- back: B.onPause, A.onRestart/onStart/onResume, B.onStop/onDestroy.

Intents and results:
- `startActivity` takes explicit Intents to activities in the manifest (others throw `ActivityNotFoundException`, as Android does);
- `ACTION_VIEW` of an http(s) URL opens it on the Mac;
- `startActivityForResult`/`setResult` deliver `onActivityResult`.

Back is Esc, Cmd-[ or the mouse's back button. Closing the window destroys
every Activity, top first.

**Input.** The launcher turns the mouse into a single finger (down, move, up)
in pixels. The scroll wheel becomes `ACTION_SCROLL` and keys become KeyEvents
with Android key codes. Keys go to the Activity, which hands them to the
focused view. Tab moves focus. The first view that is `focusableInTouchMode`
(an EditText) gets focus at start, as on Android.

**The 120 MB lesson.** The first scripted run measured 206-231 MB of
footprint. The tool was the per-tag ledger in `task_info(TASK_VM_INFO)`, now
behind `AOM_MEM_LOG=1`. It showed 122 MB in the `graphics` ledger.
- The cause is in AppKit, not ART. A plain AppKit view (a 40-line C program) whose `drawRect:` runs three times jumps from 17 MB to 151 MB the same way. My reading, not verified in AppKit's source: AppKit moves a frequently redrawn layer to GPU-accelerated drawing.
- The launcher now draws each frame on the CPU into one of two alternating IOSurfaces and sets it as the layer's contents. The window server shares the surface without copying it, and nothing in-process touches the GPU.
- The result is 29 MB at idle (J2 was 36 MB) and 35-42 MB after interaction.

**Test hooks.** `AOM_SCRIPT` drives the app through `NSWindow sendEvent:`,
the same path as real input. Its steps are `click`, `down`, `up`, `drag`,
`scroll`, `type`, `key`, `wait`, `snap` (the view's pixels), `wsnap` (the
window as the window server composites it) and `quit`. `AOM_TEST_PASTEBOARD=1`
gives the app a private clipboard, so test runs never overwrite the user's.

### Built but not exercised by the tests

These exist in code, and no test drives them yet, so treat them as unverified:
- ScrollView scrolling by wheel or drag (DadosD's About page fits the window, so nothing scrolls);
- Tab focus traversal, `startActivityForResult`/`onActivityResult`, `ACTION_VIEW` of a URL;
- Cmd-V/C/X in an EditText;
- vector drawables drawing empty, `<include>`, `<merge>` and `android:theme` on a view.

### Not done yet

These are the next things a plain-widget app is likely to hit:
- text selection, IME composition and the soft keyboard's editor info;
- spans (links show as plain text);
- ellipsis, compound drawables;
- ListView/GridView/Spinner and adapters;
- menus and the options menu;
- dialogs;
- vector drawables;
- animations and ViewPropertyAnimator;
- SharedPreferences, SQLite, notifications, services and receivers.

Window sizes are fixed at 480x800 dp. The window can be resized and the app
reflows, but there is no configuration change or rotation model.

## J2: an Activity in a Mac window

![The J2 test app in its Mac window](images/lane-j2-hello.png)

J2's `hello.apk` was one `MainActivity` that called `setContentView(R.layout.main)`
(a `LinearLayout` with two `TextView`s, a `@string` resource, padding in dp,
sizes in sp, colors) and then `findViewById(R.id.status).setText(...)`. J3
extended the same test app.

**How it runs.** One process: `aom-art` ([lanej/launcher/aom_art.mm](../lanej/launcher/aom_art.mm)).

1. It calls `JNI_CreateJavaVM` with core-oj, core-libart and our framework jar as the boot class path and the APK as the class path.
2. It registers the framework's natives.
3. It calls `android.app.ActivityThread.main` on the main thread, which is also AppKit's.
4. ActivityThread reads `AndroidManifest.xml` from the APK and finds the MAIN/LAUNCHER activity.
5. It creates the `Application` and the `Activity`, then runs `onCreate`, `onStart` and `onResume`.
6. It runs the macOS event loop. Closing the window or pressing Cmd-Q destroys every Activity, then main returns normally and the process exits 0.

There is no VM, no zygote and no system_server. `aom install` makes a `.app`
whose executable `exec`s aom-art on the APK, so a launched app is still one
process; verified with `open` and `ps`.

**J2 measurements** (before J3's changes; M-series Mac, warm, 5 runs):

| | aom-art hello.apk | empty AppKit window (same size, C) |
|---|---|---|
| Processes | 1 (12 threads) | 1 |
| First frame after exec | 177-207 ms | |
| Max RSS (`/usr/bin/time -l`) | 118 MB | 83 MB |
| Peak memory footprint | 36 MB | 18 MB |
| Idle CPU (window open, 10 s) | 0.00 s CPU | |
| Runtime on disk | 28.5 MB | |

**Why the budget is footprint, not RSS.** An empty 480x800 AppKit window is
83 MB RSS on its own (measured with [lanej/bench/empty_window.m](../lanej/bench/empty_window.m)),
mostly shared framework pages, so a 60 MB RSS budget cannot fit any windowed
app. After J2 the lane J budget became peak footprint under 60 MB per app.
For comparison, lane F runs Note A Spend at 148 MB RSS.

**Threads and locks.** The process has more than one thread, and ART's locks
on Darwin are its own futex-based ones (`base/futex_darwin.h`, see
ART_PORT.md). Darwin's writer-preferring `pthread_rwlock` is not used for
ART's ReaderWriterMutex. `Smoke`'s threads-gc-stress check runs 8 allocating,
locking, class-loading threads against a GC thread; it passed 15/15 runs.

## J4 sizing: AndroidX and AppCompat

Most real apps are built on AndroidX: AppCompat, Fragment, RecyclerView and
usually Material Components. These are ordinary libraries inside the APK's
dex, so they need no special support. They need the `android.*` API they call
to exist in our framework.

**Method.** I listed every `android.*` class, method and field that the AppCompat
stack references, from the jars in the local Gradle cache, with `javap -c`
([scripts in the lane's scratch dir](#reproducing-the-sizing)). The stack:
- appcompat 1.7.1, core 1.19.0, fragment 1.8.9, activity 1.13.0;
- lifecycle-runtime 2.7.0, recyclerview 1.0.0, emoji2 1.3.0;
- customview, vectordrawable(-animated), savedstate, cursoradapter, drawerlayout.

Each reference was resolved against our framework classes, with inheritance,
as the runtime would. AndroidX keeps newer-API calls in `ApiNNImpl` classes.
At our SDK_INT 28, the ones for API 29 and up never run, so they are left out.

| | referenced | in our framework | missing |
|---|---|---|---|
| framework classes | 483 | 92 | 391 |
| methods and fields | 3,776 | 783 | 2,993 |
| ...of which in classes we already have | 1,532 | 783 | 749 |

Missing classes by package:
- view 52, app 40, widget 39, graphics 32, os 25, text 20, content 19;
- view.accessibility 15, view.animation 15, content.pm 14, text.style 14;
- util 13, animation 10, and a long tail.

The classes with the most missing members:
- View 161, AccessibilityNodeInfo 137, TextView 61, Notification.Builder 54, Bundle 44, Parcel 42;
- MenuItem 40, ListView 39, ViewPropertyAnimator 37, Context 36, PopupWindow 33, WindowInsets 30.

**What that means.** These are static references, an upper bound. ART links
lazily, so a missing method only fails if it is called. A missing class makes
only the methods that use it fail verification. The work that matters is what
common screens execute:

| Area | Needed for | Size |
|---|---|---|
| Window, Window.Callback, LayoutInflater factories, ContextThemeWrapper details | AppCompatActivity's delegate swaps in its own views at inflate time | M |
| Menu, MenuItem, MenuInflater, PopupWindow, ListPopupWindow | the Toolbar/ActionBar and overflow menus | L |
| Fragment host (FragmentController needs Activity/Window hooks), Parcel/Bundle/Parcelable save state | any Fragment app | M-L |
| RecyclerView support: ViewConfiguration, VelocityTracker, OverScroller, EdgeEffect, View/ViewGroup layout and nested-scroll APIs | lists | L |
| Animation (ValueAnimator, ObjectAnimator, ViewPropertyAnimator, Interpolators) with a frame clock that stops when idle | ripples, transitions, RecyclerView item animations | M |
| Graphics: Matrix, Path, PorterDuff/ColorFilter, Shader, Outline, real RippleDrawable, VectorDrawable (+ AnimatedVectorDrawable) | AppCompat and Material icons are vectors | L |
| Text: Spannable and spans, Layout/StaticLayout, selection, InputConnection | AppCompatTextView, EditText behaviour | L |
| AccessibilityNodeInfo and events | referenced everywhere, needed only when a11y is on; stubs suffice at first | S stubs, L real |
| Configuration, PackageManager, WindowInsets | almost every app asks | M |
| Dialog/AlertDialog | AppCompat dialogs | M |
| Material Components (not measured: the AAR is not in the cache) | CoordinatorLayout, AppBarLayout, FAB, BottomNav | adds about 30% on top |

**Estimate.** J3 added 47 framework source files and about 8k lines
for plain widgets. Running a typical AppCompat + Fragment + RecyclerView app
to its first usable screen needs about 150 more classes and 1,500 more
members, roughly 25-35k lines: 3 to 4 times J3. Material Components adds about another 30%.
Vector drawables and a frame-clock animation system are the two pieces with
the most technical risk; the rest is breadth.

The footprint budget should still hold:
- our classes load lazily, and AndroidX's dex runs from the APK;
- the risk is Java heap growth from RecyclerView pools and image caches.

The way to drive J4 is a ladder of real F-Droid AppCompat apps, each one's
crash log naming the next missing piece, smallest first.

### Reproducing the sizing

`/Volumes/aom/lanej/scratch/androidx/collect.sh` extracts `classes.jar` from
each AAR and collects references (`refs.awk` keeps the referencing class).
`Sizing.java` resolves them against `build-macos/lanej/fw-classes`; its
output is in `sizing-refs-api28.txt`. These scripts are working files, not
part of the repo.

## Shape

```
classes.dex ──► ART (AOSP, built for darwin-arm64)
                 │  JNI
                 ▼
          android.* framework  ──► thin native layer (Core Graphics / IOSurface, AppKit, …)
          (subset, Java + native)
```

## Milestones

| # | Pass test | Status |
|---|---|---|
| J1 | ART runs `HelloWorld.dex` on darwin-arm64 and prints | done |
| J2 | An Activity with one TextView renders in a Mac window | done |
| J3 | A real F-Droid app (plain widgets) runs; touch, keyboard, drawables, themes, Intents | done |
| J4 | AndroidX/AppCompat apps: a ladder of real F-Droid apps | next |

## Known hard parts

- Most Play Store apps depend on Google Play Services. Out of scope.
- WebView-based apps need a WebView implementation, which would map to WKWebView.
- Compose apps need the full Android UI toolkit plus Skia. That's the largest piece and comes after J4.
- Mac.apk's approach (dex → JVM bytecode on HotSpot) works today but costs about 17 s of startup. ART-direct starts in under 200 ms here.
