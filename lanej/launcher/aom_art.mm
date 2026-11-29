// SPDX-License-Identifier: Apache-2.0
// aom-art: run one Android APK's launcher Activity on ART in this process.
//
//   aom-art <app.apk>
//
// The process is ART (libart, JNI_CreateJavaVM), our framework jar on the boot
// class path, the APK on the class path, and the natives that framework calls:
// resources and binary XML through libandroidfw, drawing through Core
// Graphics and Core Text into one NSWindow. ActivityThread.main runs the
// Activity on this thread, which is also the AppKit main thread.
//
// Test hooks (environment): AOM_SNAPSHOT=<file.png> writes the window's
// content after the first frame; AOM_QUIT_AFTER_MS=<n> closes the window n ms
// after the first frame (the normal close path, so the lifecycle still runs).

#import <AppKit/AppKit.h>
#import <CoreText/CoreText.h>
#include <dispatch/dispatch.h>
#include <jni.h>
#include <limits.h>
#include <mach-o/dyld.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/sysctl.h>
#include <sys/time.h>
#include <unistd.h>

#include <map>
#include <string>
#include <utility>
#include <vector>

// The C API uses glibc's off64_t; Darwin's off_t is already 64-bit.
typedef off_t off64_t;
extern "C" {
#include <androidfw/androidfw_c_api.h>
}

extern "C" jint JNI_CreateJavaVM(JavaVM** p_vm, JNIEnv** p_env, void* vm_args);

namespace {

JavaVM* gVm = nullptr;
JNIEnv* gEnv = nullptr;  // the main thread's env; every native below runs on it
                         // except Looper.nativeScheduleWake, which only uses dispatch.
jmethodID gOnDraw = nullptr;
jmethodID gOnClosed = nullptr;
jmethodID gLooperDispatch = nullptr;
jclass gLooperClass = nullptr;
jfieldID gTvType, gTvData, gTvString, gTvCookie, gTvResourceId;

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

[[noreturn]] void Die(const char* what) {
  fprintf(stderr, "aom-art: %s\n", what);
  exit(1);
}

// A Java exception from a callback into Java: print it and stop the app.
void CheckJava(JNIEnv* env, const char* where) {
  if (env->ExceptionCheck()) {
    fprintf(stderr, "aom-art: uncaught exception in %s\n", where);
    env->ExceptionDescribe();
    exit(1);
  }
}

NSString* ToNSString(JNIEnv* env, jstring s) {
  if (s == nullptr) return @"";
  const jchar* chars = env->GetStringChars(s, nullptr);
  NSString* out = [NSString stringWithCharacters:reinterpret_cast<const unichar*>(chars)
                                          length:env->GetStringLength(s)];
  env->ReleaseStringChars(s, chars);
  return out;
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

CTFontRef FontFor(float size, int style) {
  static std::map<std::pair<float, int>, CTFontRef> cache;
  auto key = std::make_pair(size, style);
  auto it = cache.find(key);
  if (it != cache.end()) return it->second;
  CTFontRef font = CTFontCreateUIFontForLanguage(kCTFontUIFontSystem, size, nullptr);
  CTFontSymbolicTraits traits = 0;
  if (style & 1) traits |= kCTFontBoldTrait;
  if (style & 2) traits |= kCTFontItalicTrait;
  if (traits != 0) {
    CTFontRef styled = CTFontCreateCopyWithSymbolicTraits(font, size, nullptr, traits, traits);
    if (styled != nullptr) {
      CFRelease(font);
      font = styled;
    }
  }
  cache[key] = font;  // kept for the life of the process
  return font;
}

CGColorRef CreateColor(int argb) {
  return CGColorCreateSRGB(((argb >> 16) & 0xff) / 255.0, ((argb >> 8) & 0xff) / 255.0,
                           (argb & 0xff) / 255.0, ((static_cast<unsigned>(argb) >> 24) & 0xff) / 255.0);
}

CTLineRef CreateLine(JNIEnv* env, jstring text, float size, int style, int argb) {
  CGColorRef color = CreateColor(argb);
  NSDictionary* attrs = @{
    (__bridge id)kCTFontAttributeName : (__bridge id)FontFor(size, style),
    (__bridge id)kCTForegroundColorAttributeName : (__bridge id)color,
  };
  NSAttributedString* str = [[NSAttributedString alloc] initWithString:ToNSString(env, text)
                                                            attributes:attrs];
  CTLineRef line = CTLineCreateWithAttributedString((__bridge CFAttributedStringRef)str);
  CGColorRelease(color);
  return line;
}

// ------------------------------------------------------------------ android.graphics

jfloat Paint_measureText(JNIEnv* env, jclass, jstring text, jfloat size, jint style) {
  CTLineRef line = CreateLine(env, text, size, style, 0xff000000);
  double width = CTLineGetTypographicBounds(line, nullptr, nullptr, nullptr);
  CFRelease(line);
  return static_cast<jfloat>(width);
}

void Paint_getFontMetrics(JNIEnv* env, jclass, jfloat size, jint style, jfloatArray out) {
  CTFontRef font = FontFor(size, style);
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

void Canvas_clipRect(JNIEnv*, jclass, jlong ctx, jfloat l, jfloat t, jfloat r, jfloat b) {
  CGContextClipToRect(Ctx(ctx), CGRectMake(l, t, r - l, b - t));
}

void Canvas_drawColor(JNIEnv*, jclass, jlong ctx, jint argb) {
  CGColorRef color = CreateColor(argb);
  CGContextSetFillColorWithColor(Ctx(ctx), color);
  CGContextFillRect(Ctx(ctx), CGContextGetClipBoundingBox(Ctx(ctx)));
  CGColorRelease(color);
}

void Canvas_drawRect(JNIEnv*, jclass, jlong ctx, jfloat l, jfloat t, jfloat r, jfloat b, jint argb) {
  CGColorRef color = CreateColor(argb);
  CGContextSetFillColorWithColor(Ctx(ctx), color);
  CGContextFillRect(Ctx(ctx), CGRectMake(l, t, r - l, b - t));
  CGColorRelease(color);
}

void Canvas_drawText(JNIEnv* env, jclass, jlong ctx, jstring text, jfloat x, jfloat y,
                     jfloat size, jint style, jint argb) {
  CGContextRef c = Ctx(ctx);
  CTLineRef line = CreateLine(env, text, size, style, argb);
  CGContextSaveGState(c);
  // The view is flipped (y down); Core Text draws y up, so flip the glyphs back.
  CGContextSetTextMatrix(c, CGAffineTransformMakeScale(1, -1));
  CGContextSetTextPosition(c, x, y);
  CTLineDraw(line, c);
  CGContextRestoreGState(c);
  CFRelease(line);
}

// ------------------------------------------------------------------ android.content.res

AssetManager* Am(jlong p) { return reinterpret_cast<AssetManager*>(p); }

jlong AssetManager_create(JNIEnv* env, jclass, jstring path) {
  std::string apk = ToUtf8(env, path);
  const ApkAssets* assets = ApkAssets_load(apk.c_str(), false);
  if (assets == nullptr) return 0;
  AssetManager* am = AssetManager_new();
  const ApkAssets* list[] = {assets};
  if (!AssetManager_setApkAssets(am, list, 1, true, false)) return 0;
  ResTable_config config;
  memset(&config, 0, sizeof(config));
  config.size = sizeof(config);
  AssetManager_setConfiguration(am, &config);
  return reinterpret_cast<jlong>(am);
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
  uint32_t ref = static_cast<uint32_t>(resid);
  if (resolveRefs) {
    cookie = AssetManager_resolveReference(am, cookie, &value, &config, &flags, &ref);
    if (cookie < 0) return JNI_FALSE;
  }
  env->SetIntField(out, gTvType, value.dataType);
  env->SetIntField(out, gTvData, static_cast<jint>(value.data));
  env->SetIntField(out, gTvCookie, cookie);
  env->SetIntField(out, gTvResourceId, static_cast<jint>(ref));
  jstring str = nullptr;
  if (value.dataType == TYPE_STRING) {
    const ResStringPool* pool = AssetManager_getStringPoolForCookie(am, cookie);
    size_t len = 0;
    const char16_t* chars = pool ? ResStringPool_stringAt(pool, value.data, &len) : nullptr;
    str = FromUtf16(env, chars, len);
  }
  env->SetObjectField(out, gTvString, str);
  return JNI_TRUE;
}

jint AssetManager_getResourceIdentifier(JNIEnv* env, jclass, jlong ptr, jstring name,
                                        jstring type, jstring pkg) {
  std::string n = ToUtf8(env, name), t = ToUtf8(env, type), p = ToUtf8(env, pkg);
  return static_cast<jint>(AssetManager_getResourceId(Am(ptr), n.c_str(),
                                                      type ? t.c_str() : nullptr,
                                                      pkg ? p.c_str() : nullptr));
}

ResXMLParser* Xp(jlong p) { return reinterpret_cast<ResXMLParser*>(p); }

jlong Xml_openTree(JNIEnv* env, jclass, jlong am, jstring path) {
  std::string file = ToUtf8(env, path);
  Asset* asset = AssetManager_openNonAsset(Am(am), file.c_str(), ACCESS_BUFFER);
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

jstring PoolString(JNIEnv* env, const ResStringPool* pool, int32_t idx) {
  if (pool == nullptr || idx < 0) return nullptr;
  size_t len = 0;
  const char16_t* chars = ResStringPool_stringAt(pool, static_cast<size_t>(idx), &len);
  return FromUtf16(env, chars, len);
}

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

// ------------------------------------------------------------------ android.os.Looper

void Looper_scheduleWake(JNIEnv*, jclass, jlong delayMillis) {
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, delayMillis * NSEC_PER_MSEC),
                 dispatch_get_main_queue(), ^{
                   gEnv->CallStaticVoidMethod(gLooperClass, gLooperDispatch);
                   CheckJava(gEnv, "Looper.dispatch");
                 });
}

}  // namespace

// ------------------------------------------------------------------ the window

@interface AOMView : NSView
@property(nonatomic) jobject root;  // global ref to the ViewRootImpl
@property(nonatomic) BOOL drewFirstFrame;
@end

@implementation AOMView
- (BOOL)isFlipped {
  return YES;  // Android coordinates: origin top-left, y down
}
- (BOOL)isOpaque {
  return YES;
}
- (void)drawRect:(NSRect)dirty {
  CGContextRef ctx = [[NSGraphicsContext currentContext] CGContext];
  CGContextSetRGBFillColor(ctx, 1, 1, 1, 1);  // Android's default window background
  CGContextFillRect(ctx, NSRectToCGRect(dirty));
  NSSize size = self.bounds.size;
  gEnv->CallVoidMethod(self.root, gOnDraw, reinterpret_cast<jlong>(ctx),
                       static_cast<jint>(size.width), static_cast<jint>(size.height));
  CheckJava(gEnv, "ViewRootImpl.onDraw");
  if (!self.drewFirstFrame) {
    self.drewFirstFrame = YES;
    [self afterFirstFrame];
  }
}
- (void)afterFirstFrame {
  if (getenv("AOM_FIRST_FRAME_LOG") != nullptr) {
    fprintf(stderr, "aom-art: first frame %.0f ms after process start (window %ld)\n",
            SecondsSinceProcessStart() * 1000, static_cast<long>(self.window.windowNumber));
  }
  const char* snap = getenv("AOM_SNAPSHOT");
  const char* quit = getenv("AOM_QUIT_AFTER_MS");
  dispatch_async(dispatch_get_main_queue(), ^{
    if (snap != nullptr) {
      NSBitmapImageRep* rep = [self bitmapImageRepForCachingDisplayInRect:self.bounds];
      [self cacheDisplayInRect:self.bounds toBitmapImageRep:rep];
      NSData* png = [rep representationUsingType:NSBitmapImageFileTypePNG properties:@{}];
      if (![png writeToFile:[NSString stringWithUTF8String:snap] atomically:YES]) {
        fprintf(stderr, "aom-art: could not write %s\n", snap);
      }
    }
    if (quit != nullptr) {
      dispatch_after(dispatch_time(DISPATCH_TIME_NOW, atoll(quit) * NSEC_PER_MSEC),
                     dispatch_get_main_queue(), ^{
                       [self.window performClose:nil];
                     });
    }
  });
}
@end

@interface AOMWindowDelegate : NSObject <NSWindowDelegate, NSApplicationDelegate>
@property(nonatomic) jobject root;
@end

@implementation AOMWindowDelegate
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
  // Cmd-Q: close the window instead, so the Activity is paused, stopped and
  // destroyed and main() returns normally.
  for (NSWindow* w in [NSApp windows]) {
    [w performClose:nil];
  }
  return NSTerminateCancel;
}
@end

namespace {

struct Window {
  NSWindow* window;
  AOMView* view;
  AOMWindowDelegate* delegate;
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
  [NSApp setMainMenu:bar];
}

jlong Root_createWindow(JNIEnv* env, jclass, jobject root, jstring title, jint w, jint h) {
  Window* win = new Window();
  NSRect frame = NSMakeRect(0, 0, w, h);
  win->window = [[NSWindow alloc]
      initWithContentRect:frame
                styleMask:NSWindowStyleMaskTitled | NSWindowStyleMaskClosable |
                          NSWindowStyleMaskMiniaturizable | NSWindowStyleMaskResizable
                  backing:NSBackingStoreBuffered
                    defer:NO];
  win->window.releasedWhenClosed = NO;
  win->window.title = ToNSString(env, title);
  [win->window center];
  win->view = [[AOMView alloc] initWithFrame:frame];
  win->view.root = env->NewGlobalRef(root);
  win->window.contentView = win->view;
  win->delegate = [[AOMWindowDelegate alloc] init];
  win->delegate.root = win->view.root;
  win->window.delegate = win->delegate;
  NSApp.delegate = win->delegate;
  InstallMenu(win->window.title);
  return reinterpret_cast<jlong>(win);
}

Window* Win(jlong w) { return reinterpret_cast<Window*>(w); }

void Root_setTitle(JNIEnv* env, jclass, jlong w, jstring title) {
  Win(w)->window.title = ToNSString(env, title);
}

void Root_invalidate(JNIEnv*, jclass, jlong w) {
  [Win(w)->view setNeedsDisplay:YES];
}

void Root_runUntilClosed(JNIEnv*, jclass, jlong w) {
  [Win(w)->window makeKeyAndOrderFront:nil];
  [NSApp activateIgnoringOtherApps:YES];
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

void RegisterNatives(JNIEnv* env) {
  static const JNINativeMethod paint[] = {
      NM("nativeMeasureText", "(Ljava/lang/String;FI)F", Paint_measureText),
      NM("nativeGetFontMetrics", "(FI[F)V", Paint_getFontMetrics),
  };
  static const JNINativeMethod canvas[] = {
      NM("nativeSave", "(J)V", Canvas_save),
      NM("nativeRestore", "(J)V", Canvas_restore),
      NM("nativeTranslate", "(JFF)V", Canvas_translate),
      NM("nativeClipRect", "(JFFFF)V", Canvas_clipRect),
      NM("nativeDrawColor", "(JI)V", Canvas_drawColor),
      NM("nativeDrawRect", "(JFFFFI)V", Canvas_drawRect),
      NM("nativeDrawText", "(JLjava/lang/String;FFFII)V", Canvas_drawText),
  };
  static const JNINativeMethod assets[] = {
      NM("nativeCreate", "(Ljava/lang/String;)J", AssetManager_create),
      NM("nativeGetResourceValue", "(JILandroid/util/TypedValue;Z)Z", AssetManager_getResourceValue),
      NM("nativeGetResourceIdentifier", "(JLjava/lang/String;Ljava/lang/String;Ljava/lang/String;)I",
         AssetManager_getResourceIdentifier),
  };
  static const JNINativeMethod xml[] = {
      NM("nativeOpenXmlTree", "(JLjava/lang/String;)J", Xml_openTree),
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
      NM("nativeCreateWindow", "(Landroid/view/ViewRootImpl;Ljava/lang/String;II)J", Root_createWindow),
      NM("nativeSetTitle", "(JLjava/lang/String;)V", Root_setTitle),
      NM("nativeInvalidate", "(J)V", Root_invalidate),
      NM("nativeRunUntilClosed", "(J)V", Root_runUntilClosed),
      NM("nativeClose", "(J)V", Root_close),
  };
  static const JNINativeMethod looper[] = {
      NM("nativeScheduleWake", "(J)V", Looper_scheduleWake),
  };
  Register(env, "android/graphics/Paint", paint, sizeof(paint) / sizeof(paint[0]));
  Register(env, "android/graphics/Canvas", canvas, sizeof(canvas) / sizeof(canvas[0]));
  Register(env, "android/content/res/AssetManager", assets, sizeof(assets) / sizeof(assets[0]));
  Register(env, "android/content/res/XmlBlock", xml, sizeof(xml) / sizeof(xml[0]));
  Register(env, "android/view/ViewRootImpl", root, sizeof(root) / sizeof(root[0]));
  Register(env, "android/os/Looper", looper, sizeof(looper) / sizeof(looper[0]));

  jclass tv = env->FindClass("android/util/TypedValue");
  gTvType = env->GetFieldID(tv, "type", "I");
  gTvData = env->GetFieldID(tv, "data", "I");
  gTvString = env->GetFieldID(tv, "string", "Ljava/lang/CharSequence;");
  gTvCookie = env->GetFieldID(tv, "assetCookie", "I");
  gTvResourceId = env->GetFieldID(tv, "resourceId", "I");
  jclass rootClass = env->FindClass("android/view/ViewRootImpl");
  gOnDraw = env->GetMethodID(rootClass, "onDraw", "(JII)V");
  gOnClosed = env->GetMethodID(rootClass, "onClosed", "()V");
  gLooperClass = static_cast<jclass>(env->NewGlobalRef(env->FindClass("android/os/Looper")));
  gLooperDispatch = env->GetStaticMethodID(gLooperClass, "dispatch", "()V");
  if (!gTvType || !gTvData || !gTvString || !gTvCookie || !gTvResourceId || !gOnDraw ||
      !gOnClosed || !gLooperDispatch) {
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
  return bin.substr(0, bin.rfind('/'));  // <root>/bin/aom-art -> <root>
}

}  // namespace

int main(int argc, char** argv) {
  @autoreleasepool {
    if (argc != 2) {
      fprintf(stderr, "usage: aom-art <app.apk>\n");
      return 2;
    }
    char apk[PATH_MAX];
    if (realpath(argv[1], apk) == nullptr) {
      perror(argv[1]);
      return 2;
    }
    std::string root = InstallRoot();
    std::string jars = root + "/lib/java/dex/art/";
    std::string bootcp = "-Xbootclasspath:" + jars + "core-oj-hostdex.jar:" + jars +
                         "core-libart-hostdex.jar:" + jars + "aom-framework.jar";
    std::string classpath = std::string("-Djava.class.path=") + apk;
    // App data: <apps>/<package>/data, the layout aom uses for every lane.
    const char* home = getenv("HOME");
    const char* appsEnv = getenv("AOM_APPS_DIR");
    std::string apps = (appsEnv != nullptr && appsEnv[0] != '\0')
                           ? std::string(appsEnv)
                           : std::string(home ? home : "/tmp") +
                                 "/Library/Application Support/apk-on-mac/apps";

    [NSApplication sharedApplication];
    [NSApp setActivationPolicy:NSApplicationActivationPolicyRegular];

    std::vector<JavaVMOption> options = {
        {const_cast<char*>(bootcp.c_str()), nullptr},
        {const_cast<char*>(classpath.c_str()), nullptr},
    };
    JavaVMInitArgs args;
    args.version = JNI_VERSION_1_6;
    args.nOptions = static_cast<jint>(options.size());
    args.options = options.data();
    args.ignoreUnrecognized = JNI_FALSE;
    if (JNI_CreateJavaVM(&gVm, &gEnv, &args) != JNI_OK) Die("JNI_CreateJavaVM failed");

    RegisterNatives(gEnv);

    jclass thread = gEnv->FindClass("android/app/ActivityThread");
    if (thread == nullptr) {
      gEnv->ExceptionDescribe();
      Die("no android.app.ActivityThread in the framework jar");
    }
    jmethodID mainMethod = gEnv->GetStaticMethodID(thread, "main", "([Ljava/lang/String;)V");
    jobjectArray jargs = gEnv->NewObjectArray(2, gEnv->FindClass("java/lang/String"), nullptr);
    gEnv->SetObjectArrayElement(jargs, 0, gEnv->NewStringUTF(apk));
    gEnv->SetObjectArrayElement(jargs, 1, gEnv->NewStringUTF(apps.c_str()));
    gEnv->CallStaticVoidMethod(thread, mainMethod, jargs);
    if (gEnv->ExceptionCheck()) {
      gEnv->ExceptionDescribe();
      return 1;
    }
    gVm->DestroyJavaVM();
    return 0;
  }
}
