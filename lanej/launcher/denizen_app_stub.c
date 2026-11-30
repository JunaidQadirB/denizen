// The executable inside a lane J app bundle (Contents/MacOS/<Name>): a real Mach-O program, so
// launchers, Spotlight-based search (Raycast, Alfred) and Gatekeeper treat the bundle as a
// normal app, where a shell-script executable can be skipped. It reads
// Contents/Resources/denizen-launch (three lines: denizen-art's path, the APK, the apps folder)
// and execs denizen-art, so the app stays one process.
#include <libgen.h>
#include <limits.h>
#include <mach-o/dyld.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

static int read_line(FILE* f, char* buf, size_t size) {
  if (!fgets(buf, (int)size, f)) return 0;
  buf[strcspn(buf, "\r\n")] = 0;
  return buf[0] != 0;
}

int main(void) {
  char exe[PATH_MAX];
  uint32_t size = sizeof exe;
  if (_NSGetExecutablePath(exe, &size) != 0) return 1;
  char real[PATH_MAX];
  if (!realpath(exe, real)) return 1;
  char config[PATH_MAX];
  // .../Contents/MacOS/<Name> -> .../Contents/Resources/denizen-launch
  snprintf(config, sizeof config, "%s/../Resources/denizen-launch", dirname(real));
  FILE* f = fopen(config, "r");
  if (!f) {
    fprintf(stderr, "denizen: missing %s\n", config);
    return 1;
  }
  char launcher[PATH_MAX], apk[PATH_MAX], apps[PATH_MAX];
  int ok = read_line(f, launcher, sizeof launcher) && read_line(f, apk, sizeof apk) && read_line(f, apps, sizeof apps);
  fclose(f);
  if (!ok) {
    fprintf(stderr, "denizen: %s needs three lines (launcher, apk, apps folder)\n", config);
    return 1;
  }
  setenv("DENIZEN_APPS_DIR", apps, 1);
  char* argv[] = {launcher, apk, NULL};
  execv(launcher, argv);
  perror("denizen: could not start denizen-art");
  return 1;
}
