# Direct macOS arm64 build of ART (dalvikvm) from art_standalone.
#
# art_standalone builds with a trimmed Android-6-era make system that only
# knows gcc on Linux. This file lists the same modules with the same sources
# (taken from each module's Android.mk) and builds them with Apple clang into
# Mach-O dylibs. Libraries keep their ".so" names because ART and libcore
# hard-code them (libart.so, libjavacore.so, libopenjdk.so).
#
# Configure:  cmake -S art -B <build> -G Ninja -DART_SRC=<art_standalone>
cmake_minimum_required(VERSION 3.24)
project(art_macos C CXX ASM)

if(NOT APPLE OR NOT CMAKE_SYSTEM_PROCESSOR MATCHES "arm64|aarch64")
  message(FATAL_ERROR "This build targets macOS on arm64 only.")
endif()

set(ART_SRC "" CACHE PATH "Path to an art_standalone checkout with art/patches applied")
if(NOT EXISTS "${ART_SRC}/art/runtime/runtime.cc")
  message(FATAL_ERROR "ART_SRC=${ART_SRC} is not an art_standalone checkout")
endif()

find_package(Python3 REQUIRED COMPONENTS Interpreter)
find_package(ZLIB REQUIRED)

set(HOMEBREW_PREFIX "/opt/homebrew" CACHE PATH "Homebrew prefix (lz4, xz, icu4c)")
find_path(LZ4_INCLUDE_DIR lz4.h HINTS ${HOMEBREW_PREFIX}/opt/lz4/include REQUIRED)
find_library(LZ4_LIBRARY lz4 HINTS ${HOMEBREW_PREFIX}/opt/lz4/lib REQUIRED)
find_path(LZMA_INCLUDE_DIR lzma.h HINTS ${HOMEBREW_PREFIX}/opt/xz/include REQUIRED)
find_library(LZMA_LIBRARY lzma HINTS ${HOMEBREW_PREFIX}/opt/xz/lib REQUIRED)
find_path(ICU_INCLUDE_DIR unicode/uchar.h HINTS ${HOMEBREW_PREFIX}/opt/icu4c/include REQUIRED NO_DEFAULT_PATH)
find_library(ICUUC_LIBRARY icuuc HINTS ${HOMEBREW_PREFIX}/opt/icu4c/lib REQUIRED NO_DEFAULT_PATH)
find_library(ICUI18N_LIBRARY icui18n HINTS ${HOMEBREW_PREFIX}/opt/icu4c/lib REQUIRED NO_DEFAULT_PATH)
find_library(EXPAT_LIBRARY expat REQUIRED)

set(SHIMS ${CMAKE_CURRENT_SOURCE_DIR}/shims)
set(GEN ${CMAKE_CURRENT_BINARY_DIR}/gen)
file(MAKE_DIRECTORY ${GEN})

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_EXTENSIONS ON)
set(CMAKE_SHARED_LIBRARY_SUFFIX ".so")
# The build tree uses the install layout (bin/, lib/art/) so it runs in place:
# every dylib finds its siblings via @loader_path, dalvikvm64 via ../lib/art.
set(CMAKE_BUILD_WITH_INSTALL_RPATH ON)
set(CMAKE_INSTALL_NAME_DIR "@rpath")
set(CMAKE_INSTALL_RPATH "@loader_path")
set(CMAKE_LIBRARY_OUTPUT_DIRECTORY ${CMAKE_BINARY_DIR}/lib/art)
set(CMAKE_RUNTIME_OUTPUT_DIRECTORY ${CMAKE_BINARY_DIR}/bin)
set(CMAKE_ARCHIVE_OUTPUT_DIRECTORY ${CMAKE_BINARY_DIR}/static)

# Bring-up build: warnings are silenced because this is 2019-2021 AOSP code
# under a 2026 compiler; -Werror would stop on hundreds of new diagnostics
# that are not defects. NDEBUG matters for correctness too: debug builds turn
# on ObjPtr cookie poisoning, which packs object pointers into 32 bits and
# cannot work once the heap lives above 4 GiB (see docs/ART_PORT.md).
add_compile_options(-g -O2 -DNDEBUG -fno-omit-frame-pointer -w
                    -D_LIBCPP_ENABLE_CXX17_REMOVED_FEATURES
                    -D_LIBCPP_DISABLE_DEPRECATION_WARNINGS
                    # What the AOSP host build force-included via AndroidConfig.h.
                    -DHAVE_SYS_UIO_H=1 -DHAVE_PTHREADS=1 "-DOS_PATH_SEPARATOR='/'")

set(SYSCORE ${ART_SRC}/system/core)
set(COMMON_INCLUDES
  ${SYSCORE}/include
  ${ART_SRC}/libbase/include
  ${ART_SRC}/libnativehelper/include
  ${ART_SRC}/libnativehelper/include/nativehelper
  ${ART_SRC}/libziparchive/include
  ${SYSCORE}/libnativebridge/include
  ${SYSCORE}/libutils/include)

function(art_module name)
  target_include_directories(${name} PRIVATE ${COMMON_INCLUDES})
endfunction()

# ---------------------------------------------------------------- liblog
# shims/liblog.c replaces the Android 6 host liblog (see the file header).
add_library(log SHARED ${SHIMS}/liblog.c)
art_module(log)

# ---------------------------------------------------------------- libbase
set(B ${ART_SRC}/libbase)
add_library(base SHARED
  ${B}/errors_unix.cpp ${B}/abi_compatibility.cpp ${B}/chrono_utils.cpp ${B}/cmsg.cpp
  ${B}/file.cpp ${B}/hex.cpp ${B}/logging.cpp ${B}/mapped_file.cpp ${B}/parsebool.cpp
  ${B}/parsenetaddress.cpp ${B}/posix_strerror_r.cpp ${B}/process.cpp ${B}/stringprintf.cpp
  ${B}/strings.cpp ${B}/threads.cpp ${B}/test_utils.cpp)
art_module(base)
target_link_libraries(base PRIVATE log)

# ---------------------------------------------------------------- libziparchive
set(Z ${ART_SRC}/libziparchive)
add_library(ziparchive SHARED
  ${Z}/zip_archive.cc ${Z}/zip_archive_stream_entry.cc ${Z}/zip_cd_entry_map.cc
  ${Z}/zip_error.cc ${Z}/zip_writer.cc)
target_compile_definitions(ziparchive PRIVATE ZLIB_CONST INCFS_SUPPORT_DISABLED=1
                           ZIPARCHIVE_DISABLE_CALLBACK_API=1)
art_module(ziparchive)
target_include_directories(ziparchive PRIVATE ${Z}/incfs_support/include)
target_link_libraries(ziparchive PRIVATE base log ZLIB::ZLIB)

# ---------------------------------------------------------------- libnativehelper
set(NH ${ART_SRC}/libnativehelper)
add_library(nativehelper SHARED
  ${NH}/JNIHelp.cpp ${NH}/JniConstants.cpp ${NH}/toStringArray.cpp ${NH}/JniInvocation.cpp
  ${NH}/AsynchronousCloseMonitor.cpp)
art_module(nativehelper)
target_include_directories(nativehelper PRIVATE ${ART_SRC}/libcore/include)
target_link_libraries(nativehelper PRIVATE log)

# ---------------------------------------------------------------- libnativebridge
add_library(nativebridge SHARED ${SYSCORE}/libnativebridge/native_bridge.cc)
art_module(nativebridge)
target_link_libraries(nativebridge PRIVATE log base)

# ---------------------------------------------------------------- libdl_bio (shim)
add_library(dl_bio SHARED ${SHIMS}/dl_bio.c)

# ---------------------------------------------------------------- ART common flags
set(A ${ART_SRC}/art)
set(ART_INCLUDES
  ${GEN}
  ${A}/libelffile ${A}/libartbase ${A}/libdexfile ${A}/libartpalette/include
  ${A}/libprofile ${A}/cmdline ${A}/runtime ${A}/sigchainlib
  ${A}/tools/cpp-define-generator
  ${ZLIB_INCLUDE_DIRS} ${LZ4_INCLUDE_DIR} ${LZMA_INCLUDE_DIR}
  ${SHIMS}/include)
set(ART_DEFINES
  ART_DEFAULT_GC_TYPE_IS_CMS
  BUILDING_LIBART=1
  # Gaps must be page aligned (static_assert) and pages are 16 KiB here.
  ART_STACK_OVERFLOW_GAP_arm=16384 ART_STACK_OVERFLOW_GAP_arm64=16384
  ART_STACK_OVERFLOW_GAP_mips=16384 ART_STACK_OVERFLOW_GAP_mips64=16384
  ART_STACK_OVERFLOW_GAP_x86=16384 ART_STACK_OVERFLOW_GAP_x86_64=16384
  ART_FRAME_SIZE_LIMIT=1736
  ART_DEFAULT_COMPACT_DEX_LEVEL=none
  IMT_SIZE=64
  ART_BASE_ADDRESS=0x60000000
  ART_BASE_ADDRESS_MIN_DELTA=-0x1000000
  ART_BASE_ADDRESS_MAX_DELTA=0x1000000
  ART_DEFAULT_INSTRUCTION_SET_FEATURES=default
  ART_ENABLE_CODEGEN_arm64
  ART_USE_CXX_INTERPRETER=1)
set(ART_CXX_FLAGS -fno-rtti -fvisibility=protected -fstrict-aliasing)

function(art_lib name)
  art_module(${name})
  # BEFORE: libbase/include also ships a base/ directory that shadows ART's.
  target_include_directories(${name} BEFORE PRIVATE ${ART_INCLUDES})
  target_compile_definitions(${name} PRIVATE ${ART_DEFINES})
  target_compile_options(${name} PRIVATE $<$<COMPILE_LANGUAGE:CXX>:${ART_CXX_FLAGS}>)
  # ART itself is C++17 code (aggregate and comparison rules changed in 20);
  # the newer libbase/libziparchive it sits on need C++20.
  set_target_properties(${name} PROPERTIES CXX_STANDARD 17)
endfunction()

# operator<< generators: art/tools/generate_operator_out.py <root> <header>
function(art_operator_out out_var root)
  set(outs)
  foreach(hdr ${ARGN})
    set(out ${GEN}/operator_out/${hdr}_operator_out.cc)
    get_filename_component(out_dir ${out} DIRECTORY)
    add_custom_command(OUTPUT ${out}
      COMMAND ${CMAKE_COMMAND} -E make_directory ${out_dir}
      COMMAND ${Python3_EXECUTABLE} ${A}/tools/generate_operator_out.py ${root} ${root}/${hdr} > ${out}
      DEPENDS ${root}/${hdr} ${A}/tools/generate_operator_out.py
      VERBATIM)
    list(APPEND outs ${out})
  endforeach()
  set(${out_var} ${outs} PARENT_SCOPE)
endfunction()

# ---------------------------------------------------------------- libsigchain
add_library(sigchain SHARED ${A}/sigchainlib/sigchain.cc)
art_lib(sigchain)
target_link_libraries(sigchain PRIVATE log)

# ---------------------------------------------------------------- libartpalette
add_library(artpalette SHARED ${A}/libartpalette/system/palette_fake.cc)
art_lib(artpalette)
target_link_libraries(artpalette PRIVATE base log)

# ---------------------------------------------------------------- libartbase
set(AB ${A}/libartbase)
art_operator_out(ARTBASE_OPS ${AB} arch/instruction_set.h base/allocator.h base/unix_file/fd_file.h)
add_library(artbase SHARED ${ARTBASE_OPS}
  ${AB}/base/mem_map_unix.cc ${AB}/arch/instruction_set.cc ${AB}/base/allocator.cc
  ${AB}/base/arena_allocator.cc ${AB}/base/arena_bit_vector.cc ${AB}/base/bit_vector.cc
  ${AB}/base/enums.cc ${AB}/base/file_magic.cc ${AB}/base/file_utils.cc ${AB}/base/hex_dump.cc
  ${AB}/base/hiddenapi_flags.cc ${AB}/base/logging.cc ${AB}/base/malloc_arena_pool.cc
  ${AB}/base/membarrier.cc ${AB}/base/memfd.cc ${AB}/base/memory_region.cc ${AB}/base/mem_map.cc
  ${AB}/base/os_linux.cc ${AB}/base/runtime_debug.cc ${AB}/base/safe_copy.cc
  ${AB}/base/scoped_arena_allocator.cc ${AB}/base/scoped_flock.cc
  ${AB}/base/socket_peer_is_trusted.cc ${AB}/base/time_utils.cc
  ${AB}/base/unix_file/fd_file.cc ${AB}/base/unix_file/random_access_file_utils.cc
  ${AB}/base/utils.cc ${AB}/base/zip_archive.cc)
art_lib(artbase)
target_link_libraries(artbase PRIVATE ziparchive log artpalette base ZLIB::ZLIB ${LZ4_LIBRARY} ${LZMA_LIBRARY})

# ---------------------------------------------------------------- libdexfile
set(DF ${A}/libdexfile)
art_operator_out(DEXFILE_OPS ${DF} dex/dex_file.h dex/dex_file_layout.h dex/dex_instruction.h
                 dex/dex_instruction_utils.h dex/invoke_type.h dex/method_reference.h)
add_library(dexfile SHARED ${DEXFILE_OPS}
  ${DF}/dex/art_dex_file_loader.cc ${DF}/dex/compact_dex_file.cc ${DF}/dex/compact_offset_table.cc
  ${DF}/dex/descriptors_names.cc ${DF}/dex/dex_file.cc ${DF}/dex/dex_file_exception_helpers.cc
  ${DF}/dex/dex_file_layout.cc ${DF}/dex/dex_file_loader.cc ${DF}/dex/dex_file_tracking_registrar.cc
  ${DF}/dex/dex_file_verifier.cc ${DF}/dex/dex_instruction.cc ${DF}/dex/modifiers.cc
  ${DF}/dex/primitive.cc ${DF}/dex/signature.cc ${DF}/dex/standard_dex_file.cc
  ${DF}/dex/type_lookup_table.cc ${DF}/dex/utf.cc)
art_lib(dexfile)
target_link_libraries(dexfile PRIVATE ziparchive artbase artpalette log base ZLIB::ZLIB)

# ---------------------------------------------------------------- libprofile
add_library(profile SHARED ${A}/libprofile/profile/profile_compilation_info.cc)
art_lib(profile)
target_link_libraries(profile PRIVATE artbase artpalette dexfile ziparchive base log ZLIB::ZLIB)

# ---------------------------------------------------------------- asm_defines.h
# cpp-define-generator: compile asm_defines.cc to assembly with the runtime's
# flags, then scrape the ">>NAME value<<" markers into #defines.
get_directory_property(_dir_opts COMPILE_OPTIONS)
set(_asm_def_flags)
foreach(d ${ART_DEFINES})
  list(APPEND _asm_def_flags -D${d})
endforeach()
# Same include order as art_lib(): ART first (libbase/include has its own base/).
foreach(i ${ART_INCLUDES} ${COMMON_INCLUDES})
  list(APPEND _asm_def_flags -I${i})
endforeach()
add_custom_command(OUTPUT ${GEN}/asm_defines.h
  COMMAND ${CMAKE_CXX_COMPILER} -std=gnu++17 ${_dir_opts} ${ART_CXX_FLAGS} ${_asm_def_flags}
          -MD -MF ${GEN}/asm_defines.d -MT ${GEN}/asm_defines.h
          -S ${A}/tools/cpp-define-generator/asm_defines.cc -o ${GEN}/asm_defines.S
  COMMAND ${Python3_EXECUTABLE} ${A}/tools/cpp-define-generator/make_header.py ${GEN}/asm_defines.S > ${GEN}/asm_defines.h
  DEPENDS ${A}/tools/cpp-define-generator/asm_defines.cc
  DEPFILE ${GEN}/asm_defines.d
  VERBATIM)
add_custom_target(asm_defines DEPENDS ${GEN}/asm_defines.h)

# ---------------------------------------------------------------- libbacktrace (stub)
add_library(backtrace STATIC ${SHIMS}/backtrace_stub.cc)
art_module(backtrace)

# ---------------------------------------------------------------- libart
set(R ${A}/runtime)
art_operator_out(RUNTIME_OPS ${R}
  base/callee_save_type.h base/locks.h class_loader_context.h class_status.h debugger.h gc_root.h
  gc/allocator_type.h gc/allocator/rosalloc.h gc/collector_type.h gc/collector/gc_type.h gc/heap.h
  gc/space/region_space.h gc/space/space.h gc/weak_root_state.h image.h instrumentation.h
  indirect_reference_table.h jdwp_provider.h jdwp/jdwp.h jdwp/jdwp_constants.h lock_word.h oat.h
  object_callbacks.h process_state.h stack.h suspend_reason.h thread.h thread_state.h ti/agent.h
  trace.h verifier/verifier_enums.h)
set(LIBART_SRCS
  interpreter/mterp/mterp.cc arch/arm64/context_arm64.cc arch/arm64/entrypoints_init_arm64.cc
  arch/arm64/jni_entrypoints_arm64.S arch/arm64/memcmp16_arm64.S arch/arm64/quick_entrypoints_arm64.S
  arch/arm64/thread_arm64.cc monitor_pool.cc arch/arm64/fault_handler_arm64.cc
  monitor_linux.cc runtime_linux.cc thread_linux.cc
  aot_class_linker.cc art_field.cc art_method.cc backtrace_helper.cc barrier.cc base/locks.cc
  base/mem_map_arena_pool.cc base/mutex.cc base/quasi_atomic.cc base/timing_logger.cc cha.cc
  class_linker.cc class_loader_context.cc class_root.cc class_table.cc common_throws.cc
  compiler_filter.cc debug_print.cc debugger.cc dex/dex_file_annotations.cc dex_register_location.cc
  dex_to_dex_decompiler.cc elf_file.cc exec_utils.cc fault_handler.cc gc/allocation_record.cc
  gc/allocator/dlmalloc.cc gc/allocator/rosalloc.cc gc/accounting/bitmap.cc gc/accounting/card_table.cc
  gc/accounting/heap_bitmap.cc gc/accounting/mod_union_table.cc gc/accounting/remembered_set.cc
  gc/accounting/space_bitmap.cc gc/collector/concurrent_copying.cc gc/collector/garbage_collector.cc
  gc/collector/immune_region.cc gc/collector/immune_spaces.cc gc/collector/mark_sweep.cc
  gc/collector/partial_mark_sweep.cc gc/collector/semi_space.cc gc/collector/sticky_mark_sweep.cc
  gc/gc_cause.cc gc/heap.cc gc/reference_processor.cc gc/reference_queue.cc
  gc/scoped_gc_critical_section.cc gc/space/bump_pointer_space.cc gc/space/dlmalloc_space.cc
  gc/space/image_space.cc gc/space/large_object_space.cc gc/space/malloc_space.cc
  gc/space/region_space.cc gc/space/rosalloc_space.cc gc/space/space.cc gc/space/zygote_space.cc
  gc/task_processor.cc gc/verification.cc hidden_api.cc hprof/hprof.cc image.cc index_bss_mapping.cc
  indirect_reference_table.cc instrumentation.cc intern_table.cc interpreter/interpreter.cc
  interpreter/interpreter_cache.cc interpreter/interpreter_common.cc
  interpreter/interpreter_intrinsics.cc interpreter/interpreter_switch_impl0.cc
  interpreter/interpreter_switch_impl1.cc interpreter/interpreter_switch_impl2.cc
  interpreter/interpreter_switch_impl3.cc interpreter/lock_count_data.cc interpreter/shadow_frame.cc
  interpreter/unstarted_runtime.cc java_frame_root_info.cc jdwp/jdwp_event.cc
  jdwp/jdwp_expand_buf.cc jdwp/jdwp_handler.cc jdwp/jdwp_main.cc jdwp/jdwp_request.cc
  jdwp/jdwp_socket.cc jdwp/object_registry.cc jit/debugger_interface.cc jit/jit.cc
  jit/jit_code_cache.cc jit/profiling_info.cc jit/profile_saver.cc jni/check_jni.cc
  jni/java_vm_ext.cc jni/jni_env_ext.cc jni/jni_internal.cc linear_alloc.cc managed_stack.cc
  method_handles.cc mirror/array.cc mirror/class.cc mirror/class_ext.cc mirror/dex_cache.cc
  mirror/emulated_stack_frame.cc mirror/executable.cc mirror/field.cc mirror/method.cc
  mirror/method_handle_impl.cc mirror/method_handles_lookup.cc mirror/method_type.cc
  mirror/object.cc mirror/stack_trace_element.cc mirror/string.cc mirror/throwable.cc
  mirror/var_handle.cc monitor.cc monitor_objects_stack_visitor.cc native_bridge_art_interface.cc
  native_stack_dump.cc native/dalvik_system_DexFile.cc native/dalvik_system_VMDebug.cc
  native/dalvik_system_VMRuntime.cc native/dalvik_system_VMStack.cc
  native/dalvik_system_ZygoteHooks.cc native/java_lang_Class.cc native/java_lang_Object.cc
  native/java_lang_String.cc native/java_lang_StringFactory.cc native/java_lang_System.cc
  native/java_lang_Thread.cc native/java_lang_Throwable.cc native/java_lang_VMClassLoader.cc
  native/java_lang_invoke_MethodHandleImpl.cc native/java_lang_ref_FinalizerReference.cc
  native/java_lang_ref_Reference.cc native/java_lang_reflect_Array.cc
  native/java_lang_reflect_Constructor.cc native/java_lang_reflect_Executable.cc
  native/java_lang_reflect_Field.cc native/java_lang_reflect_Method.cc
  native/java_lang_reflect_Parameter.cc native/java_lang_reflect_Proxy.cc
  native/java_util_concurrent_atomic_AtomicLong.cc native/libcore_util_CharsetUtils.cc
  native/org_apache_harmony_dalvik_ddmc_DdmServer.cc
  native/org_apache_harmony_dalvik_ddmc_DdmVmInternal.cc native/sun_misc_Unsafe.cc
  non_debuggable_classes.cc oat.cc oat_file.cc oat_file_assistant.cc oat_file_manager.cc
  oat_quick_method_header.cc object_lock.cc offsets.cc parsed_options.cc plugin.cc
  quick_exception_handler.cc read_barrier.cc reference_table.cc reflection.cc runtime.cc
  runtime_callbacks.cc runtime_common.cc runtime_intrinsics.cc runtime_options.cc
  scoped_thread_state_change.cc signal_catcher.cc stack.cc stack_map.cc thread.cc thread_list.cc
  thread_pool.cc ti/agent.cc trace.cc transaction.cc var_handles.cc vdex_file.cc
  verifier/class_verifier.cc verifier/instruction_flags.cc verifier/method_verifier.cc
  verifier/reg_type.cc verifier/reg_type_cache.cc verifier/register_line.cc
  verifier/verifier_deps.cc verify_object.cc well_known_classes.cc arch/context.cc
  arch/instruction_set_features.cc arch/memcmp16.cc arch/arm/instruction_set_features_arm.cc
  arch/arm/registers_arm.cc arch/arm64/instruction_set_features_arm64.cc
  arch/arm64/registers_arm64.cc arch/mips/instruction_set_features_mips.cc
  arch/mips/registers_mips.cc arch/mips64/instruction_set_features_mips64.cc
  arch/mips64/registers_mips64.cc arch/x86/instruction_set_features_x86.cc arch/x86/registers_x86.cc
  arch/x86_64/registers_x86_64.cc entrypoints/entrypoint_utils.cc entrypoints/jni/jni_entrypoints.cc
  entrypoints/math_entrypoints.cc entrypoints/quick/quick_alloc_entrypoints.cc
  entrypoints/quick/quick_cast_entrypoints.cc entrypoints/quick/quick_deoptimization_entrypoints.cc
  entrypoints/quick/quick_dexcache_entrypoints.cc entrypoints/quick/quick_entrypoints_enum.cc
  entrypoints/quick/quick_field_entrypoints.cc entrypoints/quick/quick_fillarray_entrypoints.cc
  entrypoints/quick/quick_jni_entrypoints.cc entrypoints/quick/quick_lock_entrypoints.cc
  entrypoints/quick/quick_math_entrypoints.cc entrypoints/quick/quick_thread_entrypoints.cc
  entrypoints/quick/quick_throw_entrypoints.cc entrypoints/quick/quick_trampoline_entrypoints.cc)
list(TRANSFORM LIBART_SRCS PREPEND ${R}/)
add_library(art SHARED ${LIBART_SRCS} ${RUNTIME_OPS} ${SHIMS}/mterp_stub_darwin.S)
art_lib(art)
add_dependencies(art asm_defines)
target_include_directories(art PRIVATE ${ART_SRC})
target_link_libraries(art PRIVATE artpalette nativebridge log base sigchain artbase dexfile profile
                      ziparchive dl_bio backtrace ZLIB::ZLIB ${LZ4_LIBRARY})

# ---------------------------------------------------------------- libopenjdkjvm
add_library(openjdkjvm SHARED ${A}/openjdkjvm/OpenjdkJvm.cc)
art_lib(openjdkjvm)
add_dependencies(openjdkjvm asm_defines)
target_include_directories(openjdkjvm PRIVATE ${ART_SRC})
target_link_libraries(openjdkjvm PRIVATE art artbase base log)

# ---------------------------------------------------------------- dalvikvm
add_executable(dalvikvm64 ${A}/dalvikvm/dalvikvm.cc)
art_lib(dalvikvm64)
target_link_libraries(dalvikvm64 PRIVATE nativehelper sigchain)
set_target_properties(dalvikvm64 PROPERTIES INSTALL_RPATH "@executable_path/../lib/art")

# ---------------------------------------------------------------- fdlibm
set(FD ${ART_SRC}/external/fdlibm)
file(GLOB FDLIBM_SRCS ${FD}/[ekws]_*.c)
add_library(fdlibm STATIC ${FDLIBM_SRCS})
target_compile_options(fdlibm PRIVATE -ffp-contract=off)
target_compile_definitions(fdlibm PRIVATE _IEEE_LIBM)

# ---------------------------------------------------------------- libjavacore
set(LN ${ART_SRC}/libcore/luni/src/main/native)
add_library(javacore SHARED
  ${LN}/ExecStrings.cpp ${LN}/IcuUtilities.cpp ${LN}/JniException.cpp ${LN}/NetworkUtilities.cpp
  ${LN}/Register.cpp ${LN}/ZipUtilities.cpp ${LN}/android_system_OsConstants.cpp ${LN}/cbigint.cpp
  ${LN}/java_lang_StringToReal.cpp ${LN}/java_lang_invoke_MethodHandle.cpp
  ${LN}/java_util_regex_Matcher.cpp ${LN}/java_util_regex_Pattern.cpp ${LN}/libcore_icu_ICU.cpp
  ${LN}/libcore_icu_NativeConverter.cpp ${LN}/libcore_icu_TimeZoneNames.cpp
  ${LN}/libcore_io_AsynchronousCloseMonitor.cpp ${LN}/libcore_io_Linux.cpp ${LN}/libcore_io_Memory.cpp
  ${LN}/libcore_util_NativeAllocationRegistry.cpp ${LN}/org_apache_harmony_xml_ExpatParser.cpp
  ${LN}/sun_misc_Unsafe.cpp ${LN}/valueOf.cpp
  ${ART_SRC}/libcore/dalvik/src/main/native/org_apache_harmony_dalvik_NativeTestTarget.cpp)
art_module(javacore)
target_compile_definitions(javacore PRIVATE U_USING_ICU_NAMESPACE=0)
target_include_directories(javacore PRIVATE ${ART_SRC}/libcore/include ${ICU_INCLUDE_DIR})
target_link_libraries(javacore PRIVATE nativehelper log base ziparchive fdlibm ${ICUUC_LIBRARY}
                      ${ICUI18N_LIBRARY} ${EXPAT_LIBRARY} ZLIB::ZLIB)

# ---------------------------------------------------------------- libopenjdk
set(OJ ${ART_SRC}/libcore/ojluni/src/main/native)
set(OPENJDK_SRCS
  java_util_zip_ZipFile.c java_util_zip_Inflater.c java_util_zip_Deflater.c java_util_zip_CRC32.c
  Adler32.c zip_util.c jni_util.c jni_util_md.c io_util.c canonicalize_md.c FileDescriptor_md.c
  DatagramChannelImpl.c DatagramDispatcher.c Console_md.c IOUtil.c PollArrayWrapper.c
  SocketChannelImpl.c FileChannelImpl.c FileDispatcherImpl.c FileOutputStream_md.c FileInputStream.c
  FileSystemPreferences.c UnixAsynchronousServerSocketChannelImpl.c
  UnixAsynchronousSocketChannelImpl.c io_util_md.c NativeThread.c FileKey.c UnixFileSystem_md.c
  ObjectStreamClass.c ObjectOutputStream.c ObjectInputStream.c UnixCopyFile.c UnixNativeDispatcher.c
  InetAddress.c net_util.c net_util_md.c Net.c MappedByteBuffer.c Inet6Address.c Inet4Address.c
  linux_close.cpp ServerSocketChannelImpl.c SocketInputStream.c SocketOutputStream.c Float.c
  Double.c StrictMath.c Math.c ProcessEnvironment_md.c System.c Runtime.c UNIXProcess_md.c Bits.c
  Character.cpp Register.cpp socket_tagger_util.cpp)
list(TRANSFORM OPENJDK_SRCS PREPEND ${OJ}/)
add_library(openjdk SHARED ${OPENJDK_SRCS} ${SHIMS}/jvm_timeout.c)
art_module(openjdk)
target_compile_options(openjdk PRIVATE -include ${SHIMS}/include/denizen_darwin_linux_compat.h)
target_include_directories(openjdk PRIVATE ${ART_SRC}/libcore/include ${OJ} ${FD} ${ICU_INCLUDE_DIR})
target_link_libraries(openjdk PRIVATE openjdkjvm art nativehelper log base fdlibm ${ICUUC_LIBRARY}
                      ZLIB::ZLIB)

# ---------------------------------------------------------------- libandroidfw (lane J resources)
# Resource tables, binary XML and the APK's AssetManager, behind ATL's C API
# (include/androidfw/androidfw_c_api.h). The libutils pieces it needs
# (String8/16, RefBase, Vector, FileMap, Unicode) are compiled in.
set(FW ${ART_SRC}/libandroidfw)
set(UT ${SYSCORE}/libutils)
add_library(androidfw SHARED
  ${FW}/ApkAssets.cpp ${FW}/ApkParsing.cpp ${FW}/Asset.cpp ${FW}/AssetDir.cpp ${FW}/AssetManager.cpp
  ${FW}/AssetManager2.cpp ${FW}/AssetsProvider.cpp ${FW}/AttributeResolution.cpp ${FW}/BigBuffer.cpp
  ${FW}/BigBufferStream.cpp ${FW}/ChunkIterator.cpp ${FW}/ConfigDescription.cpp ${FW}/FileStream.cpp
  ${FW}/Idmap.cpp ${FW}/LoadedArsc.cpp ${FW}/Locale.cpp ${FW}/LocaleData.cpp ${FW}/LocaleDataLookup.cpp
  ${FW}/misc.cpp ${FW}/NinePatch.cpp ${FW}/ObbFile.cpp ${FW}/PosixUtils.cpp
  ${FW}/ResourceTimer.cpp ${FW}/ResourceTypes.cpp
  ${FW}/ResourceUtils.cpp ${FW}/StreamingZipInflater.cpp ${FW}/StringPool.cpp ${FW}/TypeWrappers.cpp
  ${FW}/Util.cpp ${FW}/ZipFileRO.cpp ${FW}/ZipUtils.cpp ${FW}/androidfw_c_api.cpp ${FW}/PathUtils.cpp
  ${ART_SRC}/incfs/util/map_ptr.cpp
  ${UT}/binder/Errors.cpp ${UT}/binder/RefBase.cpp ${UT}/binder/SharedBuffer.cpp ${UT}/binder/String16.cpp
  ${UT}/binder/String8.cpp ${UT}/binder/StrongPointer.cpp ${UT}/binder/Unicode.cpp ${UT}/binder/VectorImpl.cpp
  ${UT}/FileMap.cpp ${UT}/JenkinsHash.cpp ${UT}/misc.cpp ${UT}/SystemClock.cpp ${UT}/Timers.cpp
  ${UT}/Threads.cpp)
# Png.cpp, PngCrunch.cpp, PngChunkFilter.cpp are aapt2's build-time PNG tools (need libpng).
art_module(androidfw)
target_include_directories(androidfw BEFORE PRIVATE ${SHIMS}/include-androidfw)
# off64_t: android/asset_manager.h uses it before utils/Compat.h typedefs it.
target_compile_options(androidfw PRIVATE -Doff64_t=off_t -Wno-invalid-constexpr)
target_include_directories(androidfw PRIVATE ${FW}/include ${FW}/include_pathutils ${UT}/include
                           ${UT}/binder/include ${UT}/binder ${ART_SRC}/incfs/util/include)
target_compile_definitions(androidfw PRIVATE INCFS_SUPPORT_DISABLED=1)
target_link_libraries(androidfw PRIVATE ziparchive base log ZLIB::ZLIB)

# ================================================================ the compiler (AOT and boot images)
# dex2oat and libart-compiler with the arm64 backend only. The backend's
# assembler is VIXL (AOSP external/vixl, android12-release), fetched next to
# art_standalone by build-macos.sh.
set(VIXL_SRC "${ART_SRC}/../vixl12" CACHE PATH "Path to AOSP external/vixl (android12-release)")
if(NOT EXISTS "${VIXL_SRC}/src/aarch64/macro-assembler-aarch64.h")
  message(FATAL_ERROR "VIXL_SRC=${VIXL_SRC} is not an external/vixl checkout (android12-release)")
endif()

# ---------------------------------------------------------------- libvixl (A64 assembler, no simulator)
file(GLOB VIXL_SRCS ${VIXL_SRC}/src/*.cc ${VIXL_SRC}/src/aarch64/*.cc)
list(FILTER VIXL_SRCS EXCLUDE REGEX "simulator|logic-aarch64")
add_library(vixl STATIC ${VIXL_SRCS})
target_include_directories(vixl PUBLIC ${VIXL_SRC}/src)
target_compile_definitions(vixl PUBLIC VIXL_INCLUDE_TARGET_A64 VIXL_CODE_BUFFER_MALLOC
                           VIXL_GENERATE_SIMULATOR_INSTRUCTIONS_VALUE=0)
set_target_properties(vixl PROPERTIES POSITION_INDEPENDENT_CODE ON CXX_STANDARD 17)

# ---------------------------------------------------------------- libelffile
add_library(elffile STATIC ${A}/libelffile/elf/xz_utils.cc
  ${A}/libelffile/stream/buffered_output_stream.cc ${A}/libelffile/stream/file_output_stream.cc
  ${A}/libelffile/stream/output_stream.cc ${A}/libelffile/stream/vector_output_stream.cc)
art_lib(elffile)
set_target_properties(elffile PROPERTIES POSITION_INDEPENDENT_CODE ON)

# ---------------------------------------------------------------- libart-compiler
set(C ${A}/compiler)
art_operator_out(COMPILER_OPS ${C} driver/compiler_options.h linker/linker_patch.h
                 optimizing/locations.h optimizing/optimizing_compiler_stats.h)
set(COMPILER_SRCS
  compiled_method.cc debug/elf_debug_writer.cc dex/inline_method_analyser.cc dex/verified_method.cc
  dex/verification_results.cc driver/compiled_method_storage.cc driver/compiler_options.cc
  driver/dex_compilation_unit.cc jit/jit_compiler.cc jit/jit_logger.cc jni/quick/calling_convention.cc
  jni/quick/jni_compiler.cc optimizing/block_builder.cc optimizing/bounds_check_elimination.cc
  optimizing/builder.cc optimizing/cha_guard_optimization.cc optimizing/code_generator.cc
  optimizing/code_generator_utils.cc optimizing/code_sinking.cc optimizing/constant_folding.cc
  optimizing/constructor_fence_redundancy_elimination.cc optimizing/data_type.cc
  optimizing/dead_code_elimination.cc optimizing/escape.cc optimizing/graph_checker.cc
  optimizing/graph_visualizer.cc optimizing/gvn.cc optimizing/induction_var_analysis.cc
  optimizing/induction_var_range.cc optimizing/inliner.cc optimizing/instruction_builder.cc
  optimizing/instruction_simplifier.cc optimizing/intrinsic_objects.cc optimizing/intrinsics.cc
  optimizing/licm.cc optimizing/linear_order.cc optimizing/load_store_analysis.cc
  optimizing/load_store_elimination.cc optimizing/locations.cc optimizing/loop_analysis.cc
  optimizing/loop_optimization.cc optimizing/nodes.cc optimizing/optimization.cc
  optimizing/optimizing_compiler.cc optimizing/parallel_move_resolver.cc
  optimizing/prepare_for_register_allocation.cc optimizing/reference_type_propagation.cc
  optimizing/register_allocation_resolver.cc optimizing/register_allocator.cc
  optimizing/register_allocator_graph_color.cc optimizing/register_allocator_linear_scan.cc
  optimizing/select_generator.cc optimizing/scheduler.cc optimizing/sharpening.cc
  optimizing/side_effects_analysis.cc optimizing/ssa_builder.cc optimizing/ssa_liveness_analysis.cc
  optimizing/ssa_phi_elimination.cc optimizing/stack_map_stream.cc optimizing/superblock_cloner.cc
  trampolines/trampoline_compiler.cc utils/assembler.cc utils/jni_macro_assembler.cc
  utils/swap_space.cc compiler.cc
  # arm64
  jni/quick/arm64/calling_convention_arm64.cc optimizing/code_generator_arm64.cc
  optimizing/code_generator_vector_arm64.cc optimizing/scheduler_arm64.cc
  optimizing/instruction_simplifier_arm64.cc optimizing/intrinsics_arm64.cc
  optimizing/instruction_simplifier_shared.cc optimizing/nodes_shared.cc
  utils/arm64/assembler_arm64.cc utils/arm64/jni_macro_assembler_arm64.cc
  utils/arm64/managed_register_arm64.cc)
list(TRANSFORM COMPILER_SRCS PREPEND ${C}/)
add_library(art-compiler SHARED ${COMPILER_SRCS} ${COMPILER_OPS})
art_lib(art-compiler)
add_dependencies(art-compiler asm_defines)
target_include_directories(art-compiler PRIVATE ${C} ${A}/disassembler ${ART_SRC})
target_link_libraries(art-compiler PRIVATE art artbase artpalette profile dexfile vixl elffile
                      base log ziparchive ${LZMA_LIBRARY})

# ---------------------------------------------------------------- libart-dexlayout
set(DL ${A}/dexlayout)
add_library(art-dexlayout SHARED ${DL}/compact_dex_writer.cc ${DL}/dexlayout.cc ${DL}/dex_ir.cc
  ${DL}/dex_ir_builder.cc ${DL}/dex_verify.cc ${DL}/dex_visualize.cc ${DL}/dex_writer.cc)
art_lib(art-dexlayout)
target_link_libraries(art-dexlayout PRIVATE art artbase artpalette profile dexfile base log ziparchive)

# ---------------------------------------------------------------- dex2oat
set(D2 ${A}/dex2oat)
art_operator_out(DEX2OAT_OPS ${D2} dex/dex_to_dex_compiler.h driver/compiler_driver.h linker/image_writer.h)
add_executable(dex2oat ${D2}/dex2oat_options.cc ${D2}/dex2oat.cc
  ${D2}/dex/dex_to_dex_compiler.cc ${D2}/dex/quick_compiler_callbacks.cc ${D2}/driver/compiler_driver.cc
  ${D2}/linker/elf_writer.cc ${D2}/linker/elf_writer_quick.cc ${D2}/linker/image_writer.cc
  ${D2}/linker/multi_oat_relative_patcher.cc ${D2}/linker/oat_writer.cc ${D2}/linker/relative_patcher.cc
  ${D2}/linker/arm/relative_patcher_arm_base.cc ${D2}/linker/arm64/relative_patcher_arm64.cc ${DEX2OAT_OPS})
art_lib(dex2oat)
add_dependencies(dex2oat asm_defines)
target_include_directories(dex2oat PRIVATE ${D2} ${D2}/include ${C} ${DL} ${ART_SRC})
target_link_libraries(dex2oat PRIVATE art-compiler art-dexlayout art artbase artpalette profile dexfile
                      elffile vixl sigchain base log ziparchive ZLIB::ZLIB ${LZ4_LIBRARY} ${LZMA_LIBRARY})
set_target_properties(dex2oat PROPERTIES INSTALL_RPATH "@executable_path/../lib/art")
