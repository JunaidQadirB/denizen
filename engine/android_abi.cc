// Engine patch 4 (see engine/build.sh, engine/gen_abi_thunks.py): dart:ui natives whose
// stack arguments an Android snapshot lays out differently from what the Apple arm64
// engine expects are reached through thunks that repack those arguments.
#include <string_view>
#include <unordered_map>

#define DENIZEN_ABI_THUNK(i, name)              \
  extern "C" void denizen_abi_thunk_##i(void);  \
  extern "C" void* denizen_abi_target_##i;
#include "flutter/lib/ui/denizen/android_abi_table.inc"
#undef DENIZEN_ABI_THUNK

namespace flutter::denizen {  // declared inside namespace flutter in dart_ui.cc

void WrapAndroidAbiNatives(std::unordered_map<std::string_view, void*>& dispatchers) {
#define DENIZEN_ABI_THUNK(i, name)                                                  \
  if (auto it = dispatchers.find(name); it != dispatchers.end()) {                \
    denizen_abi_target_##i = it->second;                                         \
    it->second = reinterpret_cast<void*>(&denizen_abi_thunk_##i);                \
  }
#include "flutter/lib/ui/denizen/android_abi_table.inc"
#undef DENIZEN_ABI_THUNK
}

}  // namespace flutter::denizen
