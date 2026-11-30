# What doesn't work yet, and the plan

As of 2026-11-29 05:15 PKT. Ordered by value to you, then effort.

## P1: small, high value (hours)

| Gap | Effect today | Plan | Effort |
|---|---|---|---|
| `wakelock_plus` | Mac may sleep during video/reading | IOPMAssertion on toggle | 30 min |
| Audio (`audioplayers`, `just_audio`) | No sound in apps that play audio files | AVPlayer per player id; events on their event channels | 2 h |
| App-specific Java channels (e.g. Note A Spend `quick_capture`, `backup_folder`) | MissingPluginException; that feature is off | Needs lane J in general. For your own apps: a tiny per-app stand-in file (backup folder = NSOpenPanel dir) | 1 h per app |
| Unverified paths | llama titles, notification delivery and tap, location fix, Keychain prompt | Run each in an installed .app with you present (needs your clicks for prompts) | 1 h with you |

## P2: medium (a day each)

| Gap | Plan |
|---|---|
| **Other Flutter versions** | Each APK needs its exact engine. `engine/build-for.sh <rev>` exists (~1 h, ~5 GB each). Next: `denizen` notices a missing runtime and offers to build it in the background; keep a cache of common versions (3.24–3.50) on the drive |
| **Platform views** (WebView, Google Maps, ads) | Embedder compositor: Flutter layers as stacked CAMetalLayers with native NSViews between them. Then `webview_flutter_android` (a ProxyApi like CameraX) on WKWebView. Maps after |
| **Native libs without a macOS build** | ELF loader + bionic→libSystem shim for small C/C++ libs (e.g. `libdatastore_shared_counter.so`) |
| **FFI ABI edge cases** | Android vs Apple arm64 differ on varargs and on 1–2 byte arguments. Shimmed for libdartjni; generalize with per-symbol thunks generated from the Dart FFI signatures in the snapshot |
| **Accessibility** | Bridge Flutter's semantics tree (embedder semantics callbacks) to NSAccessibility so VoiceOver works |
| **Text polish** | IME candidate window position, native spellcheck, autofill (Keychain passwords), Mac-style text context menu |

## P3: large (weeks)

| Gap | Plan |
|---|---|
| **Java/Kotlin apps (lane J)** | ART built for macOS + a reimplemented `android.*` framework. J1-J3 done: plain-widget apps run (an unmodified F-Droid app, DadosD). J4 steps 1-2 done: unmodified F-Droid AppCompat apps run, with Fragments (Mindful scale, BmiCalc). Next: RecyclerView. See [LANE_J.md](LANE_J.md) |
| **Google Play Services / Firebase** | Map firebase_* plugins onto Firebase's Apple SDK (Auth, Firestore, Messaging) where an equivalent exists. No Play Billing or Play Integrity |
| **Background work** | `workmanager`, alarms and services while the app is closed: a launchd agent per app that starts a headless engine |
| **Distribution** | Today `denizen` needs your Flutter SDK (aapt2, impellerc) and the engine checkout. To share it: bundle the runtime + tools into one signed, notarized `APK Installer.app` with prebuilt engines |

## Queued feedback (Note A Spend 1.0.32 release test, 2026-11-30)

From driving a real flow under `denizen run`; the app itself ran correctly.

| Item | Plan |
|---|---|
| **Script Flutter apps by meaning** (biggest win) | A lane F script hook like lane J's `DENIZEN_SCRIPT`: find a widget by its text in the semantics tree, tap, type, wait. Today the host's `--test-input` only takes coordinates. The blocker is gone: engine patch 4 (`engine/gen_abi_thunks.py`) fixed the stack-argument ABI crash in `updateNode`, `initSemanticsFlags` and `drawAtlas`, so the semantics tree works and unmodified integration tests run (Note A Spend's `note_line_flow_test`: 7/7 headless). |
| **Settle / wait step** | Wait until no frame has been scheduled for N ms before a capture, so screenshots don't catch a drawer mid-slide. |
| **Discoverability** | `denizen` isn't on PATH from a repo build (add `denizen link` or document `swift build -c release` + a symlink); `probe` lives only at `/Volumes/aom/rivals/bin/probe`, not in the repo. |
| **Log noise** | "notification (not shown: run as an installed .app) — Spent anything today?" logs 5+ times at start under `denizen run`: log each distinct notification once. |

## Known rough edges

- The installed Note A Spend's data folder holds tonight's test entries ("Milk 220", "Coffee 350"). Clear in-app, or ask me to wipe it.
- `~/Applications/aom_counter.app` is a leftover test install (safe to trash).
- Scheduled notifications only show from installed .apps, not `denizen run`.
- Windows start phone-sized; there's no rotation/orientation model yet (resizing works and apps reflow).

## Recommended order

1. P1 plugins: wakelock, then audio. (`local_auth` is done: Touch ID with the Mac password as fallback.)
2. "Other Flutter versions" automation. It's the biggest blocker for running *any* Flutter APK, not just ones built with 3.50.
3. Distribution: one signed, notarized APK Installer with prebuilt engines, so it runs without the Flutter SDK.
4. Lane J: DuckDuckGo's native libraries, then Compose (apps using it are refused with a reason until then).
