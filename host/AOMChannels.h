// Platform-channel handlers: Flutter core channels plus the Android plugins
// an APK expects, answered natively on macOS with the Android wire format.
#import <AppKit/AppKit.h>
#import <FlutterEmbedder/FlutterEmbedder.h>

NS_ASSUME_NONNULL_BEGIN

@class AOMTextInput;

@interface AOMChannels : NSObject
@property(nonatomic) FLUTTER_API_SYMBOL(FlutterEngine) engine;
@property(nonatomic, strong) AOMTextInput* textInput;
@property(nonatomic, weak, nullable) NSWindow* window;
/// package, version, build, title: answers package_info.
@property(nonatomic, copy) NSDictionary<NSString*, NSString*>* appInfo;

/// `dataDir` holds the app's files (Android's /data/data/<pkg>).
- (instancetype)initWithDataDir:(NSString*)dataDir;
/// Called on the platform (main) thread for every message from Dart.
- (void)handleMessage:(const FlutterPlatformMessage*)message;
/// Sends a message to Dart with no reply expected.
- (void)send:(NSString*)channel data:(NSData*)data;
@end

@class AOMMethodCall;
@interface AOMChannels (Permissions)
- (void)handlePermissions:(nullable AOMMethodCall*)call handle:(const FlutterPlatformMessageResponseHandle* _Nullable)h;
@end

/// The flutter/textinput client: holds the editing state of the focused
/// text field and turns key presses into editing-state updates.
@interface AOMTextInput : NSObject
@property(nonatomic, weak) AOMChannels* channels;
@property(nonatomic, readonly) BOOL active;
- (nullable NSData*)handleCall:(NSString*)method arguments:(nullable id)args;
/// Returns YES if the key was consumed by the text field.
- (BOOL)handleKeyDown:(NSEvent*)event;
/// Types text into the focused field (tests, paste).
- (void)insertText:(NSString*)text;
/// Presses Return in the focused field.
- (void)pressReturn;
@end

NS_ASSUME_NONNULL_END
