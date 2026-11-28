// A native stand-in for the Java side of camera_android_camerax (Pigeon
// ProxyApi over CameraX), backed by the Mac camera. Enough for preview.
#import <Foundation/Foundation.h>
#import <FlutterEmbedder/FlutterEmbedder.h>

NS_ASSUME_NONNULL_BEGIN

@class AOMChannels;

@interface AOMCameraX : NSObject
- (instancetype)initWithChannels:(AOMChannels*)channels;
/// YES if the channel belongs to camera_android_camerax.
+ (BOOL)handles:(NSString*)channel;
- (void)handle:(NSString*)channel
          data:(NSData*)data
         reply:(const FlutterPlatformMessageResponseHandle* _Nullable)reply;
@end

NS_ASSUME_NONNULL_END
