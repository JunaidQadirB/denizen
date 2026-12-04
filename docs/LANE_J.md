# Lane J: Java/Kotlin APKs

Status:
- **J1 done:** ART runs dex natively on macOS arm64 ([ART_PORT.md](ART_PORT.md), `art/build-macos.sh`).
- **J2 done:** an APK's Activity inflates a layout and draws a TextView in a Mac window, as one native process.
- **J3 done:** an unmodified F-Droid APK (DadosD) runs: mouse clicks, Toasts, a second Activity and Back. Our test app adds typing into an EditText, OnTouchListener, `layout_weight`, shape drawables and an Intent extra.
- **J4 step 1 done:** an unmodified F-Droid AppCompat app (Mindful Attention Awareness Scale) runs end to end: AppCompatActivity, its Toolbar, radio buttons, a gradient progress bar, two AppCompat AlertDialogs and Back.
- **J4 step 2 done:** an unmodified F-Droid app built on AndroidX Fragments (BmiCalc) runs: two `<fragment>` tags, one replaced at run time, in a ConstraintLayout with a CalendarView, Spinners, a TableLayout, the overflow menu and Up navigation.
- **J4 install-time work done:** a boot image plus an odex verified once at install. First frames are now 137 to 165 ms and launch footprint is 4 to 7 MB lower.
- **J4 step 3 done:** an unmodified F-Droid app with a RecyclerView (Clean Timer) runs: a GestureDetector-driven timer, a list that scrolls, flings and drops a row on swipe, and a theme switch that restarts the activity.
- **J4 dirty-region redraw done:** frames redraw and present only the tiles that changed; a running stopwatch redraws about 20 K of 1.5 M px.
- **J5 breadth (2026-12-01):** 330 of 400 F-Droid APKs (the J4 candidate set) start and survive 4 s headless, up from 101. See "J5: breadth" below for what was added and how it was measured.
- **Next:** the remaining blockers are a long tail (one or two apps each, listed in "J5: breadth"), plus Android native code (`.so`), which lane J does not run.

**Budgets, per app** (enforced by `lanej/build-j2.sh` on all five APKs):
- peak memory footprint under 60 MB (the number Activity Monitor shows);
- first frame under 200 ms after exec (median of 3 warm launches; 300 ms until the J4 install-time work);
- idle CPU under 1%;
- one process;
- runtime under 100 MB on disk.

```sh
art/build-macos.sh /Volumes/denizen-src/lanej/art_standalone      # ART + libandroidfw
lanej/build-j2.sh  /Volumes/denizen-src/lanej/art_standalone      # framework, resources, launcher, test APK, tests, budgets
out-macos/bin/denizen-art app.apk                              # or: denizen run app.apk
denizen install app.apk                                        # a .app in ~/Applications (needs build-j2.sh --install)
```

## J5: breadth

**How it was measured.** All 400 APKs in `/Volumes/denizen-src/lanej/fdroid/j4` (small F-Droid apps
without native code, the J4 candidate scan) run headless for 4 s each; an app counts when it
exits 0 (it started, drew and was closed). A crash's root cause is the innermost exception
of the uncaught one, so each round fixed what blocked the most apps. Sampled apps were then
checked by screenshot, since starting is not the same as working. Across the rounds no app
that started stopped starting.

| Round | Starting |
|---|---|
| before | 101 |
| menus, long press, fonts, provider meta-data, UriMatcher | 130 |
| loaders, managed dialogs, `<fragment>`, tabs, services | 150 |
| widgets (Switch, SeekBar, GridView, NumberPicker, TabHost, …) | 179 |
| `android.preference` | 218 |
| Material switch/progress fixes, TextView compound padding | 225 |
| Toolbar decor, pickers, lists, SearchView, audio | 250 |
| system services, text.format, TextToSpeech, time zone | 282 |
| Java TLS, labelRes, absolute data dir | 291 |
| network interfaces, `Uri` (Capacitor), tail classes | 330 |

**What was added** (each verified on at least one unmodified F-Droid app, by screenshot or
log, unless marked):
- **Menus.** The platform options menu: the decor's action bar is a platform `Toolbar`
  (id `android:id/action_bar`, as Material's decor is) showing action items, an overflow and
  the Up arrow; F2 or the PC context-menu key is Android's Menu key. Context menus open on a
  long press or a right-click (Control-click too) with `AdapterContextMenuInfo` for list rows.
  PopupMenu, SearchView as an action view, `Activity.setActionBar`, action-bar navigation tabs
  (not seen in an app yet).
- **Input.** Long press never existed before: a held press now fires `performLongClick`, list
  items fire `OnItemLongClickListener`, and a right-click fires the press's long press at once.
  `android:longClickable`, `duplicateParentState`, pressed state passed to non-clickable
  children.
- **Widgets.** Switch, ToggleButton, SeekBar, RatingBar, GridView, ViewFlipper and the
  switchers, NumberPicker, GridLayout, TabHost/TabWidget, TextClock, AutoCompleteTextView,
  DatePicker/TimePicker and their dialogs, ExpandableListView, SurfaceView (a bitmap surface),
  VideoView and GLSurfaceView (inflate; no video frames or GL), key listeners.
- **Activities.** ListActivity, ExpandableListActivity, PreferenceActivity, TabActivity with
  LocalActivityManager (tabs holding whole activities), managed dialogs, platform `<fragment>`
  tags, Loaders (AsyncTaskLoader, CursorLoader), detach/attach.
- **Preferences.** `android.preference` from AOSP: PreferenceManager, every preference type,
  PreferenceFragment, headers.
- **Text and fonts.** The app's own fonts (files, assets, `res/font`) through Core Text;
  `android.text.format` (the Mac's 12/24-hour setting); TextView measures through
  `getCompoundPadding*`, so AppCompat's SwitchCompat (every MaterialSwitch) gets its width.
- **WebView.** `file:///android_asset/` and `android_res` (Cordova), `shouldInterceptRequest`
  for origins the app serves itself (Capacitor's `https://localhost`, WebViewAssetLoader) via
  a WKURLSchemeHandler, and the calls apps still make. Headless runs switch off WebKit's
  occlusion throttling so test snapshots show pages.
- **Audio.** MediaPlayer, SoundPool (Vorbis through stb_vorbis), AudioRecord, MediaRecorder
  (audio), all on AudioToolbox; TextToSpeech on AVSpeechSynthesizer (lazy dylib).
- **Network.** Java TLS 1.2/1.3 over OpenSSL with macOS trust (see "TLS: Java HTTPS");
  `org.apache.http.legacy` for apps that ask; NetworkInterface no longer aborts (libcore's
  `getifaddrs` now reads macOS link-layer entries; `art/patches/0002`).
- **Services.** Wi-Fi (connection info, locks), Bluetooth (none, as Android without it),
  NSD, LauncherApps, DevicePolicyManager, battery (sticky BATTERY_CHANGED), camera2 (no
  cameras), NFC (none), contacts and SMS providers (empty), the Mac's time zone.
- **Fixes found on the way:** InsetDrawable is a DrawableWrapper and StateList/LevelList are
  DrawableContainers (Material's code verified against them), unchanged tints no longer
  invalidate and `invalidateDrawable` no longer calls `invalidate()` (two stack overflows in
  Material components), `Uri.appendEncodedPath` follows AOSP exactly (Capacitor's routing),
  `getIdentifier` with a null type no longer crashes libandroidfw, `labelRes`, TypedArray
  string-to-number conversion, `install` with no launcher icon.

**Tools.** `DENIZEN_SCRIPT` gained `rclick:x,y` (right-click), `key:menu` and `tree` (the view
hierarchy with bounds, visibility, text and drawable sizes on stderr).

**Still missing**, by apps blocked in the sweep (one or two each): native code (`.so`
libraries; lane J runs Java and Kotlin only), video frames (SurfaceView/TextureView decoding),
GL rendering, view-animation motion (XML animations load; motion is not drawn), SSLEngine and
TLS server sockets, a few platform classes per the latest sweep's `causes.tsv`.

## J4: dirty-region redraw

A frame now redraws, and presents, only what changed. Before, every frame
cleared and redrew the whole 960x1600 px window and swapped one full-window
surface. Clean Timer's running stopwatch now redraws about 20 K px of its
1.5 M px window.

Clean Timer with its timer running, from 1 to 5 s after it starts (three runs
each, the previous commit against this one, `scratch/dirty/bench.sh`):

| | before | after |
|---|---|---|
| Pixels redrawn per frame | 1,536,000 | about 19,700 |
| Draw time per frame (beginFrame, layout, draw) | 0.91 to 0.94 ms | 0.51 to 0.52 ms (one run 1.02 ms) |
| Frames per second | 120 | 120 |
| Peak footprint | 46.7 to 47.2 MB | 40.6 to 41.2 MB |
| denizen-art CPU over the 4 s | 4.0 s | 4.0 s |
| WindowServer CPU over the 4 s | 1.43 to 1.45 s | 0.95 to 1.76 s |

The app's CPU stays at one core, and drawing is not the reason. The stopwatch
is a runnable that reposts itself with no delay, so the main loop runs it
continuously; Android's would too. Drawing is now about 6% of that core,
down from about 11%.

The window server's CPU did not clearly drop: it composites 120 new frames a
second either way, and the cost seems to be per frame more than per pixel.
Capping the frame rate would be the lever for that; not done.

The scripted runs' peaks (median of 3) went from 49.3 to 44.8 MB for Clean
Timer, and stayed at 43.4 to 43.6 MB for hello.apk.

**How it works.**
- **Invalidation.** `View.invalidate` reports a rect, carried up the tree into
  window pixels. Each step adds the view's position and translation, takes
  away the parent's scroll, widens for an elevation shadow (4 x z) or for a
  scale or rotation (to the parent's whole area), and clips to the parent.
  `invalidate(Rect)` uses Android's scrolled coordinates. `setFrame`,
  translation, elevation and translationZ damage both the old and the new
  place. A new content view, a popup or a toast damages the whole window.
- **Drawing.** `ViewRootImpl.beginFrame` lays out, runs the pre-draw and draw
  listeners, and returns the changed rect. `onDraw` then draws under a clip,
  and `ViewGroup.drawChild` skips children outside it (`Canvas.quickReject`,
  new, as is `getClipBounds`).
- **Tiles.** The window is a grid of 512 px tile layers, two IOSurfaces each.
  A frame touches only the tiles the rect covers, and redraws in each only
  what that buffer missed since it last showed (buffer age). Unchanged tiles'
  layers are not touched. A tile that stops changing keeps one buffer (one
  window of pixels at rest).
- **Why 512 px.** 256 px tiles made full-window frames slower: BmiCalc's
  first frame went from about 160 to 185 ms, because of 28 layers and 28
  clipped tree walks. At 512 px its first-frame draw is 14.7 ms against
  10.6 ms before, and its warm first frame is 155 to 160 ms.

**Damage check.** `DENIZEN_DAMAGE_CHECK=1` makes every `snap`/`wsnap` redraw the
whole window afresh and compare it with what the tiles show. Channels may
differ by up to 8 levels; path edges drawn at a tile's offset round a level
apart. `build-j2.sh` reruns every app's scripted flow with it, in fresh app
data so the measured run's footprint is unaffected, and fails on any
difference. All 31 snapshots match.

**Bugs it found, fixed:**
- A Spinner's `onMeasure` sets its selected view's text, which requested
  layout. That reached the root and asked for another frame, forever. That
  loop predates this change; at about 1 ms a frame nobody noticed.
  `View.requestLayout` now stops at a parent already waiting for layout, as
  on Android. A request that reaches the root during layout gets up to two
  more passes in the same frame, like Android's second layout pass.
- Popups and the toast were laid out while drawing. A popup ListView moving
  its rows then damaged, and asked for, the next frame without end. They are
  now laid out in `beginFrame` when new, resized or asking.
- An invalidate made while a frame draws (ItemTouchHelper asking for the next
  frame of its swipe animation) went straight to `setNeedsDisplay`. AppKit
  displayed again within the same run loop pass, the Looper never ran, and
  the animation never finished. Such invalidates now wait for the next pass,
  as Android's wait for the next vsync.
- Returning to an activity whose view tree was already laid out produced no
  damage. `setView` now damages the whole window.
- Snapshots used `displayIfNeeded`, which does not draw a dirty layer whose
  view reports `needsDisplay` NO; they now draw pending changes themselves.

## J4 step 3: RecyclerView

![Clean Timer: start, the inspection countdown, the timer running, a solve recorded, the stats screen's RecyclerView, after a fling, after swiping a row away, the light theme](images/lane-j4-cleantimer-sequence.png)

That is **Clean Timer** 1.1 (`com.mzhang.cleantimer_2.apk`), a cube timer, as
F-Droid serves it. The build checks its SHA-256 against F-Droid's index.

How I picked it: I scanned the 401 small F-Droid APKs already downloaded for
app classes that extend AndroidX `RecyclerView.Adapter` (`dexdump`). Clean
Timer is the smallest non-minified one without Material Components or Kotlin:
- 1.6 MB, targetSdk 29, AndroidX AppCompat, ConstraintLayout and RecyclerView;
- the main screen is driven by a `GestureDetector`: a long press starts the
  15 s inspection countdown, releasing starts the timer (a runnable that
  reposts itself with no delay), and a tap stops it;
- a vertical fling opens the stats screen. It shows averages and a
  `RecyclerView` with a `LinearLayoutManager`, a `DividerItemDecoration` and
  an `ItemTouchHelper` whose swipe removes a solve;
- the bulb switches themes with `finish()` and then `startActivity()` on
  itself; solves are kept in SharedPreferences.

The ten frames come from the build test's scripted input:
1. the start screen;
2. holding: "Begin inspection!" and the countdown;
3. released: "Go!" and the timer running;
4. tapped: the solve is recorded;
5. after 21 more solves, a fling opens the stats screen. Its list holds every
   solve and runs past the bottom of its box;
6. a wheel scroll moves the list;
7. a fling scrolls it to the end, decelerating through `OverScroller`;
8. a sideways swipe on a row removes it, and the averages change;
9. Back returns to the timer;
10. the bulb restarts the activity in the light theme.

The test checks that:
- each step changes the screen;
- the log shows both activities, and two MainActivity starts for the theme restart;
- nothing throws;
- every saved solve time is under a second. The script holds the timer for
  about 250 ms, so a main loop that starved input would record seconds.

**What step 3 needed.** RecyclerView itself needed little. It and the app
statically reference 11 framework members we lacked, and RecyclerView calls 5
more that it inherits from ViewGroup. The rest of the work came from the app.
- **GestureDetector and VelocityTracker** (new): down, show press, tap, long
  press, scroll, fling and double tap, with ViewConfiguration's timeouts and
  slops. Velocity is a least-squares fit over the last 100 ms.
- **The main looper is fair.** The timer's runnable reposts itself with
  no delay. Our Looper used to drain every due message before returning, so
  this hung the app. Each pass now runs only the messages queued and due when
  it began.
- **Looper wakes come from one run loop timer.** Each pass also scheduled its
  own `dispatch_after` wake, so wake blocks multiplied and pushed input and
  script steps back by seconds. One `CFRunLoopTimer` now runs the Looper, and
  scheduling a wake moves its fire date. A timer fires at most once per run
  loop pass, so input, dispatch blocks and display get their turn between
  passes, as they do between messages on Android.
- **finish() then startActivity()** keeps the app alive. The finishing
  activity waits, the new one resumes, and then the old one is stopped and
  destroyed. That is Android's order. Before, the finish closed the window.
- `Vibrator` (no vibrator: `hasVibrator()` is false, vibrations do nothing)
  and `VibrationEffect`.
- `FocusFinder`, `View.focusSearch`, `ViewGroup.addFocusables` with focus modes,
  `offsetDescendantRectToMyCoords` and `offsetRectIntoDescendantCoords`,
  `getDrawingTime`, `Canvas.clipRect` overloads, `PointF`,
  `Parcel.readArrayList`, `LayoutTransition.getAnimator`, and the
  multi-pointer and button constants of `MotionEvent`.
- `AsyncTask` (RecyclerView references its executor): serial and pooled
  executors, results on the main looper. The pool's threads end after 30 s idle.
- The launcher's test script gained `fling:x0,y0,x1,y1,ms`, a drag spread over
  time so it has a velocity. A `drag` delivers all of its moves in the same
  millisecond.

SelfTest has 13 new checks (64 in all), covering velocity, fling and tap
detection, descendant rects, FocusFinder and AsyncTask.

**Numbers** (one full `build-j2.sh` run after step 3; all five apps pass
every budget):

| | Clean Timer | BmiCalc | Mindful scale | hello.apk | DadosD | budget |
|---|---|---|---|---|---|---|
| First frame, median of 3 warm | 145 ms | 165 ms | 137 ms | 155 ms | 138 ms | 200 ms |
| Peak footprint, scripted run | 53.9 MB | 48.8 MB | 47.4 MB | 43.1 MB | 41.3 MB | 60 MB |
| Idle CPU, 2 s to 5 s | 0.00 s | 0.00 s | 0.00 s | 0.00 s | 0.00 s | < 0.03 s |
| Processes | 1 | 1 | 1 | 1 | 1 | 1 |

Runtime on disk: 72 MB. Clean Timer's launch footprint is 28.8 MB (median of
3). Its scripted peak is the highest of the five because the running timer
redraws the whole window at about 50 fps. While it runs, footprint holds near
46 MB, about 24 MB of which is purgeable IOSurface backing stores (frames in
flight at 960x1664). It falls back when the timer stops; there is no leak.
Redrawing only the changed region would cut that.

### Not done in step 3

- Item animations were not checked frame by frame: the test looks only at the
  list after the swipe has settled.
- `GridLayoutManager`, `StaggeredGridLayoutManager`, nested scrolling with an
  `AppBarLayout`, and item drag (`ItemTouchHelper`'s move) are not exercised.
  No step-3 app needs them; Material Components apps will.
- View state saving across process death is not implemented
  (`dispatchFreezeSelfOnly` records nothing).

## J4: install-time work (boot image, ahead-of-time verify)

Every app now starts from a **boot image** and runs its own dex from an
**odex** made when it is installed. First frames are 137 to 165 ms (they were
210 to 282 ms), and launch footprint is 4 to 7 MB lower.

| App | first frame, before | after | launch footprint, before | after |
|---|---|---|---|---|
| hello.apk | 226 ms | 145 ms | 31.5 MB | 28.9 MB |
| DadosD | 210 ms | 140 ms | 29.8 MB | 26.7 MB |
| Mindful scale | 219 ms | 137 ms | 38.4 MB | 35.4 MB |
| BmiCalc | 282 ms | 165 ms | 44.7 MB | 38.3 MB |

The first-frame numbers are medians of 5 warm launches. The footprint numbers
are the median peak of 3 launches that quit after 1.5 s. "Before" is the
previous commit's launcher with no boot image and no odex; "after" is this
build. Measured one after the other on the same machine
(`/Volumes/denizen-src/lanej/scratch/ba2/measure.sh`). The new launcher on its own,
still without the image or odex, gives 188, 175, 189 and 242 ms: 30 to
40 ms of the gain is the launcher and the rest is the install-time work.
`lanej/build-j2.sh` runs the scripted flows, which have higher peaks, and
reported first frames of 133 to 167 ms and peaks of 41 to 53 MB over three runs. The scripted peak moves by a few MB from run to run.

**Boot image.** `lanej/build-j2.sh` runs dex2oat over core-oj, core-libart and
denizen-framework once the framework jar is built:

- It writes `lib/java/dex/art/oat/arm64/boot*.{art,oat,vdex}`, 3.7 MB in all.
- The image classes are every denizen-framework class plus the 1,411 core classes
  the four test apps load (`lanej/framework/preloaded-classes`). Regenerate
  that list with `lanej/framework/tools/collect-preloaded-classes.sh`.
- Those classes come in verified, with their strings and types resolved and,
  where dex2oat can do it safely, initialised.
- `JNI_CreateJavaVM` drops from about 50 ms to 6 ms.

The image is built for `0x200070000000`, inside the heap's reference window.
On macOS the runtime maps it there without relocating it
(`kDefaultMustRelocate` is false when `kHeapReferenceBase != 0`; `-verbose:image`
shows `MaybeRelocateSpaces` taking 0 us). It is a private file mapping, so
pages the runtime only reads stay file-backed. I could not measure the clean
and dirty split per region: `vmmap` hangs when attached to denizen-art.

**An installed copy works anywhere.** The image records each boot jar under a
fixed name (`/denizen/art/<jar>`), not its path in the build tree. The launcher and
`denizen-compile` pass those names as `-Xbootclasspath-locations`, and the real
files as `-Xbootclasspath`.

- The image, and every odex compiled against it, match a runtime copied
  anywhere. Before this, a copy under `~/Library/Application Support` failed
  "Failed to match oat boot class path". It then ran without the image, and
  the first frame took about 9.5 s.
- Libcore opens boot-jar resources (the ICU data inside core-libart) by
  those locations, so `VMClassLoader.getBootClassPathEntries` (patch 0001)
  now returns the file each location stands for.
- `build-j2.sh` checks both cases. It copies the runtime, as `--install`
  does, to a path containing a space. `denizen install` runs against that copy,
  and the installed app must boot from the image and run from its odex. An
  odex compiled by the build tree's runtime must also stay valid under the
  copy.
- Odex files compiled before this change recorded the old absolute
  locations. ART treats them as out of date and runs from the APK; running
  `denizen install` again recompiles them.

**App odex.** `denizen-compile <app.apk>` (installed to `bin/`) runs dex2oat with
`--compiler-filter=quicken` against the boot image. It writes
`oat/arm64/<name>.odex` and `.vdex` next to the APK, which is where ART's
OatFileAssistant looks first. If the APK or the boot image changes, ART finds
the odex out of date and runs from the APK as before.

- `denizen install` calls it on its copy of the APK. A failure is reported and the
  install still finishes, because the app runs without the odex.
- The build compiles each test APK. The hello.apk and BmiCalc tests check with
  `-verbose:oat` that the boot image and a `kOatUpToDate` quicken odex were
  used. The `denizen install` test checks that the installed app has its odex.

**No machine code yet.** dex2oat, libart-compiler and libart-dexlayout are
built with the arm64 backend (VIXL android12-release), but quicken produces no
compiled methods. Compiled code, including JNI stubs, still assumes references
are addresses below 4 GiB, while our heap sits in a window at
`kHeapReferenceBase`. So on macOS quicken leaves native methods to the generic
JNI trampoline. Full AOT (`speed`) needs two things first: codegen that adds
the window base on reference loads and stores, and the same change in the
assembly stubs. Running the image needs no `MAP_JIT`: the oat file's few
executable trampoline bytes are copied into anonymous memory and then
mprotected read-execute.

**Launcher.** The window is now drawn once before `[NSApp run]` starts
(`displayIfNeeded` plus a `CATransaction` flush), so the first frame is not
held for the run loop's first display cycle. On BmiCalc that took the time
from entering the run loop to the first draw from about 53 ms to 22 ms.

I also tried creating and showing the window before the VM starts, so the
window server would work in parallel with ART's boot. That was slower: ART's
boot ran about 45 ms longer while the window server worked, and the first
frame was about 185 ms with it and about 170 ms without it. I removed it.

What remains on BmiCalc: AppKit init about 55 ms (an empty AppKit program
takes about 40 ms here), window creation about 33 ms, the activity about
27 ms, and layout, draw and present about 20 ms.

**TableLayout fix.** BmiCalc's table header cells have `layout_width=match_parent`
and `layout_weight=1`. On Android a TableRow is a LinearLayout, so weighted
cells share whatever row width the columns leave unused. Our TableRow gave
each cell exactly its column width. In frame 1, with only the header, the
four columns were squeezed to their text widths. Now the weighted cells
share the spare width as LinearLayout does: the header fills the row in frame 1,
and body rows line up under it. SelfTest has 3 new checks (51 in all).

## J4 step 2: Fragments

![BmiCalc: start, after Calculate, the units drop-down, metric (the height fragment replaced), the overflow menu, About, after Up](images/lane-j4-bmicalc-sequence.png)

That is **BmiCalc** 1.0 (`com.ei.bmicalc_1.apk`) as F-Droid serves it; the
build checks its SHA-256 against F-Droid's index. I scanned the F-Droid
AppCompat APKs for app classes that extend AndroidX `Fragment` (`dexdump`,
not resource names, since every AppCompat app ships the fragment library).
BmiCalc is the smallest non-minified one without RecyclerView or Material
Components whose UI does not depend on audio, sensors or a server:
- 1.9 MB, targetSdk 28, AndroidX AppCompat, Fragment and ConstraintLayout;
- its main screen is a ScrollView holding a ConstraintLayout with two `<fragment>` tags: a TableFragment (a TableLayout of saved results) and the height entry, whose fragment is swapped between imperial (ft and in) and metric (cm) when the units Spinner changes;
- a CalendarView, two Spinners with `android:entries`, an options menu in the Toolbar's overflow, and an About activity with an Up arrow.

The seven frames come from the build test's scripted input:
1. the start screen, today selected;
2. after picking the 17th, typing 5 ft 9 in and 70 kg and **Calculate**: a row (Nov 17, 70, 22.79, Healthy weight) joins the table fragment;
3. the units Spinner's drop-down, a popup with an elevation shadow;
4. **metric** picked: the height fragment is replaced and shows 175 cm, converted from 5 ft 9 in;
5. the overflow menu;
6. **About BmiCalc**, with the Toolbar's Up arrow (a vector drawable);
7. after Up, back on the main screen. A Back then leaves the app.

The test also checks the log for both activities and no uncaught exception,
and that frames 1 to 5 each differ from the one before.

**Numbers** (one full `build-j2.sh` run after step 2; all four apps):

| | BmiCalc | Mindful scale | hello.apk | DadosD | budget |
|---|---|---|---|---|---|
| First frame after exec, median of 3 warm | 277 ms | 230 ms | 226 ms | 214 ms | 300 ms |
| Peak footprint, scripted run with window captures | 55.6 MB (7 captures) | 54.4 MB (6) | 46.1 MB | 43.9 MB | 60 MB |
| Peak footprint, the BmiCalc run without captures | 53.0 MB | | | | 60 MB |
| CPU from 2 s to 5 s after launch | 0.00 s | 0.00 s | 0.00 s | 0.00 s | 0.03 s |
| Processes | 1 | 1 | 1 | 1 | 1 |
| Runtime on disk | 62 MB | | | | 100 MB |

All four pass, but BmiCalc is close on two budgets: 23 ms under the first
frame budget and 4-5 MB under the footprint budget. Its dex (2.7 MB, not
minified) is four times Mindful's, and every class is verified at startup because ART runs without
a boot image or compiled app code. Mindful's footprint rose about 1 MB with
step 2's elevation shadows. Two levers I tried did not pay off: marking the
idle IOSurface back buffer purgeable made the window server hold more
buffers (peak went up to 58 MB, so I took it out), and
`-XX:HeapTargetUtilization=0.75` moved the peak by less than run-to-run noise.
The lever with real room is compiling or at least verifying the app's dex
once at install, so launches skip verification.

### What step 2 needed

Driven the same way as step 1, from what failed while the app ran.

- **Fragments:** LayoutInflater now asks the Activity as its private factory after the app's factory (that is where AndroidX FragmentActivity inflates `<fragment>`), and a cloned inflater may set its own factory, which is asked before the inherited one. Without those two Android rules, fragment views could not inflate.
- **ConstraintLayout:** `View` now calls `LayoutParams.resolveLayoutDirection` when params are set and before measuring. ConstraintLayout turns start/end into left/right there; without it every horizontal constraint was dropped and all views stacked at the left edge. ViewGroup gained `onViewAdded`/`onViewRemoved` and hierarchy listeners.
- **Widgets:** CalendarView (drawn as a Material month view), Spinner and AbsSpinner (selection reported after layout, as Android does), PopupWindow (drop-downs and menus as panels, Back and outside touches dismiss), TableLayout/TableRow (shared column widths, stretch/shrink/collapse), more of AbsListView for AppCompat's DropDownListView.
- **Drawables:** layer-list items with `gravity`, `width`, `height`, `start`/`end` and the layer-list's own padding and `paddingMode` (Material's spinner arrow); tint modes MULTIPLY and SRC_ATOP besides SRC_IN (AppCompat tints its popup nine-patch with MULTIPLY); outlines for shapes, colors and wrappers.
- **Elevation shadows:** a view with elevation casts a soft shadow from its outline, drawn outside the outline. The Toolbar (4 dp), popups and menus now have shadows as on Android.
- **Activity and OS:** Up navigation (`getParentActivityIntent`, `navigateUpTo`; the parent instance is kept, as with singleTop), `getPreferences`, `Environment` (its external storage is a directory beside the app's data, never the Mac user's home), `getResourcesForApplication`, the 3-argument `Resources` constructor.

The self-test grew to 48 checks:
- table column widths;
- layer gravity and padding;
- MULTIPLY tint read back from pixels;
- factory order in cloned inflaters;
- CalendarView dates.

### Not done in step 2

- **Load and Save:** they open Android's document picker through `Intent.createChooser`, which has no Mac counterpart yet (an NSOpenPanel/NSSavePanel mapping is the natural fit). The tap throws ActivityNotFoundException; the launcher logs it and the app keeps running, so the test does not tap them.
- **Framework `<fragment>`:** `android.app.Fragment` in a `<fragment>` tag throws a clear InflateException. AndroidX fragments, the kind apps use, work.
- **Up navigation** keeps the parent instance even when Android would recreate it (a standard launch mode with CLEAR_TOP).
- **CalendarView** pages by its arrows only: no swipe, no year picker.

## J4 step 1: an AppCompat app

![Mindful scale: intro, pretest, an answer picked, the score, "About the score" dialog, after Back](images/lane-j4-mindful-sequence.png)

That is **Mindful Attention Awareness Scale** 1.0.8 (`biz.binarysolutions.mindfulscale_9.apk`)
exactly as F-Droid serves it; the build checks its SHA-256 against F-Droid's
index on every run. It is the smallest F-Droid app I found that uses AndroidX
AppCompat with only activities, a Toolbar and plain widgets:
- 899 KB, minSdk 21, targetSdk 35, R8-obfuscated (AppCompatActivity is `d.n`);
- five AppCompatActivity screens, `Theme.AppCompat.Light.DarkActionBar` with its own colors;
- a RadioGroup of six RadioButtons whose circles are the theme's `listChoiceIndicatorSingle` (an animated-selector of vector drawables), as `drawableBottom`;
- a ProgressBar with a `layer-list`/`clip` gradient drawable, `SharedPreferences`, and AppCompat `AlertDialog`s.

Smaller AppCompat candidates (Night Light, MicroPinner) use the old support
library, and Wattz extends `android.app.Activity`, so none of them tests AppCompat.

The six frames are window captures from the build test, which drives the app
with scripted input:
1. the intro, with the AppCompat Toolbar in the app's purple;
2. **Measure** opens the pretest screen;
3. **Start** opens question 1 of 15; picking an answer checks it in the accent color and enables **Next**;
4. after all 15 answers, the score screen (it animates for about half a second, 31 frames, then the frame clock stops);
5. **About the score** opens an AppCompat AlertDialog over a dimmed window;
6. Back closes the dialog. A second Back finishes the app.

The test also checks the log for each screen, exactly 15 question screens, and no uncaught exception.

**Numbers** (same Mac; two full `build-j2.sh` runs):

| | Mindful scale | hello.apk | DadosD | budget |
|---|---|---|---|---|
| First frame after exec, median of 3 warm | 226-249 ms | 215-224 ms | 213-215 ms | 300 ms |
| Peak footprint, scripted run with 6 window captures | 50.8-53.1 MB | 44.5-44.7 MB | 44.0 MB | 60 MB |
| Peak footprint, the same run without captures | 49.0 MB | | | 60 MB |
| Peak footprint at launch: intro / score screen | 37.9 / 50.4 MB | | | 60 MB |
| CPU from 2 s to 5 s after launch | 0.00 s | 0.00 s | 0.00 s | 0.03 s |
| Processes | 1 | 1 | 1 | 1 |
| Runtime on disk | 62 MB | | | 100 MB |

Two costs moved since J3. First frames are 25-30 ms slower for every app,
because the framework jar grew from 207 KB to 639 KB and ART runs without a
boot image, so more of it is loaded and verified at startup. About 12 MB of
the score screen's footprint is the two IOSurface frame buffers, which only
exist once a second frame is drawn; marking the idle back buffer purgeable is
the obvious lever if the budget gets tight.

### How it was driven

I ran the app under `-verbose:verifier` and implemented what failed, in the
order it failed: each `NoClassDefFoundError`, `NoSuchMethodError` or wrong
class hierarchy that ART reported while the app ran, plus the soft verifier
failures in classes that actually loaded. When one member of a class failed,
I filled in that class's members from the static reference list, not one at
a time. Some classes came in because AndroidX checks for them on the way:
`instanceof Dialog`/`Service` in AppCompatDelegate, the framework `Fragment` for
lifecycle's ReportFragment. The framework went from 83 files and 10.8k lines
after J3 to 297 files and 26.8k lines.

What the app needed, by area:
- **AppCompat's window:** `Window.Callback` on Activity, LayoutInflater `Factory2`, ContextThemeWrapper copying its base theme before applying its own (a dialog's ThemeOverlay lost `colorBackground` without it), `onFinishInflate`, ViewStub, Space, menus, the Toolbar's TextView API.
- **Text:** Spanned/Spannable/SpannableStringBuilder with spans that move with edits and honour point/mark flags, InputFilter, TransformationMethod, Layout/StaticLayout, TextUtils, a small `Html.fromHtml`, compound drawables on TextView.
- **Widgets:** CompoundButton, RadioButton, RadioGroup, CheckBox, ProgressBar, ListView with ArrayAdapter (AppCompat's AlertController links against it), CheckedTextView, EdgeEffect.
- **Layout:** LinearLayout now follows Android's weighted measurement for apps targeting API 24+, where 0dp weighted children in a wrap_content parent share their natural size; a row whose children are all `match_parent` takes their height.
- **Drawables:** vector drawables (done first, as asked), `animated-selector`, `clip`, `scale`, `level-list`, `transition`, levels through LayerDrawable, linear and radial gradients (Core Graphics), and `android:tint` on shapes (Material's grey buttons).
- **Dialogs:** framework `AlertDialog` and its Builder (the app uses AppCompat's, which now works on our `Dialog`).
- **OS:** Handler/Message with tokens (`obtainMessage`, `removeCallbacksAndMessages(token)`), Binder tokens for windows, a real `Uri` parser and builder.
- **Animation:** ValueAnimator and the Choreographer run only while a callback is pending. The score screen draws 31 frames as it opens, then nothing: idle CPU stays at 0.00 s.

**Self-test.** `lanej/testapp`'s `SelfTest` runs 38 checks of these additions
inside the test app (Uri parsing, span movement, LengthFilter, Html,
Handler tokens, weighted wrap_content rows, RadioGroup, ProgressBar levels,
SparseIntArray, LruCache, ListView layout/selection/choice, compound padding,
theme overlays). It is compiled against the SDK's `android.jar`, so every call
is the real signature, and the build fails unless it logs "38 checks passed".

**Test hook.** `DENIZEN_TEST_NO_OPEN_URL=1` logs URLs an app opens instead of
opening them in the Mac's browser. The build sets it on every test launch.
While I was exploring by hand, without it, the app's donation dialog opened
its donation page in the default browser once.

### Not exercised yet

- ListView drag and wheel scrolling, headers and footers, and the framework `AlertDialog` (its layout is built in code, not from `alert_dialog_material`).
- CheckBox, CheckedTextView, ScaleDrawable, LevelListDrawable and TransitionDrawable.
- Indeterminate ProgressBars draw their drawable still: no spinner animation.
- Spans are kept and measured as plain text: no bold, colors or underlines yet.
- List rows show no pressed selector. EdgeEffect draws nothing.
- Custom font files load as the default face, with a warning.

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
`android-35/android.jar` and packs them as `lib/java/res/denizen-framework-res.apk`:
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
behind `DENIZEN_MEM_LOG=1`. It showed 122 MB in the `graphics` ledger.
- The cause is in AppKit, not ART. A plain AppKit view (a 40-line C program) whose `drawRect:` runs three times jumps from 17 MB to 151 MB the same way. My reading, not verified in AppKit's source: AppKit moves a frequently redrawn layer to GPU-accelerated drawing.
- The launcher now draws each frame on the CPU into one of two alternating IOSurfaces and sets it as the layer's contents. The window server shares the surface without copying it, and nothing in-process touches the GPU.
- The result is 29 MB at idle (J2 was 36 MB) and 35-42 MB after interaction.

**Test hooks.** `DENIZEN_SCRIPT` drives the app through `NSWindow sendEvent:`,
the same path as real input. Its steps are `click`, `down`, `up`, `drag`,
`scroll`, `type`, `key`, `wait`, `snap` (the view's pixels), `wsnap` (the
window as the window server composites it) and `quit`. `DENIZEN_TEST_PASTEBOARD=1`
gives the app a private clipboard, so test runs never overwrite the user's.

### Built but not exercised by the tests

These exist in code, and no test drives them yet, so treat them as unverified:
- ScrollView scrolling by wheel or drag (DadosD's About page fits the window, so nothing scrolls);
- Tab focus traversal, `startActivityForResult`/`onActivityResult`, `ACTION_VIEW` of a URL;
- Cmd-V/C/X in an EditText;
- `<include>`, `<merge>` and `android:theme` on a view. (Vector drawables now draw: the test app shows one, and Mindful scale's radio circles are vectors.)

### Not done yet

These are the next things a plain-widget app is likely to hit (J4 step 1
since added dialogs, ListView, compound drawables, vector drawables, the
animation classes and SharedPreferences):
- text selection, IME composition and the soft keyboard's editor info;
- drawing spans (they are kept, but drawn as plain text);
- GridView, Spinner, the options menu;
- SQLite, real notifications, services and receivers beyond in-process calls.

Window sizes are fixed at 480x800 dp. The window can be resized and the app
reflows, but there is no configuration change or rotation model.

## J2: an Activity in a Mac window

![The J2 test app in its Mac window](images/lane-j2-hello.png)

J2's `hello.apk` was one `MainActivity` that called `setContentView(R.layout.main)`
(a `LinearLayout` with two `TextView`s, a `@string` resource, padding in dp,
sizes in sp, colors) and then `findViewById(R.id.status).setText(...)`. J3
extended the same test app.

**How it runs.** One process: `denizen-art` ([lanej/launcher/denizen_art.mm](../lanej/launcher/denizen_art.mm)).

1. It calls `JNI_CreateJavaVM` with core-oj, core-libart and our framework jar as the boot class path and the APK as the class path.
2. It registers the framework's natives.
3. It calls `android.app.ActivityThread.main` on the main thread, which is also AppKit's.
4. ActivityThread reads `AndroidManifest.xml` from the APK and finds the MAIN/LAUNCHER activity.
5. It creates the `Application` and the `Activity`, then runs `onCreate`, `onStart` and `onResume`.
6. It runs the macOS event loop. Closing the window or pressing Cmd-Q destroys every Activity, then main returns normally and the process exits 0.

There is no VM, no zygote and no system_server. `denizen install` makes a `.app`
whose executable `exec`s denizen-art on the APK, so a launched app is still one
process; verified with `open` and `ps`.

**J2 measurements** (before J3's changes; M-series Mac, warm, 5 runs):

| | denizen-art hello.apk | empty AppKit window (same size, C) |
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

`/Volumes/denizen-src/lanej/scratch/androidx/collect.sh` extracts `classes.jar` from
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
| J4 | AndroidX/AppCompat apps: a ladder of real F-Droid apps | steps 1 (AppCompat activities), 2 (Fragments) and 3 (RecyclerView) done; install-time boot image and odex done |
| J5 (planned) | Full AOT: dex2oat `speed` code for the boot image and apps | parked; see below |

### Planned: full AOT (parked)

dex2oat and libart-compiler already build with the arm64 backend, but every
filter that emits machine code is off on macOS: quicken only verifies and
quickens. Compiled code, including JNI stubs, assumes a heap reference is
an address below 4 GiB. Our heap lives in a window at `kHeapReferenceBase`
(0x200000000000), and references are its low 32 bits.

What turning it on takes:
- **Codegen.** The arm64 code generator has to add the base when it turns a
  reference into an address. That covers field and array loads, the
  `ArtMethod` and class loads, and the read paths that compare or store
  references.
- **Stubs.** The hand-written stubs in `quick_entrypoints_arm64.S` and
  `jni_entrypoints_arm64.S` need the same change. So do the JNI stub
  compiler and the image writer's patches for compiled code.
- **Proof.** The `speed` filter for the boot image and the test APKs, with
  Smoke/JniArgs plus all five app flows passing on compiled code. Then
  measure first frame, interpreter-bound work, footprint and disk again.

No `MAP_JIT` is needed: oat code is copied into anonymous memory and made
read-execute, as the trampolines already are. I come back to this after the
J4 ladder, as agreed.

### WebView on WKWebView, and native overlays

`android.webkit.WebView` is a mapping onto macOS's WKWebView; there is no browser engine of
our own. The hard part is composition: a real NSView inside a window whose content is CPU-drawn
tiles. The mechanism is general (maps and video will reuse it), so it is designed once, as a
**native overlay**, and WebView is its first client.

**Overlay: a hole in the tiles, the native view behind them.**

- The overlay's NSView is a subview of the content view (DZView), so AppKit lays it out, keeps
  its layer and routes events to it. Its layer is ordered *below* the tile layers
  (`zPosition` −1).
- Where the owning View is drawn, it clears its own bounds to transparent:
  `canvas.drawColor(0, PorterDuff.Mode.CLEAR)`, which is `CGContextClearRect` under the current
  clip. The tiles become transparent there, and the native view shows through.
- Everything else falls out of the draw order the tree already has:
  - **Z-order:** views drawn after the owner (a floating button over a map, a toast, a popup)
    paint over the cleared pixels as usual and cover the native view. Views drawn before it
    (its parent's background) are what the clear removes.
  - **Clipping:** the clear is clipped like any drawing, by every parent's `clipRect` (and a
    rounded outline, when clip-to-outline lands). The native view keeps its full frame, but
    outside the cleared area the opaque tiles hide it. A WebView half scrolled out of a
    ScrollView shows only its visible half without any clip arithmetic on the native side.
  - **Damage:** a cleared area is just tile pixels. Dirty-region redraw keeps it until that
    area is redrawn, and redrawing runs the owner's `onDraw`, which clears it again.
- **Frame and visibility:** the owner registers a pre-draw listener while attached. Each frame
  (`ViewRootImpl.beginFrame`, after layout) it works out its rect in window pixels (offsets,
  translations and parent scrolls, as `View.damage` walks them) and whether it is shown. It
  tells the native side only when either changed. Detached or not shown hides the NSView.
- **Input:** AppKit hit-testing goes by view, not by layer, so the native view would get clicks
  even where a drawn view covers it. DZView overrides `hitTest:` and gives a point to the
  overlay only if the tile pixel there is transparent, that is, only if nothing was drawn over
  the hole. Everything else goes to the tree as before.
- **Keys:** a focused WKWebView takes typing directly. It passes Escape (Back) on to the content
  view, so Back still reaches the Activity.
- **Cost:** none for windows without an overlay. The tile layers were never marked opaque, so
  the hole changes nothing in how they are composited. WebKit itself is not linked into
  `denizen-art`: it lives in `lib/art/libdenizen-webkit.dylib` (`lanej/launcher/denizen_webview.mm`),
  which `android.webkit.WebKitLoader` opens the first time an app touches `WebView` or
  `CookieManager`. Apps without a WebView never load WebKit, and their launch time and
  footprint stay as they were. `build-j2.sh` fails if `denizen-art` ever links WebKit.

**WebView API mapping**

| Android | WKWebView |
|---|---|
| `new WebView(context)` | `WKWebView`, with a `WKWebViewConfiguration` per app |
| per-app data | `[WKWebsiteDataStore dataStoreForIdentifier:]` (macOS 14+), with the UUID derived from the package name: cookies, local storage and caches stay per app |
| `loadUrl(url[, headers])` | `loadRequest:` (an `NSMutableURLRequest` with the headers) |
| `loadData(data, mime, enc)` / `loadDataWithBaseURL` | `loadData:MIMEType:characterEncodingName:baseURL:` (base64 decoded first when `encoding` is `"base64"`) |
| `evaluateJavascript(js, cb)` | `evaluateJavaScript:completionHandler:`; the result goes to `cb` as the JSON text Android gives |
| `addJavascriptInterface(obj, name)` | a user script defining `window.name` with one stub per `@JavascriptInterface` method; each stub calls `prompt("denizen-bridge:" + JSON)`, which WKUIDelegate's text-input panel answers synchronously with the Java method's JSON result, because Android's bridge calls are synchronous |
| `goBack` / `goForward` / `canGoBack` / `canGoForward` / `reload` / `stopLoading` | the WKWebView methods of the same names |
| `getUrl` / `getTitle` / `getProgress` | `URL`, `title`, `estimatedProgress` |
| `WebSettings.setJavaScriptEnabled` | `allowsContentJavaScript` on the `WKWebpagePreferences` of each navigation (`decidePolicyForNavigationAction:preferences:`), because a live WKWebView's `configuration` is a copy; as on Android, it applies from the next page load. Off by default, as on Android |
| `setUserAgentString` / `getDefaultUserAgent` | `customUserAgent` / WebKit's own |
| `setDomStorageEnabled` | kept; WKWebView always has DOM storage, in the per-app data store |
| `setTextZoom` | `pageZoom`, which scales the whole page, not only its text |
| `WebViewClient.shouldOverrideUrlLoading` | `decidePolicyForNavigationAction:` (cancel when it returns true), main frame only. As on Android, it is not asked about the app's own navigations: the first main-frame navigation after `loadUrl` or `loadData`, back/forward and reload |
| `onPageStarted` / `onPageFinished` | `didStartProvisionalNavigation:` / `didFinishNavigation:` |
| `onReceivedError` | `didFailProvisionalNavigation:` and `didFailNavigation:`, `NSError` mapped to `ERROR_*` |
| `WebChromeClient.onProgressChanged` / `onReceivedTitle` | KVO on `estimatedProgress` / `title` |
| `onConsoleMessage` | a user script wrapping `console.*`, posting to a `WKScriptMessageHandler` |
| `onJsAlert` / `onJsConfirm` / `onJsPrompt` | WKUIDelegate's panels. A client that returns true answers through `JsResult` (now or later); one that returns false, or no client, gets an NSAlert |
| `DownloadListener` | `decidePolicyForNavigationResponse:`: a response WebKit cannot show is cancelled and reported; nothing is saved |
| `CookieManager` | `WKHTTPCookieStore` of the app's data store. Android's `getCookie` is synchronous, so a Java-side mirror is kept current through `WKHTTPCookieStoreObserver`; `setCookie` writes both |

**Threads:** WebKit calls back on the main thread, and so do `@JavascriptInterface` methods
(Android runs those on a background thread). A bridge method that blocks waiting for the main
thread would hang here.

**Not planned in the first cut:** file chooser, saving downloads, `WebView` printing, Safe Browsing,
service workers, `WebViewAssetLoader` interception (`shouldInterceptRequest`, which needs a
custom URL scheme handler), multiple windows (`onCreateWindow`) and geolocation.

**Proof (webtest, in `build-j2.sh`).** `lanej/webtest/` is a small APK: a WebView loading a
local page through `loadDataWithBaseURL`, with a `@JavascriptInterface`, a console message, a
link to `denizen://next` that its `WebViewClient` overrides, a cookie set through `CookieManager`,
and a drawn Native button lying over the page's top bar. The suite clicks the page, the button
and the link, and checks:

- the bridge answers synchronously (`bridge says hello web`), and the console message, page
  finish and `evaluateJavascript` (`"Web Test Page"`, as JSON) arrive;
- `getCookie` answers at once from the mirror (`flavor=mint`), and the page sees the same
  cookie in `document.cookie`, so it reached the WebKit store;
- a click on the page reaches WebKit at the right page point (`mousedown at 100,94`), a click on
  the drawn button reaches the button only (the page logs exactly one click), and the link goes
  to `shouldOverrideUrlLoading`;
- budgets, for the app's own process: first frame about 150 ms (median of 3 warm), peak
  footprint about 43 MB, idle CPU 0.01 s. The WKWebView, and WebKit itself, come up after the
  WebView's first draw (calls made before that are queued and run in order); made in the
  constructor, they put the first frame at 198-206 ms, over the 200 ms budget;
- `libdenizen-webkit.dylib` is opened by webtest and not by hello.

Two things the first runs taught:

- WKWebView ignores the first click into a window that is not key (`acceptsFirstMouse:` is NO),
  so clicks were lost whenever another app was active. DZWebView accepts first mouse, as
  DZView does: on Android a touch never needs a focusing click.
- A bare `<WebView>` tag needs `android.webkit.` among the inflater's packages; it now tries
  `android.widget.`, `android.webkit.`, `android.app.` and `android.view.`, as Android does.

**What WKWebView costs outside the app.** Pages run in WebKit's own processes, which launchd
starts as XPC services: with webtest open they measured GPU 129 MB, WebContent 22 MB and
Networking 6 MB. They are outside the app's 1-process and 60 MB budgets, as they are for
Safari and every Mac app with a web view; no in-process WebKit exists on macOS.

(Separately: every app, WebView or not, maps WebKit a moment after its first frame, because
AppKit adds Writing Tools items to the Edit menu we install, and Writing Tools loads
SafariServices and WebKit. That predates WebView support and is already inside the measured
footprints.)

**Still to prove:** DuckDuckGo reaching its first page.

### DuckDuckGo: the ladder so far

DuckDuckGo (`com.duckduckgo.mobile.android`, 103 MB, Kotlin, Room, WorkManager, its own DI) is
the WebView proof's real app. R8's TraceReferences over its dex against our framework lists
9,030 missing references (`java -cp d8.jar com.android.tools.r8.tracereferences.TraceReferences
--check --lib <core and framework jars> --source <apk>`); most are off the path to its first
page, so it is climbed at runtime, filling each class from that list when it is first touched.
It now gets through `Application.onCreate` and its dependency graph, resumes its launch activity
and draws a first frame. What that took:

- **android.database.sqlite** (Room). AOSP's Java layer is copied (SQLiteDatabase, the
  connection pool and sessions, cursors, CursorWindow, DatabaseUtils, the exceptions; listed in
  `THIRD_PARTY_NOTICES.md`); the natives are our own, over macOS's libsqlite3
  (`lanej/launcher/denizen_sqlite.mm`): AOSP's result-code-to-exception mapping, its rules for
  filling a CursorWindow page by page, its field conversions, LOCALIZED and UNICODE collations.
  A CursorWindow here is an in-process row store capped at its size (Android's is shared memory,
  for crossing processes). hello's background self-test opens a database through
  SQLiteOpenHelper, inserts in a transaction and reads about 4 MB back across window refills.
- **Background loopers**: `Looper.prepare()`/`loop()` on any thread and HandlerThread; a
  background looper waits on itself, the main one stays on the Mac run loop.
- **Crypto**: the ART tree's stripped-down BouncyCastle is built and put on the boot class path
  (`bouncycastle-hostdex.jar`), the provider libcore's `security.properties` names. Measured
  lesson: with BouncyCastle second in the provider list, finding a default SecureRandom (every
  `UUID.randomUUID()`, which androidx Fragments call) built BouncyCastle's provider before the
  first frame, 25 ms on BmiCalc. Providers 2 and 4 are swapped at startup, so defaults come from
  Harmony's light provider and BouncyCastle loads when something only it has is asked for.
- **http:** URLs: `java.net.URL` hands `http:` to `com.android.okhttp.HttpHandler`, which did not
  exist, so every `Cipher.init` crashed (javax.crypto's JceSecurity makes an `http:` URL). The ART
  tree's okhttp is built onto the boot class path. Java HTTPS now works too: see "TLS" below.
- **System services**, each saying what a Mac cannot do: ActivityManager, ConnectivityManager
  (one network, always on), JobScheduler (jobs recorded, not run; WorkManager's in-process
  scheduler still runs work), LocationManager (location off), AudioManager, UserManager,
  TelephonyManager (no phone), KeyguardManager, AppOpsManager, LocaleManager, RoleManager,
  AppWidgetManager and ShortcutManager (no home screen), BiometricManager (no hardware),
  InputManager, SensorManager (no sensors), PrintManager (jobs fail).
- **Types DDG's classes extend**, found in one pass by listing every android.* superclass and
  interface in its dex that we lacked: IntentService, VpnService, TileService, AutofillService
  and its request types, FileObserver, RemoteCallbackList, ImageDecoder, ShapeDrawable, the
  replacement and paragraph spans, Transition's Visibility and Scene, InputConnectionWrapper,
  ScaleGestureDetector (AOSP), TouchDelegate, HorizontalScrollView, and the listener types of
  Camera, MediaPlayer, SurfaceHolder, TextureView, PixelCopy and WindowInsetsAnimation.
- **CookieManager off the main thread**: DDG calls it from a worker, which WebKit forbids (a
  trap in WebKit's own initialisation); the cookie natives hand their WebKit work to the main
  thread.

- **Android Keystore**: an "AndroidKeyStore" provider (KeyStore and AES/HMAC KeyGenerators taking
  KeyGenParameterSpec), registered in libcore's first free provider slot by property (adding it
  with `Security.addProvider` would build every provider at startup). Keys live in one file in
  the app's data directory, mode 0600: unlike Android, they are not in secure hardware and their
  bytes are readable by the app. StrongBox requests fail as on devices without one (androidx's
  MasterKey then retries without it).

**Where it stops: native code.** With TaskStackBuilder and the keystore in, DuckDuckGo's browser
starts its omnibar and calls `System.loadLibrary("url_predictor")`. The APK ships ten Android
native libraries (`lib/arm64-v8a`: url_predictor, sqlcipher, ddgcrypto, https-bloom-lib, netguard,
wg-go, crashpad, crashkit and two small androidx/DataStore helpers). They are Linux ELF objects
built against bionic, and lane J runs an app's Java and Kotlin code only, so DuckDuckGo cannot
reach its first page here as it is. The crash alert says so: "This app uses Android native code
(liburl_predictor.so), which Denizen cannot run yet." Getting further would take macOS builds
of those libraries with the same JNI entry points (DuckDuckGo is open source), a per-app effort.

The widgets DuckDuckGo extends that are still missing (AutoCompleteTextView, GridView, GridLayout,
CursorAdapter, Filter) get real implementations when a screen that runs inflates them. SeekBar,
RatingBar, ToggleButton and Switch are in (see "Switch, SeekBar, RatingBar, ToggleButton" below).

## TLS: Java HTTPS

Apps' HTTPS works: HttpsURLConnection (Android's okhttp), apps' own OkHttp 3 and 4, Apache
HttpClient, Volley and plain SSLSocket. The handshake is OpenSSL 3. Certificates are checked by
macOS (SecTrust with the TLS policy), so an app trusts what Safari trusts: the system roots, plus
whatever the Mac's keychains and trust settings add or distrust.

**Pieces.**
- `lanej/launcher/denizen_tls.cc` becomes `lib/art/libdenizen-tls.dylib`. It links Homebrew's
  static `libssl`/`libcrypto` (Apache License 2.0; see `THIRD_PARTY_NOTICES.md`), so installs do
  not need Homebrew's OpenSSL. denizen-art opens it the first time an app makes a TLS connection
  or reads the system's certificates (`NativeTls.nativeLoad`, as WebKit is loaded).
- `com.android.internal.net.tls` holds the provider in libcore's slot 1. That slot is WolfSSL in
  the standalone ART tree, which we don't build (wolfSSL is GPLv3 or commercial). The provider
  gives SSLContext ("TLS", "TLSv1.2", "TLSv1.3", "Default", ...), TrustManagerFactory and
  KeyManagerFactory "PKIX", and KeyStore "AndroidCAStore" (the Mac's system roots, under Android's
  `system:<hash>.0` aliases). It also adds `android.net.http.X509TrustManagerExtensions`.
- **DzSslSocket** layers TLS over any plain socket. OpenSSL works on memory buffers, and the Java
  side moves bytes to and from the plain socket's streams. So socket timeouts and proxy tunnels
  keep working, no lock is held while waiting on the network, and one reader and one writer can
  work at once (HTTP/2).
- **Certificate checks happen during the handshake.** The context's X509TrustManager checks the
  peer from OpenSSL's verify callback. A custom trust manager (pinned CA, trust-all) is honored.
  A rejection ends the handshake with a bad_certificate alert, and the SSLHandshakeException's
  cause is the CertificateException, so okhttp doesn't retry. Host names are checked by the
  caller's HostnameVerifier, as on Android.
- Client sessions are cached per SSLContext by host and port (128 at most) and resumed, TLS 1.3
  tickets included. Client certificates come from the KeyManager (PKCS#8-exportable keys only).

**Conscrypt's class names.** OkHttp 3.12.13+ and 4.x find their Android platform through
`com.android.org.conscrypt.OpenSSLSocketImpl`, `OpenSSLSocketFactoryImpl` and `SSLParametersImpl`.
Without them, OkHttp 3 throws "No platform found on Android" and OkHttp 4's `Platform` fails to
initialize, so no OkHttpClient can be built. Our socket and factory extend those names, so OkHttp
sets SNI, session tickets and ALPN, and talks HTTP/2. It can also find the trust manager of a
factory passed without one. None of Conscrypt's code is here.

**Apache HTTP.** `org.apache.http.legacy.jar` is built from the ART tree's `external/apache-http`.
As on Android 9 and later, it is not a boot jar. ActivityThread adds it after the APK for apps that
declare `<uses-library android:name="org.apache.http.legacy">` or target API 27 or lower. It has no
odex, so its classes are verified when first used.

**Measured.**
- **Test APK.** `lanej/tlstest` gets HTTPS from example.com and www.google.com, and SSLSocket gets
  TLS 1.3 with ALPN h2. expired, self-signed and untrusted-root badssl.com are rejected with
  macOS's reason ("“*.badssl.com” certificate is expired"). wrong.host fails hostname
  verification. AndroidCAStore lists 159 roots, and Apache HttpClient gets example.com.
  `build-j2.sh` runs its hermetic part against a local `openssl s_server` with a throwaway CA. The
  CA is rejected by default and trusted from a KeyStore, a trust-all manager is honored, and a
  second connection resumes the session. That step also checks that hello.apk never opens
  libdenizen-tls.
- **OkHttp.** 4.12 and 3.12.13 test builds get h2 over TLS 1.3. Twelve parallel requests over one
  HTTP/2 connection all completed. A 25 MB download ran at about curl's speed (3.5 s against 3.2 s).
- **Real apps.** Unmodified F-Droid apps that failed before now show fetched data: Cheese BTC
  Widget (live prices) and IETF sched (the meeting agenda).
- **Cost to apps that don't use TLS.** First frame changed by -3 to +7 ms in medians of 7 runs
  (within run-to-run noise) for hello, BmiCalc, DadosD and Clean Timer. Peak footprint went up
  0 to 0.3 MB (the framework image grew by 16 KB). None of them opens the library. An app that
  uses TLS peaks at 38 to 39 MB.

**Not yet.** SSLEngine and TLS server sockets (both throw, saying so). HttpsURLConnection stays at
TLS 1.2: Android's okhttp in the ART tree predates TLS 1.3 (its `TlsVersion` has no 1.3, and its
connection specs end at 1.2), and OkHttp and SSLSocket get 1.3. No OCSP stapling or SCTs from the
handshake are passed to SecTrust (certificates' embedded SCTs are what it checks). The session
context does not list sessions by id.

## Switch, SeekBar, RatingBar, ToggleButton

Our own implementations of the public API, drawn with the theme's drawables (Material's
nine-patch switch thumb, its split SeekBar track, its star tiles), so they look as on Android:

- **Switch** slides a thumb along a track after the text. A click toggles it with a 250 ms
  thumb animation; dragging the thumb moves it and a release settles on the nearer side or
  the side a fling points to. showText puts textOn or textOff on the thumb.
- **SeekBar** (AbsSeekBar) tracks drags and taps (a press on the thumb does not make it
  jump), steps with the arrow keys (max / 20 by default) and draws tick marks.
  OnSeekBarChangeListener sees start, change and stop, for taps too.
- **RatingBar** repeats the progress drawable's background, secondaryProgress and progress
  stars numStars times, each cut at its fraction, as Android's tiled drawable does. Touches
  round up to the next step; indicator mode ignores touches and keys.
- **ToggleButton** shows textOn or textOff, and dims the background's toggle layer while
  disabled.
- A widget the theme gives no drawables (made in code with no style) draws a Material disc,
  bar, line or star in the theme's control colors (`WidgetDefaults`).
- **NumberKeyListener** and its subclasses (Digits, Dialer, Date, Time, DateTime) filter as
  InputFilters: TextView adds its key listener to the field's filters, as Android's does, so
  typing and pasting both pass it. `android:digits` sets a DigitsKeyListener.

## Known hard parts

- Most Play Store apps depend on Google Play Services. Out of scope.
- WebView-based apps need a WebView implementation, which would map to WKWebView.
- Compose apps need the full Android UI toolkit plus Skia. That's the largest piece and comes after J4.
- Mac.apk's approach (dex → JVM bytecode on HotSpot) works today but costs about 17 s of startup. ART-direct starts in under 200 ms here.
