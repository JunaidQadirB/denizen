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

It starts in about 80 ms (`/usr/bin/time`: real 0.08 s) because nothing is
compiled ahead of time and there is no boot image to map. Stderr carries three
informational lines (no boot image; boot jars "not in a known location").

## Build

```sh
art/build-macos.sh /Volumes/aom/lanej/art_standalone   # out: ../out-macos, build: ../build-macos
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
a raw `uint32` vreg or arg back into a pointer (interpreter JNI args,
unstarted runtime). The sentinel fault page is skipped (its address is inside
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
- `LockSupport.park/unpark` on `os_sync_wait_on_address` (the futex path is Linux-only).
- The signal catcher resets SIGQUIT/SIGUSR1 from `SIG_IGN`: Darwin drops ignored signals even when blocked, so a VM started from a non-interactive shell hung forever in `DestroyJavaVM`.
- Fatal signals re-raise after the dump (crash reports work); native stack dumps work for the current thread (`backtrace(3)` + `dladdr`).
- `dl_iterate_phdr` replaced by a dyld image walk; `execvpe` by `execvp` with a swapped environment; arm64 fault handler reads `mcontext` `__ss`/`__es`; thread and process CPU clocks enabled.
- Defaults on macOS: no JIT (`-Xusejit:true` would need `MAP_JIT`), no boot image or app dex2oat (`-Ximage-dex2oat` turns both back on).
- Default boot class path: only jars that exist; no crash when libart runs from a build tree.
- libjavacore's `JNI_OnUnload` no longer aborts when ART unloads it after the last thread detached.

**libcore natives.** A Darwin section in `Portability.h` (byte swap, `*64`
aliases, `sendfile` emulation, xattr/`mincore` signatures, `posix_fallocate`,
`gettid`, and stand-in netlink/packet/capability/ucred types whose calls fail
with `EAFNOSUPPORT`/`ENOSYS`); Linux-only `OsConstants` left at their
placeholders; `SIGIO` for blocked-IO wakeups (Darwin has no real-time
signals); `shims/include/aom_darwin_linux_compat.h` force-included into the
OpenJDK natives.

**Shims** (`art/shims/`): `liblog.c` (stderr logger), `dl_bio.c`
(bionic_translation's `bionic_dlopen` on dyld, resolving bare names next to
libart; the seam for a future ELF loader), `backtrace_stub.cc`,
`mterp_stub_darwin.S`, `jvm_timeout.c`, and musl's `elf.h`.

## Stubbed or not built

- **JIT, dex2oat, libart-compiler**: not built. Execution is the C++ switch interpreter.
- **mterp** (the arm64 assembly interpreter): not ported; `mterp_stub_darwin.S` traps if reached.
- **Boot image**: none; every start initialises classes from dex.
- **Jars**: only core-oj and core-libart. No Conscrypt/wolfSSL (TLS), Bouncy Castle, OkHttp, Apache HTTP/XML, JUnit.
- **libbacktrace/libunwind, libcutils, libutils, libandroidfw, adbd**: not built (libandroidfw is needed for J2).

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

All three pass on a clean clone.

## Next steps toward J2 (an Activity drawing through our framework)

1. **Embed ART in the aom host.** Call `JNI_CreateJavaVM` from the host process instead of `dalvikvm64`, with the APK's `classes*.dex` on the class path (ART reads dex from the APK zip directly).
2. **Build libandroidfw** (also in art_standalone) for macOS, to read `resources.arsc`, binary XML layouts and the manifest.
3. **A minimal framework jar**: `Context`, `Activity`, `View`/`ViewGroup`, `TextView`, `Canvas`, `Paint`, compiled against core-oj/core-libart, with natives that draw through Core Graphics/Core Text first and the lane F Metal layer later.
4. **A launcher**: parse the manifest, construct `Application` and the main `Activity`, run `onCreate` → `setContentView` → measure/layout/draw on a looper thread.
5. **Speed, when it matters**: port mterp with the same Mach-O helpers (faster than the switch interpreter; not measured here), then a JIT on `MAP_JIT` + `pthread_jit_write_protect_np`.
