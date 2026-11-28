#import "AOMVideo.h"

#import <AVFoundation/AVFoundation.h>
#import <CoreVideo/CoreVideo.h>
#import <Metal/Metal.h>

#import "AOMChannels.h"
#import "AOMCodec.h"

#pragma mark - texture registry

static NSMutableDictionary<NSNumber*, id<AOMTextureSource>>* gSources;

@implementation AOMTextures
+ (void)setSource:(id<AOMTextureSource>)source forTexture:(int64_t)textureId {
  @synchronized(self) {
    if (!gSources) gSources = [NSMutableDictionary dictionary];
    if (source) gSources[@(textureId)] = source;
    else [gSources removeObjectForKey:@(textureId)];
  }
}
+ (BOOL)copyFrameForTexture:(int64_t)textureId width:(size_t)w height:(size_t)h to:(FlutterMetalExternalTexture*)out {
  id<AOMTextureSource> s;
  @synchronized(self) {
    s = gSources[@(textureId)];
  }
  return [s copyFrameForTexture:textureId width:w height:h to:out];
}
@end

#pragma mark - one player

// Pigeon tags (video_player_android 2.13 messages.g.dart).
enum { kTagState = 130, kTagInit = 131, kTagStateEvent = 132, kTagPlayingEvent = 133, kTagIds = 138 };
enum { kStateIdle = 0, kStateBuffering = 1, kStateReady = 2, kStateEnded = 3 };

static AOMCustomValue* custom(uint8_t tag, id value) {
  AOMCustomValue* v = [AOMCustomValue new];
  v.tag = tag;
  v.value = value;
  return v;
}

@interface AOMVideoPlayer : NSObject <AOMTextureSource>
@property(nonatomic) int64_t playerId;
@property(nonatomic) int64_t textureId;
@property(nonatomic) BOOL looping;
@property(nonatomic, copy) void (^sendEvent)(id event);
@end

@implementation AOMVideoPlayer {
  AVPlayer* _player;
  AVPlayerItem* _item;
  AVPlayerItemVideoOutput* _output;
  CVMetalTextureCacheRef _cache;
  CVMetalTextureRef _inFlight;
  FLUTTER_API_SYMBOL(FlutterEngine) _engine;
  NSTimer* _timer;
  BOOL _initialized;
  id _endObserver;
}

- (instancetype)initWithURL:(NSURL*)url headers:(NSDictionary*)headers engine:(FLUTTER_API_SYMBOL(FlutterEngine))engine
                     device:(id<MTLDevice>)device {
  if ((self = [super init])) {
    _engine = engine;
    CVMetalTextureCacheCreate(kCFAllocatorDefault, NULL, device, NULL, &_cache);
    NSDictionary* opts = headers.count ? @{@"AVURLAssetHTTPHeaderFieldsKey" : headers} : nil;
    AVURLAsset* asset = [AVURLAsset URLAssetWithURL:url options:opts];
    _item = [AVPlayerItem playerItemWithAsset:asset];
    _output = [[AVPlayerItemVideoOutput alloc] initWithPixelBufferAttributes:@{
      (id)kCVPixelBufferPixelFormatTypeKey : @(kCVPixelFormatType_32BGRA),
      (id)kCVPixelBufferMetalCompatibilityKey : @YES,
    }];
    [_item addOutput:_output];
    _player = [AVPlayer playerWithPlayerItem:_item];
    [_item addObserver:self forKeyPath:@"status" options:0 context:NULL];
    __weak AOMVideoPlayer* weak = self;
    _endObserver = [NSNotificationCenter.defaultCenter addObserverForName:AVPlayerItemDidPlayToEndTimeNotification
                                                                   object:_item
                                                                    queue:NSOperationQueue.mainQueue
                                                               usingBlock:^(NSNotification* n) { [weak didEnd]; }];
    // Poll for new frames on the main run loop (60 Hz is enough for video).
    _timer = [NSTimer timerWithTimeInterval:1.0 / 60 repeats:YES block:^(NSTimer* t) { [weak tick]; }];
    [NSRunLoop.mainRunLoop addTimer:_timer forMode:NSRunLoopCommonModes];
  }
  return self;
}

- (void)observeValueForKeyPath:(NSString*)keyPath ofObject:(id)object change:(NSDictionary*)change context:(void*)context {
  dispatch_async(dispatch_get_main_queue(), ^{
    if (self->_item.status == AVPlayerItemStatusReadyToPlay && !self->_initialized) {
      self->_initialized = YES;
      CGSize size = self->_item.presentationSize;  // display size, rotation applied
      int64_t duration = CMTIME_IS_NUMERIC(self->_item.duration) ? (int64_t)(CMTimeGetSeconds(self->_item.duration) * 1000) : 0;
      self.sendEvent(custom(kTagInit, @[ @(duration), @((int64_t)size.width), @((int64_t)size.height), @0 ]));
      self.sendEvent(custom(kTagStateEvent, @[ custom(kTagState, @(kStateReady)) ]));
    } else if (self->_item.status == AVPlayerItemStatusFailed) {
      NSLog(@"[aom] video failed: %@", self->_item.error);
    }
  });
}

- (void)didEnd {
  if (self.looping) {
    [_player seekToTime:kCMTimeZero];
    [_player play];
    return;
  }
  self.sendEvent(custom(kTagStateEvent, @[ custom(kTagState, @(kStateEnded)) ]));
  self.sendEvent(custom(kTagPlayingEvent, @[ @NO ]));
}

- (void)tick {
  CMTime t = [_output itemTimeForHostTime:CACurrentMediaTime()];
  if ([_output hasNewPixelBufferForItemTime:t] && _engine) {
    FlutterEngineMarkExternalTextureFrameAvailable(_engine, self.textureId);
  }
}

- (BOOL)copyFrameForTexture:(int64_t)textureId width:(size_t)w height:(size_t)h to:(FlutterMetalExternalTexture*)out {
  CMTime t = [_output itemTimeForHostTime:CACurrentMediaTime()];
  CVPixelBufferRef pb = [_output copyPixelBufferForItemTime:t itemTimeForDisplay:NULL];
  if (!pb) return _inFlight != NULL ? [self fill:out] : NO;
  CVMetalTextureRef mt = NULL;
  CVMetalTextureCacheCreateTextureFromImage(kCFAllocatorDefault, _cache, pb, NULL, MTLPixelFormatBGRA8Unorm,
                                            CVPixelBufferGetWidth(pb), CVPixelBufferGetHeight(pb), 0, &mt);
  CVPixelBufferRelease(pb);
  if (!mt) return NO;
  if (_inFlight) CFRelease(_inFlight);
  _inFlight = mt;
  return [self fill:out];
}

- (BOOL)fill:(FlutterMetalExternalTexture*)out {
  static FlutterMetalTextureHandle handles[1];
  id<MTLTexture> tex = CVMetalTextureGetTexture(_inFlight);
  handles[0] = (__bridge FlutterMetalTextureHandle)tex;
  out->struct_size = sizeof(FlutterMetalExternalTexture);
  out->width = tex.width;
  out->height = tex.height;
  out->pixel_format = kRGBA;
  out->num_textures = 1;
  out->textures = handles;
  return YES;
}

- (void)play {
  [_player play];
  self.sendEvent(custom(kTagPlayingEvent, @[ @YES ]));
}
- (void)pause {
  [_player pause];
  self.sendEvent(custom(kTagPlayingEvent, @[ @NO ]));
}
- (void)setVolume:(double)v { _player.volume = (float)v; }
- (void)setSpeed:(double)s { _player.defaultRate = (float)s; if (_player.rate > 0) _player.rate = (float)s; }
- (void)seekTo:(int64_t)ms { [_player seekToTime:CMTimeMake(ms, 1000) toleranceBefore:kCMTimeZero toleranceAfter:kCMTimeZero]; }
- (int64_t)position { return (int64_t)(CMTimeGetSeconds(_player.currentTime) * 1000); }
- (int64_t)buffered {
  CMTimeRange r = [_item.loadedTimeRanges.lastObject CMTimeRangeValue];
  return (int64_t)(CMTimeGetSeconds(CMTimeRangeGetEnd(r)) * 1000);
}

- (void)dispose {
  [_timer invalidate];
  [_player pause];
  [_item removeObserver:self forKeyPath:@"status"];
  [NSNotificationCenter.defaultCenter removeObserver:_endObserver];
  if (_inFlight) CFRelease(_inFlight);
  _inFlight = NULL;
  if (_engine) FlutterEngineUnregisterExternalTexture(_engine, self.textureId);
  [AOMTextures setSource:nil forTexture:self.textureId];
}
@end

#pragma mark - plugin

static NSString* const kPrefix = @"dev.flutter.pigeon.video_player_android.";

@implementation AOMVideo {
  __weak AOMChannels* _channels;
  id<MTLDevice> _device;
  NSMutableDictionary<NSNumber*, AOMVideoPlayer*>* _players;
  int64_t _nextId;
}

- (instancetype)initWithChannels:(AOMChannels*)channels device:(id)device {
  if ((self = [super init])) {
    _channels = channels;
    _device = device ?: MTLCreateSystemDefaultDevice();
    _players = [NSMutableDictionary dictionary];
    _nextId = 100;  // texture ids below 100 are the camera's
  }
  return self;
}

+ (BOOL)handles:(NSString*)channel {
  return [channel hasPrefix:kPrefix];
}

static NSData* ok(id v) { return [AOMStandardCodec encode:@[ v ?: [NSNull null] ]]; }
static NSData* err(NSString* code, NSString* msg) { return [AOMStandardCodec encode:@[ code, msg ?: [NSNull null], [NSNull null] ]]; }

- (NSURL*)urlFor:(NSString*)uri {
  if ([uri hasPrefix:@"asset:///"]) {
    // asset:///flutter_assets/<key> -> unpacked flutter_assets/<key>
    NSString* key = [uri substringFromIndex:9];
    if ([key hasPrefix:@"flutter_assets/"]) key = [key substringFromIndex:15];
    return [NSURL fileURLWithPath:[_channels.assetsDir stringByAppendingPathComponent:key]];
  }
  if ([uri hasPrefix:@"/"]) return [NSURL fileURLWithPath:uri];
  return [NSURL URLWithString:uri];
}

- (void)handle:(NSString*)channel data:(NSData*)data reply:(const FlutterPlatformMessageResponseHandle*)h {
  NSArray* parts = [[channel substringFromIndex:kPrefix.length] componentsSeparatedByString:@"."];
  NSString* api = parts.count > 0 ? parts[0] : @"";
  NSString* method = parts.count > 1 ? parts[1] : @"";
  NSNumber* suffix = parts.count > 2 ? @([parts[2] longLongValue]) : nil;
  id decoded = [AOMStandardCodec decode:data];
  NSArray* args = [decoded isKindOfClass:[NSArray class]] ? decoded : @[];
  NSData* out = ok(nil);

  if ([api isEqualToString:@"VideoEventChannel"]) {
    // EventChannel listen/cancel arrive as standard method calls.
    out = [AOMMethodCodec encodeStandardSuccess:nil];
  } else if ([api isEqualToString:@"AndroidVideoPlayerApi"]) {
    if ([method isEqualToString:@"createForTextureView"]) {
      AOMCustomValue* options = args.count ? args[0] : nil;
      NSArray* f = [options.value isKindOfClass:[NSArray class]] ? options.value : @[];
      NSString* uri = f.count ? f[0] : nil;
      NSDictionary* headers = f.count > 2 && [f[2] isKindOfClass:[NSDictionary class]] ? f[2] : nil;
      NSURL* url = [uri isKindOfClass:[NSString class]] ? [self urlFor:uri] : nil;
      if (!url) {
        out = err(@"video", @"Unsupported video source");
      } else {
        int64_t ident = _nextId++;
        AOMVideoPlayer* p = [[AOMVideoPlayer alloc] initWithURL:url headers:headers engine:_channels.engine device:_device];
        p.playerId = ident;
        p.textureId = ident;
        __weak AOMChannels* ch = _channels;
        NSString* events = [NSString stringWithFormat:@"%@VideoEventChannel.videoEvents.%lld", kPrefix, ident];
        p.sendEvent = ^(id event) { [ch send:events data:[AOMMethodCodec encodeStandardSuccess:event]]; };
        _players[@(ident)] = p;
        [AOMTextures setSource:p forTexture:ident];
        FlutterEngineRegisterExternalTexture(_channels.engine, ident);
        out = ok(custom(kTagIds, @[ @(ident), @(ident) ]));
      }
    } else if ([method isEqualToString:@"createForPlatformView"]) {
      out = err(@"unsupported", @"Platform-view video isn't supported on apk-on-mac; use texture view");
    } else if ([method isEqualToString:@"dispose"]) {
      NSNumber* ident = args.count ? args[0] : nil;
      [_players[ident] dispose];
      if (ident) [_players removeObjectForKey:ident];
    } else if ([method isEqualToString:@"getLookupKeyForAsset"]) {
      NSString* asset = args.count ? args[0] : @"";
      NSString* package = args.count > 1 && args[1] != [NSNull null] ? args[1] : nil;
      out = ok(package ? [NSString stringWithFormat:@"flutter_assets/packages/%@/%@", package, asset]
                       : [@"flutter_assets/" stringByAppendingString:asset]);
    }
    // initialize, setMixWithOthers: nothing to do.
  } else if ([api isEqualToString:@"VideoPlayerInstanceApi"]) {
    AOMVideoPlayer* p = _players[suffix];
    double arg = args.count && [args[0] isKindOfClass:[NSNumber class]] ? [args[0] doubleValue] : 0;
    if (!p) out = err(@"video", @"No such player");
    else if ([method isEqualToString:@"play"]) [p play];
    else if ([method isEqualToString:@"pause"]) [p pause];
    else if ([method isEqualToString:@"setLooping"]) p.looping = arg != 0;
    else if ([method isEqualToString:@"setVolume"]) [p setVolume:arg];
    else if ([method isEqualToString:@"setPlaybackSpeed"]) [p setSpeed:arg];
    else if ([method isEqualToString:@"seekTo"]) [p seekTo:(int64_t)arg];
    else if ([method isEqualToString:@"getCurrentPosition"]) out = ok(@([p position]));
    else if ([method isEqualToString:@"getBufferedPosition"]) out = ok(@([p buffered]));
    else if ([method hasPrefix:@"get"] && [method hasSuffix:@"Tracks"]) out = ok(@[]);
  }
  if (h) FlutterEngineSendPlatformMessageResponse(_channels.engine, h, out.bytes, out.length);
}
@end
