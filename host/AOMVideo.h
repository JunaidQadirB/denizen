// video_player (Android side) on AVPlayer, plus the external-texture
// registry shared with the camera.
#import <Foundation/Foundation.h>
#import <FlutterEmbedder/FlutterEmbedder.h>

NS_ASSUME_NONNULL_BEGIN

@class AOMChannels;

/// Anything that can fill a Flutter external texture.
@protocol AOMTextureSource <NSObject>
- (BOOL)copyFrameForTexture:(int64_t)textureId
                      width:(size_t)width
                     height:(size_t)height
                         to:(FlutterMetalExternalTexture*)out;
@end

/// textureId -> source. The engine's Metal external-texture callback asks here.
@interface AOMTextures : NSObject
+ (void)setSource:(nullable id<AOMTextureSource>)source forTexture:(int64_t)textureId;
+ (BOOL)copyFrameForTexture:(int64_t)textureId
                      width:(size_t)width
                     height:(size_t)height
                         to:(FlutterMetalExternalTexture*)out;
@end

@interface AOMVideo : NSObject
- (instancetype)initWithChannels:(AOMChannels*)channels device:(id)metalDevice;
+ (BOOL)handles:(NSString*)channel;
- (void)handle:(NSString*)channel
          data:(NSData*)data
         reply:(const FlutterPlatformMessageResponseHandle* _Nullable)reply;
@end

NS_ASSUME_NONNULL_END
