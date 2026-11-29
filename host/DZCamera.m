#import "DZCamera.h"
#import "DZVideo.h"

#import <CoreVideo/CoreVideo.h>
#import <os/lock.h>
#import <CoreImage/CoreImage.h>
#import <ImageIO/ImageIO.h>
#import <UniformTypeIdentifiers/UniformTypeIdentifiers.h>

@interface DZCamera () <AVCaptureVideoDataOutputSampleBufferDelegate>
@end

@implementation DZCamera {
  FLUTTER_API_SYMBOL(FlutterEngine) _engine;
  id<MTLDevice> _device;
  CVMetalTextureCacheRef _cache;
  AVCaptureSession* _session;
  dispatch_queue_t _queue;
  os_unfair_lock _lock;
  CVPixelBufferRef _latest;      // guarded by _lock
  CVMetalTextureRef _inFlight;   // kept alive while the engine samples it
  id<MTLTexture> _inFlightTexture;
  BOOL _registered;
}

+ (instancetype)shared {
  static DZCamera* camera;
  static dispatch_once_t once;
  dispatch_once(&once, ^{ camera = [DZCamera new]; });
  return camera;
}

- (instancetype)init {
  if ((self = [super init])) {
    _lock = OS_UNFAIR_LOCK_INIT;
    _queue = dispatch_queue_create("denizen.camera", DISPATCH_QUEUE_SERIAL);
    _textureId = 1;
  }
  return self;
}

- (void)attachEngine:(FLUTTER_API_SYMBOL(FlutterEngine))engine device:(id<MTLDevice>)device {
  _engine = engine;
  _device = device;
  CVMetalTextureCacheCreate(kCFAllocatorDefault, NULL, device, NULL, &_cache);
  [DZTextures setSource:(id<DZTextureSource>)self forTexture:_textureId];
}

+ (NSArray<AVCaptureDevice*>*)devices {
  AVCaptureDeviceDiscoverySession* s = [AVCaptureDeviceDiscoverySession
      discoverySessionWithDeviceTypes:@[ AVCaptureDeviceTypeBuiltInWideAngleCamera, AVCaptureDeviceTypeExternal,
                                         AVCaptureDeviceTypeContinuityCamera ]
                            mediaType:AVMediaTypeVideo
                             position:AVCaptureDevicePositionUnspecified];
  // Built-in first, then Continuity (iPhone), then external; virtual cameras
  // (OBS etc.) last, since they are often idle and send no frames.
  NSArray* rank = @[ AVCaptureDeviceTypeBuiltInWideAngleCamera, AVCaptureDeviceTypeContinuityCamera, AVCaptureDeviceTypeExternal ];
  return [s.devices sortedArrayUsingComparator:^NSComparisonResult(AVCaptureDevice* a, AVCaptureDevice* b) {
    BOOL va = [a.localizedName.lowercaseString containsString:@"virtual"], vb = [b.localizedName.lowercaseString containsString:@"virtual"];
    if (va != vb) return va ? NSOrderedDescending : NSOrderedAscending;
    NSUInteger ia = [rank indexOfObject:a.deviceType], ib = [rank indexOfObject:b.deviceType];
    return ia < ib ? NSOrderedAscending : ia > ib ? NSOrderedDescending : NSOrderedSame;
  }];
}

+ (void)requestAccess:(void (^)(BOOL))done {
  AVAuthorizationStatus st = [AVCaptureDevice authorizationStatusForMediaType:AVMediaTypeVideo];
  if (st == AVAuthorizationStatusAuthorized) {
    done(YES);
    return;
  }
  if (st != AVAuthorizationStatusNotDetermined) {
    done(NO);
    return;
  }
  [AVCaptureDevice requestAccessForMediaType:AVMediaTypeVideo
                           completionHandler:^(BOOL granted) {
                             dispatch_async(dispatch_get_main_queue(), ^{ done(granted); });
                           }];
}

- (int64_t)startDevice:(AVCaptureDevice*)device {
  if (_session) return _textureId;
  device = device ?: [DZCamera devices].firstObject ?: [AVCaptureDevice defaultDeviceWithMediaType:AVMediaTypeVideo];
  if (!device) {
    NSLog(@"[denizen] camera: no capture device");
    return -1;
  }
  NSError* err = nil;
  AVCaptureDeviceInput* input = [AVCaptureDeviceInput deviceInputWithDevice:device error:&err];
  if (!input) {
    NSLog(@"[denizen] camera: %@", err);
    return -1;
  }
  AVCaptureVideoDataOutput* output = [AVCaptureVideoDataOutput new];
  output.videoSettings = @{
    (id)kCVPixelBufferPixelFormatTypeKey : @(kCVPixelFormatType_32BGRA),
    (id)kCVPixelBufferMetalCompatibilityKey : @YES,
  };
  output.alwaysDiscardsLateVideoFrames = YES;
  [output setSampleBufferDelegate:self queue:_queue];

  AVCaptureSession* session = [AVCaptureSession new];
  session.sessionPreset = AVCaptureSessionPreset1280x720;
  if (![session canAddInput:input] || ![session canAddOutput:output]) {
    NSLog(@"[denizen] camera: session rejected input/output");
    return -1;
  }
  [session addInput:input];
  [session addOutput:output];

  CMVideoDimensions dims = CMVideoFormatDescriptionGetDimensions(device.activeFormat.formatDescription);
  _width = dims.width ?: 1280;
  _height = dims.height ?: 720;
  if (!_registered && _engine) {
    FlutterEngineRegisterExternalTexture(_engine, _textureId);
    _registered = YES;
  }
  _session = session;
  dispatch_async(_queue, ^{ [session startRunning]; });
  _running = YES;
  NSLog(@"[denizen] camera: started %@ %dx%d -> texture %lld", device.localizedName, _width, _height, _textureId);
  return _textureId;
}

- (void)writeJPEGInto:(NSString*)dir done:(void (^)(NSString*))done {
  os_unfair_lock_lock(&_lock);
  CVPixelBufferRef pb = _latest ? CVPixelBufferRetain(_latest) : NULL;
  os_unfair_lock_unlock(&_lock);
  if (!pb) {
    done(nil);
    return;
  }
  dispatch_async(dispatch_get_global_queue(QOS_CLASS_USER_INITIATED, 0), ^{
    CIImage* image = [CIImage imageWithCVPixelBuffer:pb];
    CVPixelBufferRelease(pb);
    CGImageRef cg = [[CIContext contextWithOptions:nil] createCGImage:image fromRect:image.extent];
    NSString* name = [NSString stringWithFormat:@"CAP_%lld.jpg", (long long)(NSDate.date.timeIntervalSince1970 * 1000)];
    NSString* path = [dir stringByAppendingPathComponent:name];
    [NSFileManager.defaultManager createDirectoryAtPath:dir withIntermediateDirectories:YES attributes:nil error:nil];
    CGImageDestinationRef dest = CGImageDestinationCreateWithURL((__bridge CFURLRef)[NSURL fileURLWithPath:path],
                                                                 (__bridge CFStringRef)UTTypeJPEG.identifier, 1, NULL);
    BOOL ok = NO;
    if (dest && cg) {
      CGImageDestinationAddImage(dest, cg, (__bridge CFDictionaryRef)@{(id)kCGImageDestinationLossyCompressionQuality : @0.9});
      ok = CGImageDestinationFinalize(dest);
    }
    if (dest) CFRelease(dest);
    if (cg) CGImageRelease(cg);
    dispatch_async(dispatch_get_main_queue(), ^{ done(ok ? path : nil); });
  });
}

- (void)stop {
  AVCaptureSession* s = _session;
  _session = nil;
  _running = NO;
  dispatch_async(_queue, ^{ [s stopRunning]; });
}

- (void)captureOutput:(AVCaptureOutput*)output
    didOutputSampleBuffer:(CMSampleBufferRef)sampleBuffer
           fromConnection:(AVCaptureConnection*)connection {
  CVPixelBufferRef pb = CMSampleBufferGetImageBuffer(sampleBuffer);
  if (!pb) return;
  CVPixelBufferRetain(pb);
  os_unfair_lock_lock(&_lock);
  CVPixelBufferRef old = _latest;
  _latest = pb;
  os_unfair_lock_unlock(&_lock);
  if (old) CVPixelBufferRelease(old);
  _width = (int32_t)CVPixelBufferGetWidth(pb);
  _height = (int32_t)CVPixelBufferGetHeight(pb);
  static int frames;
  if (++frames == 1 || frames == 60) NSLog(@"[denizen] camera: frame %d (%dx%d)", frames, _width, _height);
  if (_engine) FlutterEngineMarkExternalTextureFrameAvailable(_engine, _textureId);
}

- (BOOL)copyFrameForTexture:(int64_t)textureId
                      width:(size_t)width
                     height:(size_t)height
                         to:(FlutterMetalExternalTexture*)out {
  if (textureId != _textureId || !_cache) return NO;
  os_unfair_lock_lock(&_lock);
  CVPixelBufferRef pb = _latest ? CVPixelBufferRetain(_latest) : NULL;
  os_unfair_lock_unlock(&_lock);
  if (!pb) return NO;

  size_t w = CVPixelBufferGetWidth(pb), h = CVPixelBufferGetHeight(pb);
  CVMetalTextureRef mt = NULL;
  CVReturn r = CVMetalTextureCacheCreateTextureFromImage(kCFAllocatorDefault, _cache, pb, NULL,
                                                         MTLPixelFormatBGRA8Unorm, w, h, 0, &mt);
  CVPixelBufferRelease(pb);
  if (r != kCVReturnSuccess || !mt) return NO;
  static BOOL logged;
  if (!logged) { logged = YES; NSLog(@"[denizen] camera: engine sampled first frame %zux%zu", w, h); }

  // Keep this frame's texture alive until the next callback replaces it.
  if (_inFlight) CFRelease(_inFlight);
  _inFlight = mt;
  _inFlightTexture = CVMetalTextureGetTexture(mt);
  static FlutterMetalTextureHandle handles[1];
  handles[0] = (__bridge FlutterMetalTextureHandle)_inFlightTexture;

  out->struct_size = sizeof(FlutterMetalExternalTexture);
  out->width = w;
  out->height = h;
  out->pixel_format = kRGBA;
  out->num_textures = 1;
  out->textures = handles;
  CVMetalTextureCacheFlush(_cache, 0);
  return YES;
}
@end
