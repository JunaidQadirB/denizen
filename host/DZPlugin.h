// A native stand-in for one Android plugin's MethodChannel(s). Plugins are
// registered with DZChannels and get decoded standard-codec calls.
#import <AppKit/AppKit.h>

#import "DZCodec.h"

NS_ASSUME_NONNULL_BEGIN

@class DZChannels;

/// reply(nil) means "not implemented" (Dart sees MissingPluginException).
typedef void (^DZReply)(NSData* _Nullable data);

@protocol DZMethodPlugin <NSObject>
/// Channel names this plugin answers.
@property(nonatomic, readonly) NSArray<NSString*>* channels;
/// Called on the main thread. Must call `reply` exactly once.
- (void)handle:(DZMethodCall*)call channel:(NSString*)channel reply:(DZReply)reply;
@optional
/// Lets the plugin send to Dart.
@property(nonatomic, weak) DZChannels* host;
@end

static inline NSData* DZOk(id _Nullable value) { return [DZMethodCodec encodeStandardSuccess:value]; }
static inline NSData* DZError(NSString* code, NSString* _Nullable message) {
  return [DZMethodCodec encodeStandardErrorCode:code message:message];
}

/// YES when running as an installed .app (UserNotifications and some other
/// macOS services refuse bare binaries).
static inline BOOL DZInAppBundle(void) { return [NSBundle.mainBundle.bundlePath hasSuffix:@".app"]; }

NS_ASSUME_NONNULL_END
