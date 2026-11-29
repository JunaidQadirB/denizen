### Start time to first frame (ms, median (min–max), 3 runs)

| App | aom cold, wall | aom cold, host | aom warm, wall | aom warm, host | emu cold | emu warm | emu hot |
|---|---|---|---|---|---|---|---|
| aom_bench | 2,591 (2,568–2,598) | 121 (120–150) | 492 (465–497) | 136 (121–149) | 1,730 (1,726–1,746) | 1,643 (1,640–1,645) | 36 (30–42) |
| material_3_demo | 2,637 (2,620–2,658) | 154 (133–162) | 505 (495–514) | 134 (128–145) | 270 (254–1,030) | 181 (179–234) | 33 (32–38) |
| note_a_spend | 2,039 (2,016–2,071) | 166 (156–182) | 574 (571–584) | 162 (157–182) | 348 (295–385) | 192 (170–202) | 38 (36–88) |
| wonderous | 3,034 (3,004–3,043) | 157 (148–163) | 722 (712–725) | 160 (152–165) | 264 (248–290) | 168 (136–182) | 42 (40–44) |

### Memory after 10 s idle (MB, median (min–max))

| App | aom RSS | aom footprint | emu app PSS (guest) | emu qemu RSS (host) | emu qemu `top` MEM (host) | emu qemu compressed (host) |
|---|---|---|---|---|---|---|
| aom_bench | 148 (146–149) | 104 (102–105) | 125 (125–127) | 3,750 (3,739–3,761) | 4,810 (4,772–4,816) | 661 (651–672) |
| material_3_demo | 135 (135–135) | 78 (78–78) | 84 (83–85) | 3,802 (3,799–3,807) | 4,620 (4,610–4,638) | 617 (613–621) |
| note_a_spend | 142 (142–143) | 88 (88–88) | 93 (92–98) | 3,534 (3,316–4,654) | 4,826 (4,794–4,872) | 861 (0–1,375) |
| wonderous | 134 (134–134) | 94 (94–94) | 88 (88–92) | 3,868 (3,867–3,875) | 4,730 (4,676–4,938) | 557 (552–559) |

Emulator with no app running (after boot + settle): qemu RSS 4515.0 MB, `top` MEM 4593.5 MB, compressed 0 MB, footprint None MB (None = footprint hung), CPU 17.97% of one core.

### Idle CPU over 5 s after 10 s idle (% of one core, median (min–max))

| App | aom-host | emulator (qemu, whole VM) |
|---|---|---|
| aom_bench | 12.5 (11.3–12.7) | 50.7 (49.6–52.4) |
| material_3_demo | 1.0 (0.8–1.0) | 9.5 (9.2–9.7) |
| note_a_spend | 0.8 (0.8–1.0) | 10.5 (6.7–28.8) |
| wonderous | 0.8 (0.8–0.8) | 8.7 (8.1–14.2) |

### aom_bench (median (min–max) over 3 runs; higher is better except ms/s)

| Test | aom | Emulator | aom ÷ emu | better |
|---|---|---|---|---|
| primes_to_200k (runs/s) | 1,266 (1,251–1,275) | 682 (675–684) | 1.86× | aom |
| fib_27_recursive (runs/s) | 1,216 (1,215–1,225) | 1,215 (1,214–1,223) | 1.00× | tie |
| sort_100k_doubles (runs/s) | 39.4 (39.4–44.6) | 40.3 (40.2–42.5) | 0.98× | tie |
| json_roundtrip_2k (runs/s) | 623 (611–623) | 601 (596–603) | 1.04× | tie |
| matmul_120 (runs/s) | 214 (175–217) | 209 (208–212) | 1.02× | tie |
| frames (count) | 604 (575–605) | 306 (305–306) | 1.97× |  |
| fps (fps) | 119 (113–120) | 60 (60–60) | 2.00× | aom |
| frame_p50 (ms) | 12.05 (11.99–12.06) | 21.17 (20.48–21.55) | 0.57× | aom |
| frame_p95 (ms) | 14.93 (13.96–20.70) | 23.88 (23.07–24.51) | 0.63× | aom |
| build_p95 (ms) | 8.67 (8.63–10.21) | 12.02 (11.97–12.37) | 0.72× | aom |
| raster_p95 (ms) | 4.75 (4.56–5.13) | 10.98 (10.61–11.23) | 0.43× | aom |
| janky_over_16ms (frames) | 15.0 (12.0–75.0) | 306.0 (305.0–306.0) | 0.05× | aom |
| total_wall_time (s) | 13.16 (13.13–13.16) | 13.14 (13.13–13.15) | 1.00× | tie |

### Disk

| Item | Size |
|---|---|
| aom runtime (engine + host, shared by all apps) | 31 MB |
| aom library substitutes (TFLite, llama.cpp) | 18 MB |
| aom CLI binary | 0 MB |
| aom per-app folder, note_a_spend (APK 149 MB) | 12 MB |
| aom per-app folder, aom_bench (APK 15 MB) | 4 MB |
| aom per-app folder, material_3_demo (APK 18 MB) | 7 MB |
| aom per-app folder, wonderous (APK 61 MB) | 52 MB |
| Emulator binaries | 1,152 MB |
| Emulator system image (android-36 google_apis arm64) | 4,363 MB |
| AVD Pixel_9_Test (userdata + snapshots) | 11,557 MB |
| Emulator guest install dir, aom_bench | 15 MB |
| Emulator guest install dir, material_3_demo | 18 MB |
| Emulator guest install dir, note_a_spend | 151 MB |
| Emulator guest install dir, wonderous | 62 MB |
