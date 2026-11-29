// JVM_Timeout for libopenjdk on macOS.
//
// SocketInputStream.c calls JVM_Timeout(fd, ms) before a read with SO_TIMEOUT
// set. ART's OpenjdkJvm.cc does not define it; on Linux the unresolved
// reference is tolerated by the ELF loader until first call, Mach-O requires it
// at link time. Semantics follow HotSpot's os::timeout on BSD/Linux: wait for
// the fd to become readable, retrying on EINTR with the remaining time, and
// return poll(2)'s result (1 ready, 0 timed out, -1 error with errno set).
#include <errno.h>
#include <poll.h>
#include <sys/time.h>

static long now_millis(void) {
  struct timeval tv;
  gettimeofday(&tv, NULL);
  return (long)tv.tv_sec * 1000L + (long)(tv.tv_usec / 1000);
}

int JVM_Timeout(int fd, long timeout) {
  long remaining = timeout;
  long start = now_millis();
  for (;;) {
    struct pollfd pfd = {fd, POLLIN | POLLERR, 0};
    int res = poll(&pfd, 1, (int)remaining);
    if (res == -1 && errno == EINTR) {
      if (timeout >= 0) {
        long elapsed = now_millis() - start;
        remaining = timeout - elapsed;
        if (remaining <= 0) {
          errno = EINTR;
          return 0;
        }
      }
      continue;
    }
    return res;
  }
}
