# Rivals: Denizen against the other ways to run Android apps on a Mac

Measured on 2026-11-29, on the same Mac, with the same unmodified APKs and the same external
tools for every runtime. Raw data: `bench/results/2026-11-29-rivals/` (one JSON per run, window
screenshots, the runtimes' own logs, `tables.md`). Scripts: `bench/rivals/`.

Of the three rivals the brief named, **one was measured (Mac.apk)**. BlueStacks Air needs an admin
password to install, and MacLauncher needs someone to accept the Android SDK terms before it will
start an app; both stopped there, as briefed (details in [What ran and what didn't](#what-ran-and-what-didnt)).

<!-- HEADLINE -->

## What ran and what didn't

| Rival | Version | Installed? | Measured? |
|---|---|---|---|
| Denizen | Java lane `denizen-art` (installed runtime, see the run JSON for its SHA-256); Flutter via `denizen run`, repo `HEAD` | already installed | yes, all six apps, back to back with Mac.apk |
| Mac.apk | 1.0.2404 (latest release, from the user's `~/Downloads/macapk.dmg`; notarized, Developer ID Kaleb Simpson 2G75R49XQL) | yes: `/Applications/Mac.apk.app`, runtime via its own `macapk-installhelper runtime-install` | yes, all six apps |
| MacLauncher | 0.8.3 (latest release, `MacLauncher.app.zip`, SHA-256 `83c5a394…6ad4`; ad-hoc signed, Gatekeeper rejects it) | unpacked in `/Volumes/denizen-src/rivals/maclauncher/app`, nothing in `/Applications` | **no**: blocked on the Android SDK terms (below) |
| BlueStacks Air | 5.21.795.7549 (official `getdownloadnow?platform=mac` → `ak-build.bluestacks.com`) | **no**: the `.pkg` needs an admin password | **no** |

**BlueStacks Air.** The official download is `BlueStacksInstaller_5.21.795.7549.pkg` (1.03 GB,
notarized, "Developer ID Installer: now.gg, Inc. (UJYFHY4XNR)"). Its two packages,
`com.now.gg.BlueStacks` (2.8 GB installed, into `/Applications/BlueStacks.app`) and
`com.now.gg.BlueStacksAirMIM` (into `/Applications/BlueStacks Air multi-instance manager.app`), are
both `auth="Root"` with postinstall scripts and `rootVolumeOnly`. Installing needs an administrator
password, so I stopped there. To continue: `sudo installer -pkg
/Volumes/denizen-src/rivals/bluestacks/download/BlueStacksInstaller_5.21.795.7549.pkg -target /` (or open it),
then any first-run sign-in, then `bench/rivals/run.sh` with a BlueStacks adapter (it would need adb into
the VM; not written).

**MacLauncher.** MacLauncher is a game launcher (Electron) whose Android runtime ("MacLauncher Android",
runtime id `klepton`) has a JVM engine and an ART engine. It has a headless command line, the one its own
`.command` shortcuts use (`ELECTRON_RUN_AS_NODE=1 MacLauncher.app/Contents/MacOS/MacLauncher
app.asar/src/core/game-cli.js --game <apk> --user-data <dir>`), and `--inspect` worked on DadosD
(detected as an Android app, runtime `klepton`, alternatives `macapk` and `aim`). Launching, even on the
default JVM engine, stops with "MacLauncher Android is required. Run with --yes
--accept-runtime-licenses": its runtime download includes Google's Android 16 system image under the
Android SDK terms (https://developer.android.com/studio/terms). Accepting a licence on the user's behalf
was refused by this session's permission check, so nothing was downloaded. With the user's go-ahead the
same command with `--yes --accept-runtime-licenses` installs it into the isolated user-data folder on
the project volume, and both engines can then be measured with the same harness.

## Method

Everything a number depends on is measured from outside the runtime by one tool,
`bench/rivals/probe.swift`, so no runtime is timed by its own logging.

- **Apps.** The four F-Droid APKs our Lane J tests use (SHA-256s match `lanej/build-j2.sh`) and two
  Flutter release APKs from `docs/BENCHMARKS.md` (Material 3 demo, Wonderous), copied to
  `/Volumes/denizen-src/rivals/apks/`. Note A Spend was not used.
- **How each app starts.** Each runtime's own per-app executable, spawned directly by the harness:
  - Denizen, Java apps: `~/Library/Application Support/Denizen/art/bin/denizen-art <apk>` with
    `DENIZEN_APPS_DIR` in the work folder, `DENIZEN_TEST_PASTEBOARD=1`, `DENIZEN_TEST_NO_OPEN_URL=1`,
    `DENIZEN_FIRST_FRAME_LOG=1`; the APK's odex was made once beforehand with the installed `denizen-compile`
    (what `denizen install` does).
  - Denizen, Flutter apps: `denizen run <apk>` (repo build), `DENIZEN_APPS_DIR` in the work folder.
  - Mac.apk: each APK installed with Mac.apk's own headless installer
    (`macapk-installhelper install --apk <apk> --source gui`), which makes `/Applications/<App>.app`;
    the harness runs that bundle's executable, which execs Mac.apk's shared runtime in place.
  Launching through `open` or the Dock adds LaunchServices time to every runtime alike; it is not included.
- **Warm runs.** One untimed launch first (Mac.apk converts the app's DEX to Java bytecode on its first
  launch; Denizen unpacks a Flutter APK), reported separately as *first launch*. Then 3 timed launches.
- **Launch clock.** `t0` is taken just before `posix_spawn`. *First window* is when a window of at least
  120×120 pt owned by the runtime's processes is on screen (`CGWindowListCopyWindowInfo`, polled every
  5 ms). *Visually complete* is the first window capture after which the window stays within one grey
  level (mean absolute difference of a 32×32 grey thumbnail) of its final look; the window is captured
  about every 30 ms for 12 s after it appears. Both clocks are the same code for every runtime.
- **Memory.** `proc_pid_rusage` (`RUSAGE_INFO_V4`) summed over every process of the runtime: the app's
  process and all its descendants, plus, for Mac.apk, anything running from its runtime folder or
  app bundle. *Footprint* is `ri_phys_footprint` (Activity Monitor's Memory, `footprint`'s Footprint),
  cross-checked with Apple's `footprint` tool on the first timed run of each cell. *Settled* is read 15 s
  after the first window; *peak* is the highest footprint sum of the samples taken every 0.5 s from spawn
  to the end of the run. RSS is `ri_resident_size`.
- **Idle CPU.** CPU time (`ri_user_time + ri_system_time`) of the same processes over 5 s right after the
  settled reading; 100% is one core.
- **Processes.** Count of the selected processes at the settled reading.
- **Machine load.** Before each run the harness waits until nobody has touched the keyboard, mouse or
  trackpad for 20 s (up to 5 min) and the CPU is at least 70% idle (up to 90 s), and records the 1-minute
  load average with every run. The Mac was shared with another agent building and testing ART all session.
- **Runs a person touched.** The app windows open on a screen someone was using. After a click landed in a
  Mac.apk window mid-run (its log shows a trackpad touch that ran "Gerar dados"), the harness reads the
  system's HID idle time at the end of each run and samples the cursor every 0.5 s. A run with input during
  it and the cursor over the app's window at any sample is kept on disk, flagged, left out of the tables,
  and replaced by another run (up to twice the planned number). Runs recorded before the cursor sampling
  was added are left out on any input at all. `tables.md` lists every run left out and why.
- **Does it work?** The same interaction our Lane J tests do, driven from outside by `bench/rivals/interact.py`:
  DadosD, tap "Gerar dados"; BmiCalc, enter 5 ft 9 in and 70 kg and tap Calculate. Clicks and keys go
  through the HID event tap after the app is activated, and the tool refuses to click unless the app's
  window is the topmost window at that point, then puts the cursor back. The clipboard is saved and
  restored around the test. Pass/fail is read off the after-screenshot.
- **Disk.** `du -skP` (allocated blocks, symlinks not followed) of every place each runtime writes.
- **Screenshots** are of the app's window only (`CGWindowListCreateImage` with the window's id), never the
  screen.

<!-- RESULTS -->
