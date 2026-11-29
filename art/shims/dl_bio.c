// macOS stand-in for bionic_translation's libdl_bio.
//
// ART (as patched by android_translation_layer) loads JNI libraries through
// bionic_dlopen/bionic_dlsym so that Android ELF libraries can be loaded by a
// custom linker on Linux. On macOS the libraries ART loads are Mach-O builds,
// so these calls map onto the system dyld. One addition: a bare library name
// ("libjavacore.so") is resolved against the directory that holds libart and
// then each entry of DENIZEN_ART_LIBRARY_PATH, because macOS dlopen() does not
// search the loader's rpath for leaf names.
#include <dlfcn.h>
#include <limits.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

static int is_leaf_name(const char *filename) {
  return filename != NULL && strchr(filename, '/') == NULL;
}

static void *try_dir(const char *dir, size_t dir_len, const char *leaf, int flag) {
  char path[PATH_MAX];
  int n = snprintf(path, sizeof(path), "%.*s/%s", (int)dir_len, dir, leaf);
  if (n <= 0 || (size_t)n >= sizeof(path) || access(path, F_OK) != 0) {
    return NULL;
  }
  return dlopen(path, flag);
}

static void *open_leaf(const char *leaf, int flag) {
  Dl_info info;
  if (dladdr((const void *)&open_leaf, &info) != 0 && info.dli_fname != NULL) {
    const char *slash = strrchr(info.dli_fname, '/');
    if (slash != NULL) {
      void *h = try_dir(info.dli_fname, (size_t)(slash - info.dli_fname), leaf, flag);
      if (h != NULL) return h;
    }
  }
  const char *search = getenv("DENIZEN_ART_LIBRARY_PATH");
  while (search != NULL && *search != '\0') {
    const char *colon = strchr(search, ':');
    size_t len = colon != NULL ? (size_t)(colon - search) : strlen(search);
    if (len > 0) {
      void *h = try_dir(search, len, leaf, flag);
      if (h != NULL) return h;
    }
    search = colon != NULL ? colon + 1 : NULL;
  }
  return NULL;
}

// bionic_translation's linker keeps its own search path; nothing in this
// build calls it, and dyld paths come from DENIZEN_ART_LIBRARY_PATH instead.
void dl_parse_library_path(const char *path, char *delim) {
  (void)path;
  (void)delim;
}

void *bionic_dlopen(const char *filename, int flag) {
  // bionic_translation's header uses the glibc RTLD_* values; only LAZY/NOW
  // (identical on Darwin) are meaningful here.
  int mac_flag = (flag & 0x1) ? RTLD_LAZY : RTLD_NOW;
  mac_flag |= RTLD_GLOBAL;
  if (filename == NULL) return dlopen(NULL, mac_flag);
  if (is_leaf_name(filename)) {
    void *h = open_leaf(filename, mac_flag);
    if (h != NULL) return h;
  }
  return dlopen(filename, mac_flag);
}

const char *bionic_dlerror(void) { return dlerror(); }

void *bionic_dlsym(void *handle, const char *symbol) { return dlsym(handle, symbol); }

int bionic_dlclose(void *handle) { return dlclose(handle); }
