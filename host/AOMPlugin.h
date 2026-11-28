// A native stand-in for one Android plugin's MethodChannel(s). Plugins are
// registered with AOMChannels and get decoded standard-codec calls.
#import <AppKit/AppKit.h>

#import "AOMCodec.h"

NS_ASSUME_NONNULL_BEGIN

@class AOMChannels;

/// reply(nil) means "not implemented" (Dart sees MissingPluginException).
typedef void (^AOMReply)(NSData* _Nullable data);

@protocol AOMMethodPlugin <NSObject>
/// Channel names this plugin answers.
@property(nonatomic, readonly) NSArray<NSString*>* channels;
/// Called on the main thread. Must call `reply` exactly once.
- (void)handle:(AOMMethodCall*)call channel:(NSString*)channel reply:(AOMReply)reply;
@optional
/// Lets the plugin send to Dart.
@property(nonatomic, weak) AOMChannels* host;
@end

static inline NSData* AOMOk(id _Nullable value) { return [AOMMethodCodec encodeStandardSuccess:value]; }
static inline NSData* AOMError(NSString* code, NSString* _Nullable message) {
  return [AOMMethodCodec encodeStandardErrorCode:code message:message];
}

/// YES when running as an installed .app (UserNotifications and some other
/// macOS services refuse bare binaries).
static inline BOOL AOMInAppBundle(void) { return [NSBundle.mainBundle.bundlePath hasSuffix:@".app"]; }

NS_ASSUME_NONNULL_END
