// Force-included (-include) into libopenjdk's C/C++ sources on macOS.
//
// Android's ojluni natives are the OpenJDK *Linux* sources: they call the
// glibc large-file "*64" API and rely on glibc headers pulling in <string.h>
// and friends transitively. On Darwin off_t, ino_t and struct stat are
// already 64-bit, so every *64 name is an alias of the plain one.
#ifndef DENIZEN_DARWIN_LINUX_COMPAT_H_
#define DENIZEN_DARWIN_LINUX_COMPAT_H_

#if defined(__APPLE__)

#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <netinet/in.h>
#include <pthread.h>
#include <sys/mman.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/statvfs.h>
#include <sys/types.h>
#include <sys/uio.h>
#include <sys/wait.h>
#include <unistd.h>

#define off64_t off_t
#define ino64_t ino_t
#define stat64 stat
#define fstat64 fstat
#define lstat64 lstat
#define fstatat64 fstatat
#define statvfs64 statvfs
#define fstatvfs64 fstatvfs
#define open64 open
#define openat64 openat
#define lseek64 lseek
#define pread64 pread
#define pwrite64 pwrite
#define ftruncate64 ftruncate
#define truncate64 truncate
#define mmap64 mmap
#define dirent64 dirent
#define readdir64 readdir
#define readdir64_r readdir_r
#define flock64 flock
#define F_GETLK64 F_GETLK
#define F_SETLK64 F_SETLK
#define F_SETLKW64 F_SETLKW

// Darwin spells the RFC 3493 IPv6 multicast options JOIN/LEAVE.
#define IPV6_ADD_MEMBERSHIP IPV6_JOIN_GROUP
#define IPV6_DROP_MEMBERSHIP IPV6_LEAVE_GROUP

static inline int fdatasync(int fd) { return fsync(fd); }

#endif  // __APPLE__
#endif  // DENIZEN_DARWIN_LINUX_COMPAT_H_
