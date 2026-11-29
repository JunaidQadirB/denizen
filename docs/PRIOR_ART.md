# Prior art (2026-11-29)

Research by a read-only research agent, from pages and source it read.
Confidence tags: [HIGH] read in source or docs, [MED] secondary sources,
[LOW] thin evidence.

## Bottom line

"First to run APKs natively on a Mac" **does not hold**. Mac.apk, AIM and
MacLauncher already run Android apps on Apple Silicon without a VM, and
Mac.apk already runs Android Flutter release apps. Our defensible claims are
narrower (below). Our strongest pitch is measured footprint and speed; see
[BENCHMARKS.md](BENCHMARKS.md).

## Existing approaches

| Project | Approach | Platform | VM? | Status | URL |
|---|---|---|---|---|---|
| Mac.apk | dex2jvm → HotSpot; own framework in AppKit; arm64 .so via Bionic shim; ANGLE/MoltenVK. Runs Flutter apps by loading Android's libflutter.so + libapp.so | macOS 26.4+, Apple Silicon | No | Alpha, very active, AGPL-3.0; 57/78 apps fully playable | github.com/kksimp/Mac.apk |
| AIM (formerly artm) | Unmodified Android 16 arm64 userspace (linker64, bionic, ART, framework, SurfaceFlinger) on an in-process Linux-syscall layer; HALs to CoreAudio/Metal/AppKit | macOS, Apple Silicon | No | Since 2026-08 | github.com/hahnlee/aim |
| MacLauncher Android | JVM path (dex2jvm + Robolectric android-all) and ART path (AIM's ART port); native libs via Klepton | macOS, Apple Silicon | No | Since 2026-10 | github.com/procrastinine/maclauncher-android |
| Klepton | Relinks Android .so to Mach-O; synthetic JavaVM/JNIEnv ("no ART, no JVM"); bionic → libSystem; Unity VR games | visionOS, macOS | No | Since 2026-08 | github.com/shinyquagsire23/Klepton |
| andromach | Real Android userland precompiled to signed Mach-O on a Linux-syscall runtime; boots toybox/mksh, ART planned | Apple Silicon | No | Very early | github.com/tapacuk93/andromach |
| Android Translation Layer | AOSP ART + libcore, Android APIs reimplemented, GTK widgets | Linux | No | Active, NLnet-funded, GPL-3.0 | gitlab.com/android_translation_layer |
| Shashlik | Modified AOSP stack, x86 only | Linux | Partial | Dormant since 2016 [MED] | cnx-software |
| Anbox / Waydroid | Full Android in LXC | Linux | Container | Anbox archived 2024; Waydroid active | anbox, waydro.id |
| ARC Welder / ARChon | Android 4.4 on Native Client in Chrome | Chrome | NaCl | Dead | Wikipedia |
| BlueStacks Air | Android VM for games | macOS M1–M4 | Yes | Active | bluestacks.com/mac |
| Windows Subsystem for Android | Android in Hyper-V | Windows 11 | Yes | Ended 2025-03 | theregister, microsoft/WSA |
| Genymotion Desktop | QEMU on Hypervisor.framework | Multi | Yes | Active | genymotion |
| Darling / Wine | Architecture references (other directions) | Linux / multi | No | Active | darlinghq.org, Wine |

## Per-technique verdicts

1. **Android `libapp.so` loaded unmodified into a macOS-built engine** (embedder API, snapshot feature check patched): *first as far as we can find in this form* [MED]. Close prior art: Mac.apk runs Android Flutter apps by translating Android's own `libflutter.so` and loading `libapp.so` through its Bionic shim [HIGH]. blutter and reFlutter touch `libapp.so` for analysis only.
2. **Fake JVM / JNIEnv with no Java:** *prior art exists* [HIGH]: FalsoJNI, fake-jni, droidports, AndroidNativeEmu, Klepton. Narrow sub-claim (package:jni / jnigen / pigeon native interop answered without a JVM): none found, not exhaustively searched [LOW-MED].
3. **AAPCS64 vs Apple variadic ABI bridge:** *prior art exists* [HIGH]: Mac.apk `bionic_shim_jni_bare.cpp` (public 2026-10-19); MacLauncher docs.
4. **ART natively on macOS with a framework on native UI:** *prior art exists* [HIGH]: AIM (ART on Apple Silicon), MacLauncher's ART binding, ATL (Linux/GTK). AOSP removed darwin host ART (commit 47f9c9f).

## Strongest defensible claim

> As far as we can find, apk-on-mac is the first to run an unmodified
> Android-built Flutter release snapshot (`libapp.so`) on a macOS-built
> Flutter engine through the embedder API, instead of running Android's own
> `libflutter.so` under a Bionic shim as Mac.apk does, and the first to
> answer Flutter's package:jni/jnigen interop from a native JNIEnv with no JVM.

Don't claim "first" for: APKs on Mac without an emulator, Flutter APKs on Mac,
fake JNI, the variadic bridge, or ART on macOS. Recheck Mac.apk (active,
public) before publishing anything.

## Sources

- https://github.com/kksimp/Mac.apk · /wiki/How-Mac.apk-Works · /blob/main/runtime/translator/src/bionic_shim_jni_bare.cpp · /blob/main/COMPATIBILITY.md · /blob/main/runtime/translator/src/bionic_shim.cpp (read in clone, not verifier-checked)
- https://github.com/kksimp/dex2jvm
- https://github.com/hahnlee/aim
- https://github.com/procrastinine/maclauncher-android
- https://github.com/shinyquagsire23/Klepton
- https://github.com/tapacuk93/andromach
- https://gitlab.com/android_translation_layer/android_translation_layer · https://nlnet.nl/project/ATL/
- https://github.com/aa-forks/FalsoJNI · https://github.com/dukeify/fake-jni · https://github.com/johnnyonflame/droidports
- https://github.com/worawit/blutter · https://github.com/Impact-I/reFlutter
- https://github.com/anbox/anbox · https://waydro.id/
- https://en.wikipedia.org/wiki/Google_App_Runtime_for_Chrome
- https://www.cnx-software.com/2016/03/08/run-android-apps-in-linux-with-shashlik-android-emulation-layer/
- https://www.bluestacks.com/mac · https://www.theregister.com/2024/03/05/windows_subsystem_android/ · https://github.com/microsoft/WSA
- https://docs.genymotion.com/desktop/Get_started/012_Macos_install
- https://darlinghq.org/ · https://en.wikipedia.org/wiki/Wine_(software)
- https://developer.apple.com/documentation/apple-silicon/running-your-ios-apps-in-macos
- https://android.googlesource.com/platform/art/+/47f9c9fdd01835e69b1cae705254c8e5c2b01afc
- https://github.com/robolectric/robolectric
- https://flutter.googlesource.com/mirrors/engine/+show/HEAD/docs/Custom-Flutter-Engine-Embedding-in-AOT-Mode.md
- https://docteau.github.io/pubs/octeau-fse12.pdf (title confirmed by hand)
