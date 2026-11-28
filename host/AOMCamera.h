// The Mac camera as a Flutter external texture: AVFoundation frames go to
// the engine through a CVMetalTextureCache, zero-copy.
#import <AVFoundation/AVFoundation.h>
#import <FlutterEmbedder/FlutterEmbedder.h>
#import <Metal/Metal.h>

NS_ASSUME_NONNULL_BEGIN

@interface AOMCamera : NSObject
@property(nonatomic, readonly) int64_t textureId;
@property(nonatomic, readonly) int32_t width;
@property(nonatomic, readonly) int32_t height;
@property(nonatomic, readonly) BOOL running;

+ (instancetype)shared;
/// Call once after the engine is running.
- (void)attachEngine:(FLUTTER_API_SYMBOL(FlutterEngine))engine device:(id<MTLDevice>)device;

/// Front/back as Android sees it; Macs have one built-in front camera
/// plus any external ones.
+ (NSArray<AVCaptureDevice*>*)devices;

/// Asks macOS for camera access (shows the system prompt the first time).
+ (void)requestAccess:(void (^)(BOOL granted))done;

/// Writes the latest frame as a JPEG into `dir`; calls back on the main
/// thread with its path, or nil if there is no frame yet.
- (void)writeJPEGInto:(NSString*)dir done:(void (^)(NSString* _Nullable path))done;

/// Starts streaming the device into a registered texture; returns its id.
- (int64_t)startDevice:(nullable AVCaptureDevice*)device;
- (void)stop;

/// Engine callback (raster thread): fill `out` with the latest frame.
- (BOOL)copyFrameForTexture:(int64_t)textureId
                      width:(size_t)width
                     height:(size_t)height
                         to:(FlutterMetalExternalTexture*)out;
@end

NS_ASSUME_NONNULL_END
