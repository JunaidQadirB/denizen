// Platform-channel handlers: Flutter core channels plus the Android plugins
// an APK expects, answered natively on macOS with the Android wire format.
#import <AppKit/AppKit.h>
#import <FlutterEmbedder/FlutterEmbedder.h>
#include <unistd.h>

NS_ASSUME_NONNULL_BEGIN

/// Ends a scripted run (--quit-after-first-frame, a finished integration test) at once.
/// exit() would run C++ static destructors while the engine's raster thread may still be
/// drawing, and that thread then aborts on a destroyed mutex (PersistentCache).
static inline void DZExitNow(int code) {
  fflush(NULL);
  _exit(code);
}

@class DZTextInput;

@interface DZChannels : NSObject
@property(nonatomic) FLUTTER_API_SYMBOL(FlutterEngine) engine;
@property(nonatomic, strong) DZTextInput* textInput;
@property(nonatomic, weak, nullable) NSWindow* window;
/// package, version, build, title: answers package_info.
@property(nonatomic, copy) NSDictionary<NSString*, NSString*>* appInfo;
/// The unpacked flutter_assets folder.
@property(nonatomic, copy, nullable) NSString* assetsDir;
/// Called with YES when the app asks for light status bar icons (SystemChrome.setSystemUIOverlayStyle).
@property(nonatomic, copy, nullable) void (^onStatusBarIcons)(BOOL light);
/// Android's /data/data/<pkg> for this app.
@property(nonatomic, readonly) NSString* dataDir;

/// `dataDir` holds the app's files (Android's /data/data/<pkg>).
- (instancetype)initWithDataDir:(NSString*)dataDir;
/// Called on the platform (main) thread for every message from Dart.
- (void)handleMessage:(const FlutterPlatformMessage*)message;
/// Sends a message to Dart with no reply expected.
- (void)send:(NSString*)channel data:(NSData*)data;
/// The pigeon channel handlers, callable directly (pigeon over JNI).
- (nullable NSData*)pigeonReplyFor:(NSString*)channel data:(NSData*)data;
@end

@class DZMethodCall;
@interface DZChannels (Permissions)
- (void)handlePermissions:(nullable DZMethodCall*)call handle:(const FlutterPlatformMessageResponseHandle* _Nullable)h;
@end

/// The flutter/textinput client: holds the editing state of the focused
/// text field and turns key presses into editing-state updates.
@interface DZTextInput : NSObject
@property(nonatomic, weak) DZChannels* channels;
@property(nonatomic, readonly) BOOL active;
@property(nonatomic, readonly) NSString* text;
- (nullable NSData*)handleCall:(NSString*)method arguments:(nullable id)args;
/// Cmd shortcuts (copy, paste, cut, select all). YES if consumed.
- (BOOL)handleKeyDown:(NSEvent*)event;
/// Edit-menu actions on the focused field: copy, cut, paste, selectAll.
- (BOOL)performEditAction:(NSString*)action;
/// Types text into the focused field (tests, paste).
- (void)insertText:(NSString*)text;
/// Presses Return in the focused field.
- (void)pressReturn;

// NSTextInputClient plumbing, called by the host view.
- (void)insertText:(NSString*)text replacementRange:(NSRange)range;
- (void)setMarkedText:(NSString*)text selectedRange:(NSRange)sel replacementRange:(NSRange)range;
- (void)unmarkText;
- (BOOL)hasMarkedText;
- (NSRange)markedRange;
- (NSRange)selectedRange;
- (BOOL)doCommand:(SEL)selector;
/// IME candidate-window anchor, in view points from the top-left.
- (NSRect)markedRectInView;
@end

NS_ASSUME_NONNULL_END
