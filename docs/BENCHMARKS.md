# Benchmarks: Denizen vs the Android Emulator

Same four arm64 release APKs, same Mac, run natively with `denizen` and inside the
Android Emulator. Everything here comes from `bench/run.sh`; the raw output of
this run is in `bench/results/2026-11-29/`. The older
[bench-2026-11-28.md](bench-2026-11-28.md) compared against a headless emulator
that had just booted and is superseded by this page.

## Headline

Medians of 3 runs. Lower is better except where noted. "Emulator" means a
booted AVD with a window and host GPU.

| | Denizen | Android Emulator | Result |
|---|---|---|---|
| Launch, wall clock, app files already unpacked / process restarted | 505–722 ms | 168–192 ms | **Emulator wins** about 3× |
| Launch, inside the host (from `main()` to first frame) | 134–162 ms | 168–192 ms (warm), 264–348 ms (cold) | Denizen wins, but the two clocks start at different points (see Method) |
| First launch of a never-seen APK | 2.0–3.0 s (unpack) | n/a (install takes 0.3–0.6 s, not included above) | not comparable |
| Boot | none | 10.2 s cold boot | Denizen |
| Memory per app, owned by the app's process | 78–104 MB footprint (134–148 MB RSS) | 84–125 MB inside the guest (PSS), but the VM holds **2.6–3.0 GB** footprint (1 run, see caveats) and 3.3–4.7 GB RSS | Denizen, roughly 25–35× less per app |
| Idle CPU, 5 s window, one core = 100% | 0.8–1.0% | 8.7–10.5% (18% with no app) | Denizen, about 10× less |
| CPU benchmark (5 tests) | 4 of 5 within 4% of the emulator, primes 1.86× faster | | tie, one Denizen win |
| Render benchmark, raster p95 | 4.75 ms | 10.98 ms | Denizen 2.3×, but not like for like (see caveats) |
| Render benchmark, fps | 119 | 60 | Denizen, mostly a refresh-rate gap (120 Hz vs the emulator's 60 Hz cap) |
| Disk | 31 MB runtime + 4–52 MB per app | 1.15 GB emulator + 4.36 GB system image + AVD (11.6 GB here, of which 1 GB snapshots) | Denizen |

Where the emulator wins: once it is booted, it starts these apps faster than
`denizen run` does by wall clock (about 170–350 ms against 500–720 ms). Most of the
Denizen gap is not the engine; it is about 350–560 ms spent in the `denizen` CLI
before `denizen-host` starts (probing the APK, preparing the bundle, exec).

## Hardware and software

| | |
|---|---|
| Machine | Mac16,8, Apple M4 Pro, 14 cores, 20-core GPU, 24 GB RAM |
| OS | macOS 26.7.3 (25G342), on AC power |
| Display | 3024×1964 Retina, ProMotion (Denizen's display link ran at 120 Hz) |
| Denizen | `.build/release/denizen`, runtime engine 371f772 (Flutter 3.50), Impeller on Metal for all four apps |
| Emulator | Android Emulator 36.4.9.0, AVD `Pixel_9_Test`: android-36 `google_apis` arm64, 4 cores, 2 GB RAM, 1080×2424 at 420 dpi, 60 Hz |
| Emulator graphics | window shown, `-gpu host`; log says `Graphics backend: gfxstream`, Vulkan and GLES both on `host` (Metal underneath). Flutter inside the guest used **Impeller on OpenGLES** |
| Emulator flags | `-gpu host -no-snapshot -read-only -no-boot-anim -no-audio -verbose`. `-read-only` keeps the AVD on disk untouched, `-no-snapshot` forces a cold boot |
| Denizen window | 412×860 pt content, which is 824×1720 px at 2×. The emulator draws 1080×2424 px, 1.84× more pixels |

The machine is shared with other work. Before every sample the harness waited
for the CPU to be at least 80% idle and recorded the load; the lowest idle seen
before any recorded sample was 86%. The 1-minute load average, which includes the
emulator's own threads, was under 3.7 in every denizen run and reached 11.2 in the
emulator phase (`quiet` field in each run's JSON), so treat emulator cells with a
wide min–max as noisy.

APKs: Note A Spend 1.0.24 `base.apk` (149 MB), aom_bench (15 MB), Material 3
demo (18 MB), Wonderous (61 MB).

## Method

Everything is driven by `bench/run.sh` (prerequisites are in its header). Denizen
runs first, then the emulator; the two never run at the same time.

### Denizen (`bench/denizen_bench.py`)

- `DENIZEN_APPS_DIR=/tmp/denizen-bench-apps`, so real installed apps and their data are
  never touched. The harness refuses to run if that points at the real apps
  folder.
- **Cold** = `DENIZEN_APPS_DIR/<pkg>` deleted, then `denizen run <apk>`. Includes unpack.
  3 runs. The macOS file cache is not purged (that needs root), so "cold"
  means a first launch, not a cold disk.
- **Warm** = `denizen run <apk>` again with the folder already unpacked. 3 runs.
  This is also what memory and CPU are sampled from.
- **First frame, two clocks.** *Wall* is `perf_counter` from just before the
  process is spawned to the moment the line `[denizen] first frame presented at N ms`
  appears on stderr. *Host* is that `N`, counted from `denizen-host`'s `main()`.
  The difference is the work `denizen run` does before the host starts.
- **Memory** 10 s after first frame: `ps -o rss` and `footprint` (phys_footprint).
- **Idle CPU** over the next 5 s: difference in `ps -o time` divided by elapsed
  time, so 100% is one core.
- Processes are stopped with SIGTERM, only the ones the harness started.

### Emulator (`bench/emu_bench.py`)

- Boot: time from spawning `emulator` to `sys.boot_completed=1`. Then 60 s of
  settling, then a baseline with no app: qemu RSS, `top` memory and CPU over 5 s.
- Per APK: install with `-t -g`, then 3 runs of cold, warm, hot.
- **Cold** = `am force-stop`, then `adb root` + `echo 3 > /proc/sys/vm/drop_caches`
  in the guest, then `am start -W`. The process starts from nothing and the
  guest's page cache is empty; the host's cache of the disk image is not dropped.
- **Warm** = `am force-stop` only, then `am start -W`. The guest cache is warm.
  This is the closest match to Denizen's warm.
- **Hot** = HOME key, then `am start -W` with the process still alive.
  Denizen has no equivalent.
- **Start time** = `TotalTime` from `am start -W`. For a FlutterActivity without
  a splash screen, Android delays the first draw until Flutter has drawn its
  first frame, so this is close to Flutter's first frame. Evidence: for aom_bench,
  Material 3 demo and Wonderous, the `Fully drawn` line (which Flutter reports
  on its first frame) equals `TotalTime` in every run. Note A Spend uses its own
  activity and logs no `Fully drawn`, only `Displayed`; its logcat shows the
  Dart startup finishing a few ms before `Displayed`, so I treat its number the
  same way but it is less certain.
- **Memory** 10 s after the app is up: `dumpsys meminfo <pkg>` TOTAL PSS (inside
  the guest), plus the qemu processes on the Mac: `ps` RSS, `top` MEM and
  compressed memory, and `footprint` when it works.
- **Idle CPU**: the whole emulator (qemu and its helper) over 5 s, same method
  as denizen. This is the true host cost, because the VM's CPU use is the price of
  running the app there.
- `dumpsys gfxinfo` is saved but not useful: Flutter draws through its own
  surface, not HWUI (it reports 1 frame).
- The emulator is killed with `adb emu kill` at the end.

### aom_bench

The same APK prints `BENCH <name> <value> <unit>` lines. Denizen: from the 3 warm
runs. Emulator: from the cold launch of each of the 3 runs, read from logcat.

## Results

Medians, with (min–max) over 3 runs.

### Start time to first frame (ms)

| App | Denizen first run (wall) | Denizen warm, wall | Denizen warm, host | emu cold | emu warm | emu hot |
|---|---|---|---|---|---|---|
| Note A Spend | 2,039 (2,016–2,071) | 574 (571–584) | 162 (157–182) | 348 (295–385) | 192 (170–202) | 38 (36–88) |
| Material 3 demo | 2,637 (2,620–2,658) | 505 (495–514) | 134 (128–145) | 270 (254–1,030) | 181 (179–234) | 33 (32–38) |
| Wonderous | 3,034 (3,004–3,043) | 722 (712–725) | 160 (152–165) | 264 (248–290) | 168 (136–182) | 42 (40–44) |
| aom_bench (see caveat 4) | 2,591 (2,568–2,598) | 492 (465–497) | 136 (121–149) | 1,730 (1,726–1,746) | 1,643 (1,640–1,645) | 36 (30–42) |

The Denizen first-run column is `denizen run` on a fresh folder: 1.9–2.9 s of it is
unpacking before the host starts. Denizen cold host times (not shown) are 120–182 ms,
same as warm. The 1,030 ms Material 3 cold sample is the first cold launch
right after install; the other two were 254 and 270 ms.

Breakdown of the Denizen warm wall time: host 134–162 ms, plus 344–412 ms in the
CLI before the host starts (Wonderous: 557–565 ms, its APK is bigger).

### Memory after 10 s idle (MB)

| App | Denizen RSS | Denizen footprint | emu app PSS (guest) | emu qemu RSS (Mac) | emu qemu `top` MEM (Mac) |
|---|---|---|---|---|---|
| Note A Spend | 142 (142–143) | 88 (88–88) | 93 (92–98) | 3,534 (3,316–4,654) | 4,826 (4,794–4,872) |
| Material 3 demo | 135 (135–135) | 78 (78–78) | 84 (83–85) | 3,802 (3,799–3,807) | 4,620 (4,610–4,638) |
| Wonderous | 134 (134–134) | 94 (94–94) | 88 (88–92) | 3,868 (3,867–3,875) | 4,730 (4,676–4,938) |
| aom_bench | 148 (146–149) | 104 (102–105) | 125 (125–127) | 3,750 (3,739–3,761) | 4,810 (4,772–4,816) |

Emulator with no app, after boot and 60 s settle: qemu RSS 4,515 MB, `top` MEM
4,594 MB, CPU 18% of one core.

The emulator's own footprint was only read in an earlier one-run trial, before
`footprint` and `vmmap` started hanging on this Mac (see caveat 7): 2,558 MB
with no app, 2,677 MB with Material 3 demo, 2,888 MB with aom_bench
(`bench/results/2026-11-29/trial-pre-hang/`). That is the number I would quote for
"memory the VM owns"; RSS and `top` MEM also count file-backed pages of the disk
images and swing as macOS compresses the process (RSS 3.3–4.7 GB across runs).

### Idle CPU over 5 s, 10 s after start (% of one core)

| App | denizen-host | emulator (qemu, whole VM) |
|---|---|---|
| Note A Spend | 0.8 (0.8–1.0) | 10.5 (6.7–28.8) |
| Material 3 demo | 1.0 (0.8–1.0) | 9.5 (9.2–9.7) |
| Wonderous | 0.8 (0.8–0.8) | 8.7 (8.1–14.2) |
| aom_bench (see caveat 5) | 12.5 (11.3–12.7) | 50.7 (49.6–52.4) |

### aom_bench

Higher is better except ms and s.

| Test | Denizen | Emulator | Denizen ÷ emu | better |
|---|---|---|---|---|
| primes_to_200k (runs/s) | 1,266 (1,251–1,275) | 682 (675–684) | 1.86× | Denizen |
| fib_27_recursive (runs/s) | 1,216 (1,215–1,225) | 1,215 (1,214–1,223) | 1.00× | tie |
| sort_100k_doubles (runs/s) | 39.4 (39.4–44.6) | 40.3 (40.2–42.5) | 0.98× | tie |
| json_roundtrip_2k (runs/s) | 623 (611–623) | 601 (596–603) | 1.04× | tie |
| matmul_120 (runs/s) | 214 (175–217) | 209 (208–212) | 1.02× | tie |
| render fps | 119 (113–120) | 60 (60–60) | 2.00× | Denizen (see caveat 3) |
| render frame p50 (ms) | 12.05 (11.99–12.06) | 21.17 (20.48–21.55) | 0.57× | Denizen |
| render frame p95 (ms) | 14.93 (13.96–20.70) | 23.88 (23.07–24.51) | 0.63× | Denizen |
| render build p95 (ms) | 8.67 (8.63–10.21) | 12.02 (11.97–12.37) | 0.72× | Denizen |
| render raster p95 (ms) | 4.75 (4.56–5.13) | 10.98 (10.61–11.23) | 0.43× | Denizen |
| frames over 16.7 ms | 15 (12–75) | 306 (305–306) | | Denizen |
| frames in 5 s | 604 (575–605) | 306 (305–306) | | |

Compared with the 2026-11-28 page, the emulator's CPU numbers are far better
here (primes 682 against 236 runs/s). That run used a headless emulator right
after boot; this one has a window, host GPU and a 60 s settle. With a fair
emulator, the CPU gap closes to roughly zero for four of five tests.

### Disk

| Item | Size |
|---|---|
| Denizen runtime (engine + host, shared by all apps) | 31 MB |
| Denizen library substitutes (TFLite, llama.cpp) | 18 MB |
| Denizen per-app folder: aom_bench / Material 3 / Note A Spend / Wonderous | 4 / 7 / 12 / 52 MB |
| Emulator binaries | 1,152 MB |
| Emulator system image (android-36 google_apis arm64) | 4,363 MB |
| AVD `Pixel_9_Test` (userdata + snapshots) | 11,557 MB |
| Emulator guest install dir: aom_bench / Material 3 / Note A Spend / Wonderous | 15 / 18 / 151 / 62 MB |

`du -sk`, allocated blocks. The AVD size is what this AVD has accumulated
(about 10 GB of userdata, 1 GB of snapshots); a fresh one is smaller. The
emulator's per-app cost is the installed APK plus guest data; Denizen stores the
unpacked bundle, and Wonderous (52 MB for a 61 MB APK) shows that when assets
dominate, the two are about the same.

## Caveats

1. **The two "first frame" clocks start at different places.** Denizen's host time
   starts at `main()`; the emulator's `TotalTime` starts when the activity
   manager receives the intent, with the OS already booted and zygote ready.
   Denizen's wall time adds the CLI's pre-work. I report both for Denizen and do not pick
   the flattering one. Launching an *installed* Denizen app (a `.app` made by
   `denizen install`) may skip the probe; I did not measure that, because it would
   touch real installed apps' data.
2. **"Cold" means different things.** On the emulator the guest page cache is
   dropped. On Denizen the file cache is warm and the cold case is a fresh unpacked
   folder. macOS purge needs root and I did not use it.
3. **Render numbers are not like for like.** The emulator is capped at 60 Hz and
   Denizen ran at 120 Hz, so the 2× fps gap is mostly the refresh rate. The emulator
   draws 1.84× more pixels, and the two use different Impeller backends (Metal on
   Denizen, OpenGLES through gfxstream on the emulator). Per-frame cost (raster p95,
   build p95) is the better comparison; even so, a different backend and pixel
   count mean the ratio says "this setup", not "Metal vs GLES".
4. **aom_bench start times are not comparable.** The app runs a 1.5 s CPU test
   right after its first frame. On the emulator its first frame arrives at
   1.7 s (`Displayed` waits for it); on Denizen it arrives at 120–150 ms. I did not
   investigate why; I leave it out of the launch conclusions.
5. **aom_bench idle CPU is not idle.** It has a repeating `AnimationController`
   that never stops, so 12.5% (Denizen) and 50.7% (emulator) are the cost of a running
   ticker, not of sitting idle.
6. **A one-off slow first launch on denizen.** The very first launch of aom_bench ever
   (before the harness runs) reached first frame at 1,727 ms, which matches the
   "Metal pipeline compile, once" note in the older page. It did not repeat in
   any cold or warm run here (log: `trial-pre-hang/denizen-first-ever-launch-aom_bench.stderr.log`).
7. **Emulator host memory is only partly measured.** `footprint -p <qemu>` hung
   partway through an earlier emulator pass; after that `footprint` and `vmmap`
   hung on every process, including a plain shell, so for the final run the
   `footprint` column is empty and I fell back to RSS and `top` MEM. The three
   footprint values quoted above come from a one-run trial taken while it still
   worked (settle 15 s, 1 run, an earlier version of the harness). The
   cause of the hang is not known; the harness now gives up after 20 s. Denizen's
   footprint values come from the full run, taken before the hang. As a
   cross-check on a later Denizen launch, `top` MEM was 76 MB against footprint
   78 MB, so `top` MEM tracks footprint for Denizen but overshoots it for qemu.
8. **A VM is shared between apps; Denizen processes are not.** The emulator's ~2.6–3.0
   GB is paid once however many apps you install in it, while each Denizen app
   costs its own 80–105 MB. On memory the break-even is roughly 25–35 apps open at once.
   This benchmark runs one app at a time.
9. **The emulator was started cold (`-no-snapshot`).** A Quick Boot snapshot
   restore, the usual developer setup, would boot faster; I did not measure it.
   Boot took 10.2 s in the final run and 10–11 s in earlier attempts.
10. **Small sample.** 3 runs per cell, one machine, one emulator configuration (4
    cores, 2 GB). The AVD's `hw.gpu.enabled = no` in `config.ini` was overridden
    by `-gpu host`; the log confirms host GPU.
11. **Not measured:** battery or power draw, thermal behaviour, WindowServer and GPU
    time on the Mac, scrolling or input latency, whether each app behaves
    correctly in each runtime (see COMPAT.md), Skia on Denizen (all four apps ran Impeller),
    and an emulator with a different GPU mode.
12. **`adb_root` reads `false` in `emu/emulator.json`.** That is a recording bug in
    the harness version that produced these results: it looked for "restarting adbd
    as root" on stdout, but adb prints that on stderr. Root did work (checked by
    hand afterwards: `uid=0`, and `echo 3 > /proc/sys/vm/drop_caches` succeeds), and
    the harness now records `uid=0` from `id` instead. The raw file is left as produced.
13. **Machine shared with other work.** See the quiet-gate note above; one
    sample had load1 7.6, and the highest-variance cells (Note A Spend emulator
    idle CPU 6.7–28.8%, Material 3 cold 1,030 ms) are visible in the min/max.

## Reproduce

```sh
APK_NOTESPEND=/path/to/note-a-spend.apk bench/run.sh
```

About 30 minutes, with an emulator window open. Prerequisites, environment
variables and the list of APK overrides are at the top of `bench/run.sh`.
Output goes to `bench/results/<date>/`: `env.json` (hardware and versions),
`denizen/<app>/` and `emu/<app>/` (one JSON per run plus raw logs, logcat, meminfo,
gfxinfo), `disk.json`, `summary.json` and `tables.md` (the tables above).
`SKIP_DENIZEN=1` or `SKIP_EMU=1` runs one side; `bench/summarize.py <dir>` rebuilds
the tables from existing results.

## Addendum: launching an installed .app (2026-11-29)

The wall-clock launch figures above go through `denizen run`, which re-reads the
APK on every start. An installed `.app` skips that: its host reads
`Resources/denizen.json` and starts the engine directly.

`bench/installed_launch.py ~/Applications/aom_counter.app` (counter test app, 4 warm runs):

| Run | Wall clock (exec → first frame) | Host's own first-frame time |
|---|---|---|
| 1 | 177 ms | 147 ms |
| 2 | 183 ms | 142 ms |
| 3 | 207 ms | 174 ms |
| 4 | 171 ms | 133 ms |

So an installed app launches in 171–207 ms, level with the emulator's
168–192 ms for a warm process restart, and with no 10 s emulator boot first.
Caveats: a counter app, not the four benchmark apps; wall clock is measured by
polling the log every 5 ms; launch via `open`/Dock adds LaunchServices time
that neither side's figure includes.
