// Points GetGlobalEnv()'s variadic slots at denizenjni_abi.c's replacements.
// Compiled with the same -DglobalEnv_X=denizen_variadic_X renames as
// global_jni_env.c, so the shims are reached by their symbol names.
#include "dartjni.h"
#include "third_party/global_jni_env.h"

#define SHIM(Name) extern void shim_##Name(void) __asm__("_globalEnv_" #Name);
#define NAMES(X) X(NewObject) X(CallObjectMethod) X(CallBooleanMethod) X(CallByteMethod) X(CallCharMethod) \
  X(CallShortMethod) X(CallIntMethod) X(CallLongMethod) X(CallFloatMethod) X(CallDoubleMethod) X(CallVoidMethod) \
  X(CallStaticObjectMethod) X(CallStaticBooleanMethod) X(CallStaticByteMethod) X(CallStaticCharMethod)           \
  X(CallStaticShortMethod) X(CallStaticIntMethod) X(CallStaticLongMethod) X(CallStaticFloatMethod)               \
  X(CallStaticDoubleMethod) X(CallStaticVoidMethod) X(CallNonvirtualObjectMethod) X(CallNonvirtualBooleanMethod) \
  X(CallNonvirtualByteMethod) X(CallNonvirtualCharMethod) X(CallNonvirtualShortMethod) X(CallNonvirtualIntMethod) \
  X(CallNonvirtualLongMethod) X(CallNonvirtualFloatMethod) X(CallNonvirtualDoubleMethod) X(CallNonvirtualVoidMethod)
NAMES(SHIM)

void denizenjni_patch_global_env(void) {
  GlobalJniEnvStruct* env = GetGlobalEnv();
  if (!env) return;
#define PATCH(Name) env->Name = (void*)shim_##Name;
  NAMES(PATCH)
}
