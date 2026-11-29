// liblog for the macOS ART build.
//
// The art_standalone liblog is the Android 6 host version (fake log device,
// a C file written in C++ syntax, platform config via a force-included
// AndroidConfig.h). On macOS all a host process needs from liblog is "write
// this line to stderr", so this file implements exactly the entry points the
// modules in this build call, with the same signatures as the headers in
// system/core/include.
//
// Lines below ANDROID_LOG_INFO are dropped unless DENIZEN_LOG_VERBOSE=1.
#include <android/log.h>
#include <stdarg.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static const char kPriorityChar[] = {'?', '?', 'V', 'D', 'I', 'W', 'E', 'F', 'S'};

static int min_priority(void) {
  static int cached = -1;
  if (cached < 0) {
    const char *v = getenv("DENIZEN_LOG_VERBOSE");
    cached = (v != NULL && v[0] == '1') ? ANDROID_LOG_VERBOSE : ANDROID_LOG_INFO;
  }
  return cached;
}

static char priority_char(int prio) {
  if (prio < 0 || prio >= (int)sizeof(kPriorityChar)) return '?';
  return kPriorityChar[prio];
}

int __android_log_is_loggable(int prio, const char *tag, int default_prio) {
  (void)tag;
  int floor = default_prio > ANDROID_LOG_DEFAULT ? default_prio : min_priority();
  return prio >= floor;
}

int __android_log_buf_write(int bufID, int prio, const char *tag, const char *text) {
  (void)bufID;
  if (prio < min_priority()) return 0;
  if (tag == NULL) tag = "";
  if (text == NULL) text = "";
  int n = fprintf(stderr, "%c/%s: %s%s", priority_char(prio), tag, text,
                  (text[0] != '\0' && text[strlen(text) - 1] == '\n') ? "" : "\n");
  return n < 0 ? -1 : n;
}

int __android_log_write(int prio, const char *tag, const char *text) {
  return __android_log_buf_write(0, prio, tag, text);
}

int __android_log_vprint(int prio, const char *tag, const char *fmt, va_list ap) {
  char buf[4096];
  vsnprintf(buf, sizeof(buf), fmt, ap);
  return __android_log_write(prio, tag, buf);
}

int __android_log_print(int prio, const char *tag, const char *fmt, ...) {
  va_list ap;
  va_start(ap, fmt);
  int r = __android_log_vprint(prio, tag, fmt, ap);
  va_end(ap);
  return r;
}

int __android_log_buf_print(int bufID, int prio, const char *tag, const char *fmt, ...) {
  char buf[4096];
  va_list ap;
  va_start(ap, fmt);
  vsnprintf(buf, sizeof(buf), fmt, ap);
  va_end(ap);
  return __android_log_buf_write(bufID, prio, tag, buf);
}

void __android_log_assert(const char *cond, const char *tag, const char *fmt, ...) {
  char buf[4096];
  if (fmt != NULL) {
    va_list ap;
    va_start(ap, fmt);
    vsnprintf(buf, sizeof(buf), fmt, ap);
    va_end(ap);
  } else if (cond != NULL) {
    snprintf(buf, sizeof(buf), "Assertion failed: %s", cond);
  } else {
    snprintf(buf, sizeof(buf), "Unspecified assertion failed");
  }
  __android_log_write(ANDROID_LOG_FATAL, tag, buf);
  abort();
}

// Binary event-log entries (EventLog) have no reader on macOS; they are
// accepted and dropped, as the Android host fake log device also did.
int __android_log_bwrite(int32_t tag, const void *payload, size_t len) {
  (void)tag;
  (void)payload;
  return (int)len;
}

int __android_log_btwrite(int32_t tag, char type, const void *payload, size_t len) {
  (void)tag;
  (void)type;
  (void)payload;
  return (int)len;
}

int __android_log_error_write(int tag, const char *subTag, int32_t uid, const char *data,
                              uint32_t dataLen) {
  (void)tag;
  (void)uid;
  (void)data;
  (void)dataLen;
  fprintf(stderr, "E/errorWriteLog: %s\n", subTag != NULL ? subTag : "");
  return 0;
}
