// SPDX-License-Identifier: Apache-2.0
// denizen-art: run one Android APK on ART in this process.
//
//   denizen-art <app.apk>
//
// The process is ART (libart, JNI_CreateJavaVM), our framework jar on the boot
// class path, the APK on the class path, and the natives that framework calls:
// resources, themes and binary XML through libandroidfw (the framework's own
// resources APK first, then the app's), drawing through Core Graphics, Core
// Text and ImageIO into one NSWindow, and the mouse, wheel and keyboard back
// into Java. ActivityThread.main runs the app on this thread, which is also
// the AppKit main thread.
//
// Units: one Android pixel is one backing-store pixel. The density is the
// main screen's backing scale (2 on Retina: 320 dpi, one dp per point); the
// view scales its CTM by 1/scale so Java draws in pixels, and mouse points are
// multiplied by the scale on the way in.
//
// Test hooks (environment):
//   DENIZEN_SNAPSHOT=<file.png>   write the window's content after the first frame
//   DENIZEN_QUIT_AFTER_MS=<n>     close the window n ms after the first frame
//   DENIZEN_HEADLESS=1            no Dock icon, no focus, window off screen (scripted input still works)
//   DENIZEN_FIRST_FRAME_LOG=1     log the first frame's time since process start
//   DENIZEN_SCRIPT=<steps>        after the first frame, run ';'-separated steps:
//       wait:<ms>  click:<x>,<y>  rclick:<x>,<y> (right-click)  down:<x>,<y>  up:<x>,<y>  drag:<x0>,<y0>,<x1>,<y1>
//       fling:<x0>,<y0>,<x1>,<y1>,<ms> (a drag spread over ms, so it has a velocity)
//       scroll:<x>,<y>,<dy>  type:<text>  key:<back|enter|tab|del|esc|left|right|menu>  quit
//       snap:<file.png> (the content view's pixels)  wsnap:<file.png> (the window, as composited)
//       tree (the view hierarchy on stderr: class, id, bounds in px, visibility, text, drawables)
//     Coordinates are points (dp) in the content view, from the top-left. The
//     events go through NSWindow sendEvent:, the same path as real input.
//   DENIZEN_FRAMEWORK_RES=<apk>   framework resources (default <root>/lib/java/res/denizen-framework-res.apk)
//   DENIZEN_TEST_PASTEBOARD=1     the clipboard is a private pasteboard, not the user's
//   DENIZEN_TEST_NO_OPEN_URL=1    URLs an app opens are logged ("denizen-art: open-url <url>"), not opened
//   DENIZEN_MEM_LOG=1             log footprint and malloc use after every frame
//   DENIZEN_FRAME_LOG=1           log each frame's redrawn area and its time
//   DENIZEN_DAMAGE_CHECK=1        at each snap/wsnap, redraw the whole frame and compare it with the one shown
//   DENIZEN_ART_OPTS=<options>    extra runtime options, space-separated (e.g. -verbose:gc)

#import <AppKit/AppKit.h>
#import <CoreText/CoreText.h>
#import <ImageIO/ImageIO.h>
#import <IOSurface/IOSurface.h>
#import <QuartzCore/QuartzCore.h>
#include <dispatch/dispatch.h>
#include <dlfcn.h>
#include <jni.h>
#include <limits.h>
#include <mach-o/dyld.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/sysctl.h>
#include <sys/time.h>
#include <unistd.h>
#include <mach/mach.h>
#include <mach/mach_vm.h>
#include <malloc/malloc.h>

#include <algorithm>
#include <fcntl.h>
#include <map>
#include <mutex>
#include <string>
#include <tuple>
#include <utility>
#include <vector>

// The C API uses glibc's off64_t; Darwin's off_t is already 64-bit.
typedef off_t off64_t;
extern "C" {
#include <androidfw/androidfw_c_api.h>
}

#include "denizen_launcher.h"

extern "C" jint JNI_CreateJavaVM(JavaVM** p_vm, JNIEnv** p_env, void* vm_args);

namespace {


JavaVM* gVm = nullptr;
JNIEnv* gEnv = nullptr;  // the main thread's env; every native below runs on it
                         // except Looper.nativeScheduleWake, which hops to the main thread.
CGFloat gScale = 1;      // Android pixels per point (the density)
bool gInFrame = false;   // inside DZView updateLayer: beginFrame and onDraw
bool gInvalidateDeferred = false;
jmethodID gBeginFrame, gOnDraw, gOnClosed, gOnMouse, gOnScroll, gOnKey;
jmethodID gLooperDispatch = nullptr;
jclass gLooperClass = nullptr;
jfieldID gTvType, gTvData, gTvString, gTvCookie, gTvResourceId, gTvDensity;

// Wall time since this process was created (exec), from the kernel's process start time.
double SecondsSinceProcessStart() {
  struct kinfo_proc info;
  size_t len = sizeof(info);
  int mib[4] = {CTL_KERN, KERN_PROC, KERN_PROC_PID, getpid()};
  if (sysctl(mib, 4, &info, &len, nullptr, 0) != 0) return -1;
  struct timeval start = info.kp_proc.p_starttime;
  struct timeval now;
  gettimeofday(&now, nullptr);
  return (now.tv_sec - start.tv_sec) + (now.tv_usec - start.tv_usec) / 1e6;
}

// DENIZEN_MEM_LOG: the process's footprint and malloc use, plus the dirty memory
// per VM tag (the tags vmmap names: 1-11 malloc, 30 Java/ART anonymous, 35
// CoreGraphics, 61 IOSurface, ...), to find what grows.
void LogMemory(const char* where) {
  task_vm_info_data_t info;
  mach_msg_type_number_t count = TASK_VM_INFO_COUNT;
  if (task_info(mach_task_self(), TASK_VM_INFO, reinterpret_cast<task_info_t>(&info), &count) != KERN_SUCCESS) {
    return;
  }
  malloc_statistics_t stats;
  malloc_zone_statistics(nullptr, &stats);
  std::map<unsigned, uint64_t> dirtyByTag;
  mach_vm_address_t addr = 0;
  natural_t depth = 0;
  while (true) {
    mach_vm_size_t size = 0;
    vm_region_submap_info_data_64_t region;
    mach_msg_type_number_t n = VM_REGION_SUBMAP_INFO_COUNT_64;
    if (mach_vm_region_recurse(mach_task_self(), &addr, &size, &depth,
                               reinterpret_cast<vm_region_recurse_info_t>(&region), &n) != KERN_SUCCESS) {
      break;
    }
    if (region.is_submap) {
      depth++;
      continue;
    }
    dirtyByTag[region.user_tag] += static_cast<uint64_t>(region.pages_dirtied) * vm_page_size;
    addr += size;
  }
  fprintf(stderr, "denizen-art: mem %s: footprint %.1f MB, malloc in use %.1f MB,", where,
          info.phys_footprint / 1048576.0, stats.size_in_use / 1048576.0);
  fprintf(stderr, " internal %.1f, compressed %.1f, graphics %.1f, media %.1f, purgeable %.1f, dirty by tag:",
          info.internal / 1048576.0, info.compressed / 1048576.0,
          info.ledger_tag_graphics_footprint / 1048576.0, info.ledger_tag_media_footprint / 1048576.0,
          info.ledger_purgeable_nonvolatile / 1048576.0);
  for (const auto& [tag, bytes] : dirtyByTag) {
    if (bytes >= 1048576) fprintf(stderr, " %u=%.1f", tag, bytes / 1048576.0);
  }
  fprintf(stderr, "\n");
}

std::string gAppName;  // the app's label, once ActivityThread has read the manifest
std::string gLogPath;  // where stderr goes when the app was not started from a terminal
// Set once the app has stopped. The alert's modal loop still delivers redraws and timers,
// and a broken app fails again in them; with this set they do nothing, so the second
// failure cannot take the alert down before the person has read it.
bool gStopping = false;

// DENIZEN_HEADLESS=1: test runs (lanej/build-j2.sh) keep their window off screen.
bool Headless() {
  static const bool headless = [] {
    const char* v = getenv("DENIZEN_HEADLESS");
    return v != nullptr && *v != 0 && strcmp(v, "0") != 0;
  }();
  return headless;
}

// The app cannot go on. Someone who double-clicked it must see why: an alert with the
// reason, pointing at the log, which has the whole trace. Automated runs (DENIZEN_SCRIPT,
// DENIZEN_QUIT_AFTER_MS) print the alert's text instead of waiting for a click.
[[noreturn]] void StopApp(const std::string& reason) {
  gStopping = true;
  fflush(stderr);
  std::string title = (gAppName.empty() ? std::string("The app") : gAppName) + " stopped";
  std::string body = reason;
  if (!gLogPath.empty()) body += "\n\nThe full report is in " + gLogPath;
  // Nobody is there to click: scripted runs, install-time icon rendering, headless runs.
  const char* headless = getenv("DENIZEN_HEADLESS");
  if (getenv("DENIZEN_SCRIPT") != nullptr || getenv("DENIZEN_QUIT_AFTER_MS") != nullptr
      || getenv("DENIZEN_RENDER_ICON") != nullptr || (headless != nullptr && strcmp(headless, "1") == 0)) {
    fprintf(stderr, "denizen-art: alert: %s: %s\n", title.c_str(), reason.c_str());
    exit(1);
  }
  fprintf(stderr, "denizen-art: %s: %s\n", title.c_str(), reason.c_str());
  fflush(stderr);
  [NSApplication sharedApplication];
  [NSApp setActivationPolicy:NSApplicationActivationPolicyRegular];
  // Before [NSApp run] (an exception in onCreate) the app has not finished launching, and
  // the alert would stay off screen.
  if (!NSApp.isRunning) [NSApp finishLaunching];
  // The app's half-drawn window would only sit behind the alert and keep asking to redraw.
  for (NSWindow* w in NSApp.windows) [w orderOut:nil];
  [NSApp activateIgnoringOtherApps:YES];
  NSAlert* alert = [[NSAlert alloc] init];
  alert.alertStyle = NSAlertStyleCritical;
  alert.messageText = [NSString stringWithUTF8String:title.c_str()];
  alert.informativeText = [NSString stringWithUTF8String:body.c_str()] ?: @"";
  [alert addButtonWithTitle:@"Quit"];
  if (!gLogPath.empty()) [alert addButtonWithTitle:@"Show Log"];
  if ([alert runModal] == NSAlertSecondButtonReturn) {
    NSURL* log = [NSURL fileURLWithPath:[NSString stringWithUTF8String:gLogPath.c_str()]];
    [[NSWorkspace sharedWorkspace] activateFileViewerSelectingURLs:@[ log ]];
  }
  exit(1);
}

[[noreturn]] void Die(const char* what) {
  fprintf(stderr, "denizen-art: %s\n", what);
  StopApp(what);
}

std::string JavaToString(JNIEnv* env, jobject o) {
  jclass object = env->FindClass("java/lang/Object");
  jstring s = static_cast<jstring>(
      env->CallObjectMethod(o, env->GetMethodID(object, "toString", "()Ljava/lang/String;")));
  if (env->ExceptionCheck() || s == nullptr) {
    env->ExceptionClear();
    return "(no description)";
  }
  const char* chars = env->GetStringUTFChars(s, nullptr);
  std::string out = chars;
  env->ReleaseStringUTFChars(s, chars);
  return out;
}

// "Outer: message", plus the innermost cause when there is one (wrappers such as
// InvocationTargetException say little; the cause says what went wrong).
std::string DescribeThrowable(JNIEnv* env, jthrowable t) {
  jmethodID getCause = env->GetMethodID(env->FindClass("java/lang/Throwable"), "getCause",
                                        "()Ljava/lang/Throwable;");
  std::string out = JavaToString(env, t);
  jthrowable root = t;
  for (int depth = 0; depth < 16; depth++) {
    jthrowable cause = static_cast<jthrowable>(env->CallObjectMethod(root, getCause));
    if (env->ExceptionCheck()) {
      env->ExceptionClear();
      break;
    }
    if (cause == nullptr || env->IsSameObject(cause, root)) break;
    root = cause;
  }
  if (!env->IsSameObject(root, t)) out += "\nCaused by: " + JavaToString(env, root);
  return out;
}

// A Java exception from a callback into Java: print its trace (to the log when started from
// Finder) and stop the app, as an uncaught exception on Android's main thread does.
void CheckJava(JNIEnv* env, const char* where) {
  if (!env->ExceptionCheck()) return;
  if (gStopping) {  // the alert for the first failure is already up
    env->ExceptionClear();
    return;
  }
  jthrowable t = env->ExceptionOccurred();
  fprintf(stderr, "denizen-art: uncaught exception in %s\n", where);
  env->ExceptionDescribe();  // prints the trace
  env->ExceptionClear();     // ART leaves it pending
  StopApp(DescribeThrowable(env, t));
}

NSString* ToNSString(JNIEnv* env, jstring s) {
  if (s == nullptr) return @"";
  const jchar* chars = env->GetStringChars(s, nullptr);
  NSString* out = [NSString stringWithCharacters:reinterpret_cast<const unichar*>(chars)
                                          length:env->GetStringLength(s)];
  env->ReleaseStringChars(s, chars);
  return out;
}

jstring FromNSString(JNIEnv* env, NSString* s) {
  if (s == nil) return nullptr;
  std::vector<unichar> buf(s.length);
  [s getCharacters:buf.data() range:NSMakeRange(0, s.length)];
  return env->NewString(reinterpret_cast<const jchar*>(buf.data()), static_cast<jsize>(buf.size()));
}

std::string ToUtf8(JNIEnv* env, jstring s) {
  if (s == nullptr) return std::string();
  const char* utf = env->GetStringUTFChars(s, nullptr);
  std::string out(utf);
  env->ReleaseStringUTFChars(s, utf);
  return out;
}

jstring FromUtf16(JNIEnv* env, const char16_t* chars, size_t len) {
  if (chars == nullptr) return nullptr;
  return env->NewString(reinterpret_cast<const jchar*>(chars), static_cast<jsize>(len));
}

// ------------------------------------------------------------------ fonts

// Fonts an app loaded from its own files (Typeface.createFromFile/Asset, Resources.getFont):
// family 3 is the first. Never unregistered; an app loads a handful.
std::mutex gCustomFontsLock;
std::vector<CTFontDescriptorRef> gCustomFonts;

// Typeface.nativeRegisterFont: a font file's bytes -> its family number, or -1 if it is no font.
jint Typeface_registerFont(JNIEnv* env, jclass, jbyteArray bytes) {
  jsize n = env->GetArrayLength(bytes);
  NSMutableData* data = [NSMutableData dataWithLength:static_cast<NSUInteger>(n)];
  env->GetByteArrayRegion(bytes, 0, n, static_cast<jbyte*>(data.mutableBytes));
  CTFontDescriptorRef d = CTFontManagerCreateFontDescriptorFromData((__bridge CFDataRef)data);
  if (d == nullptr) return -1;
  std::lock_guard<std::mutex> lock(gCustomFontsLock);
  if (gCustomFonts.size() >= 250) {
    CFRelease(d);
    return -1;
  }
  gCustomFonts.push_back(d);
  return static_cast<jint>(gCustomFonts.size() - 1 + 3);
}

// A face of a custom font at a size: the file's own face, made bold or italic when asked for
// and the font has such a face (else the face itself, as Android draws it).
CTFontRef CustomFontFor(float size, int family, int key) {
  CTFontDescriptorRef d;
  {
    std::lock_guard<std::mutex> lock(gCustomFontsLock);
    size_t i = static_cast<size_t>(family - 3);
    if (i >= gCustomFonts.size()) return nullptr;
    d = gCustomFonts[i];
  }
  CTFontRef font = CTFontCreateWithFontDescriptor(d, size, nullptr);
  CTFontSymbolicTraits want = 0;
  if (((key >> 4) & 0xf) >= 6) want |= kCTFontTraitBold;
  if (key & 2) want |= kCTFontTraitItalic;
  if (want != 0 && (CTFontGetSymbolicTraits(font) & want) != want) {
    CTFontRef styled = CTFontCreateCopyWithSymbolicTraits(font, size, nullptr, want, want);
    if (styled != nullptr) {
      CFRelease(font);
      font = styled;
    }
  }
  return font;
}

// key (Typeface.nativeKey): bits 0-1 style (2 = italic), bits 4-7 weight/100, bits 8-15 family
// (0 sans-serif, 1 serif, 2 monospace, 3 and up the app's own fonts).
CTFontRef FontFor(float size, int key) {
  static std::mutex lock;
  static std::map<std::pair<float, int>, CTFontRef> cache;
  std::lock_guard<std::mutex> guard(lock);
  auto cacheKey = std::make_pair(size, key);
  auto it = cache.find(cacheKey);
  if (it != cache.end()) return it->second;
  if (((key >> 8) & 0xff) >= 3) {
    CTFontRef custom = CustomFontFor(size, (key >> 8) & 0xff, key);
    if (custom != nullptr) {
      cache[cacheKey] = custom;  // kept for the life of the process
      return custom;
    }
  }
  int hundreds = (key >> 4) & 0xf;
  if (hundreds == 0) hundreds = (key & 1) ? 7 : 4;
  static const NSFontWeight kWeights[] = {
      NSFontWeightRegular, NSFontWeightUltraLight, NSFontWeightThin, NSFontWeightLight,
      NSFontWeightRegular, NSFontWeightMedium, NSFontWeightSemibold, NSFontWeightBold,
      NSFontWeightHeavy, NSFontWeightBlack};
  NSFont* font = [NSFont systemFontOfSize:size weight:kWeights[hundreds > 9 ? 9 : hundreds]];
  NSFontDescriptor* d = font.fontDescriptor;
  int family = (key >> 8) & 0xff;
  if (family == 1) d = [d fontDescriptorWithDesign:NSFontDescriptorSystemDesignSerif] ?: d;
  if (family == 2) d = [d fontDescriptorWithDesign:NSFontDescriptorSystemDesignMonospaced] ?: d;
  if (key & 2) d = [d fontDescriptorWithSymbolicTraits:d.symbolicTraits | NSFontDescriptorTraitItalic];
  NSFont* styled = [NSFont fontWithDescriptor:d size:size] ?: font;
  CTFontRef ct = (CTFontRef)CFBridgingRetain(styled);
  cache[cacheKey] = ct;  // kept for the life of the process
  return ct;
}

CGColorRef CreateColor(int argb) {
  return CGColorCreateSRGB(((argb >> 16) & 0xff) / 255.0, ((argb >> 8) & 0xff) / 255.0,
                           (argb & 0xff) / 255.0, ((static_cast<unsigned>(argb) >> 24) & 0xff) / 255.0);
}

CTLineRef CreateLine(JNIEnv* env, jstring text, float size, int key, int argb) {
  CGColorRef color = CreateColor(argb);
  NSDictionary* attrs = @{
    (__bridge id)kCTFontAttributeName : (__bridge id)FontFor(size, key),
    (__bridge id)kCTForegroundColorAttributeName : (__bridge id)color,
  };
  NSAttributedString* str = [[NSAttributedString alloc] initWithString:ToNSString(env, text)
                                                            attributes:attrs];
  CTLineRef line = CTLineCreateWithAttributedString((__bridge CFAttributedStringRef)str);
  CGColorRelease(color);
  return line;
}

// ------------------------------------------------------------------ android.graphics

jfloat Paint_measureText(JNIEnv* env, jclass, jstring text, jfloat size, jint key) {
  CTLineRef line = CreateLine(env, text, size, key, 0xff000000);
  double width = CTLineGetTypographicBounds(line, nullptr, nullptr, nullptr);
  CFRelease(line);
  return static_cast<jfloat>(width);
}

void Paint_getFontMetrics(JNIEnv* env, jclass, jfloat size, jint key, jfloatArray out) {
  CTFontRef font = FontFor(size, key);
  jfloat m[3] = {static_cast<jfloat>(-CTFontGetAscent(font)),
                 static_cast<jfloat>(CTFontGetDescent(font)),
                 static_cast<jfloat>(CTFontGetLeading(font))};
  env->SetFloatArrayRegion(out, 0, 3, m);
}

CGContextRef Ctx(jlong ctx) { return reinterpret_cast<CGContextRef>(ctx); }

void Canvas_save(JNIEnv*, jclass, jlong ctx) { CGContextSaveGState(Ctx(ctx)); }
void Canvas_restore(JNIEnv*, jclass, jlong ctx) { CGContextRestoreGState(Ctx(ctx)); }

void Canvas_translate(JNIEnv*, jclass, jlong ctx, jfloat dx, jfloat dy) {
  CGContextTranslateCTM(Ctx(ctx), dx, dy);
}

void Canvas_scale(JNIEnv*, jclass, jlong ctx, jfloat sx, jfloat sy) {
  CGContextScaleCTM(Ctx(ctx), sx, sy);
}

void Canvas_clipRect(JNIEnv*, jclass, jlong ctx, jfloat l, jfloat t, jfloat r, jfloat b) {
  CGContextClipToRect(Ctx(ctx), CGRectMake(l, t, r - l, b - t));
}

jboolean Canvas_quickReject(JNIEnv*, jclass, jlong ctx, jfloat l, jfloat t, jfloat r, jfloat b) {
  if (r <= l || b <= t) return JNI_TRUE;
  // The clip's bounding box in user space: the current transform is already applied.
  return CGRectIntersectsRect(CGContextGetClipBoundingBox(Ctx(ctx)), CGRectMake(l, t, r - l, b - t))
             ? JNI_FALSE : JNI_TRUE;
}

void Canvas_getClipBounds(JNIEnv* env, jclass, jlong ctx, jfloatArray out) {
  CGRect c = CGContextGetClipBoundingBox(Ctx(ctx));
  jfloat v[4] = {static_cast<jfloat>(CGRectGetMinX(c)), static_cast<jfloat>(CGRectGetMinY(c)),
                 static_cast<jfloat>(CGRectGetMaxX(c)), static_cast<jfloat>(CGRectGetMaxY(c))};
  env->SetFloatArrayRegion(out, 0, 4, v);
}


void Canvas_drawColor(JNIEnv*, jclass, jlong ctx, jint argb) {
  CGColorRef color = CreateColor(argb);
  CGContextSetFillColorWithColor(Ctx(ctx), color);
  CGContextFillRect(Ctx(ctx), CGContextGetClipBoundingBox(Ctx(ctx)));
  CGColorRelease(color);
}

// Canvas.drawColor(color, mode): mode is a PorterDuff.Mode ordinal. CLEAR is how a native
// overlay's owner opens the hole the overlay shows through (NativeOverlay.punch).
void Canvas_drawColorMode(JNIEnv* env, jclass cls, jlong ctx, jint argb, jint mode) {
  static const CGBlendMode kModes[] = {
      kCGBlendModeClear,           kCGBlendModeCopy,           kCGBlendModeNormal /* DST */,
      kCGBlendModeNormal,          kCGBlendModeDestinationOver, kCGBlendModeSourceIn,
      kCGBlendModeDestinationIn,   kCGBlendModeSourceOut,      kCGBlendModeDestinationOut,
      kCGBlendModeSourceAtop,      kCGBlendModeDestinationAtop, kCGBlendModeXOR,
      kCGBlendModeDarken,          kCGBlendModeLighten,        kCGBlendModeMultiply,
      kCGBlendModeScreen,          kCGBlendModePlusLighter,    kCGBlendModeOverlay,
  };
  if (mode == 2) return;  // DST: the destination stays as it is
  if (mode < 0 || mode >= static_cast<jint>(sizeof(kModes) / sizeof(kModes[0]))) {
    Canvas_drawColor(env, cls, ctx, argb);  // a mode this table does not know draws as SRC_OVER
    return;
  }
  CGContextSaveGState(Ctx(ctx));
  CGContextSetBlendMode(Ctx(ctx), kModes[mode]);
  Canvas_drawColor(env, cls, ctx, argb);
  CGContextRestoreGState(Ctx(ctx));
}

// style: 0 fill, 1 stroke (Paint.Style; FILL_AND_STROKE draws as fill).
void FillOrStroke(CGContextRef c, CGPathRef path, int argb, int style, float strokeWidth) {
  CGColorRef color = CreateColor(argb);
  CGContextAddPath(c, path);
  if (style == 1) {
    CGContextSetStrokeColorWithColor(c, color);
    CGContextSetLineWidth(c, strokeWidth > 0 ? strokeWidth : 1);
    CGContextStrokePath(c);
  } else {
    CGContextSetFillColorWithColor(c, color);
    CGContextFillPath(c);
  }
  CGColorRelease(color);
}

void Canvas_drawRoundRect(JNIEnv*, jclass, jlong ctx, jfloat l, jfloat t, jfloat r, jfloat b,
                          jfloat rx, jfloat ry, jint argb, jint style, jfloat strokeWidth) {
  if (r <= l || b <= t) return;
  CGRect rect = CGRectMake(l, t, r - l, b - t);
  CGFloat cx = fmin(rx, rect.size.width / 2);
  CGFloat cy = fmin(ry, rect.size.height / 2);
  CGPathRef path = (cx > 0 && cy > 0) ? CGPathCreateWithRoundedRect(rect, cx, cy, nullptr)
                                      : CGPathCreateWithRect(rect, nullptr);
  FillOrStroke(Ctx(ctx), path, argb, style, strokeWidth);
  CGPathRelease(path);
}

void Canvas_drawOval(JNIEnv*, jclass, jlong ctx, jfloat l, jfloat t, jfloat r, jfloat b, jint argb,
                     jint style, jfloat strokeWidth) {
  if (r <= l || b <= t) return;
  CGPathRef path = CGPathCreateWithEllipseInRect(CGRectMake(l, t, r - l, b - t), nullptr);
  FillOrStroke(Ctx(ctx), path, argb, style, strokeWidth);
  CGPathRelease(path);
}


// Fills the current clip with a gradient. type 0: linear (x0,y0)->(x1,y1); 1: radial
// centered at (x0,y0) with the given radius. colors are ARGB; positions may be null (even spacing).
void Canvas_drawGradient(JNIEnv* env, jclass, jlong ctx, jint type, jfloat x0, jfloat y0, jfloat x1,
                         jfloat y1, jfloat radius, jintArray colors, jfloatArray positions) {
  jsize n = env->GetArrayLength(colors);
  if (n < 2 || n > 16) return;
  jint argb[16];
  env->GetIntArrayRegion(colors, 0, n, argb);
  CGFloat comps[64];
  CGFloat locs[16];
  jfloat pos[16];
  bool hasPos = positions != nullptr && env->GetArrayLength(positions) == n;
  if (hasPos) env->GetFloatArrayRegion(positions, 0, n, pos);
  for (jsize i = 0; i < n; i++) {
    comps[i * 4 + 0] = ((argb[i] >> 16) & 0xff) / 255.0;
    comps[i * 4 + 1] = ((argb[i] >> 8) & 0xff) / 255.0;
    comps[i * 4 + 2] = (argb[i] & 0xff) / 255.0;
    comps[i * 4 + 3] = ((static_cast<uint32_t>(argb[i]) >> 24) & 0xff) / 255.0;
    locs[i] = hasPos ? pos[i] : static_cast<CGFloat>(i) / (n - 1);
  }
  CGColorSpaceRef space = CGColorSpaceCreateWithName(kCGColorSpaceSRGB);
  CGGradientRef gradient = CGGradientCreateWithColorComponents(space, comps, locs, n);
  CGColorSpaceRelease(space);
  if (gradient == nullptr) return;
  CGGradientDrawingOptions extend = kCGGradientDrawsBeforeStartLocation | kCGGradientDrawsAfterEndLocation;
  if (type == 1) {
    CGContextDrawRadialGradient(Ctx(ctx), gradient, CGPointMake(x0, y0), 0, CGPointMake(x0, y0),
                                radius > 0 ? radius : 1, extend);
  } else if (type == 2) {
    // Sweep: Android starts at 3 o'clock and goes clockwise in y-down space; a conic gradient
    // at angle 0 starts at 3 o'clock and runs counterclockwise in y-up space, which is the
    // same direction once the view's y flip applies.
    CGContextDrawConicGradient(Ctx(ctx), gradient, CGPointMake(x0, y0), 0);
  } else {
    CGContextDrawLinearGradient(Ctx(ctx), gradient, CGPointMake(x0, y0), CGPointMake(x1, y1), extend);
  }
  CGGradientRelease(gradient);
}


// A Material-style shadow for an elevated outline: a blurred shape offset
// downwards, drawn only outside the shape (the view's own background covers
// the inside, and may be translucent). elevation is in pixels.
void Canvas_drawShadow(JNIEnv*, jclass, jlong ctx, jfloat l, jfloat t, jfloat r, jfloat b,
                       jfloat radius, jfloat elevation, jfloat alpha) {
  if (r <= l || b <= t || elevation <= 0 || alpha <= 0) return;
  CGContextRef c = Ctx(ctx);
  CGRect rect = CGRectMake(l, t, r - l, b - t);
  CGFloat rad = fmin(radius, fmin(rect.size.width, rect.size.height) / 2);
  CGPathRef shape = rad > 0 ? CGPathCreateWithRoundedRect(rect, rad, rad, nullptr) : CGPathCreateWithRect(rect, nullptr);
  CGContextSaveGState(c);
  CGMutablePathRef outside = CGPathCreateMutable();
  CGPathAddRect(outside, nullptr, CGRectInset(rect, -4 * elevation, -4 * elevation));
  CGPathAddPath(outside, nullptr, shape);
  CGContextAddPath(c, outside);
  CGContextEOClip(c);
  CGPathRelease(outside);
  // The shadow offset is in the context's base space, which is y-up; the CTM is flipped to y-down.
  CGColorRef color = CreateColor(static_cast<int>(fmin(1.0, 0.26 * alpha) * 255) << 24);
  CGContextSetShadowWithColor(c, CGSizeMake(0, -elevation * 0.5), elevation, color);
  CGColorRelease(color);
  CGContextAddPath(c, shape);
  CGContextSetGrayFillColor(c, 0, 1);
  CGContextFillPath(c);
  CGContextRestoreGState(c);
  CGPathRelease(shape);
}

void Canvas_drawLine(JNIEnv*, jclass, jlong ctx, jfloat x0, jfloat y0, jfloat x1, jfloat y1,
                     jint argb, jfloat width) {
  CGMutablePathRef path = CGPathCreateMutable();
  CGPathMoveToPoint(path, nullptr, x0, y0);
  CGPathAddLineToPoint(path, nullptr, x1, y1);
  FillOrStroke(Ctx(ctx), path, argb, 1, width);
  CGPathRelease(path);
}

void Canvas_beginLayer(JNIEnv*, jclass, jlong ctx, jfloat alpha) {
  CGContextSaveGState(Ctx(ctx));
  CGContextSetAlpha(Ctx(ctx), alpha);
  CGContextBeginTransparencyLayer(Ctx(ctx), nullptr);
}

void Canvas_endLayer(JNIEnv*, jclass, jlong ctx) {
  CGContextEndTransparencyLayer(Ctx(ctx));
  CGContextRestoreGState(Ctx(ctx));
}

void Canvas_rotate(JNIEnv*, jclass, jlong ctx, jfloat radians) {
  CGContextRotateCTM(Ctx(ctx), radians);
}

void Canvas_concat(JNIEnv*, jclass, jlong ctx, jfloat a, jfloat b, jfloat c, jfloat d, jfloat tx,
                   jfloat ty) {
  CGContextConcatCTM(Ctx(ctx), CGAffineTransformMake(a, b, c, d, tx, ty));
}

// The current transform as [a b c d tx ty]; Canvas.getMatrix/setMatrix work relative to the
// transform the canvas started with.
void Canvas_getCTM(JNIEnv* env, jclass, jlong ctx, jfloatArray out) {
  CGAffineTransform t = CGContextGetCTM(Ctx(ctx));
  jfloat v[6] = {static_cast<jfloat>(t.a), static_cast<jfloat>(t.b), static_cast<jfloat>(t.c),
                 static_cast<jfloat>(t.d), static_cast<jfloat>(t.tx), static_cast<jfloat>(t.ty)};
  env->SetFloatArrayRegion(out, 0, 6, v);
}

// Opacity for everything drawn until the next restore (a shaded paint's alpha).
void Canvas_setAlpha(JNIEnv*, jclass, jlong ctx, jfloat alpha) {
  CGContextSetAlpha(Ctx(ctx), fmax(0.0, fmin(1.0, alpha)));
}

// PorterDuff.Mode (by ordinal) for everything drawn until the next restore. DST keeps the
// destination as it is, so it draws nothing.
void Canvas_setBlendMode(JNIEnv*, jclass, jlong ctx, jint mode) {
  static const CGBlendMode kModes[] = {
      kCGBlendModeClear,           kCGBlendModeCopy,           kCGBlendModeNormal /* DST */,
      kCGBlendModeNormal,          kCGBlendModeDestinationOver, kCGBlendModeSourceIn,
      kCGBlendModeDestinationIn,   kCGBlendModeSourceOut,      kCGBlendModeDestinationOut,
      kCGBlendModeSourceAtop,      kCGBlendModeDestinationAtop, kCGBlendModeXOR,
      kCGBlendModeDarken,          kCGBlendModeLighten,        kCGBlendModeMultiply,
      kCGBlendModeScreen,          kCGBlendModePlusLighter,    kCGBlendModeOverlay,
  };
  if (mode == 2) {
    CGContextSetAlpha(Ctx(ctx), 0);
    return;
  }
  if (mode < 0 || mode >= static_cast<jint>(sizeof(kModes) / sizeof(kModes[0]))) return;
  CGContextSetBlendMode(Ctx(ctx), kModes[mode]);
}

// A dash pattern for strokes until the next restore (DashPathEffect).
void Canvas_setLineDash(JNIEnv* env, jclass, jlong ctx, jfloatArray intervals, jfloat phase) {
  jsize n = env->GetArrayLength(intervals);
  if (n < 2 || n > 64) return;
  jfloat in[64];
  CGFloat lengths[64];
  env->GetFloatArrayRegion(intervals, 0, n, in);
  for (jsize i = 0; i < n; i++) lengths[i] = fmax(0.0, in[i]);
  CGContextSetLineDash(Ctx(ctx), phase, lengths, n);
}

CGPathRef CreatePath(JNIEnv* env, jintArray verbs, jfloatArray points);

// Clips to the outline a stroke of the path would cover, so a shader can fill the stroke.
void Canvas_clipStroke(JNIEnv* env, jclass, jlong ctx, jintArray verbs, jfloatArray points, jfloat strokeWidth,
                       jint cap, jint join, jfloat miter) {
  static const CGLineCap kCaps[] = {kCGLineCapButt, kCGLineCapRound, kCGLineCapSquare};
  static const CGLineJoin kJoins[] = {kCGLineJoinMiter, kCGLineJoinRound, kCGLineJoinBevel};
  CGContextRef c = Ctx(ctx);
  CGPathRef path = CreatePath(env, verbs, points);
  CGContextAddPath(c, path);
  CGContextSetLineWidth(c, strokeWidth > 0 ? strokeWidth : 1);
  CGContextSetLineCap(c, kCaps[cap >= 0 && cap < 3 ? cap : 0]);
  CGContextSetLineJoin(c, kJoins[join >= 0 && join < 3 ? join : 0]);
  CGContextSetMiterLimit(c, miter);
  CGContextReplacePathWithStrokedPath(c);
  CGContextClip(c);
  CGPathRelease(path);
}

// android.graphics.Path's verbs (0 move, 1 line, 2 quad, 3 cubic, 4 close) as a CGPath.
CGPathRef CreatePath(JNIEnv* env, jintArray verbs, jfloatArray points) {
  jsize nv = env->GetArrayLength(verbs);
  jsize np = env->GetArrayLength(points);
  jint* v = env->GetIntArrayElements(verbs, nullptr);
  jfloat* p = env->GetFloatArrayElements(points, nullptr);
  CGMutablePathRef path = CGPathCreateMutable();
  jsize k = 0;
  for (jsize i = 0; i < nv; i++) {
    int need = v[i] == 0 || v[i] == 1 ? 2 : v[i] == 2 ? 4 : v[i] == 3 ? 6 : 0;
    if (k + need > np) break;
    switch (v[i]) {
      case 0: CGPathMoveToPoint(path, nullptr, p[k], p[k + 1]); break;
      case 1: CGPathAddLineToPoint(path, nullptr, p[k], p[k + 1]); break;
      case 2: CGPathAddQuadCurveToPoint(path, nullptr, p[k], p[k + 1], p[k + 2], p[k + 3]); break;
      case 3:
        CGPathAddCurveToPoint(path, nullptr, p[k], p[k + 1], p[k + 2], p[k + 3], p[k + 4], p[k + 5]);
        break;
      case 4: CGPathCloseSubpath(path); break;
      default: break;
    }
    k += need;
  }
  env->ReleaseIntArrayElements(verbs, v, JNI_ABORT);
  env->ReleaseFloatArrayElements(points, p, JNI_ABORT);
  return path;
}

// Path.op: Core Graphics' boolean path operations (macOS 14). The result comes back as one
// float stream, each element its verb (0 move .. 4 close) followed by that verb's points.
// op: 0 DIFFERENCE, 1 INTERSECT, 2 UNION, 3 XOR, 4 REVERSE_DIFFERENCE. Compose hit-tests a
// non-simple rounded shape (e.g. a bottom sheet's top-only corners) by intersecting it with a
// tiny square at the touch, so INTERSECT has to be real for taps inside such shapes.
jfloatArray Path_op(JNIEnv* env, jclass, jintArray v1, jfloatArray p1, jintArray v2, jfloatArray p2, jboolean evenOdd,
                    jint op) {
  CGPathRef a = CreatePath(env, v1, p1);
  CGPathRef b = CreatePath(env, v2, p2);
  CGPathRef r = nullptr;
  switch (op) {
    case 0: r = CGPathCreateCopyBySubtractingPath(a, b, evenOdd); break;
    case 1: r = CGPathCreateCopyByIntersectingPath(a, b, evenOdd); break;
    case 2: r = CGPathCreateCopyByUnioningPath(a, b, evenOdd); break;
    case 3: r = CGPathCreateCopyBySymmetricDifferenceOfPath(a, b, evenOdd); break;
    case 4: r = CGPathCreateCopyBySubtractingPath(b, a, evenOdd); break;
    default: break;
  }
  CGPathRelease(a);
  CGPathRelease(b);
  if (!r) return nullptr;
  std::vector<float> out;
  std::vector<float>* o = &out;  // blocks capture C++ objects by const copy
  CGPathApplyWithBlock(r, ^(const CGPathElement* e) {
    const CGPoint* q = e->points;
    switch (e->type) {
      case kCGPathElementMoveToPoint: o->insert(o->end(), {0, (float)q[0].x, (float)q[0].y}); break;
      case kCGPathElementAddLineToPoint: o->insert(o->end(), {1, (float)q[0].x, (float)q[0].y}); break;
      case kCGPathElementAddQuadCurveToPoint:
        o->insert(o->end(), {2, (float)q[0].x, (float)q[0].y, (float)q[1].x, (float)q[1].y});
        break;
      case kCGPathElementAddCurveToPoint:
        o->insert(o->end(), {3, (float)q[0].x, (float)q[0].y, (float)q[1].x, (float)q[1].y, (float)q[2].x,
                             (float)q[2].y});
        break;
      case kCGPathElementCloseSubpath: o->push_back(4); break;
    }
  });
  CGPathRelease(r);
  jfloatArray arr = env->NewFloatArray((jsize)out.size());
  if (arr && !out.empty()) env->SetFloatArrayRegion(arr, 0, (jsize)out.size(), out.data());
  return arr;
}

void Canvas_clipPath(JNIEnv* env, jclass, jlong ctx, jintArray verbs, jfloatArray points, jint fillType) {
  CGPathRef path = CreatePath(env, verbs, points);
  CGContextAddPath(Ctx(ctx), path);
  if (fillType == 1) CGContextEOClip(Ctx(ctx));
  else CGContextClip(Ctx(ctx));
  CGPathRelease(path);
}

// style: 0 fill, 1 stroke, 2 fill and stroke; cap and join in Paint's enum order.
void Canvas_drawPath(JNIEnv* env, jclass, jlong ctx, jintArray verbs, jfloatArray points, jint fillType,
                     jint argb, jint style, jfloat strokeWidth, jint cap, jint join, jfloat miter) {
  CGContextRef c = Ctx(ctx);
  CGPathRef path = CreatePath(env, verbs, points);
  CGColorRef color = CreateColor(argb);
  if (style != 1) {
    CGContextAddPath(c, path);
    CGContextSetFillColorWithColor(c, color);
    if (fillType == 1) CGContextEOFillPath(c);
    else CGContextFillPath(c);
  }
  if (style != 0) {
    static const CGLineCap kCaps[] = {kCGLineCapButt, kCGLineCapRound, kCGLineCapSquare};
    static const CGLineJoin kJoins[] = {kCGLineJoinMiter, kCGLineJoinRound, kCGLineJoinBevel};
    CGContextAddPath(c, path);
    CGContextSetStrokeColorWithColor(c, color);
    CGContextSetLineWidth(c, strokeWidth > 0 ? strokeWidth : 1);
    CGContextSetLineCap(c, kCaps[cap >= 0 && cap < 3 ? cap : 0]);
    CGContextSetLineJoin(c, kJoins[join >= 0 && join < 3 ? join : 0]);
    CGContextSetMiterLimit(c, miter);
    CGContextStrokePath(c);
  }
  CGColorRelease(color);
  CGPathRelease(path);
}

void Canvas_drawText(JNIEnv* env, jclass, jlong ctx, jstring text, jfloat x, jfloat y,
                     jfloat size, jint key, jint argb) {
  CGContextRef c = Ctx(ctx);
  CTLineRef line = CreateLine(env, text, size, key, argb);
  CGContextSaveGState(c);
  // The view is flipped (y down); Core Text draws y up, so flip the glyphs back.
  CGContextSetTextMatrix(c, CGAffineTransformMakeScale(1, -1));
  CGContextSetTextPosition(c, x, y);
  CTLineDraw(line, c);
  CGContextRestoreGState(c);
  CFRelease(line);
}

CGImageRef Img(jlong p) { return reinterpret_cast<CGImageRef>(p); }

// Tinted copies of bitmaps, made once per (bitmap, tint, mode): SRC_IN fills the bitmap's alpha
// with the tint, as Android tints its alpha-mask assets; MULTIPLY multiplies the colors (keeping
// shadows in nine-patches such as AppCompat's popup background); SRC_ATOP paints over the opaque parts.
// Rendering them ahead keeps transparency layers (a window-sized offscreen
// buffer each on a layer-backed view) out of every frame.
std::map<std::tuple<CGImageRef, int, int>, CGImageRef>& TintCache() {
  static std::map<std::tuple<CGImageRef, int, int>, CGImageRef> cache;
  return cache;
}

CGImageRef TintedImage(CGImageRef image, int tint, int mode) {
  auto key = std::make_tuple(image, tint, mode);
  auto it = TintCache().find(key);
  if (it != TintCache().end()) return it->second;
  size_t w = CGImageGetWidth(image);
  size_t h = CGImageGetHeight(image);
  CGColorSpaceRef space = CGColorSpaceCreateWithName(kCGColorSpaceSRGB);
  CGContextRef bc = CGBitmapContextCreate(nullptr, w, h, 8, w * 4, space,
                                          kCGImageAlphaPremultipliedLast);
  CGColorSpaceRelease(space);
  if (bc == nullptr) return nullptr;
  CGRect r = CGRectMake(0, 0, w, h);
  CGContextDrawImage(bc, r, image);
  if (mode == 1) {
    // Porter-Duff MULTIPLY: [Sa * Da, Sc * Dc] on premultiplied pixels.
    uint32_t a = (static_cast<uint32_t>(tint) >> 24) & 0xff;
    uint32_t tr = ((tint >> 16) & 0xff) * a / 255;
    uint32_t tg = ((tint >> 8) & 0xff) * a / 255;
    uint32_t tb = (tint & 0xff) * a / 255;
    uint8_t* p = static_cast<uint8_t*>(CGBitmapContextGetData(bc));
    for (size_t i = 0; i < w * h; i++, p += 4) {
      p[0] = static_cast<uint8_t>(p[0] * tr / 255);
      p[1] = static_cast<uint8_t>(p[1] * tg / 255);
      p[2] = static_cast<uint8_t>(p[2] * tb / 255);
      p[3] = static_cast<uint8_t>(p[3] * a / 255);
    }
  } else {
    CGContextSetBlendMode(bc, mode == 2 ? kCGBlendModeSourceAtop : kCGBlendModeSourceIn);
    CGColorRef color = CreateColor(tint);
    CGContextSetFillColorWithColor(bc, color);
    CGContextFillRect(bc, r);
    CGColorRelease(color);
  }
  CGImageRef tinted = CGBitmapContextCreateImage(bc);
  CGContextRelease(bc);
  TintCache()[key] = tinted;
  return tinted;
}

// src in bitmap pixels, dst in canvas pixels; a non-zero tint draws the
// bitmap's tinted copy.
void Canvas_drawBitmap(JNIEnv*, jclass, jlong ctx, jlong image, jint sl, jint st, jint sr, jint sb,
                       jfloat dl, jfloat dt, jfloat dr, jfloat db, jint alpha, jint tint, jint tintMode) {
  CGContextRef c = Ctx(ctx);
  CGImageRef full = tint != 0 ? TintedImage(Img(image), tint, tintMode) : Img(image);
  if (full == nullptr || dr <= dl || db <= dt || sr <= sl || sb <= st) return;
  bool whole = sl == 0 && st == 0 && static_cast<size_t>(sr) == CGImageGetWidth(full) &&
               static_cast<size_t>(sb) == CGImageGetHeight(full);
  CGImageRef part = whole ? CGImageRetain(full)
                          : CGImageCreateWithImageInRect(full, CGRectMake(sl, st, sr - sl, sb - st));
  if (part == nullptr) return;
  CGContextSaveGState(c);
  CGContextSetAlpha(c, alpha / 255.0);
  CGContextSetInterpolationQuality(c, kCGInterpolationHigh);
  // Images draw y-up; flip around the destination rect inside the flipped view.
  CGContextTranslateCTM(c, dl, db);
  CGContextScaleCTM(c, 1, -1);
  CGContextDrawImage(c, CGRectMake(0, 0, dr - dl, db - dt), part);
  CGContextRestoreGState(c);
  CGImageRelease(part);
}

jlong Bitmap_decode(JNIEnv* env, jclass, jbyteArray data, jint offset, jint length, jintArray outSize) {
  jbyte* bytes = env->GetByteArrayElements(data, nullptr);
  CFDataRef cf = CFDataCreate(nullptr, reinterpret_cast<const UInt8*>(bytes + offset), length);
  env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
  CGImageSourceRef src = CGImageSourceCreateWithData(cf, nullptr);
  CFRelease(cf);
  if (src == nullptr) return 0;
  CGImageRef image = CGImageSourceCreateImageAtIndex(src, 0, nullptr);
  CFRelease(src);
  if (image == nullptr) return 0;
  jint size[2] = {static_cast<jint>(CGImageGetWidth(image)), static_cast<jint>(CGImageGetHeight(image))};
  env->SetIntArrayRegion(outSize, 0, 2, size);
  return reinterpret_cast<jlong>(image);
}

void Bitmap_release(JNIEnv*, jclass, jlong image) {
  CGImageRef img = Img(image);
  auto& cache = TintCache();
  for (auto it = cache.lower_bound(std::make_tuple(img, INT_MIN, INT_MIN));
       it != cache.end() && std::get<0>(it->first) == img;) {
    CGImageRelease(it->second);
    it = cache.erase(it);
  }
  CGImageRelease(img);
}

// Mutable bitmaps: an sRGB premultiplied-ARGB context, CTM flipped so Java draws y-down.
jlong Bitmap_createContext(JNIEnv*, jclass, jint w, jint h) {
  CGColorSpaceRef space = CGColorSpaceCreateWithName(kCGColorSpaceSRGB);
  CGContextRef ctx = CGBitmapContextCreate(nullptr, w, h, 8, 0, space,
                                           kCGImageAlphaPremultipliedFirst | kCGBitmapByteOrder32Little);
  CGColorSpaceRelease(space);
  if (ctx == nullptr) return 0;
  CGContextClearRect(ctx, CGRectMake(0, 0, w, h));
  CGContextTranslateCTM(ctx, 0, h);
  CGContextScaleCTM(ctx, 1, -1);
  return reinterpret_cast<jlong>(ctx);
}

void Bitmap_releaseContext(JNIEnv*, jclass, jlong ctx) { CGContextRelease(Ctx(ctx)); }

jlong Bitmap_snapshot(JNIEnv*, jclass, jlong ctx) {
  return reinterpret_cast<jlong>(CGBitmapContextCreateImage(Ctx(ctx)));
}

// Unpremultiplied ARGB of a w x h region at (x, y), top-left origin.
void Bitmap_getPixels(JNIEnv* env, jclass, jlong image, jintArray out, jint x, jint y, jint w, jint h) {
  CGImageRef img = Img(image);
  std::vector<uint32_t> px(static_cast<size_t>(w) * h);
  CGColorSpaceRef space = CGColorSpaceCreateWithName(kCGColorSpaceSRGB);
  CGContextRef c = CGBitmapContextCreate(px.data(), w, h, 8, w * 4, space,
                                         kCGImageAlphaPremultipliedFirst | kCGBitmapByteOrder32Little);
  CGColorSpaceRelease(space);
  if (c == nullptr) return;
  CGFloat iw = CGImageGetWidth(img), ih = CGImageGetHeight(img);
  CGContextDrawImage(c, CGRectMake(-x, -(ih - y - h), iw, ih), img);
  CGContextRelease(c);
  std::vector<jint> argb(px.size());
  for (size_t i = 0; i < px.size(); i++) {
    uint32_t p = px[i];
    uint32_t a = p >> 24;
    uint32_t r = (p >> 16) & 0xff, g = (p >> 8) & 0xff, b = p & 0xff;
    if (a != 0 && a != 255) {
      r = r * 255 / a;
      g = g * 255 / a;
      b = b * 255 / a;
    }
    argb[i] = static_cast<jint>((a << 24) | (r << 16) | (g << 8) | b);
  }
  env->SetIntArrayRegion(out, 0, static_cast<jsize>(argb.size()), argb.data());
}

void Bitmap_setPixels(JNIEnv* env, jclass, jlong ctx, jintArray pixels, jint x, jint y, jint w, jint h,
                      jint height) {
  CGContextRef c = Ctx(ctx);
  uint8_t* base = static_cast<uint8_t*>(CGBitmapContextGetData(c));
  size_t stride = CGBitmapContextGetBytesPerRow(c);
  jint* src = env->GetIntArrayElements(pixels, nullptr);
  for (jint row = 0; row < h; row++) {
    uint32_t* line = reinterpret_cast<uint32_t*>(base + static_cast<size_t>(y + row) * stride) + x;
    for (jint col = 0; col < w; col++) {
      uint32_t p = static_cast<uint32_t>(src[row * w + col]);
      uint32_t a = p >> 24;
      uint32_t r = ((p >> 16) & 0xff) * a / 255, g = ((p >> 8) & 0xff) * a / 255, b = (p & 0xff) * a / 255;
      line[col] = (a << 24) | (r << 16) | (g << 8) | b;
    }
  }
  env->ReleaseIntArrayElements(pixels, src, JNI_ABORT);
}

jbyteArray Bitmap_encode(JNIEnv* env, jclass, jlong image, jint format, jint quality) {
  CFMutableDataRef data = CFDataCreateMutable(nullptr, 0);
  CGImageDestinationRef dest = CGImageDestinationCreateWithData(
      data, format == 1 ? CFSTR("public.jpeg") : CFSTR("public.png"), 1, nullptr);
  if (dest == nullptr) {
    CFRelease(data);
    return nullptr;
  }
  NSDictionary* props = @{(__bridge id)kCGImageDestinationLossyCompressionQuality : @(quality / 100.0)};
  CGImageDestinationAddImage(dest, Img(image), (__bridge CFDictionaryRef)props);
  bool ok = CGImageDestinationFinalize(dest);
  CFRelease(dest);
  jbyteArray out = nullptr;
  if (ok) {
    out = env->NewByteArray(static_cast<jsize>(CFDataGetLength(data)));
    env->SetByteArrayRegion(out, 0, static_cast<jsize>(CFDataGetLength(data)),
                            reinterpret_cast<const jbyte*>(CFDataGetBytePtr(data)));
  }
  CFRelease(data);
  return out;
}

// ------------------------------------------------------------------ android.content.res

AssetManager* Am(jlong p) { return reinterpret_cast<AssetManager*>(p); }
Theme* Th(jlong p) { return reinterpret_cast<Theme*>(p); }
ResXMLParser* Xp(jlong p) { return reinterpret_cast<ResXMLParser*>(p); }

// paths[0] is the framework resources APK (package 0x01), then the app.
jlong AssetManager_create(JNIEnv* env, jclass, jobjectArray paths) {
  jsize n = env->GetArrayLength(paths);
  std::vector<const ApkAssets*> list;
  for (jsize i = 0; i < n; i++) {
    std::string path = ToUtf8(env, static_cast<jstring>(env->GetObjectArrayElement(paths, i)));
    const ApkAssets* assets = ApkAssets_load(path.c_str(), i == 0);
    if (assets == nullptr) {
      fprintf(stderr, "denizen-art: cannot load resources from %s\n", path.c_str());
      return 0;
    }
    list.push_back(assets);
  }
  AssetManager* am = AssetManager_new();
  if (!AssetManager_setApkAssets(am, list.data(), list.size(), true, false)) return 0;
  return reinterpret_cast<jlong>(am);
}

void AssetManager_setConfiguration(JNIEnv*, jclass, jlong ptr, jint densityDpi, jint sdk,
                                   jint widthDp, jint heightDp) {
  ResTable_config config;
  memset(&config, 0, sizeof(config));
  config.size = sizeof(config);
  config.density = static_cast<uint16_t>(densityDpi);
  config.sdkVersion = static_cast<uint16_t>(sdk);
  config.screenWidthDp = static_cast<uint16_t>(widthDp);
  config.screenHeightDp = static_cast<uint16_t>(heightDp);
  config.smallestScreenWidthDp = static_cast<uint16_t>(widthDp < heightDp ? widthDp : heightDp);
  config.orientation = widthDp <= heightDp ? 1 : 2;  // ORIENTATION_PORT / LAND
  config.touchscreen = 3;                              // TOUCHSCREEN_FINGER
  config.keyboard = 2;                                 // KEYBOARD_QWERTY
  config.navigation = 1;                               // NAVIGATION_NONAV
  config.uiMode = 0x01 | 0x10;                         // UI_MODE_TYPE_NORMAL | NIGHT_NO
  NSString* lang = [[NSLocale preferredLanguages] firstObject] ?: @"en";
  if (lang.length >= 2) {
    config.language[0] = static_cast<char>([lang characterAtIndex:0]);
    config.language[1] = static_cast<char>([lang characterAtIndex:1]);
  }
  AssetManager_setConfiguration(Am(ptr), &config);
}

// Java sees Android's Java cookies: the APK index + 1 (framework 1, app 2), and
// -1 for none, as libandroidfw's ApplyStyle writes them.
jint ToJavaCookie(ApkAssetsCookie c) { return c >= 0 ? c + 1 : -1; }
ApkAssetsCookie ToApkCookie(jint c) { return c > 0 ? c - 1 : -1; }

void FillTypedValue(JNIEnv* env, jobject out, const Res_value& value, ApkAssetsCookie cookie,
                    uint32_t resid, const ResTable_config& config) {
  env->SetIntField(out, gTvType, value.dataType);
  env->SetIntField(out, gTvData, static_cast<jint>(value.data));
  env->SetIntField(out, gTvCookie, ToJavaCookie(cookie));
  env->SetIntField(out, gTvResourceId, static_cast<jint>(resid));
  env->SetIntField(out, gTvDensity, config.density);
  env->SetObjectField(out, gTvString, nullptr);  // Java loads strings from the pool by cookie
}

jboolean AssetManager_getResourceValue(JNIEnv* env, jclass, jlong ptr, jint resid, jobject out,
                                       jboolean resolveRefs) {
  AssetManager* am = Am(ptr);
  Res_value value;
  ResTable_config config;
  uint32_t flags = 0;
  ApkAssetsCookie cookie = AssetManager_getResource(am, static_cast<uint32_t>(resid), false, 0,
                                                    &value, &config, &flags);
  if (cookie < 0) return JNI_FALSE;
  uint32_t ref = 0;
  if (resolveRefs) {
    cookie = AssetManager_resolveReference(am, cookie, &value, &config, &flags, &ref);
    if (cookie < 0) return JNI_FALSE;
  }
  FillTypedValue(env, out, value, cookie, ref != 0 ? ref : static_cast<uint32_t>(resid), config);
  return JNI_TRUE;
}

jstring PoolString(JNIEnv* env, const ResStringPool* pool, int32_t idx) {
  if (pool == nullptr || idx < 0) return nullptr;
  size_t len = 0;
  const char16_t* chars = ResStringPool_stringAt(pool, static_cast<size_t>(idx), &len);
  if (chars != nullptr) return FromUtf16(env, chars, len);
  const char* utf8 = ResStringPool_string8At(pool, static_cast<size_t>(idx), &len);
  return utf8 ? env->NewStringUTF(std::string(utf8, len).c_str()) : nullptr;
}

jstring AssetManager_getPooledString(JNIEnv* env, jclass, jlong ptr, jint cookie, jint idx) {
  ApkAssetsCookie c = ToApkCookie(cookie);
  return c < 0 ? nullptr : PoolString(env, AssetManager_getStringPoolForCookie(Am(ptr), c), idx);
}

jint AssetManager_getResourceIdentifier(JNIEnv* env, jclass, jlong ptr, jstring name,
                                        jstring type, jstring pkg) {
  std::string n = ToUtf8(env, name), t = ToUtf8(env, type), p = ToUtf8(env, pkg);
  return static_cast<jint>(AssetManager_getResourceId(Am(ptr), n.c_str(),
                                                      type ? t.c_str() : nullptr,
                                                      pkg ? p.c_str() : nullptr));
}

std::string Utf16ToUtf8(const char16_t* s, size_t len) {
  NSString* str = [NSString stringWithCharacters:reinterpret_cast<const unichar*>(s) length:len];
  return std::string(str.UTF8String);
}

// "package:type/entry", as Resources.getResourceName.
jstring AssetManager_getResourceName(JNIEnv* env, jclass, jlong ptr, jint resid) {
  struct resource_name name;
  memset(&name, 0, sizeof(name));
  if (!AssetManager_getResourceName(Am(ptr), static_cast<uint32_t>(resid), &name)) return nullptr;
  std::string out;
  if (name.package) out.append(name.package, name.package_len).append(":");
  if (name.type) out.append(name.type, name.type_len);
  else if (name.type16) out.append(Utf16ToUtf8(name.type16, name.type_len));
  out.append("/");
  if (name.entry) out.append(name.entry, name.entry_len);
  else if (name.entry16) out.append(Utf16ToUtf8(name.entry16, name.entry_len));
  return env->NewStringUTF(out.c_str());
}

// An array resource's items, each resolved: 4 ints per item (type, data, cookie, resource ID).
jintArray AssetManager_getArray(JNIEnv* env, jclass, jlong ptr, jint resid) {
  AssetManager* am = Am(ptr);
  const ResolvedBag* bag = AssetManager_getBag(am, static_cast<uint32_t>(resid));
  if (bag == nullptr) return nullptr;
  std::vector<jint> out;
  out.reserve(bag->entry_count * 4);
  for (uint32_t i = 0; i < bag->entry_count; i++) {
    Res_value value = bag->entries[i].value;
    ApkAssetsCookie cookie = bag->entries[i].cookie;
    ResTable_config config;
    memset(&config, 0, sizeof(config));
    uint32_t flags = 0;
    uint32_t ref = 0;
    ApkAssetsCookie resolved = AssetManager_resolveReference(am, cookie, &value, &config, &flags, &ref);
    if (resolved >= 0) cookie = resolved;
    out.push_back(value.dataType);
    out.push_back(static_cast<jint>(value.data));
    out.push_back(ToJavaCookie(cookie));
    out.push_back(static_cast<jint>(ref));
  }
  jintArray arr = env->NewIntArray(static_cast<jsize>(out.size()));
  env->SetIntArrayRegion(arr, 0, static_cast<jsize>(out.size()), out.data());
  return arr;
}

// The keys of a bag (e.g. plurals: ^attr-private/quantity ids), in getArray's order.
jintArray AssetManager_getBagKeys(JNIEnv* env, jclass, jlong ptr, jint resid) {
  const ResolvedBag* bag = AssetManager_getBag(Am(ptr), static_cast<uint32_t>(resid));
  if (bag == nullptr) return nullptr;
  std::vector<jint> keys;
  for (uint32_t i = 0; i < bag->entry_count; i++) keys.push_back(static_cast<jint>(bag->entries[i].key));
  jintArray arr = env->NewIntArray(static_cast<jsize>(keys.size()));
  if (!keys.empty()) env->SetIntArrayRegion(arr, 0, static_cast<jsize>(keys.size()), keys.data());
  return arr;
}

Asset* OpenFile(AssetManager* am, jint cookie, const std::string& file) {
  ApkAssetsCookie c = ToApkCookie(cookie);
  return c < 0 ? AssetManager_openNonAsset(am, file.c_str(), ACCESS_BUFFER)
               : AssetManager_openNonAssetCookie(am, c, file.c_str(), ACCESS_BUFFER);
}

jbyteArray AssetManager_readFile(JNIEnv* env, jclass, jlong ptr, jint cookie, jstring path) {
  Asset* asset = OpenFile(Am(ptr), cookie, ToUtf8(env, path));
  if (asset == nullptr) return nullptr;
  const void* data = Asset_getBuffer(asset, false);
  size_t len = Asset_getLength(asset);
  jbyteArray out = env->NewByteArray(static_cast<jsize>(len));
  env->SetByteArrayRegion(out, 0, static_cast<jsize>(len), static_cast<const jbyte*>(data));
  Asset_delete(asset);
  return out;
}

jlong AssetManager_themeCreate(JNIEnv*, jclass, jlong ptr) {
  return reinterpret_cast<jlong>(AssetManager_newTheme(Am(ptr)));
}

void AssetManager_themeApplyStyle(JNIEnv*, jclass, jlong theme, jint resid, jboolean force) {
  Theme_applyStyle(Th(theme), static_cast<uint32_t>(resid), force);
}

void AssetManager_themeCopy(JNIEnv*, jclass, jlong dst, jlong src) {
  Theme_setTo(Th(dst), Th(src));
}

// Theme.resolveAttribute: the theme's value for attr, references followed when resolve is set.
jboolean AssetManager_themeGetAttribute(JNIEnv* env, jclass, jlong ptr, jlong theme, jint attr,
                                        jobject out, jboolean resolve) {
  Res_value value;
  uint32_t flags = 0;
  ApkAssetsCookie cookie = Theme_getAttribute(Th(theme), static_cast<uint32_t>(attr), &value, &flags);
  if (cookie < 0) return JNI_FALSE;
  ResTable_config config;
  memset(&config, 0, sizeof(config));
  uint32_t ref = 0;
  if (resolve) {
    ApkAssetsCookie resolved = AssetManager_resolveReference(Am(ptr), cookie, &value, &config, &flags, &ref);
    if (resolved < 0) return JNI_FALSE;
    cookie = resolved;
  }
  FillTypedValue(env, out, value, cookie, ref, config);
  return JNI_TRUE;
}

void AssetManager_applyStyle(JNIEnv* env, jclass, jlong theme, jlong parser, jint defStyleAttr,
                             jint defStyleRes, jintArray attrs, jintArray outValues,
                             jintArray outIndices) {
  jsize n = env->GetArrayLength(attrs);
  jint* a = env->GetIntArrayElements(attrs, nullptr);
  jint* v = env->GetIntArrayElements(outValues, nullptr);
  jint* idx = env->GetIntArrayElements(outIndices, nullptr);
  ApplyStyle(Th(theme), parser ? Xp(parser) : nullptr, static_cast<uint32_t>(defStyleAttr),
             static_cast<uint32_t>(defStyleRes), reinterpret_cast<const uint32_t*>(a),
             static_cast<size_t>(n), reinterpret_cast<uint32_t*>(v), reinterpret_cast<uint32_t*>(idx));
  env->ReleaseIntArrayElements(attrs, a, JNI_ABORT);
  env->ReleaseIntArrayElements(outValues, v, 0);
  env->ReleaseIntArrayElements(outIndices, idx, 0);
}

jboolean AssetManager_retrieveAttributes(JNIEnv* env, jclass, jlong ptr, jlong parser,
                                         jintArray attrs, jintArray outValues, jintArray outIndices) {
  jsize n = env->GetArrayLength(attrs);
  jint* a = env->GetIntArrayElements(attrs, nullptr);
  jint* v = env->GetIntArrayElements(outValues, nullptr);
  jint* idx = env->GetIntArrayElements(outIndices, nullptr);
  bool ok = RetrieveAttributes(Am(ptr), Xp(parser), reinterpret_cast<uint32_t*>(a),
                               static_cast<size_t>(n), reinterpret_cast<uint32_t*>(v),
                               reinterpret_cast<uint32_t*>(idx));
  env->ReleaseIntArrayElements(attrs, a, JNI_ABORT);
  env->ReleaseIntArrayElements(outValues, v, 0);
  env->ReleaseIntArrayElements(outIndices, idx, 0);
  return ok ? JNI_TRUE : JNI_FALSE;
}

// ------------------------------------------------------------------ binary XML

jlong Xml_openTree(JNIEnv* env, jclass, jlong am, jint cookie, jstring path) {
  Asset* asset = OpenFile(Am(am), cookie, ToUtf8(env, path));
  if (asset == nullptr) return 0;
  const void* data = Asset_getBuffer(asset, true);
  size_t len = Asset_getLength(asset);
  ResXMLTree* tree = ResXMLTree_new();
  ResXMLTree_setTo(tree, data, len, true);
  Asset_delete(asset);
  return reinterpret_cast<jlong>(tree);
}

void Xml_destroyTree(JNIEnv*, jclass, jlong tree) {
  ResXMLTree_delete(reinterpret_cast<ResXMLTree*>(tree));
}

jlong Xml_createParser(JNIEnv*, jclass, jlong tree) {
  ResXMLParser* p = ResXMLParser_new(reinterpret_cast<ResXMLTree*>(tree));
  ResXMLParser_restart(p);
  return reinterpret_cast<jlong>(p);
}

void Xml_destroyParser(JNIEnv*, jclass, jlong p) { ResXMLParser_delete(Xp(p)); }
jint Xml_next(JNIEnv*, jclass, jlong p) { return ResXMLParser_next(Xp(p)); }

jstring Xml_getName(JNIEnv* env, jclass, jlong p) {
  return PoolString(env, ResXMLParser_getStrings(Xp(p)), ResXMLParser_getElementNameID(Xp(p)));
}

jstring Xml_getText(JNIEnv* env, jclass, jlong p) {
  size_t len = 0;
  const char16_t* chars = ResXMLParser_getText(Xp(p), &len);
  return FromUtf16(env, chars, len);
}

jint Xml_getLineNumber(JNIEnv*, jclass, jlong p) {
  return static_cast<jint>(ResXMLParser_getLineNumber(Xp(p)));
}

jint Xml_getAttributeCount(JNIEnv*, jclass, jlong p) {
  return static_cast<jint>(ResXMLParser_getAttributeCount(Xp(p)));
}

jstring Xml_getAttributeName(JNIEnv* env, jclass, jlong p, jint i) {
  return PoolString(env, ResXMLParser_getStrings(Xp(p)),
                    static_cast<int32_t>(ResXMLParser_getAttributeNameID(Xp(p), i)));
}

jint Xml_getAttributeNameResource(JNIEnv*, jclass, jlong p, jint i) {
  return static_cast<jint>(ResXMLParser_getAttributeNameResID(Xp(p), i));
}

jint Xml_getAttributeDataType(JNIEnv*, jclass, jlong p, jint i) {
  return ResXMLParser_getAttributeDataType(Xp(p), i);
}

jint Xml_getAttributeData(JNIEnv*, jclass, jlong p, jint i) {
  return ResXMLParser_getAttributeData(Xp(p), i);
}

jstring Xml_getAttributeString(JNIEnv* env, jclass, jlong p, jint i) {
  return PoolString(env, ResXMLParser_getStrings(Xp(p)),
                    ResXMLParser_getAttributeValueStringID(Xp(p), i));
}

jstring Xml_getPooledString(JNIEnv* env, jclass, jlong p, jint idx) {
  return PoolString(env, ResXMLParser_getStrings(Xp(p)), idx);
}

// ------------------------------------------------------------------ system services

// The general pasteboard, or with DENIZEN_TEST_PASTEBOARD set a private one, so
// automated runs never overwrite what the user copied.
NSPasteboard* Pasteboard() {
  static NSPasteboard* pb = getenv("DENIZEN_TEST_PASTEBOARD") != nullptr
                                ? [NSPasteboard pasteboardWithName:@"work.denizen.test"]
                                : [NSPasteboard generalPasteboard];
  return pb;
}

jstring Clipboard_getText(JNIEnv* env, jclass) {
  return FromNSString(env, [Pasteboard() stringForType:NSPasteboardTypeString]);
}

void Clipboard_setText(JNIEnv* env, jclass, jstring text) {
  NSPasteboard* pb = Pasteboard();
  [pb clearContents];
  [pb setString:ToNSString(env, text) forType:NSPasteboardTypeString];
}

// android.text.format.DateFormat (and Settings.System.TIME_12_24): whether the Mac shows a
// 24-hour clock. The "j" skeleton is the locale's preferred hour; NSLocale's current locale
// carries System Settings' "24-hour time" override, so the pattern says H/k (24) or h/K (12).
jboolean DateFormat_macUses24HourClock(JNIEnv*, jclass) {
  NSString* pattern = [NSDateFormatter dateFormatFromTemplate:@"j" options:0 locale:[NSLocale currentLocale]];
  if (pattern == nil) return JNI_FALSE;
  return [pattern rangeOfCharacterFromSet:[NSCharacterSet characterSetWithCharactersInString:@"Hk"]].location != NSNotFound
             ? JNI_TRUE
             : JNI_FALSE;
}

// android.os.Debug: this process's memory from task_info, in kB: {footprint (what Activity
// Monitor shows), resident, malloc heap in use}. Left unchanged when task_info fails.
void Debug_getTaskMemory(JNIEnv* env, jclass, jlongArray out) {
  task_vm_info_data_t info;
  mach_msg_type_number_t count = TASK_VM_INFO_COUNT;
  if (task_info(mach_task_self(), TASK_VM_INFO, reinterpret_cast<task_info_t>(&info), &count) != KERN_SUCCESS) {
    return;
  }
  malloc_statistics_t stats;
  malloc_zone_statistics(nullptr, &stats);
  jlong kb[3] = {static_cast<jlong>(info.phys_footprint / 1024), static_cast<jlong>(info.resident_size / 1024),
                 static_cast<jlong>(stats.size_in_use / 1024)};
  env->SetLongArrayRegion(out, 0, 3, kb);
}

void Thread_setAppName(JNIEnv* env, jclass, jstring name) {
  const char* chars = env->GetStringUTFChars(name, nullptr);
  gAppName = chars;
  env->ReleaseStringUTFChars(name, chars);
}

// An uncaught exception on any thread (ActivityThread's default handler, which has printed the
// trace): stop the app on the main thread, with the alert.
void Thread_stopApp(JNIEnv* env, jclass, jstring reason) {
  const char* chars = env->GetStringUTFChars(reason, nullptr);
  std::string text = chars;
  env->ReleaseStringUTFChars(reason, chars);
  if ([NSThread isMainThread]) StopApp(text);
  dispatch_async(dispatch_get_main_queue(), ^{
    StopApp(text);
  });
}

void Thread_openUrl(JNIEnv* env, jclass, jstring url) {
  NSURL* u = [NSURL URLWithString:ToNSString(env, url)];
  if (u == nil) return;
  if (getenv("DENIZEN_TEST_NO_OPEN_URL") != nullptr) {
    fprintf(stderr, "denizen-art: open-url %s\n", u.absoluteString.UTF8String);
    return;
  }
  [[NSWorkspace sharedWorkspace] openURL:u];
}

// ------------------------------------------------------------------ android.os.Looper

// One run loop timer runs the Looper; scheduling a wake moves its fire date. A timer fires at
// most once per run loop pass, so a runnable that reposts itself with no delay still lets
// input, dispatch blocks and display run in between, as Android's queue does.
CFRunLoopTimerRef LooperTimer() {
  static CFRunLoopTimerRef timer = [] {
    CFRunLoopTimerRef t = CFRunLoopTimerCreateWithHandler(
        kCFAllocatorDefault, DBL_MAX, 1e9, 0, 0, ^(CFRunLoopTimerRef) {
          gEnv->CallStaticVoidMethod(gLooperClass, gLooperDispatch);
          CheckJava(gEnv, "Looper.dispatch");
        });
    CFRunLoopAddTimer(CFRunLoopGetMain(), t, kCFRunLoopCommonModes);
    return t;
  }();
  return timer;
}

// Called from any thread (a background thread posting to the main looper); the Java side
// calls it only when the new wake is earlier than the one already set.
void Looper_scheduleWake(JNIEnv*, jclass, jlong delayMillis) {
  CFAbsoluteTime when = CFAbsoluteTimeGetCurrent() + static_cast<double>(delayMillis) / 1000.0;
  if ([NSThread isMainThread]) {
    CFRunLoopTimerSetNextFireDate(LooperTimer(), when);
  } else {
    dispatch_async(dispatch_get_main_queue(), ^{
      // Only ever earlier: a main-thread call made meanwhile may already have set a sooner wake.
      if (when < CFRunLoopTimerGetNextFireDate(LooperTimer())) CFRunLoopTimerSetNextFireDate(LooperTimer(), when);
    });
  }
}

// ------------------------------------------------------------------ keys

// macOS virtual key codes -> Android KEYCODE_*.
int AndroidKeyCode(unsigned short mac) {
  static const std::map<unsigned short, int> kMap = {
      {0x00, 29}, {0x0B, 30}, {0x08, 31}, {0x02, 32}, {0x0E, 33}, {0x03, 34}, {0x05, 35},
      {0x04, 36}, {0x22, 37}, {0x26, 38}, {0x28, 39}, {0x25, 40}, {0x2E, 41}, {0x2D, 42},
      {0x1F, 43}, {0x23, 44}, {0x0C, 45}, {0x0F, 46}, {0x01, 47}, {0x11, 48}, {0x20, 49},
      {0x09, 50}, {0x0D, 51}, {0x07, 52}, {0x10, 53}, {0x06, 54},              // A-Z
      {0x1D, 7}, {0x12, 8}, {0x13, 9}, {0x14, 10}, {0x15, 11}, {0x17, 12}, {0x16, 13},
      {0x1A, 14}, {0x1C, 15}, {0x19, 16},                                      // 0-9
      {0x24, 66}, {0x4C, 160}, {0x33, 67}, {0x75, 112}, {0x30, 61}, {0x31, 62},
      {0x35, 111}, {0x7B, 21}, {0x7C, 22}, {0x7D, 20}, {0x7E, 19}, {0x73, 122},
      {0x77, 123}, {0x74, 92}, {0x79, 93},                                     // controls
      {0x78, 82}, {0x6E, 82},  // F2 and the PC context-menu key: KEYCODE_MENU, as on Android's emulator
      {0x2B, 55}, {0x2F, 56}, {0x1B, 69}, {0x18, 70}, {0x21, 71}, {0x1E, 72},
      {0x29, 74}, {0x27, 75}, {0x2C, 76}, {0x2A, 73}, {0x32, 68},              // punctuation
  };
  auto it = kMap.find(mac);
  return it == kMap.end() ? 0 : it->second;
}

int AndroidMeta(NSEventModifierFlags f) {
  int meta = 0;
  if (f & NSEventModifierFlagShift) meta |= 0x1;     // META_SHIFT_ON
  if (f & NSEventModifierFlagOption) meta |= 0x2;    // META_ALT_ON
  if (f & NSEventModifierFlagControl) meta |= 0x1000;  // META_CTRL_ON
  if (f & NSEventModifierFlagCommand) meta |= 0x10000;  // META_META_ON
  return meta;
}

}  // namespace

// ------------------------------------------------------------------ the window

// The content is a grid of tile layers, each showing an IOSurface drawn on the CPU. A frame
// redraws and swaps only the tiles the damage touches, so the window server composites only
// those (a running timer swaps one or two 256 px tiles, not the window).
constexpr int kTile = 512;        // tile edge, pixels
// Per tile: the one shown and one to draw. When the window server still holds the other (it
// lets go a frame late), that one is replaced, not kept: a third buffer per tile would hold
// three windows of pixels during full-window changes.
constexpr int kTileBuffers = 2;

struct Tile {
  CALayer* layer;
  CGRect rect;                         // window pixels, origin top-left
  IOSurfaceRef buffers[kTileBuffers];
  uint64_t presented[kTileBuffers];    // per buffer: the frame it last showed
  CGRect missed[kTileBuffers];         // per buffer: window pixels changed since it was drawn
  IOSurfaceRef shown;
  double changedAt;                    // when the tile last changed (spare buffers go after a pause)
};

bool gControlClick = false;  // a Control-click is in progress (it is a right-click)

@interface DZView : NSView
@property(nonatomic) jobject root;  // global ref to the ViewRootImpl
@property(nonatomic) BOOL drewFirstFrame;
@end

@implementation DZView {
  std::vector<Tile> _tiles;
  size_t _tilesWidth, _tilesHeight;  // window pixels the grid covers
  uint64_t _frames;
  BOOL _trimScheduled;
}
- (BOOL)isFlipped {
  return YES;  // Android coordinates: origin top-left, y down
}
- (BOOL)isOpaque {
  return YES;
}
- (BOOL)acceptsFirstResponder {
  return YES;
}
- (BOOL)acceptsFirstMouse:(NSEvent*)event {
  return YES;
}
// Native overlays (a WKWebView) are subviews behind the tiles. A point over one goes to it only
// where the tiles are transparent, the hole its owner punched; where a drawn view covers it
// (a button over a web page), the drawn view gets the event, as on Android.
- (NSView*)hitTest:(NSPoint)point {
  NSView* hit = [super hitTest:point];
  if (hit == nil || hit == self) return hit;
  NSPoint local = [self convertPoint:point fromView:self.superview];
  return [self tileAlphaAt:local] == 0 ? hit : self;
}
// The alpha of the shown frame at a point (view coordinates); 255 where nothing is shown yet.
- (uint8_t)tileAlphaAt:(NSPoint)p {
  CGFloat x = floor(p.x * gScale);
  CGFloat y = floor(p.y * gScale);
  for (const Tile& t : _tiles) {
    if (!CGRectContainsPoint(t.rect, CGPointMake(x, y))) continue;
    if (t.shown == nullptr) return 255;
    IOSurfaceLock(t.shown, kIOSurfaceLockReadOnly, nullptr);
    const uint8_t* base = static_cast<const uint8_t*>(IOSurfaceGetBaseAddress(t.shown));
    size_t row = static_cast<size_t>(y - t.rect.origin.y);
    size_t col = static_cast<size_t>(x - t.rect.origin.x);
    uint8_t alpha = base[row * IOSurfaceGetBytesPerRow(t.shown) + col * 4 + 3];  // BGRA in memory
    IOSurfaceUnlock(t.shown, kIOSurfaceLockReadOnly, nullptr);
    return alpha;
  }
  return 255;
}
// Frames are drawn on the CPU into IOSurfaces that become layer contents. AppKit's drawRect:
// path, after a view's third redraw, switches the layer to GPU-accelerated drawing and charges
// the process about 120 MB of "graphics" footprint (a plain AppKit view measures the same); a
// CPU-drawn surface set as layer.contents never does, and an IOSurface is shared with the
// window server instead of copied.
- (BOOL)wantsUpdateLayer {
  return YES;
}
IOSurfaceRef NewFrameSurface(size_t w, size_t h) {
  NSDictionary* props = @{
    (id)kIOSurfaceWidth : @(w),
    (id)kIOSurfaceHeight : @(h),
    (id)kIOSurfaceBytesPerElement : @4,
    (id)kIOSurfacePixelFormat : @(static_cast<unsigned>('BGRA')),
  };
  IOSurfaceRef s = IOSurfaceCreate((__bridge CFDictionaryRef)props);
  if (s == nullptr) Die("cannot allocate a frame surface");
  CGColorSpaceRef space = CGColorSpaceCreateWithName(kCGColorSpaceSRGB);
  CFPropertyListRef plist = CGColorSpaceCopyPropertyList(space);
  IOSurfaceSetValue(s, kIOSurfaceColorSpace, plist);
  CFRelease(plist);
  CGColorSpaceRelease(space);
  return s;
}
// A bitmap context drawing into a locked surface (CG's coordinates; callers flip to Android's).
CGContextRef SurfaceContext(IOSurfaceRef s) {
  CGColorSpaceRef space = CGColorSpaceCreateWithName(kCGColorSpaceSRGB);
  CGContextRef ctx = CGBitmapContextCreate(IOSurfaceGetBaseAddress(s), IOSurfaceGetWidth(s),
                                           IOSurfaceGetHeight(s), 8, IOSurfaceGetBytesPerRow(s), space,
                                           kCGImageAlphaPremultipliedFirst | kCGBitmapByteOrder32Little);
  CGColorSpaceRelease(space);
  return ctx;
}
- (void)releaseTiles {
  for (Tile& t : _tiles) {
    [t.layer removeFromSuperlayer];
    for (IOSurfaceRef b : t.buffers) {
      if (b != nullptr) CFRelease(b);
    }
  }
  _tiles.clear();
}
// (Re)builds the grid for a window of w x h pixels.
- (void)layoutTilesWidth:(size_t)w height:(size_t)h {
  if (w == _tilesWidth && h == _tilesHeight && !_tiles.empty()) return;
  [self releaseTiles];
  _tilesWidth = w;
  _tilesHeight = h;
  self.layer.geometryFlipped = YES;  // sublayer frames from the top-left, like the tiles
  for (size_t y = 0; y < h; y += kTile) {
    for (size_t x = 0; x < w; x += kTile) {
      Tile t = {};
      t.rect = CGRectMake(x, y, std::min<size_t>(kTile, w - x), std::min<size_t>(kTile, h - y));
      t.layer = [CALayer layer];
      t.layer.actions = @{@"contents" : [NSNull null], @"bounds" : [NSNull null], @"position" : [NSNull null]};
      t.layer.contentsScale = gScale;
      t.layer.frame = CGRectMake(t.rect.origin.x / gScale, t.rect.origin.y / gScale,
                                 t.rect.size.width / gScale, t.rect.size.height / gScale);
      [self.layer addSublayer:t.layer];
      _tiles.push_back(t);
    }
  }
}
// The buffer of tile t to draw into: one the window server is not holding, else a new one.
- (int)bufferForTile:(Tile&)t {
  int best = -1;
  for (int i = 0; i < kTileBuffers; i++) {
    IOSurfaceRef b = t.buffers[i];
    if (b == nullptr || b == t.shown || IOSurfaceIsInUse(b)) continue;
    if (best < 0 || t.presented[i] > t.presented[best]) best = i;
  }
  if (best >= 0) return best;
  int slot = -1;  // an empty slot, else the buffer shown longest ago
  for (int i = 0; i < kTileBuffers; i++) {
    if (t.buffers[i] == nullptr) { slot = i; break; }
    if (t.buffers[i] != t.shown && (slot < 0 || t.presented[i] < t.presented[slot])) slot = i;
  }
  if (t.buffers[slot] != nullptr) CFRelease(t.buffers[slot]);
  t.buffers[slot] = NewFrameSurface(static_cast<size_t>(t.rect.size.width), static_cast<size_t>(t.rect.size.height));
  t.missed[slot] = t.rect;  // a new buffer holds nothing yet
  return slot;
}
// Draws `clip` (window pixels) of the frame into ctx, whose pixels start at window `origin`:
// white, then the tree (ViewRootImpl.onDraw), in Android coordinates.
- (void)drawFrameInto:(CGContextRef)ctx height:(size_t)h origin:(CGPoint)origin clip:(CGRect)clip {
  CGContextTranslateCTM(ctx, 0, h);  // origin top-left, y down
  CGContextScaleCTM(ctx, 1, -1);
  CGContextTranslateCTM(ctx, -origin.x, -origin.y);
  CGContextClipToRect(ctx, clip);
  CGContextSetRGBFillColor(ctx, 1, 1, 1, 1);
  CGContextFillRect(ctx, clip);
  gEnv->CallVoidMethod(self.root, gOnDraw, reinterpret_cast<jlong>(ctx), static_cast<jint>(_tilesWidth),
                       static_cast<jint>(_tilesHeight));
}
// A frame redraws only what changed. ViewRootImpl.beginFrame reports the window rect its views
// invalidated. Each tile that rect touches takes a free buffer, redraws what that buffer has
// missed since it was last drawn (the buffer-age scheme: the tree, clipped to it), and shows it; the
// other tiles, unchanged, are left alone.
- (void)updateLayer {
  NSSize size = self.bounds.size;
  size_t w = static_cast<size_t>(lround(size.width * gScale));
  size_t h = static_cast<size_t>(lround(size.height * gScale));
  if (w == 0 || h == 0 || gStopping) return;
  double start = CFAbsoluteTimeGetCurrent();
  gInFrame = true;
  struct FrameScope {
    ~FrameScope() { gInFrame = false; }
  } frameScope;
  jintArray dirty = static_cast<jintArray>(gEnv->CallObjectMethod(
      self.root, gBeginFrame, static_cast<jint>(w), static_cast<jint>(h)));
  CheckJava(gEnv, "ViewRootImpl.beginFrame");
  CGRect damage = CGRectNull;
  if (dirty != nullptr) {
    jint d[4];
    gEnv->GetIntArrayRegion(dirty, 0, 4, d);
    gEnv->DeleteLocalRef(dirty);
    damage = CGRectMake(d[0], d[1], d[2] - d[0], d[3] - d[1]);
  }
  if (w != _tilesWidth || h != _tilesHeight || _tiles.empty()) {
    [self layoutTilesWidth:w height:h];
    damage = CGRectMake(0, 0, w, h);  // new tiles show nothing yet
  }
  damage = CGRectIntersection(damage, CGRectMake(0, 0, w, h));
  if (CGRectIsEmpty(damage)) return;  // nothing changed
  _frames++;
  int tilesDrawn = 0;
  for (Tile& t : _tiles) {
    CGRect part = CGRectIntersection(damage, t.rect);
    for (int i = 0; i < kTileBuffers; i++) {
      if (t.buffers[i] != nullptr) t.missed[i] = CGRectUnion(t.missed[i], part);
    }
    if (CGRectIsEmpty(part)) continue;  // unchanged
    int slot = [self bufferForTile:t];
    IOSurfaceRef buffer = t.buffers[slot];
    // Only what this buffer missed since it was last drawn (this frame's change and the ones
    // shown in the other buffer meanwhile); the rest of its pixels are still current.
    CGRect clip = CGRectIntersection(t.missed[slot], t.rect);
    IOSurfaceLock(buffer, 0, nullptr);
    CGContextRef ctx = SurfaceContext(buffer);
    if (ctx == nullptr) Die("cannot draw into a frame surface");
    [self drawFrameInto:ctx height:static_cast<size_t>(t.rect.size.height) origin:t.rect.origin clip:clip];
    CGContextRelease(ctx);
    IOSurfaceUnlock(buffer, 0, nullptr);
    CheckJava(gEnv, "ViewRootImpl.onDraw");
    t.missed[slot] = CGRectNull;
    t.presented[slot] = _frames;
    t.layer.contents = (__bridge id)buffer;
    t.shown = buffer;
    t.changedAt = start;
    tilesDrawn++;
  }
  [self scheduleTrim];
  if (getenv("DENIZEN_FRAME_LOG") != nullptr) {
    fprintf(stderr, "denizen-art: frame %.0fx%.0f px at %.0f,%.0f redrawn, %d of %zu tiles, %.2f ms\n",
            damage.size.width, damage.size.height, damage.origin.x, damage.origin.y, tilesDrawn, _tiles.size(),
            (CFAbsoluteTimeGetCurrent() - start) * 1000);
  }
  if (getenv("DENIZEN_MEM_LOG") != nullptr) LogMemory("frame");
  if (!self.drewFirstFrame) {
    self.drewFirstFrame = YES;
    [self afterFirstFrame];
  }
}
// Once a tile stops changing it keeps only the buffer it shows (one window of pixels at rest);
// spare buffers stay only where something is still animating.
- (void)scheduleTrim {
  if (_trimScheduled) return;
  _trimScheduled = YES;
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 1000 * NSEC_PER_MSEC), dispatch_get_main_queue(), ^{
    self->_trimScheduled = NO;
    double now = CFAbsoluteTimeGetCurrent();
    BOOL animating = NO;
    for (Tile& t : self->_tiles) {
      if (now - t.changedAt < 0.5) {
        animating = YES;
        continue;
      }
      for (IOSurfaceRef& b : t.buffers) {
        if (b == nullptr || b == t.shown) continue;
        CFRelease(b);
        b = nullptr;
      }
    }
    if (animating) [self scheduleTrim];
  });
}
// The frame as shown: every tile's current buffer, in one bitmap (for snapshots and checks).
- (CGContextRef)newShownFrame CF_RETURNS_RETAINED {
  if (_tiles.empty()) return nullptr;
  CGColorSpaceRef space = CGColorSpaceCreateWithName(kCGColorSpaceSRGB);
  CGContextRef frame = CGBitmapContextCreate(nullptr, _tilesWidth, _tilesHeight, 8, _tilesWidth * 4, space,
                                             kCGImageAlphaPremultipliedFirst | kCGBitmapByteOrder32Little);
  CGColorSpaceRelease(space);
  if (frame == nullptr) Die("cannot allocate a frame bitmap");
  uint8_t* dst = static_cast<uint8_t*>(CGBitmapContextGetData(frame));
  for (const Tile& t : _tiles) {
    if (t.shown == nullptr) continue;
    IOSurfaceLock(t.shown, kIOSurfaceLockReadOnly, nullptr);
    const uint8_t* src = static_cast<const uint8_t*>(IOSurfaceGetBaseAddress(t.shown));
    size_t stride = IOSurfaceGetBytesPerRow(t.shown);
    size_t x = static_cast<size_t>(t.rect.origin.x), y = static_cast<size_t>(t.rect.origin.y);
    size_t tw = static_cast<size_t>(t.rect.size.width), th = static_cast<size_t>(t.rect.size.height);
    for (size_t row = 0; row < th; row++) {
      memcpy(dst + (y + row) * _tilesWidth * 4 + x * 4, src + row * stride, tw * 4);
    }
    IOSurfaceUnlock(t.shown, kIOSurfaceLockReadOnly, nullptr);
  }
  return frame;
}

// ---- input

- (void)sendMouse:(int)action event:(NSEvent*)event {
  NSPoint p = [self convertPoint:event.locationInWindow fromView:nil];
  gEnv->CallVoidMethod(self.root, gOnMouse, action, static_cast<jfloat>(p.x * gScale),
                       static_cast<jfloat>(p.y * gScale));
  CheckJava(gEnv, "ViewRootImpl.onMouse");
}
- (void)mouseDown:(NSEvent*)event {
  if (event.modifierFlags & NSEventModifierFlagControl) {
    gControlClick = true;  // its drags and release belong to the right-click
    [self rightMouseDown:event];
    return;
  }
  [self sendMouse:0 event:event];  // ACTION_DOWN
}
- (void)mouseDragged:(NSEvent*)event {
  if (gControlClick) return;
  [self sendMouse:2 event:event];  // ACTION_MOVE
}
- (void)mouseUp:(NSEvent*)event {
  if (gControlClick) {
    gControlClick = false;
    return;
  }
  [self sendMouse:1 event:event];  // ACTION_UP
}
// A right-click (or Control-click) is Android's long press: it opens context menus and item
// actions. The press and release happen at once, on the button going down.
- (void)rightMouseDown:(NSEvent*)event {
  [self sendMouse:100 event:event];  // ViewRootImpl.ACTION_SECONDARY_CLICK
}
- (void)rightMouseUp:(NSEvent*)event {}
- (void)otherMouseUp:(NSEvent*)event {
  if (event.buttonNumber == 3) [self sendBackKey];  // the mouse's back button
}
- (void)scrollWheel:(NSEvent*)event {
  NSPoint p = [self convertPoint:event.locationInWindow fromView:nil];
  CGFloat lines = event.hasPreciseScrollingDeltas ? 1 : 16;  // points per wheel line
  gEnv->CallVoidMethod(self.root, gOnScroll, static_cast<jfloat>(p.x * gScale),
                       static_cast<jfloat>(p.y * gScale),
                       static_cast<jfloat>(event.scrollingDeltaX * lines * gScale),
                       static_cast<jfloat>(event.scrollingDeltaY * lines * gScale));
  CheckJava(gEnv, "ViewRootImpl.onScroll");
}
- (void)sendKey:(int)action code:(int)code unicode:(int)unicode meta:(int)meta {
  gEnv->CallVoidMethod(self.root, gOnKey, action, code, unicode, meta);
  CheckJava(gEnv, "ViewRootImpl.onKey");
}
- (void)sendBackKey {
  [self sendKey:0 code:4 unicode:0 meta:0];  // KEYCODE_BACK
  [self sendKey:1 code:4 unicode:0 meta:0];
}
- (void)sendKeyEvent:(NSEvent*)event action:(int)action {
  int meta = AndroidMeta(event.modifierFlags);
  if ((meta & 0x10000) && [event.charactersIgnoringModifiers isEqualToString:@"["]) {
    if (action == 0) [self sendBackKey];  // Cmd-[ is Back, as in a browser
    return;
  }
  int unicode = 0;
  NSString* chars = event.characters;
  if (chars.length > 0 && !(meta & 0x11000)) {
    unichar c = [chars characterAtIndex:0];
    bool privateUse = c >= 0xF700 && c <= 0xF8FF;  // AppKit's function-key characters
    if (!privateUse && c >= 0x20 && c != 0x7f) {
      unicode = CFStringIsSurrogateHighCharacter(c) && chars.length > 1
                    ? CFStringGetLongCharacterForSurrogatePair(c, [chars characterAtIndex:1])
                    : c;
    }
  }
  [self sendKey:action code:AndroidKeyCode(event.keyCode) unicode:unicode meta:meta];
}
// A scripted run (DENIZEN_SCRIPT) takes only the keys its script posts: its window is frontmost, and
// keys typed meanwhile by someone at the Mac would otherwise land in the app under test.
bool gPostingScriptKey = false;
bool IgnoresRealKeys() {
  static const bool scripted = getenv("DENIZEN_SCRIPT") != nullptr;
  return scripted && !gPostingScriptKey;
}
- (void)keyDown:(NSEvent*)event {
  if (IgnoresRealKeys()) return;
  [self sendKeyEvent:event action:0];
}
- (void)keyUp:(NSEvent*)event {
  if (IgnoresRealKeys()) return;
  [self sendKeyEvent:event action:1];
}
// Edit menu items: the text field acts on Cmd-X/C/V as key events.
- (void)editKey:(int)code {
  [self sendKey:0 code:code unicode:0 meta:0x10000];
  [self sendKey:1 code:code unicode:0 meta:0x10000];
}
- (void)cut:(id)sender {
  [self editKey:52];
}
- (void)copy:(id)sender {
  [self editKey:31];
}
- (void)paste:(id)sender {
  [self editKey:50];
}

// ---- test hooks

// DENIZEN_DAMAGE_CHECK=1: at each snapshot, draw the whole frame afresh and compare it with the
// frame shown, which was built from redrawn rects; a difference means some change was never
// invalidated (or was invalidated too narrowly). Logs "damage check ok" or the differing area.
- (void)checkDamage {
  [self updateLayer];  // draw what is pending: needsDisplay does not report a dirty layer
  CGContextRef shownFrame = [self newShownFrame];
  if (shownFrame == nullptr) return;
  size_t w = _tilesWidth, h = _tilesHeight;
  CGColorSpaceRef space = CGColorSpaceCreateWithName(kCGColorSpaceSRGB);
  CGContextRef full = CGBitmapContextCreate(nullptr, w, h, 8, w * 4, space,
                                            kCGImageAlphaPremultipliedFirst | kCGBitmapByteOrder32Little);
  CGColorSpaceRelease(space);
  if (full == nullptr) Die("cannot allocate the damage check bitmap");
  [self drawFrameInto:full height:h origin:CGPointZero clip:CGRectMake(0, 0, w, h)];
  CheckJava(gEnv, "ViewRootImpl.onDraw");
  const uint32_t* shown = static_cast<const uint32_t*>(CGBitmapContextGetData(shownFrame));
  const uint32_t* fresh = static_cast<const uint32_t*>(CGBitmapContextGetData(full));
  // Pixels count as different when a channel is off by more than kTolerance: edges of paths drawn
  // at a tile's offset rather than the window's can round a level or two apart, while anything
  // stale (an old digit, a moved view) is off by far more.
  constexpr int kTolerance = 8;
  size_t count = 0, minX = w, minY = h, maxX = 0, maxY = 0;
  int worst = 0;
  for (size_t y = 0; y < h; y++) {
    for (size_t x = 0; x < w; x++) {
      uint32_t a = shown[y * w + x], b = fresh[y * w + x];
      if (a == b) continue;
      int delta = 0;
      for (int c = 0; c < 32; c += 8) {
        delta = std::max(delta, std::abs(static_cast<int>((a >> c) & 0xff) - static_cast<int>((b >> c) & 0xff)));
      }
      worst = std::max(worst, delta);
      if (delta <= kTolerance) continue;
      count++;
      minX = std::min(minX, x);
      maxX = std::max(maxX, x);
      minY = std::min(minY, y);
      maxY = std::max(maxY, y);
    }
  }
  CGContextRelease(shownFrame);
  CGContextRelease(full);
  if (count == 0) {
    fprintf(stderr, "denizen-art: damage check ok (largest channel difference %d)\n", worst);
  } else {
    fprintf(stderr, "denizen-art: damage check FAILED: %zu pixels differ (by up to %d) in x %zu-%zu, y %zu-%zu\n", count, worst, minX,
            maxX, minY, maxY);
  }
}
- (void)snapshotTo:(const char*)file {
  if (getenv("DENIZEN_DAMAGE_CHECK") != nullptr) [self checkDamage];
  [self updateLayer];  // draw pending changes first (displayIfNeeded may not: see checkDamage)
  CGImageRef image = nullptr;
  if (CGContextRef frame = [self newShownFrame]) {
    image = CGBitmapContextCreateImage(frame);
    CGContextRelease(frame);
  }
  NSURL* url = [NSURL fileURLWithPath:[NSString stringWithUTF8String:file]];
  CGImageDestinationRef dest = CGImageDestinationCreateWithURL((__bridge CFURLRef)url,
                                                               CFSTR("public.png"), 1, nullptr);
  bool ok = dest != nullptr && image != nullptr;
  if (ok) {
    CGImageDestinationAddImage(dest, image, nullptr);
    ok = CGImageDestinationFinalize(dest);
  }
  if (dest != nullptr) CFRelease(dest);
  if (image != nullptr) CGImageRelease(image);
  fprintf(stderr, ok ? "denizen-art: snapshot %s\n" : "denizen-art: could not write %s\n", file);
}
// The window as the window server composites it (title bar included), which
// an app may capture of its own windows without screen-recording permission.
// CGWindowListCreateImage is looked up at run time: newer SDKs mark it
// unavailable in favour of ScreenCaptureKit, which needs that permission.
- (void)windowSnapshotTo:(const char*)file {
  if (getenv("DENIZEN_DAMAGE_CHECK") != nullptr) [self checkDamage];
  [self updateLayer];
  [CATransaction flush];
  typedef CGImageRef (*CreateImageFn)(CGRect, uint32_t, uint32_t, uint32_t);
  static CreateImageFn create = reinterpret_cast<CreateImageFn>(dlsym(RTLD_DEFAULT, "CGWindowListCreateImage"));
  CGImageRef image = create ? create(CGRectNull, 1 << 3 /* kCGWindowListOptionIncludingWindow */,
                                     static_cast<uint32_t>(self.window.windowNumber),
                                     1 << 0 | 1 << 3 /* BoundsIgnoreFraming | BestResolution */)
                            : nullptr;
  NSURL* url = [NSURL fileURLWithPath:[NSString stringWithUTF8String:file]];
  CGImageDestinationRef dest = image ? CGImageDestinationCreateWithURL((__bridge CFURLRef)url,
                                                                       CFSTR("public.png"), 1, nullptr)
                                     : nullptr;
  bool ok = dest != nullptr;
  if (ok) {
    CGImageDestinationAddImage(dest, image, nullptr);
    ok = CGImageDestinationFinalize(dest);
  }
  if (dest != nullptr) CFRelease(dest);
  if (image != nullptr) CGImageRelease(image);
  fprintf(stderr, ok ? "denizen-art: window snapshot %s\n" : "denizen-art: could not capture the window to %s\n", file);
}
- (void)afterFirstFrame {
  if (getenv("DENIZEN_FIRST_FRAME_LOG") != nullptr) {
    fprintf(stderr, "denizen-art: first frame %.0f ms after process start (window %ld)\n",
            SecondsSinceProcessStart() * 1000, static_cast<long>(self.window.windowNumber));
  }
  const char* snap = getenv("DENIZEN_SNAPSHOT");
  const char* quit = getenv("DENIZEN_QUIT_AFTER_MS");
  const char* script = getenv("DENIZEN_SCRIPT");
  dispatch_async(dispatch_get_main_queue(), ^{
    if (snap != nullptr) [self snapshotTo:snap];
    if (script != nullptr) {
      NSArray<NSString*>* steps =
          [[NSString stringWithUTF8String:script] componentsSeparatedByString:@";"];
      [self runScript:steps from:0];
    }
    if (quit != nullptr) {
      dispatch_after(dispatch_time(DISPATCH_TIME_NOW, atoll(quit) * NSEC_PER_MSEC),
                     dispatch_get_main_queue(), ^{
                       [self.window performClose:nil];
                     });
    }
  });
}
- (NSPoint)windowPoint:(CGFloat)x y:(CGFloat)y {
  return [self convertPoint:NSMakePoint(x, y) toView:nil];
}
- (void)postMouse:(NSEventType)type x:(CGFloat)x y:(CGFloat)y {
  NSEvent* e = [NSEvent mouseEventWithType:type
                                  location:[self windowPoint:x y:y]
                             modifierFlags:0
                                 timestamp:[NSProcessInfo processInfo].systemUptime
                              windowNumber:self.window.windowNumber
                                   context:nil
                               eventNumber:0
                                clickCount:1
                                  pressure:type == NSEventTypeLeftMouseUp ? 0 : 1];
  [self.window sendEvent:e];
}
- (void)postKey:(unsigned short)code chars:(NSString*)chars {
  for (NSEventType type : {NSEventTypeKeyDown, NSEventTypeKeyUp}) {
    NSEvent* e = [NSEvent keyEventWithType:type
                                  location:NSZeroPoint
                             modifierFlags:0
                                 timestamp:[NSProcessInfo processInfo].systemUptime
                              windowNumber:self.window.windowNumber
                                   context:nil
                                characters:chars
               charactersIgnoringModifiers:chars
                                 isARepeat:NO
                                   keyCode:code];
    gPostingScriptKey = true;
    [self.window sendEvent:e];
    gPostingScriptKey = false;
  }
}
// Mac key code for a typed character (letters, digits, space); 0xFFFF when there is none.
- (unsigned short)macKeyFor:(unichar)c {
  // ANSI key codes 0x00-0x2F by position; '\x01' marks codes that type no character here.
  static const char kKeys[] = "asdfhgzxcv\x01" "bqweryt123465=97-80]ou[ip\x01" "lj'k;\\,/nm.";
  unichar lower = (c >= 'A' && c <= 'Z') ? c + 32 : c;
  if (lower == ' ') return 0x31;
  for (size_t i = 0; i + 1 < sizeof(kKeys); i++) {
    if (static_cast<unichar>(kKeys[i]) == lower) return static_cast<unsigned short>(i);
  }
  return 0xFFFF;
}
- (void)runScript:(NSArray<NSString*>*)steps from:(NSUInteger)i {
  if (i >= steps.count) return;
  NSString* step = [steps[i] stringByTrimmingCharactersInSet:NSCharacterSet.whitespaceCharacterSet];
  NSRange colon = [step rangeOfString:@":"];
  NSString* verb = colon.location == NSNotFound ? step : [step substringToIndex:colon.location];
  NSString* arg = colon.location == NSNotFound ? @"" : [step substringFromIndex:colon.location + 1];
  NSArray<NSString*>* nums = [arg componentsSeparatedByString:@","];
  int64_t delayMs = 60;  // let posted work (startActivity, finish) run before the next step
  if ([verb isEqualToString:@"wait"]) {
    delayMs = arg.longLongValue;
  } else if ([verb isEqualToString:@"click"] && nums.count == 2) {
    [self postMouse:NSEventTypeLeftMouseDown x:nums[0].doubleValue y:nums[1].doubleValue];
    [self postMouse:NSEventTypeLeftMouseUp x:nums[0].doubleValue y:nums[1].doubleValue];
  } else if ([verb isEqualToString:@"rclick"] && nums.count == 2) {
    [self postMouse:NSEventTypeRightMouseDown x:nums[0].doubleValue y:nums[1].doubleValue];
    [self postMouse:NSEventTypeRightMouseUp x:nums[0].doubleValue y:nums[1].doubleValue];
  } else if ([verb isEqualToString:@"down"] && nums.count == 2) {
    [self postMouse:NSEventTypeLeftMouseDown x:nums[0].doubleValue y:nums[1].doubleValue];
  } else if ([verb isEqualToString:@"up"] && nums.count == 2) {
    [self postMouse:NSEventTypeLeftMouseUp x:nums[0].doubleValue y:nums[1].doubleValue];
  } else if ([verb isEqualToString:@"drag"] && nums.count == 4) {
    CGFloat x0 = nums[0].doubleValue, y0 = nums[1].doubleValue;
    CGFloat x1 = nums[2].doubleValue, y1 = nums[3].doubleValue;
    [self postMouse:NSEventTypeLeftMouseDown x:x0 y:y0];
    for (int s = 1; s <= 10; s++) {
      [self postMouse:NSEventTypeLeftMouseDragged x:x0 + (x1 - x0) * s / 10 y:y0 + (y1 - y0) * s / 10];
    }
    [self postMouse:NSEventTypeLeftMouseUp x:x1 y:y1];
  } else if ([verb isEqualToString:@"fling"] && nums.count == 5) {
    // A drag spread over <ms>: ten moves at even intervals, so the app sees a velocity.
    CGFloat x0 = nums[0].doubleValue, y0 = nums[1].doubleValue;
    CGFloat x1 = nums[2].doubleValue, y1 = nums[3].doubleValue;
    int64_t ms = MAX(10, nums[4].longLongValue);
    [self postMouse:NSEventTypeLeftMouseDown x:x0 y:y0];
    for (int s = 1; s <= 10; s++) {
      dispatch_after(dispatch_time(DISPATCH_TIME_NOW, ms * s / 10 * NSEC_PER_MSEC), dispatch_get_main_queue(), ^{
        [self postMouse:NSEventTypeLeftMouseDragged x:x0 + (x1 - x0) * s / 10 y:y0 + (y1 - y0) * s / 10];
        if (s == 10) [self postMouse:NSEventTypeLeftMouseUp x:x1 y:y1];
      });
    }
    delayMs = ms + 60;
  } else if ([verb isEqualToString:@"scroll"] && nums.count == 3) {
    CGEventRef cg = CGEventCreateScrollWheelEvent(nullptr, kCGScrollEventUnitPixel, 1,
                                                  static_cast<int32_t>(nums[2].intValue));
    NSEvent* e = [NSEvent eventWithCGEvent:cg];
    CFRelease(cg);
    NSPoint p = NSMakePoint(nums[0].doubleValue, nums[1].doubleValue);
    // A synthesized wheel event carries the mouse location, so call the view directly.
    gEnv->CallVoidMethod(self.root, gOnScroll, static_cast<jfloat>(p.x * gScale),
                         static_cast<jfloat>(p.y * gScale), 0.0f,
                         static_cast<jfloat>(e.scrollingDeltaY * gScale));
    CheckJava(gEnv, "ViewRootImpl.onScroll");
  } else if ([verb isEqualToString:@"type"]) {
    for (NSUInteger k = 0; k < arg.length; k++) {
      unichar c = [arg characterAtIndex:k];
      unsigned short code = [self macKeyFor:c];
      [self postKey:(code == 0xFFFF ? 0 : code) chars:[NSString stringWithCharacters:&c length:1]];
    }
  } else if ([verb isEqualToString:@"key"]) {
    static NSDictionary<NSString*, NSArray*>* const kKeys = @{
      @"enter" : @[ @0x24, @"\r" ], @"tab" : @[ @0x30, @"\t" ], @"del" : @[ @0x33, @"\x7f" ],
      @"esc" : @[ @0x35, @"\x1b" ], @"back" : @[ @0x35, @"\x1b" ],
      @"menu" : @[ @0x78, @"" ],  // F2 (NSF2FunctionKey): KEYCODE_MENU
      @"left" : @[ @0x7B, @"" ], @"right" : @[ @0x7C, @"" ],
    };
    NSArray* k = kKeys[arg];
    if (k != nil) [self postKey:[k[0] unsignedShortValue] chars:k[1]];
    else fprintf(stderr, "denizen-art: unknown script key %s\n", arg.UTF8String);
  } else if ([verb isEqualToString:@"wsnap"]) {
    [self windowSnapshotTo:arg.UTF8String];
  } else if ([verb isEqualToString:@"snap"]) {
    [self snapshotTo:arg.UTF8String];
  } else if ([verb isEqualToString:@"tree"]) {
    // The view hierarchy, one view per line, on stderr (ViewRootImpl.dumpTree).
    jclass rootClass = gEnv->GetObjectClass(self.root);
    jmethodID dump = gEnv->GetMethodID(rootClass, "dumpTree", "()V");
    if (dump != nullptr) gEnv->CallVoidMethod(self.root, dump);
    CheckJava(gEnv, "ViewRootImpl.dumpTree");
    gEnv->DeleteLocalRef(rootClass);
  } else if ([verb isEqualToString:@"quit"]) {
    [self.window performClose:nil];
    return;
  } else if (verb.length > 0) {
    fprintf(stderr, "denizen-art: unknown script step '%s'\n", step.UTF8String);
  }
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, delayMs * NSEC_PER_MSEC), dispatch_get_main_queue(), ^{
    [self runScript:steps from:i + 1];
  });
}
@end

@interface DZWindowDelegate : NSObject <NSWindowDelegate, NSApplicationDelegate>
@property(nonatomic) jobject root;
@end

@implementation DZWindowDelegate
- (void)windowWillClose:(NSNotification*)note {
  gEnv->CallVoidMethod(self.root, gOnClosed);
  CheckJava(gEnv, "ViewRootImpl.onClosed");
  [NSApp stop:nil];
  // stop: takes effect after the next event; post one so run returns now.
  NSEvent* wake = [NSEvent otherEventWithType:NSEventTypeApplicationDefined
                                     location:NSZeroPoint
                                modifierFlags:0
                                    timestamp:0
                                 windowNumber:0
                                      context:nil
                                      subtype:0
                                        data1:0
                                        data2:0];
  [NSApp postEvent:wake atStart:YES];
}
- (NSApplicationTerminateReply)applicationShouldTerminate:(NSApplication*)sender {
  // Cmd-Q: close the window instead, so every Activity is paused, stopped and
  // destroyed and main() returns normally.
  for (NSWindow* w in [NSApp windows]) {
    [w performClose:nil];
  }
  return NSTerminateCancel;
}
@end

// AppKit pulls a titled window back until part of it is on a screen; a headless test
// window must stay wholly off screen, so it keeps whatever frame it is given.
@interface DZHeadlessWindow : NSWindow
@end
@implementation DZHeadlessWindow
- (NSRect)constrainFrameRect:(NSRect)frameRect toScreen:(NSScreen*)screen {
  return frameRect;
}
@end

namespace {

struct Window {
  NSWindow* window;
  DZView* view;
  DZWindowDelegate* delegate;
};

void InstallMenu(NSString* appName) {
  NSMenu* bar = [[NSMenu alloc] init];
  NSMenuItem* appItem = [[NSMenuItem alloc] init];
  [bar addItem:appItem];
  NSMenu* appMenu = [[NSMenu alloc] init];
  [appMenu addItemWithTitle:[@"Quit " stringByAppendingString:appName]
                     action:@selector(terminate:)
              keyEquivalent:@"q"];
  [appItem setSubmenu:appMenu];
  NSMenuItem* editItem = [[NSMenuItem alloc] init];
  [bar addItem:editItem];
  NSMenu* edit = [[NSMenu alloc] initWithTitle:@"Edit"];
  [edit addItemWithTitle:@"Cut" action:@selector(cut:) keyEquivalent:@"x"];
  [edit addItemWithTitle:@"Copy" action:@selector(copy:) keyEquivalent:@"c"];
  [edit addItemWithTitle:@"Paste" action:@selector(paste:) keyEquivalent:@"v"];
  [editItem setSubmenu:edit];
  [NSApp setMainMenu:bar];
}

jfloat Root_screenScale(JNIEnv*, jclass) {
  NSScreen* screen = [NSScreen mainScreen];
  return static_cast<jfloat>(screen ? screen.backingScaleFactor : 1.0);
}

jlong Root_createWindow(JNIEnv* env, jclass, jobject root, jstring title, jint w, jint h) {
  Window* win = new Window();
  NSRect frame = NSMakeRect(0, 0, w, h);
  win->window = [[(Headless() ? [DZHeadlessWindow class] : [NSWindow class]) alloc]
      initWithContentRect:frame
                styleMask:NSWindowStyleMaskTitled | NSWindowStyleMaskClosable |
                          NSWindowStyleMaskMiniaturizable | NSWindowStyleMaskResizable
                  backing:NSBackingStoreBuffered
                    defer:NO];
  win->window.releasedWhenClosed = NO;
  win->window.title = ToNSString(env, title);
  [win->window center];
  win->view = [[DZView alloc] initWithFrame:frame];
  win->view.root = env->NewGlobalRef(root);
  win->view.wantsLayer = YES;
  win->view.layerContentsRedrawPolicy = NSViewLayerContentsRedrawOnSetNeedsDisplay;
  win->window.contentView = win->view;
  [win->window makeFirstResponder:win->view];
  win->delegate = [[DZWindowDelegate alloc] init];
  win->delegate.root = win->view.root;
  win->window.delegate = win->delegate;
  NSApp.delegate = win->delegate;
  InstallMenu(win->window.title);
  return reinterpret_cast<jlong>(win);
}

Window* Win(jlong w) { return reinterpret_cast<Window*>(w); }

// ---- native overlays (android.view.NativeOverlay)
//
// The overlay is a subview of the window's DZView, behind the tile layers (zPosition -1 among
// the view layer's sublayers), at its owner View's window rect. It shows where the owner's
// onDraw cleared the tiles, so drawn views above it and parents' clips apply as to any view.

NSView* OverlayView(jlong nativeView) { return (__bridge NSView*)reinterpret_cast<void*>(nativeView); }

void Overlay_attach(JNIEnv*, jclass, jlong w, jlong nativeView) {
  NSView* overlay = OverlayView(nativeView);
  DZView* host = Win(w)->view;
  if (overlay.superview != host) {
    [overlay removeFromSuperview];
    overlay.hidden = YES;  // until the owner's first frame places it
    [host addSubview:overlay positioned:NSWindowBelow relativeTo:nil];
  }
  overlay.wantsLayer = YES;
  overlay.layer.zPosition = -1;
}

// left, top, width, height: window pixels (Android coordinates), as the tiles use.
void Overlay_setFrame(JNIEnv*, jclass, jlong nativeView, jint left, jint top, jint width, jint height,
                      jboolean shown) {
  NSView* overlay = OverlayView(nativeView);
  if (overlay.superview == nil) return;
  overlay.frame = NSMakeRect(left / gScale, top / gScale, width / gScale, height / gScale);
  overlay.layer.zPosition = -1;  // AppKit may rebuild the layer; keep it behind the tiles
  overlay.hidden = !shown || width <= 0 || height <= 0;
}

void Overlay_detach(JNIEnv*, jclass, jlong nativeView) {
  NSView* overlay = OverlayView(nativeView);
  if (overlay.window.firstResponder == overlay) [overlay.window makeFirstResponder:overlay.superview];
  [overlay removeFromSuperview];
}

// ---- android.webkit, loaded on first use
//
// WebKit costs launch time and memory, so it is not linked into denizen-art: libdenizen-webkit.dylib
// (denizen_webview.mm), next to libart, is opened the first time an app touches WebView or
// CookieManager (android.webkit.WebKitLoader), and registers their natives.
void WebKitLoader_load(JNIEnv* env, jclass) {
  void* lib = dlopen("@rpath/libdenizen-webkit.dylib", RTLD_NOW | RTLD_LOCAL);
  auto reg = lib == nullptr ? nullptr
                            : reinterpret_cast<void (*)(JNIEnv*, DzCheckJavaFn)>(dlsym(lib, "DzRegisterWebKitNatives"));
  if (reg == nullptr) {
    std::string why = std::string("cannot load android.webkit: ") + (dlerror() ?: "DzRegisterWebKitNatives missing");
    env->ThrowNew(env->FindClass("java/lang/UnsatisfiedLinkError"), why.c_str());
    return;
  }
  reg(env, CheckJava);
}

// ---- TLS, loaded on first use
//
// libdenizen-tls.dylib (denizen_tls.cc: OpenSSL, linked in, and Security.framework's trust) is
// opened the first time an app makes a TLS connection or reads the system's certificates
// (com.android.internal.net.tls.NativeTls), and registers that class's natives.
void NativeTls_load(JNIEnv* env, jclass) {
  void* lib = dlopen("@rpath/libdenizen-tls.dylib", RTLD_NOW | RTLD_LOCAL);
  auto reg = lib == nullptr ? nullptr : reinterpret_cast<void (*)(JNIEnv*)>(dlsym(lib, "DzRegisterTlsNatives"));
  if (reg == nullptr) {
    std::string why = std::string("cannot load TLS: ") + (dlerror() ?: "DzRegisterTlsNatives missing");
    env->ThrowNew(env->FindClass("java/lang/UnsatisfiedLinkError"), why.c_str());
    return;
  }
  reg(env);  // throws, with the reason, when it cannot register
}

// ---- android.speech.tts, loaded on first use
//
// AVFoundation, like WebKit, is not linked into denizen-art: libdenizen-speech.dylib
// (denizen_speech.mm) is opened the first time an app speaks or asks about voices
// (android.speech.tts.MacSpeech), and registers MacSpeech's natives.
void SpeechLoader_load(JNIEnv* env, jclass) {
  void* lib = dlopen("@rpath/libdenizen-speech.dylib", RTLD_NOW | RTLD_LOCAL);
  auto reg = lib == nullptr ? nullptr
                            : reinterpret_cast<void (*)(JNIEnv*, DzCheckJavaFn)>(dlsym(lib, "DzRegisterSpeechNatives"));
  if (reg == nullptr) {
    std::string why = std::string("cannot load android.speech.tts: ") + (dlerror() ?: "DzRegisterSpeechNatives missing");
    env->ThrowNew(env->FindClass("java/lang/UnsatisfiedLinkError"), why.c_str());
    return;
  }
  reg(env, CheckJava);
}

void Root_setTitle(JNIEnv* env, jclass, jlong w, jstring title) {
  Win(w)->window.title = ToNSString(env, title);
}

// An invalidate made while a frame is drawn (an animation asking for its next frame from
// onDraw) waits for the next run loop pass, as Android's waits for the next vsync: marked now,
// AppKit would display again within the same pass, and the loop would never turn to run the
// Looper (the animation's own clock) or input.
void Root_invalidate(JNIEnv*, jclass, jlong w) {
  DZView* view = Win(w)->view;
  if (!gInFrame) {
    [view setNeedsDisplay:YES];
    return;
  }
  if (gInvalidateDeferred) return;
  gInvalidateDeferred = true;
  dispatch_async(dispatch_get_main_queue(), ^{
    gInvalidateDeferred = false;
    [view setNeedsDisplay:YES];
  });
}

void Root_runUntilClosed(JNIEnv*, jclass, jlong w) {
  NSWindow* window = Win(w)->window;
  [window makeKeyAndOrderFront:nil];
  if (Headless()) {
    // Off every screen, after ordering in (ordering in would pull it back on screen).
    // Scripted input goes through sendEvent: and snapshots read the window itself,
    // so neither needs it visible; the person at the Mac sees nothing and keeps focus.
    NSRect all = NSZeroRect;
    for (NSScreen* s in NSScreen.screens) all = NSUnionRect(all, s.frame);
    [window setFrameOrigin:NSMakePoint(NSMaxX(all) + 4000, NSMaxY(all) + 4000)];
  } else {
    [NSApp activateIgnoringOtherApps:YES];
  }
  // Draw the first frame now, before the run loop starts, so the window comes up with the
  // app's content in it rather than empty for the first display cycle.
  [Win(w)->view setNeedsDisplay:YES];
  [Win(w)->window displayIfNeeded];
  [CATransaction flush];
  [NSApp run];
}

void Root_close(JNIEnv*, jclass, jlong w) {
  [Win(w)->window performClose:nil];
}

// ------------------------------------------------------------------ setup

void Register(JNIEnv* env, const char* cls, const JNINativeMethod* methods, int n) {
  jclass c = env->FindClass(cls);
  if (c == nullptr) {
    env->ExceptionDescribe();
    Die(cls);
  }
  if (env->RegisterNatives(c, methods, n) != JNI_OK) {
    env->ExceptionDescribe();
    Die(cls);
  }
}

#define NM(name, sig, fn) {name, sig, reinterpret_cast<void*>(fn)}
#define REGISTER(cls, table) Register(env, cls, table, sizeof(table) / sizeof(table[0]))

void RegisterNatives(JNIEnv* env) {
  static const JNINativeMethod paint[] = {
      NM("nativeMeasureText", "(Ljava/lang/String;FI)F", Paint_measureText),
      NM("nativeGetFontMetrics", "(FI[F)V", Paint_getFontMetrics),
  };
  static const JNINativeMethod typeface[] = {
      NM("nativeRegisterFont", "([B)I", Typeface_registerFont),
  };
  static const JNINativeMethod canvas[] = {
      NM("nativeSave", "(J)V", Canvas_save),
      NM("nativeRestore", "(J)V", Canvas_restore),
      NM("nativeTranslate", "(JFF)V", Canvas_translate),
      NM("nativeScale", "(JFF)V", Canvas_scale),
      NM("nativeClipRect", "(JFFFF)V", Canvas_clipRect),
      NM("nativeQuickReject", "(JFFFF)Z", Canvas_quickReject),
      NM("nativeGetClipBounds", "(J[F)V", Canvas_getClipBounds),
      NM("nativeRotate", "(JF)V", Canvas_rotate),
      NM("nativeBeginLayer", "(JF)V", Canvas_beginLayer),
      NM("nativeEndLayer", "(J)V", Canvas_endLayer),
      NM("nativeConcat", "(JFFFFFF)V", Canvas_concat),
      NM("nativeGetCTM", "(J[F)V", Canvas_getCTM),
      NM("nativeSetAlpha", "(JF)V", Canvas_setAlpha),
      NM("nativeSetBlendMode", "(JI)V", Canvas_setBlendMode),
      NM("nativeSetLineDash", "(J[FF)V", Canvas_setLineDash),
      NM("nativeClipStroke", "(J[I[FFIIF)V", Canvas_clipStroke),
      NM("nativeClipPath", "(J[I[FI)V", Canvas_clipPath),
      NM("nativeDrawPath", "(J[I[FIIIFIIF)V", Canvas_drawPath),
      NM("nativeDrawColor", "(JI)V", Canvas_drawColor),
      NM("nativeDrawColorMode", "(JII)V", Canvas_drawColorMode),
      NM("nativeDrawRoundRect", "(JFFFFFFIIF)V", Canvas_drawRoundRect),
      NM("nativeDrawGradient", "(JIFFFFF[I[F)V", Canvas_drawGradient),
      NM("nativeDrawShadow", "(JFFFFFFF)V", Canvas_drawShadow),
      NM("nativeDrawOval", "(JFFFFIIF)V", Canvas_drawOval),
      NM("nativeDrawLine", "(JFFFFIF)V", Canvas_drawLine),
      NM("nativeDrawText", "(JLjava/lang/String;FFFII)V", Canvas_drawText),
      NM("nativeDrawBitmap", "(JJIIIIFFFFIII)V", Canvas_drawBitmap),
  };
  static const JNINativeMethod bitmap[] = {
      NM("nativeDecode", "([BII[I)J", Bitmap_decode),
      NM("nativeRelease", "(J)V", Bitmap_release),
      NM("nativeCreateContext", "(II)J", Bitmap_createContext),
      NM("nativeReleaseContext", "(J)V", Bitmap_releaseContext),
      NM("nativeSnapshot", "(J)J", Bitmap_snapshot),
      NM("nativeGetPixels", "(J[IIIII)V", Bitmap_getPixels),
      NM("nativeSetPixels", "(J[IIIIII)V", Bitmap_setPixels),
      NM("nativeEncode", "(JII)[B", Bitmap_encode),
  };
  static const JNINativeMethod assets[] = {
      NM("nativeCreate", "([Ljava/lang/String;)J", AssetManager_create),
      NM("nativeSetConfiguration", "(JIIII)V", AssetManager_setConfiguration),
      NM("nativeGetResourceValue", "(JILandroid/util/TypedValue;Z)Z", AssetManager_getResourceValue),
      NM("nativeGetPooledString", "(JII)Ljava/lang/String;", AssetManager_getPooledString),
      NM("nativeGetResourceIdentifier", "(JLjava/lang/String;Ljava/lang/String;Ljava/lang/String;)I",
         AssetManager_getResourceIdentifier),
      NM("nativeGetResourceName", "(JI)Ljava/lang/String;", AssetManager_getResourceName),
      NM("nativeGetArray", "(JI)[I", AssetManager_getArray),
      NM("nativeGetBagKeys", "(JI)[I", AssetManager_getBagKeys),
      NM("nativeReadFile", "(JILjava/lang/String;)[B", AssetManager_readFile),
      NM("nativeThemeCreate", "(J)J", AssetManager_themeCreate),
      NM("nativeThemeApplyStyle", "(JIZ)V", AssetManager_themeApplyStyle),
      NM("nativeThemeCopy", "(JJ)V", AssetManager_themeCopy),
      NM("nativeThemeGetAttribute", "(JJILandroid/util/TypedValue;Z)Z", AssetManager_themeGetAttribute),
      NM("nativeApplyStyle", "(JJII[I[I[I)V", AssetManager_applyStyle),
      NM("nativeRetrieveAttributes", "(JJ[I[I[I)Z", AssetManager_retrieveAttributes),
  };
  static const JNINativeMethod xml[] = {
      NM("nativeOpenXmlTree", "(JILjava/lang/String;)J", Xml_openTree),
      NM("nativeGetPooledString", "(JI)Ljava/lang/String;", Xml_getPooledString),
      NM("nativeDestroyTree", "(J)V", Xml_destroyTree),
      NM("nativeCreateParser", "(J)J", Xml_createParser),
      NM("nativeDestroyParser", "(J)V", Xml_destroyParser),
      NM("nativeNext", "(J)I", Xml_next),
      NM("nativeGetName", "(J)Ljava/lang/String;", Xml_getName),
      NM("nativeGetText", "(J)Ljava/lang/String;", Xml_getText),
      NM("nativeGetLineNumber", "(J)I", Xml_getLineNumber),
      NM("nativeGetAttributeCount", "(J)I", Xml_getAttributeCount),
      NM("nativeGetAttributeName", "(JI)Ljava/lang/String;", Xml_getAttributeName),
      NM("nativeGetAttributeNameResource", "(JI)I", Xml_getAttributeNameResource),
      NM("nativeGetAttributeDataType", "(JI)I", Xml_getAttributeDataType),
      NM("nativeGetAttributeData", "(JI)I", Xml_getAttributeData),
      NM("nativeGetAttributeString", "(JI)Ljava/lang/String;", Xml_getAttributeString),
  };
  static const JNINativeMethod root[] = {
      NM("nativeScreenScale", "()F", Root_screenScale),
      NM("nativeCreateWindow", "(Landroid/view/ViewRootImpl;Ljava/lang/String;II)J", Root_createWindow),
      NM("nativeSetTitle", "(JLjava/lang/String;)V", Root_setTitle),
      NM("nativeInvalidate", "(J)V", Root_invalidate),
      NM("nativeRunUntilClosed", "(J)V", Root_runUntilClosed),
      NM("nativeClose", "(J)V", Root_close),
  };
  static const JNINativeMethod clipboard[] = {
      NM("nativeGetText", "()Ljava/lang/String;", Clipboard_getText),
      NM("nativeSetText", "(Ljava/lang/String;)V", Clipboard_setText),
  };
  static const JNINativeMethod thread[] = {
      NM("nativeOpenUrl", "(Ljava/lang/String;)V", Thread_openUrl),
      NM("nativeSetAppName", "(Ljava/lang/String;)V", Thread_setAppName),
      NM("nativeStopApp", "(Ljava/lang/String;)V", Thread_stopApp),
  };
  static const JNINativeMethod looper[] = {
      NM("nativeScheduleWake", "(J)V", Looper_scheduleWake),
  };
  static const JNINativeMethod path[] = {
      NM("nativeOp", "([I[F[I[FZI)[F", Path_op),
  };
  REGISTER("android/graphics/Path", path);
  REGISTER("android/graphics/Paint", paint);
  REGISTER("android/graphics/Typeface", typeface);
  REGISTER("android/graphics/Canvas", canvas);
  REGISTER("android/graphics/Bitmap", bitmap);
  REGISTER("android/content/res/AssetManager", assets);
  REGISTER("android/content/res/XmlBlock", xml);
  REGISTER("android/view/ViewRootImpl", root);
  REGISTER("android/content/ClipboardManager", clipboard);
  REGISTER("android/app/ActivityThread", thread);
  REGISTER("android/os/Looper", looper);
  static const JNINativeMethod overlay[] = {
      NM("nativeAttach", "(JJ)V", Overlay_attach),
      NM("nativeSetFrame", "(JIIIIZ)V", Overlay_setFrame),
      NM("nativeDetach", "(J)V", Overlay_detach),
  };
  static const JNINativeMethod webkit[] = {
      NM("nativeLoad", "()V", WebKitLoader_load),
  };
  REGISTER("android/view/NativeOverlay", overlay);
  REGISTER("android/webkit/WebKitLoader", webkit);
  static const JNINativeMethod tls[] = {
      NM("nativeLoad", "()V", NativeTls_load),
  };
  REGISTER("com/android/internal/net/tls/NativeTls", tls);
  static const JNINativeMethod speech[] = {
      NM("nativeLoad", "()V", SpeechLoader_load),
  };
  REGISTER("android/speech/tts/MacSpeech", speech);
  static const JNINativeMethod dateFormat[] = {
      NM("nativeMacUses24HourClock", "()Z", DateFormat_macUses24HourClock),
  };
  REGISTER("android/text/format/DateFormat", dateFormat);
  static const JNINativeMethod debug[] = {
      NM("nativeGetTaskMemory", "([J)V", Debug_getTaskMemory),
  };
  REGISTER("android/os/Debug", debug);

  jclass tv = env->FindClass("android/util/TypedValue");
  gTvType = env->GetFieldID(tv, "type", "I");
  gTvData = env->GetFieldID(tv, "data", "I");
  gTvString = env->GetFieldID(tv, "string", "Ljava/lang/CharSequence;");
  gTvCookie = env->GetFieldID(tv, "assetCookie", "I");
  gTvResourceId = env->GetFieldID(tv, "resourceId", "I");
  gTvDensity = env->GetFieldID(tv, "density", "I");
  jclass rootClass = env->FindClass("android/view/ViewRootImpl");
  gBeginFrame = env->GetMethodID(rootClass, "beginFrame", "(II)[I");
  gOnDraw = env->GetMethodID(rootClass, "onDraw", "(JII)V");
  gOnClosed = env->GetMethodID(rootClass, "onClosed", "()V");
  gOnMouse = env->GetMethodID(rootClass, "onMouse", "(IFF)V");
  gOnScroll = env->GetMethodID(rootClass, "onScroll", "(FFFF)V");
  gOnKey = env->GetMethodID(rootClass, "onKey", "(IIII)V");
  gLooperClass = static_cast<jclass>(env->NewGlobalRef(env->FindClass("android/os/Looper")));
  gLooperDispatch = env->GetStaticMethodID(gLooperClass, "dispatch", "()V");
  if (!gTvType || !gTvData || !gTvString || !gTvCookie || !gTvResourceId || !gTvDensity ||
      !gBeginFrame || !gOnDraw || !gOnClosed || !gOnMouse || !gOnScroll || !gOnKey || !gLooperDispatch) {
    env->ExceptionDescribe();
    Die("framework classes do not match the launcher");
  }
}

std::string InstallRoot() {
  char path[PATH_MAX];
  uint32_t size = sizeof(path);
  if (_NSGetExecutablePath(path, &size) != 0) Die("executable path too long");
  char resolved[PATH_MAX];
  if (realpath(path, resolved) == nullptr) Die("cannot resolve executable path");
  std::string exe(resolved);
  std::string bin = exe.substr(0, exe.rfind('/'));
  return bin.substr(0, bin.rfind('/'));  // <root>/bin/denizen-art -> <root>
}

}  // namespace

int main(int argc, char** argv) {
  @autoreleasepool {
    if (getenv("DENIZEN_FIRST_FRAME_LOG") != nullptr) {
      fprintf(stderr, "denizen-art: main %.0f ms after process start\n", SecondsSinceProcessStart() * 1000);
    }
    if (argc != 2) {
      fprintf(stderr, "usage: denizen-art <app.apk>\n");
      return 2;
    }
    char apk[PATH_MAX];
    if (realpath(argv[1], apk) == nullptr) {
      perror(argv[1]);
      return 2;
    }
    // Started from Finder or the Dock (the .app's script exec'd us, so launchd is the parent, and
    // there is no terminal): stderr, ART's log and every trace go to
    // ~/Library/Logs/Denizen/<package>.log, the previous run kept as .log.1, as lane F does.
    // An installed app's APK is <apps>/<package>/app.apk.
    // DENIZEN_LOG_DIR (tests) logs there instead, from anywhere.
    if ((getppid() == 1 && !isatty(STDERR_FILENO)) || getenv("DENIZEN_LOG_DIR") != nullptr) {
      NSString* path = [NSString stringWithUTF8String:apk];
      NSString* package = [path.lastPathComponent isEqualToString:@"app.apk"]
                              ? path.stringByDeletingLastPathComponent.lastPathComponent
                              : path.lastPathComponent.stringByDeletingPathExtension;
      NSString* dir = getenv("DENIZEN_LOG_DIR") != nullptr
                          ? [NSString stringWithUTF8String:getenv("DENIZEN_LOG_DIR")]
                          : [NSHomeDirectory() stringByAppendingPathComponent:@"Library/Logs/Denizen"];
      [NSFileManager.defaultManager createDirectoryAtPath:dir withIntermediateDirectories:YES attributes:nil error:nil];
      NSString* log = [dir stringByAppendingPathComponent:[package stringByAppendingPathExtension:@"log"]];
      NSString* old = [log stringByAppendingString:@".1"];
      [NSFileManager.defaultManager removeItemAtPath:old error:nil];
      [NSFileManager.defaultManager moveItemAtPath:log toPath:old error:nil];
      // Onto fd 2 itself: Java's System.err and ART's logging write there, not to stdio's stderr.
      int fd = open(log.fileSystemRepresentation, O_WRONLY | O_CREAT | O_APPEND, 0644);
      if (fd >= 0 && dup2(fd, STDERR_FILENO) >= 0) {
        close(fd);
        setvbuf(stderr, nullptr, _IOLBF, 0);
        gLogPath = log.UTF8String;
      }
    }
    std::string root = InstallRoot();
    std::string jars = root + "/lib/java/dex/art/";
    std::string bootcp = "-Xbootclasspath:" + jars + "core-oj-hostdex.jar:" + jars +
                         "core-libart-hostdex.jar:" + jars + "bouncycastle-hostdex.jar:" + jars + "okhttp-hostdex.jar:" + jars + "denizen-framework.jar";
    // The boot image records the boot jars under fixed names (lanej/build-j2.sh), so it and the
    // app odex files match wherever this runtime is installed.
    std::string bootcpLocations = "-Xbootclasspath-locations:/denizen/art/core-oj-hostdex.jar:"
                                  "/denizen/art/core-libart-hostdex.jar:/denizen/art/bouncycastle-hostdex.jar:"
                                  "/denizen/art/okhttp-hostdex.jar:/denizen/art/denizen-framework.jar";
    std::string classpath = std::string("-Djava.class.path=") + apk;
    const char* resEnv = getenv("DENIZEN_FRAMEWORK_RES");
    std::string frameworkRes = (resEnv != nullptr && resEnv[0] != '\0')
                                   ? std::string(resEnv)
                                   : root + "/lib/java/res/denizen-framework-res.apk";
    if (access(frameworkRes.c_str(), R_OK) != 0) {
      fprintf(stderr, "denizen-art: no framework resources at %s\n", frameworkRes.c_str());
      return 2;
    }
    // App data: <apps>/<package>/data, the layout denizen uses for every lane.
    const char* home = getenv("HOME");
    const char* appsEnv = getenv("DENIZEN_APPS_DIR");
    std::string apps = (appsEnv != nullptr && appsEnv[0] != '\0')
                           ? std::string(appsEnv)
                           : std::string(home ? home : "/tmp") +
                                 "/Library/Application Support/Denizen/apps";

    [NSApplication sharedApplication];
    if (getenv("DENIZEN_FIRST_FRAME_LOG") != nullptr) {
      fprintf(stderr, "denizen-art: appkit %.0f ms after process start\n", SecondsSinceProcessStart() * 1000);
    }
    // Headless test runs get no Dock icon and never take focus. Even an accessory app started
    // from the frontmost terminal is activated as it finishes launching; a prohibited one never
    // is. Its off-screen window still takes scripted input (sendEvent:) and snapshots.
    [NSApp setActivationPolicy:Headless() ? NSApplicationActivationPolicyProhibited
                                          : NSApplicationActivationPolicyRegular];
    NSScreen* screen = [NSScreen mainScreen];
    gScale = screen ? screen.backingScaleFactor : 1.0;

    std::vector<JavaVMOption> options = {
        {const_cast<char*>(bootcp.c_str()), nullptr},
        {const_cast<char*>(bootcpLocations.c_str()), nullptr},
        {const_cast<char*>(classpath.c_str()), nullptr},
    };
    // DENIZEN_ART_OPTS: extra runtime options, space-separated (e.g. -verbose:gc), for diagnosis.
    std::vector<std::string> extra;
    if (const char* opts = getenv("DENIZEN_ART_OPTS")) {
      NSArray<NSString*>* parts = [[NSString stringWithUTF8String:opts] componentsSeparatedByString:@" "];
      for (NSString* p in parts) {
        if (p.length > 0) extra.push_back(p.UTF8String);
      }
    }
    for (const std::string& o : extra) options.push_back({const_cast<char*>(o.c_str()), nullptr});
    JavaVMInitArgs args;
    args.version = JNI_VERSION_1_6;
    args.nOptions = static_cast<jint>(options.size());
    args.options = options.data();
    args.ignoreUnrecognized = JNI_FALSE;
    if (JNI_CreateJavaVM(&gVm, &gEnv, &args) != JNI_OK) Die("JNI_CreateJavaVM failed");
    if (getenv("DENIZEN_FIRST_FRAME_LOG") != nullptr) {
      fprintf(stderr, "denizen-art: runtime ready %.0f ms after process start\n", SecondsSinceProcessStart() * 1000);
    }

    RegisterNatives(gEnv);
    DzRegisterSqliteNatives(gEnv, CheckJava);
    DzRegisterAudioNatives(gEnv, CheckJava);

    jclass thread = gEnv->FindClass("android/app/ActivityThread");
    if (thread == nullptr) {
      gEnv->ExceptionDescribe();
      Die("no android.app.ActivityThread in the framework jar");
    }
    jmethodID mainMethod = gEnv->GetStaticMethodID(thread, "main", "([Ljava/lang/String;)V");
    jobjectArray jargs = gEnv->NewObjectArray(3, gEnv->FindClass("java/lang/String"), nullptr);
    gEnv->SetObjectArrayElement(jargs, 0, gEnv->NewStringUTF(apk));
    gEnv->SetObjectArrayElement(jargs, 1, gEnv->NewStringUTF(apps.c_str()));
    gEnv->SetObjectArrayElement(jargs, 2, gEnv->NewStringUTF(frameworkRes.c_str()));
    gEnv->CallStaticVoidMethod(thread, mainMethod, jargs);
    // An exception out of main: thrown before the first frame (Application.onCreate, the
    // launcher activity) or by the app while closing.
    CheckJava(gEnv, "ActivityThread.main");
    // The app is closed. Android ends the process here without waiting for the app's own
    // threads; DestroyJavaVM would wait for every non-daemon thread, and an app thread still
    // working (a background task, a test's worker) would keep the process alive forever.
    fflush(nullptr);
    _exit(0);
  }
}
