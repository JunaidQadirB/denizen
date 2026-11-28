#import "AOMCameraX.h"

#import "AOMCamera.h"
#import "AOMChannels.h"
#import "AOMCodec.h"

// Wire contract: camera_android_camerax 0.7.6+2 (Pigeon 27.3.2). Host-made
// objects get ids from 65536 up and are announced on
// <Class>.pigeon_newInstance, children before parents, before any reply
// that references them. Replies are [value]; errors are [code, msg, details].
static NSString* const kPrefix = @"dev.flutter.pigeon.camera_android_camerax.";

enum { kTagRef = 128, kTagLiveDataType = 132, kTagLensFacing = 135 };
enum { kLensFront = 0, kLensBack = 1, kLensExternal = 2 };

static AOMCustomValue* ref(int64_t ident) {
  AOMCustomValue* v = [AOMCustomValue new];
  v.tag = kTagRef;
  v.value = @(ident);
  return v;
}

static AOMCustomValue* enumValue(uint8_t tag, NSInteger index) {
  AOMCustomValue* v = [AOMCustomValue new];
  v.tag = tag;
  v.value = @(index);
  return v;
}

static NSData* ok(id value) { return [AOMStandardCodec encode:@[ value ?: [NSNull null] ]]; }
static NSData* fail(NSString* code, NSString* msg) {
  return [AOMStandardCodec encode:@[ code, msg ?: [NSNull null], [NSNull null] ]];
}

@implementation AOMCameraX {
  __weak AOMChannels* _channels;
  int64_t _nextId;
  int64_t _provider, _cameraInfo, _camera, _liveData;
}

- (instancetype)initWithChannels:(AOMChannels*)channels {
  if ((self = [super init])) {
    _channels = channels;
    [self reset];
  }
  return self;
}

- (void)reset {
  _nextId = 65536;
  _provider = _cameraInfo = _camera = _liveData = 0;
}

+ (BOOL)handles:(NSString*)channel {
  return [channel hasPrefix:kPrefix];
}

/// Announces a host-created instance and returns its id.
- (int64_t)announce:(NSString*)cls fields:(NSArray*)fields {
  int64_t ident = _nextId++;
  NSMutableArray* args = [NSMutableArray arrayWithObject:@(ident)];
  [args addObjectsFromArray:fields];
  [_channels send:[NSString stringWithFormat:@"%@%@.pigeon_newInstance", kPrefix, cls]
             data:[AOMStandardCodec encode:args]];
  return ident;
}

- (void)reply:(const FlutterPlatformMessageResponseHandle*)h data:(NSData*)data {
  if (h) FlutterEngineSendPlatformMessageResponse(_channels.engine, h, data.bytes, data.length);
}

/// Width and height of the preview as CameraX would report them: the
/// spec's trick is portrait numbers (h x w) for an upright landscape frame,
/// with PORTRAIT_UP and display rotation 0, so nothing gets rotated.
- (NSArray*)previewSize {
  AOMCamera* cam = AOMCamera.shared;
  int32_t w = cam.width ?: 1280, h = cam.height ?: 720;
  return @[ @(h), @(w) ];
}

- (void)handle:(NSString*)channel data:(NSData*)__unused data reply:(const FlutterPlatformMessageResponseHandle*)h {
  NSString* name = [channel substringFromIndex:kPrefix.length];  // Class.method
  if ([name isEqualToString:@"PigeonInternalInstanceManager.clear"]) {
    [self reset];
    [self reply:h data:ok(nil)];
  } else if ([name isEqualToString:@"ProcessCameraProvider.getInstance"]) {
    if (!_provider) _provider = [self announce:@"ProcessCameraProvider" fields:@[]];
    [self reply:h data:ok(ref(_provider))];
  } else if ([name isEqualToString:@"ProcessCameraProvider.getAvailableCameraInfos"]) {
    if ([AOMCamera devices].count == 0) {
      [self reply:h data:ok(@[])];
      return;
    }
    if (!_cameraInfo) {
      int64_t range = [self announce:@"CameraIntegerRange" fields:@[ @0, @0 ]];
      int64_t exposure = [self announce:@"ExposureState" fields:@[ ref(range), @(0.0) ]];
      // The Mac's built-in camera faces the user: Android's "front".
      _cameraInfo = [self announce:@"CameraInfo" fields:@[ @0, enumValue(kTagLensFacing, kLensFront), ref(exposure) ]];
    }
    [self reply:h data:ok(@[ ref(_cameraInfo) ])];
  } else if ([name isEqualToString:@"Camera2CameraInfo.getCameraId"]) {
    [self reply:h data:ok(@"0")];
  } else if ([name isEqualToString:@"SystemServicesManager.requestCameraPermissions"]) {
    [AOMCamera requestAccess:^(BOOL granted) {
      if (granted) {
        [self reply:h data:ok(nil)];
      } else {
        int64_t err = [self announce:@"CameraPermissionsError"
                              fields:@[ @"CameraAccessDenied", @"Camera access permission was denied." ]];
        [self reply:h data:ok(ref(err))];
      }
    }];
  } else if ([name isEqualToString:@"Preview.setSurfaceProvider"]) {
    [self reply:h data:ok(@(AOMCamera.shared.textureId))];
  } else if ([name isEqualToString:@"DeviceOrientationManager.getDefaultDisplayRotation"]) {
    [self reply:h data:ok(@0)];
  } else if ([name isEqualToString:@"DeviceOrientationManager.getUiOrientation"]) {
    [self reply:h data:ok(@"PORTRAIT_UP")];
  } else if ([name isEqualToString:@"Preview.surfaceProducerHandlesCropAndRotation"]) {
    [self reply:h data:ok(@YES)];
  } else if ([name isEqualToString:@"ProcessCameraProvider.bindToLifecycle"]) {
    if ([AOMCamera.shared startDevice:nil] < 0) {
      [self reply:h data:fail(@"CameraUnavailable", @"No usable camera on this Mac")];
      return;
    }
    if (!_camera) {
      int64_t control = [self announce:@"CameraControl" fields:@[]];
      _camera = [self announce:@"Camera" fields:@[ ref(control) ]];
    }
    [self reply:h data:ok(ref(_camera))];
  } else if ([name isEqualToString:@"Camera.getCameraInfo"]) {
    [self reply:h data:ok(ref(_cameraInfo))];
  } else if ([name isEqualToString:@"CameraInfo.getCameraState"]) {
    if (!_liveData) _liveData = [self announce:@"LiveData" fields:@[ enumValue(kTagLiveDataType, 0) ]];
    [self reply:h data:ok(ref(_liveData))];
  } else if ([name isEqualToString:@"Preview.getResolutionInfo"]) {
    NSArray* size = [self previewSize];
    int64_t cameraSize = [self announce:@"CameraSize" fields:size];
    int64_t info = [self announce:@"ResolutionInfo" fields:@[ ref(cameraSize) ]];
    [self reply:h data:ok(ref(info))];
  } else if ([name isEqualToString:@"ProcessCameraProvider.isBound"]) {
    // Every use case is bound by the one bindToLifecycle call.
    [self reply:h data:ok(_camera ? @YES : @NO)];
  } else if ([name isEqualToString:@"ImageCapture.takePicture"]) {
    NSString* dir = [_channels.dataDir stringByAppendingPathComponent:@"cache"];
    [AOMCamera.shared writeJPEGInto:dir
                               done:^(NSString* path) {
                                 [self reply:h data:path ? ok(path) : fail(@"CaptureFailed", @"No camera frame yet")];
                               }];
  } else if ([name isEqualToString:@"SystemServicesManager.getTempFilePath"]) {
    NSString* dir = [_channels.dataDir stringByAppendingPathComponent:@"cache"];
    NSString* name = [NSString stringWithFormat:@"REC_%lld.mp4", (long long)(NSDate.date.timeIntervalSince1970 * 1000)];
    [self reply:h data:ok([dir stringByAppendingPathComponent:name])];
  } else if ([name isEqualToString:@"Preview.releaseSurfaceProvider"]) {
    [AOMCamera.shared stop];
    [self reply:h data:ok(nil)];
  } else {
    // Constructors (args[0] is the new Dart id), setters, observers,
    // unbindAll, removeStrongReference…: acknowledge.
    [self reply:h data:ok(nil)];
  }
}
@end
