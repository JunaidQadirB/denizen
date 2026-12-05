# What doesn't work yet, and the plan

As of 2026-11-29 05:15 PKT. Ordered by value to you, then effort.

## P1: small, high value (hours)

| Gap | Effect today | Plan | Effort |
|---|---|---|---|
| `just_audio` leftovers | DASH and silence sources fail to load; shuffle plays in order; pitch, skip-silence and the Android equalizer do nothing | DASH has no AVFoundation player (convert or skip); shuffle order from the `shuffleOrder` lists | 2 h |
| App-specific Java channels (e.g. Note A Spend `quick_capture`, `backup_folder`) | MissingPluginException; that feature is off | Needs lane J in general. For your own apps: a tiny per-app stand-in file (backup folder = NSOpenPanel dir) | 1 h per app |
| Unverified paths | llama titles, notification delivery and tap, location fix, Keychain prompt | Run each in an installed .app with you present (needs your clicks for prompts) | 1 h with you |

## P2: medium (a day each)

| Gap | Plan |
|---|---|
| **Other Flutter versions** | A release APK now also runs on any staged runtime with the same Dart snapshot version (2026-12-01; on the F-Droid sweep that took apps with a runtime from 27 to 141 of 390). Otherwise it works on this Mac: `denizen run` names the missing engine, and `denizen runtime build app.apk` builds it in the background (verified with a Flutter 3.47.9 APK: ~20 min, 2.8 GB build output, a 33 MB runtime). Left: a cache of common versions (each needs a test APK; ~3 GB each, so not all of 3.24–3.50 fit on the 100 GB drive); Impeller for other versions (`ShaderFix` needs that version's SDK for `impellerc` and framework shaders, so such apps run on Skia); the APK Installer alert can't start the build (its bundled CLI has no source tree). Shipping prebuilt runtimes is the Distribution item |
| **Platform views** (WebView, Google Maps, ads) | Embedder compositor: Flutter layers as stacked CAMetalLayers with native NSViews between them. Then `webview_flutter_android` (a ProxyApi like CameraX) on WKWebView. Maps after |
| **Native libs without a macOS build** | ELF loader + bionic→libSystem shim for small C/C++ libs (e.g. `libdatastore_shared_counter.so`) |
| **FFI ABI edge cases** | Android vs Apple arm64 differ on varargs and on 1–2 byte arguments. Shimmed for libdartjni; generalize with per-symbol thunks generated from the Dart FFI signatures in the snapshot |
| **Accessibility** | Bridge Flutter's semantics tree (embedder semantics callbacks) to NSAccessibility so VoiceOver works |
| **Text polish** | IME candidate window position, native spellcheck, autofill (Keychain passwords), Mac-style text context menu |

## P3: large (weeks)

| Gap | Plan |
|---|---|
| **Java/Kotlin apps (lane J)** | ART built for macOS + a reimplemented `android.*` framework. 330 of 400 small F-Droid apps start (J5 breadth, 2026-12-01). Left: Android native libraries (`.so`), video frames and GL, view-animation motion, SSLEngine, and a long tail of platform classes. See [LANE_J.md](LANE_J.md) "J5: breadth" |
| **Google Play Services / Firebase** | Map firebase_* plugins onto Firebase's Apple SDK (Auth, Firestore, Messaging) where an equivalent exists. No Play Billing or Play Integrity |
| **Background work** | `workmanager`, alarms and services while the app is closed: a launchd agent per app that starts a headless engine |
| **Distribution** | A Homebrew release (2026-12-05, `scripts/release.sh`, tap `junaidqadirb/denizen`): the CLI plus the Flutter 3.50.0 runtimes, ART and libdartjni, ad-hoc signed, staged into the support folder on first run. Needs aapt2 from the Android SDK. Left: more Flutter versions in the release; a signed, notarized Denizen Installer for people without a terminal (needs the Apple Developer ID) |

## Queued feedback (Note A Spend 1.0.32 release test, 2026-11-30)

From driving a real flow under `denizen run`; the app itself ran correctly.

| Item | Plan |
|---|---|
| **Script Flutter apps by meaning** (biggest win) | A lane F script hook like lane J's `DENIZEN_SCRIPT`: find a widget by its text in the semantics tree, tap, type, wait. Today the host's `--test-input` only takes coordinates. The blocker is gone: engine patch 4 (`engine/gen_abi_thunks.py`) fixed the stack-argument ABI crash in `updateNode`, `initSemanticsFlags` and `drawAtlas`, so the semantics tree works and unmodified integration tests run (Note A Spend's `note_line_flow_test`: 7/7 headless). |
| **Settle / wait step** | Done 2026-12-01: `settle <ms> [path.png]` on the record control FIFO waits until nothing has been presented for that long (max 10 s), then snaps. Left: the same step in `--test-input` scripts and in adb `screencap`. |
| **Discoverability** | `denizen link [dir]` done 2026-12-01 (symlink into Homebrew's bin or another PATH folder). Left: `probe` lives only at `/Volumes/denizen-src/rivals/bin/probe`, not in the repo. |
| **Log noise** | Done 2026-12-01: each distinct unshown notification is logged once. |

## Todo: Note A Spend integration suite on Denizen (first run, 2026-11-30)

`Tests/flutter-integration.sh <project>` (build in a worktree, not the shipping checkout).
11 of 21 files pass unmodified, headless; showcase skipped (marketing recorder).

- **Pass:** account_in_line, category_tag, help_tour, home_list_views, home_note_card,
  nav_buttons, note_highlighting, note_line, overview_card, sample_data, transfer_buttons.
- **Fail, not yet diagnosed:** auto_backup (likely the folder picker), first_run_setup,
  goal_account (2 of 12), goals (2 of 2), line_autocomplete, money_in (1 of 3), recurring
  (1 of 2), screenshot (1 of 2), smart_titles (likely the on-device model), spend_gaps.
  Each needs sorting into Denizen gap, phone-only test, or real app bug.
- **Runner:** print `[n/N]` and a running pass/fail count, and write the log where the
  person can `tail -f` it.

## Spec: agent-friendly Denizen

So an agent (Claude Code or any MCP client) can drive an app like a tester who can't see:

1. `denizen tree`: the semantics tree as JSON (text, role, bounds, enabled, checked).
2. Actions by meaning, headless: `tap "Done"`, `type`, `scroll`, `back`, `long-press`.
3. `wait-idle`: returns when no frame, animation or platform call is pending.
4. `denizen drive app.apk`: a long-lived session taking those commands over stdin or a
   socket, every answer JSON, errors with codes (e.g. `unsupported: compose`).
5. `denizen mcp`: the same commands as MCP tools.
6. Determinism: fixed surface, appearance, locale and data dir exist; add a fixed clock.
7. Discoverability: `denizen link` onto PATH, `--json` everywhere, `docs/AGENTS.md`.

Order: 1-3 (see, act, wait), then 4-5, then 6-7. Unblocked by engine patch 4 (semantics).

## Known rough edges

- The installed Note A Spend's data folder holds tonight's test entries ("Milk 220", "Coffee 350"). Clear in-app, or ask me to wipe it.
- `~/Applications/aom_counter.app` is a leftover test install (safe to trash).
- Scheduled notifications only show from installed .apps, not `denizen run`.
- Windows start phone-sized; there's no rotation/orientation model yet (resizing works and apps reflow).

## Done 2026-11-30: `flutter run -d denizen`

`denizen device` is an adbd on 127.0.0.1:5595, so Denizen shows in `flutter devices` as an
Android 14 arm64 phone. adb lists it as `Denizen.local:5595`: the device registers that
local-only mDNS name (A and IPv4-mapped AAAA, so getaddrinfo doesn't stall) and keeps a running
adb server connected to it, also after `adb kill-server`. The port sits just past adb's
emulator scan (5555-5585) so adb never also lists it as emulator-5594. `pm install-create`,
`install-write` (path or stdin) and `install-commit` work, so Android Studio's Run installs;
only the base APK of a split set is installed. Verified on the counter and the 19-check plugins
app: debug build, install, VM service and DevTools, hot reload (150-430 ms), hot restart, `s`
screenshot, `q`; `--release` too. Engine patch 5 makes the debug VM report Android, and the
jnigen variadic shims read Apple stack slots in a JIT. Left: the login agent (`denizen device
--install`) not yet tried on this Mac; profile mode (needs a profile engine); `flutter attach`,
`adb shell input`, and deep links are untested.

## Direction (2026-12-01): a lightweight, fast Flutter dev target

Denizen's pitch is a dev tool: run and test your own Flutter Android build on a Mac with
no emulator (about 30× less memory, 10× less idle CPU, no boot; see BENCHMARKS.md), drive it
headless, record store videos. "Run any APK" is not the goal: on the F-Droid sweep (COMPAT.md)
7% of apps had an exact engine and engine versions, plugins and native libraries each stop
many more. Order:

1. Engine per SDK: `flutter run -d denizen` finds the developer's engine and fetches or builds
   it (debug and release); prebuilt runtimes for the current stable and the two before it.
   Build half done 2026-12-01: `denizen runtime sdk [--build]` reads the SDK on PATH (or
   FLUTTER_ROOT) and builds its missing debug/release runtimes (`build-for.sh --modes`); the
   device names a missing runtime at start, and a launch that hits one starts the build and
   says so in `flutter run`. Verified with a Flutter 3.47.9 SDK: refused with "building it now",
   then after the build (20 min: 15 syncing dependencies, 5 compiling) debug run, DevTools and hot reload
   (117 ms). Left: the fetch half (prebuilt runtimes need a public download; ask first).
2. Agent driving: `denizen tree`, actions by meaning, `wait-idle`, MCP (spec above).
3. README and positioning; a signed, notarized download (needs the Apple Developer ID).
4. Plugin stand-ins by how many apps use them (the sweep's channel counts), not app by app.

Lane J and breadth work below stay as they are; no new effort there unless it serves the above.

## Recommended order (before 2026-12-01)

1. Lane J Compose (in progress). Noise Timer (F-Droid, Compose) works fully and installs normally: noise chips, Play/Pause with sound (`AudioTrack` on an AudioQueue), the sleep-timer bottom sheet and countdown (real `Path.op` on Core Graphics, which Compose hit-testing needs; plurals), the volume slider, About, Back, its notification. Compose apps verified like this go in `ApkProbe.verifiedComposeApps` and skip the refusal; others get Denizen Installer's Try Anyway. Next: a bigger Compose app. `lanej/missing-refs.py app.apk` lists what an app references that the framework lacks. NekoVideo (Compose + Media3 video) waits on video decoding (`MediaCodec` onto a Surface) and a stand-in for `libandroidx.graphics.path.so`.
2. Distribution: the Homebrew release is out; next, a signed, notarized Denizen Installer for people without a terminal (needs the Apple Developer ID).
3. Lane J: DuckDuckGo's native libraries.
