// libbacktrace stand-in for macOS. The Linux libbacktrace depends on the
// ELF-only libunwind fork; ART only needs BacktraceMap for SIGQUIT/ANR native
// stack dumps, which native_stack_dump.cc already skips on Apple. Create()
// returns null and every caller in ART handles a null map.
#include <backtrace/BacktraceMap.h>

BacktraceMap::BacktraceMap(pid_t pid) : pid_(pid) {}
BacktraceMap::~BacktraceMap() {}
BacktraceMap* BacktraceMap::Create(pid_t, bool) { return nullptr; }
BacktraceMap* BacktraceMap::Create(pid_t, const std::vector<backtrace_map_t>&) { return nullptr; }
void BacktraceMap::FillIn(uintptr_t, backtrace_map_t* map) { *map = backtrace_map_t(); }
bool BacktraceMap::Build() { return false; }
bool BacktraceMap::ParseLine(const char*, backtrace_map_t*) { return false; }
