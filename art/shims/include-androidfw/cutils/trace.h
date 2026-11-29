// Systrace is not available on macOS. libandroidfw (through utils/Trace.h)
// only needs the begin/end calls and tag constants, which compile to nothing.
// The real header in system/core/include is Android 6 era and does not build
// as C++ with current libc++ (it re-declares the C11 atomics in namespace std).
#ifndef DENIZEN_CUTILS_TRACE_H_
#define DENIZEN_CUTILS_TRACE_H_

#include <stdint.h>

#define ATRACE_TAG_NEVER 0
#define ATRACE_TAG_ALWAYS (1 << 0)
#define ATRACE_TAG_GRAPHICS (1 << 1)
#define ATRACE_TAG_VIEW (1 << 3)
#define ATRACE_TAG_RESOURCES (1 << 13)
#define ATRACE_TAG_DALVIK (1 << 14)
#ifndef ATRACE_TAG
#define ATRACE_TAG ATRACE_TAG_NEVER
#endif

#define ATRACE_ENABLED() 0
#define ATRACE_BEGIN(name) ((void)0)
#define ATRACE_END() ((void)0)
#define ATRACE_INT(name, value) ((void)0)

static inline void atrace_begin(uint64_t tag, const char* name) { (void)tag; (void)name; }
static inline void atrace_end(uint64_t tag) { (void)tag; }
static inline uint64_t atrace_is_tag_enabled(uint64_t tag) { (void)tag; return 0; }

#endif  // DENIZEN_CUTILS_TRACE_H_
