# ART on macOS arm64 (lane J, milestone J1)

**J1 passes.** Google's ART runtime (Android 10 ART + libcore, from
android_translation_layer's `art_standalone`) builds as native Mach-O for
Apple Silicon and runs dex code:

```console
$ out-macos/bin/dalvikvm64 -cp hello.dex Hello
Hello from ART on macOS
$ echo $?
0
```

Stderr carries three informational lines (no boot image; boot jars "not in a
known location").

## Footprint (pass criteria next to J1)

All four budgets pass; `build-macos.sh` checks them on every build and fails
if one is missed.

| Budget | Measured | Limit |
|---|---|---|
| Processes | 1 per app: `dalvikvm64` (ART + the app), 10 threads. No VM, no init, zygote, system_server or OS image | 1 |
| Hello max RSS (`/usr/bin/time -l`) | **24.6 MB** (peak footprint 9.0 MB; 16.2 MB before boot dex was stored uncompressed) | 60 MB |
| Hello startup, warm (median of 3) | **0.03 s** wall (0.05 s with deflated boot dex) | 0.3 s |
| Hello startup, first run after a rebuild | 1.6-4.6 s, once (seen twice; likely dyld and code-signature checks of the new dylibs, not measured further) | |
| Idle CPU (`Idle.java` sleeping) | **0 cs over 3 s (0.0%)**, 0 idle wakeups in `top`, RSS 23 MB | ~0% |
| Runtime on disk (bin + libs + boot jars) | **27 MB**: dalvikvm64 36 KB, `lib/art` 12 MB (with libandroidfw), core-oj 4.4 MB, core-libart 12 MB (dex stored, not deflated) | 100 MB |

For comparison, lane F runs Note A Spend at 148 MB RSS and 0.8% idle CPU. The
emulator takes several GB.

`/usr/bin/time -l out-macos/bin/dalvikvm64 -cp hello.dex Hello`, warm:

```
Hello from ART on macOS
        0.05 real         0.04 user         0.00 sys
            24756224  maximum resident set size
                1859  page reclaims
                   4  page faults
                   1  voluntary context switches
                  47  involuntary context switches
           625118833  instructions retired
           205895085  cycles elapsed
            16155152  peak memory footprint
```

What the shipped set contains: release build only (no `libartd`/`*d.so`
debug variants), no dex2oat, no libart-compiler, no boot image, two boot jars.
core-libart is 10 MB because it carries ICU4J's data (21 MB uncompressed);
its dex is 2.6 MB, core-oj's 4.4 MB. The libraries keep their symbols for
crash backtraces; `strip -x` would save only 2.4 MB.

**The fix that made RSS fit.** The first J1 build used 274 MB RSS for Hello.
ART assumes Linux's `MADV_DONTNEED` semantics (the range then reads as zero
and its memory is freed). Off Linux it memsets the range before the madvise
instead. RosAlloc does that to its whole capacity when it starts, so about
256 MB was written and stayed resident. Darwin's `MADV_DONTNEED` neither
zeroes nor reliably frees. `ReleaseAnonymousPages()` (`mem_map.cc`) now maps
fresh private anonymous memory over the range, keeping each region's current
protection. All ART call sites use it: RosAlloc, the bump-pointer, dlmalloc,
RosAlloc and malloc spaces, the large object space, the heap, IRT, and
`MemMap::MadviseDontNeedAndZero`. `kMadviseZeroes` is now true on Darwin.

The same bug was a correctness bug too. The large object space frees a block
with a bare `madvise` and expects the block to read as zero when reused. The
`fresh-memory-zeroed` check in `Smoke.java` covers that. It passes now; I did
not run it against the old build.

## Build

```sh
art/build-macos.sh /Volumes/denizen-src/lanej/art_standalone   # out: ../out-macos, build: ../build-macos
```

About 50 s from a clean clone on an M-series Mac (patches, 507 C/C++/asm
files, javac + d8 of libcore and ICU4J), then three tests. Needs Xcode clang,
`cmake`, `ninja`, `python3`, Homebrew `lz4 xz icu4c openjdk@21`, and Android
build-tools `d8`. The script applies `art/patches/*.patch` to the checkout
(skipping ones already applied), builds with `art/CMakeLists.txt`, and installs:

```
out-macos/bin/dalvikvm64
out-macos/lib/art/*.so              libart + 14 support libraries (Mach-O, ".so" names kept)
out-macos/lib/java/dex/art/*.jar    core-oj-hostdex.jar, core-libart-hostdex.jar (boot class path)
```

The output links Homebrew's lz4, xz and icu4c by absolute path, so it runs on
Macs that have them installed.

**Why not the AOSP make system:** art_standalone's make build is gcc-on-Linux
only. `art/CMakeLists.txt` lists the same modules with the same source files
(copied from each `Android.mk`) and builds them with Apple clang. Source lists
for the Java side come from libcore's own `openjdk_java_files.mk` /
`non_openjdk_java_files.mk`, read with `make`.

## What changed

Patches (against art_standalone `381138f5`): `0001` art/, `0002` libcore
natives, `0003` libbase, libnativehelper, system/core.

**Address space.** ART stores every managed reference as 32 bits and keeps the
heap below 4 GiB. macOS arm64 reserves the whole low 4 GiB as `__PAGEZERO`, and
the kernel kills arm64 binaries linked with a smaller one (tested). So the heap
lives in a 4 GiB window at `kHeapReferenceBase = 0x2000_0000_0000`
(`libartbase/base/globals.h`). The base is 4 GiB aligned, so compressing a
pointer is still truncation; decompressing ORs the base back in
(`HeapReferenceToAddress`). Moved onto the window: MemMap's low-4G linear-scan
allocator, the card table, the large-object-space bitmaps, the heap's
preferred address, lock-word forwarding addresses, and every place that turned
a raw `uint32` vreg or arg back into a pointer: interpreter JNI args, unstarted
runtime, `StackVisitor::GetThisObject`, monitor lock visiting, the debugger,
and method-handle argument copying (which compared a 32-bit vreg with a 64-bit
pointer). VarHandle views of direct ByteBuffers no longer truncate the native
address to 32 bits. The sentinel fault page is skipped (its address is inside
`__PAGEZERO`, which already faults).

**16 KiB pages.** `kPageSize` is 16384 on Apple arm64; stack-overflow gaps are
16 KiB; `MonitorPool` chunk storage is scaled so monitor ids still fit.

**Assembly for Mach-O.** `asm_support_arm64.S` has Apple `ENTRY`/`END`
(underscore symbols, `.private_extern`, no `.type`/`.size`), `SYMBOL(x)` and
`SYMPFX\arg` for C symbol references, `LOAD_RUNTIME_INSTANCE` (`@GOTPAGE`
instead of `:got:`), and `GLOBAL_LABEL_IN_FUNCTION` (Mach-O forbids global
labels inside a CFI region). In the `.S` files: `.L` labels became `L` (Mach-O's
private prefix), macro arguments are comma-separated (llvm-mc in Darwin mode
does not split on spaces), and conditional branches to the lock slow paths go
through local trampolines (Mach-O cannot relocate `b.cond` to an external
symbol). The ELF build is unchanged by construction.

**Apple arm64 calling convention.** Apple packs stack-passed arguments at
their natural size (AAPCS64 gives each 8 bytes). The generic JNI trampoline
now lays out stack arguments that way (`quick_trampoline_entrypoints.cc`),
so native methods with more than 8 integer or 8 FP arguments get the right
values. Before the fix `sumInts(1..10)` returned 36 instead of 55.

**Darwin runtime pieces.**
- ART's own futex-based locks (Mutex, ReaderWriterMutex, ConditionVariable, suspend barriers, `LockSupport.park`) run on Darwin through `base/futex_darwin.h`, a futex(2) subset on `os_sync_wait_on_address`. The pthread fallback is gone: Darwin's `pthread_rwlock` prefers writers (a recursive shared acquisition behind a waiting writer deadlocks; AIM hit this as their 0036), and pthread waits cannot be woken for empty checkpoints.
- The signal catcher resets SIGQUIT/SIGUSR1 from `SIG_IGN`: Darwin drops ignored signals even when blocked, so a VM started from a non-interactive shell hung forever in `DestroyJavaVM`.
- Fatal signals re-raise after the dump (crash reports work); native stack dumps work for the current thread (`backtrace(3)` + `dladdr`).
- `dl_iterate_phdr` replaced by a dyld image walk; `execvpe` by `execvp` with a swapped environment; arm64 fault handler reads `mcontext` `__ss`/`__es`; thread and process CPU clocks enabled.
- Defaults on macOS: no JIT (`-Xusejit:true` would need `MAP_JIT`); the runtime does not run dex2oat itself (the boot image and app odex files are made at build and install time, see below); the boot image is not relocated.
- Default boot class path: only jars that exist; no crash when libart runs from a build tree.
- libjavacore's `JNI_OnUnload` no longer aborts when ART unloads it after the last thread detached.

**dex2oat, boot image and odex (J4).** `art/CMakeLists.txt` also builds
dex2oat, libart-compiler (arm64 backend only), libart-dexlayout, VIXL
(android12-release, A64, no simulator; `build-macos.sh` fetches it at a
pinned commit) and libelffile. For how lane J uses them, see
[LANE_J.md](LANE_J.md#j4-install-time-work-boot-image-ahead-of-time-verify).
Patch changes:
- **Image header addresses are window references.** The image writer stores
  32-bit references. `ImageHeader`'s begin/end getters, `GetImageRoots`,
  `GetImageMethod` (its methods are stored as 32-bit values) and
  `ReserveBootImageMemory` add `kHeapReferenceBase`. Lock-word forwarding
  addresses in `image_writer.cc` are bin offsets, so the base is subtracted
  from them.
- **No relocation in the window.** `kDefaultMustRelocate` is
  `kHeapReferenceBase == 0`. The image is built for `--base=0x200070000000`
  and mapped there unchanged.
- **Oat files load with ART's own ELF loader.** `kUseDlopen` is false on Apple,
  because dyld cannot load ELF. Darwin refuses `PROT_EXEC` on a file mapping
  that is not code-signed (EPERM). So `ElfFileImpl::Load` maps an executable
  segment as anonymous read-write memory, reads the segment into it, and
  mprotects it to the segment's protection. No `MAP_JIT` is needed in a
  process that is not hardened.
- **JNI stubs off for quicken** when `kHeapReferenceBase != 0`, because
  compiled code assumes references are addresses below 4 GiB. Full AOT
  needs window-aware codegen first.
- **dex2oat on Darwin:** the watchdog's condition variable is initialised;
  `dladdr` gets a cast; `dex_ir.h` gets a const fix; SHA-1 comes from
  CommonCrypto (`shims/include/openssl/sha.h`). The crash dump prints arm64
  registers from the Darwin `ucontext`.

**libcore natives.** A Darwin section in `Portability.h` (byte swap, `*64`
aliases, `sendfile` emulation, xattr/`mincore` signatures, `posix_fallocate`,
`gettid`, and stand-in netlink/packet/capability/ucred types whose calls fail
with `EAFNOSUPPORT`/`ENOSYS`); Linux-only `OsConstants` left at their
placeholders; `SIGIO` for blocked-IO wakeups (Darwin has no real-time
signals); `shims/include/denizen_darwin_linux_compat.h` force-included into the
OpenJDK natives.

**Shims** (`art/shims/`): `liblog.c` (stderr logger), `dl_bio.c`
(bionic_translation's `bionic_dlopen` on dyld, resolving bare names next to
libart; the seam for a future ELF loader), `backtrace_stub.cc`,
`mterp_stub_darwin.S`, `jvm_timeout.c`, and musl's `elf.h`.

## Stubbed or not built

- **JIT**: not built. dex2oat and libart-compiler are built since J4 but compile no machine code (`quicken`: verified, quickened dex). Execution is the C++ switch interpreter.
- **mterp** (the arm64 assembly interpreter): not ported; `mterp_stub_darwin.S` traps if reached.
- **Boot image**: since J4, built by `lanej/build-j2.sh` for core-oj, core-libart and denizen-framework (no compiled code). `dalvikvm64` from `art/build-macos.sh` alone still runs imageless.
- **Jars**: only core-oj and core-libart. No Conscrypt/wolfSSL (TLS), Bouncy Castle, OkHttp, Apache HTTP/XML, JUnit.
- **libbacktrace/libunwind, libcutils, adbd**: not built. libandroidfw (with the libutils pieces it needs) is built since J2; patch 0003 adds two calls to its C API, `ResXMLParser_getText` and `AssetManager_openNonAssetCookie` (J3: open a file in the APK a resource value came from).

## Known broken or limited

- Debug builds (`kIsDebugBuild`) do not work: `ObjPtr` poisoning packs pointers into 32 bits. The build is `NDEBUG`, so `DCHECK`s are off.
- Only the CMS collector. The read-barrier (CC) configuration is not supported.
- The heap window is a fixed address; if something else occupies it, MemMap scans for another gap inside the window and fails if none.
- `sigaction` from other libraries is not routed through libsigchain (no interposition on Darwin). Harmless while there is no compiled code relying on SIGSEGV.
- Native stack dumps of threads other than the current one are empty; the register dump in crash output says "Unknown architecture".
- Native ICU is Homebrew's (78) while ICU4J data in core-libart is ICU 58.
- Warnings are silenced (`-w`); the code has not been audited against clang 21 diagnostics.
- With `ANDROID_DATA` unset, ART uses `~/.cache/art` as its dalvik-cache (an empty `arm64` directory).

## Tests

`build-macos.sh` runs, against the installed tree:

| Test | Checks |
|---|---|
| `test/Hello.java` | prints `Hello from ART on macOS`, exit 0 |
| `test/Smoke.java` (`-Xmx16m`) | collections, exceptions with stack traces, `String.format`, reflection, 4 threads with `synchronized` and atomics, wait/notify, park/unpark, `ExecutorService`, `Thread.sleep`, file I/O, GC including the large object space, system properties |
| `test/JniArgs.java` + `jniargs.c` | native methods with 10-12 mixed int, long, byte, short, char, boolean, float, double arguments |
| budgets (`test/Idle.java`) | the footprint table above: disk, Hello RSS and startup, idle CPU |

Smoke also checks method handles and that reused large-object memory reads as
zero. Everything passes on a clean clone.

## Prior art: AIM and MacLauncher

[AIM](https://github.com/hahnlee/aim) (Apache-2.0) runs Android on macOS.
MacLauncher's ART binding ([maclauncher-android](https://github.com/procrastinine/maclauncher-android),
MIT) uses "AIM's port of the Android Runtime" with Robolectric's framework in
one app host process.

AIM has done this two ways:

- **Until 2026-09-28: a native Mach-O ART.** It was ART 16 rebuilt for Darwin with 184 patches (`patches/art/`, kept in git history at `c55513e7`), the same kind of port as this one.
- **Now: the unmodified Android 16 userspace.** It runs on an in-process Linux syscall layer (ADR 0012). Only ART is patched (`patches/art-android/`, 8 patches, a base-relative heap window).
  - Their measurements: 74 guest processes, about 2.8 GB RSS and 25 s to `boot_completed`.
  - That architecture is the opposite of our budgets, so we do not take it.

**What I took, by reading their docs and patches.** I copied no code; every change here is written against ART 10.

- **Confirmation of the heap design.** AIM's `docs/art-exception-patches.md` arrives at the same scheme independently: a 4 GiB-aligned base, references as the low 32 bits, decode as `base | ref`, `MemMap`'s low-4G allocator moved into the window. They chose 1 TiB so that `orr xN, xN, #base` is one instruction. Our base (2^45) is also a single-bit logical immediate, so the same holds when we generate code.
- **Their audited list of decode sites.** It pointed at four places this port had missed: `StackVisitor::GetThisObject`, `Monitor::VisitLocks`, method-handle argument copying, and the debugger's reference locals. All four are fixed.
- **Retired patches whose ideas applied here:**
  - `0057-darwin-large-object-zero-on-release`: the same bug as the `ReleaseAnonymousPages` fix above.
  - `0076-darwin-bytebuffer-native-address`: the VarHandle direct-buffer address fix.
  - `0035-darwin-rosalloc-clear-tail-protection`: why `ReleaseAnonymousPages` keeps each region's protection.
- **Open risks taken from their list, not yet hit here:**
  - `0036` (writer-preferring `pthread_rwlock`) and `0078` (pthread waits and empty checkpoints): both addressed since by running ART's futex locks on Darwin (`base/futex_darwin.h`).
- **For later:**
  - The window reservation idea: reserve the whole window up front so that no other mapping can land in it. Today the window relies on its address being out of the way.
  - Their notes on a JIT under the hardened runtime (dual RW/RX mapping).

The license allows reuse: AIM's own work is Apache-2.0, and its ART patches
carry AOSP's Apache-2.0 terms. If code is copied from AIM later, keep their
copyright headers and add it to a NOTICE.

## Next steps toward J2 (an Activity drawing through our framework)

Done in J2 and J3; see [LANE_J.md](LANE_J.md). The plan as written before J2:

1. **Embed ART in the Denizen host.** Call `JNI_CreateJavaVM` from the host process instead of `dalvikvm64`, with the APK's `classes*.dex` on the class path (ART reads dex from the APK zip directly).
2. **Build libandroidfw** (also in art_standalone) for macOS, to read `resources.arsc`, binary XML layouts and the manifest.
3. **A minimal framework jar**: `Context`, `Activity`, `View`/`ViewGroup`, `TextView`, `Canvas`, `Paint`, compiled against core-oj/core-libart, with natives that draw through Core Graphics/Core Text first and the lane F Metal layer later.
4. **A launcher**: parse the manifest, construct `Application` and the main `Activity`, run `onCreate` → `setContentView` → measure/layout/draw on a looper thread.
5. **Speed, when it matters**: port mterp with the same Mach-O helpers (faster than the switch interpreter; not measured here), then a JIT on `MAP_JIT` + `pthread_jit_write_protect_np`.
