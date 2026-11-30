// Variadic JNI calls across the Android/Apple ABI gap.
//
// jnigen code calls libdartjni's variadic exports (globalEnv_CallObjectMethod
// (obj, mid, ...)) through Dart FFI. The app's FFI trampolines were compiled
// for Android, where AAPCS64 passes variadic arguments exactly like named
// ones: integers/pointers in the next x registers, floating point in the next
// v registers, then the stack. Apple's arm64 ABI puts every variadic
// argument on the stack instead, so the stock variadic C functions read
// garbage on macOS.
//
// These replacements take the registers as ordinary (non-variadic)
// parameters, which Apple's ABI also places in x/v registers, then use the
// method signature to put the values back in order and call the jvalue*
// ("A") variant. The originals are compiled under other names (see build.sh).
//
// A debug app is different: its JIT VM compiles the FFI calls on the Mac, for
// Apple's ABI, so every variadic argument is in its own 8-byte stack slot
// (floats promoted to double). The host sets DENIZEN_DART_JIT then, and the
// values are read from the stack in order.
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

#include "third_party/jni.h"

typedef struct JniResult {
  jvalue value;
  jthrowable exception;
} JniResult;

const char* denizenjni_method_sig(jmethodID mid);

#define GP6 uint64_t g0, uint64_t g1, uint64_t g2, uint64_t g3, uint64_t g4, uint64_t g5
#define FP8 double f0, double f1, double f2, double f3, double f4, double f5, double f6, double f7
#define ST8 uint64_t s0, uint64_t s1, uint64_t s2, uint64_t s3, uint64_t s4, uint64_t s5, uint64_t s6, uint64_t s7

/// Rebuilds the argument list. `gpFirst` is the first free x register index
/// after the fixed arguments (2 for (obj, mid), 3 for (obj, cls, mid)).
static int dartJIT(void) {
  static int jit = -1;
  if (jit < 0) jit = getenv("DENIZEN_DART_JIT") != NULL;
  return jit;
}

static void unpack(jmethodID mid, int gpFirst, const uint64_t* gpRegs, const double* fpRegs, const uint64_t* stack,
                   const uint64_t* appleStack, jvalue* out) {
  const char* s = denizenjni_method_sig(mid);
  int gp = gpFirst, fp = 0, st = 0, n = 0;
  int jit = dartJIT();
  if (!s || *s != '(') return;
  for (s++; *s && *s != ')' && n < 16; n++) {
    char c = *s;
    if (c == 'F' || c == 'D') {
      double v;
      if (jit) {
        if (st >= 8) break;
        memcpy(&v, &appleStack[st++], sizeof v);
      } else {
        v = fp < 8 ? fpRegs[fp++] : *(const double*)&stack[st++];
      }
      if (c == 'F') out[n].f = (jfloat)v;
      else out[n].d = v;
      s++;
      continue;
    }
    if (jit && st >= 8) break;
    uint64_t v = jit ? appleStack[st++] : gp < 8 ? gpRegs[gp - 2] : stack[st++];
    gp++;
    switch (c) {
      case 'Z': out[n].z = (jboolean)v; s++; break;
      case 'B': out[n].b = (jbyte)v; s++; break;
      case 'C': out[n].c = (jchar)v; s++; break;
      case 'S': out[n].s = (jshort)v; s++; break;
      case 'I': out[n].i = (jint)v; s++; break;
      case 'J': out[n].j = (jlong)v; s++; break;
      default:
        out[n].l = (jobject)(uintptr_t)v;
        while (*s == '[') s++;
        if (*s == 'L') while (*s && *s != ';') s++;
        s++;
        break;
    }
  }
}

// gpRegs holds x2..x7 (indices 0..5); the 3-fixed-arg form starts at x3.
#define REGS                                                  \
  uint64_t gpRegs[6] = {g0, g1, g2, g3, g4, g5};             \
  double fpRegs[8] = {f0, f1, f2, f3, f4, f5, f6, f7};        \
  uint64_t stack[8] = {s0, s1, s2, s3, s4, s5, s6, s7};       \
  jvalue args[16] = {0}

#define INSTANCE(Name)                                                                          \
  JniResult globalEnv_##Name##A(jobject obj, jmethodID mid, jvalue* args);                     \
  __attribute__((visibility("default"))) JniResult globalEnv_##Name(jobject obj, jmethodID mid, \
                                                                    GP6, FP8, ST8) {           \
    REGS;                                                                                       \
    unpack(mid, 2, gpRegs, fpRegs, stack, stack, args);                                         \
    return globalEnv_##Name##A(obj, mid, args);                                                 \
  }

// (obj, clazz, mid, ...): x0..x2 fixed, varargs from x3; g0 is x3.
#define NONVIRTUAL(Name)                                                                          \
  JniResult globalEnv_##Name##A(jobject obj, jclass cls, jmethodID mid, jvalue* args);           \
  __attribute__((visibility("default"))) JniResult globalEnv_##Name(jobject obj, jclass cls,      \
                                                                    jmethodID mid, GP6, FP8, ST8) { \
    uint64_t gpRegs[6] = {0, g0, g1, g2, g3, g4};                                                 \
    double fpRegs[8] = {f0, f1, f2, f3, f4, f5, f6, f7};                                          \
    uint64_t stack[8] = {g5, s0, s1, s2, s3, s4, s5, s6};                                         \
    jvalue args[16] = {0};                                                                        \
    uint64_t appleStack[8] = {s0, s1, s2, s3, s4, s5, s6, s7};                                    \
    unpack(mid, 3, gpRegs, fpRegs, stack, appleStack, args);                                      \
    return globalEnv_##Name##A(obj, cls, mid, args);                                              \
  }

INSTANCE(NewObject)
INSTANCE(CallObjectMethod)
INSTANCE(CallBooleanMethod)
INSTANCE(CallByteMethod)
INSTANCE(CallCharMethod)
INSTANCE(CallShortMethod)
INSTANCE(CallIntMethod)
INSTANCE(CallLongMethod)
INSTANCE(CallFloatMethod)
INSTANCE(CallDoubleMethod)
INSTANCE(CallVoidMethod)
INSTANCE(CallStaticObjectMethod)
INSTANCE(CallStaticBooleanMethod)
INSTANCE(CallStaticByteMethod)
INSTANCE(CallStaticCharMethod)
INSTANCE(CallStaticShortMethod)
INSTANCE(CallStaticIntMethod)
INSTANCE(CallStaticLongMethod)
INSTANCE(CallStaticFloatMethod)
INSTANCE(CallStaticDoubleMethod)
INSTANCE(CallStaticVoidMethod)
NONVIRTUAL(CallNonvirtualObjectMethod)
NONVIRTUAL(CallNonvirtualBooleanMethod)
NONVIRTUAL(CallNonvirtualByteMethod)
NONVIRTUAL(CallNonvirtualCharMethod)
NONVIRTUAL(CallNonvirtualShortMethod)
NONVIRTUAL(CallNonvirtualIntMethod)
NONVIRTUAL(CallNonvirtualLongMethod)
NONVIRTUAL(CallNonvirtualFloatMethod)
NONVIRTUAL(CallNonvirtualDoubleMethod)
NONVIRTUAL(CallNonvirtualVoidMethod)
