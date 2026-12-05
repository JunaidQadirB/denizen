#import "DZRecorder.h"

#import <AVFoundation/AVFoundation.h>
#import <CoreText/CoreText.h>
#import <CoreVideo/CoreVideo.h>
#import <ImageIO/ImageIO.h>
#include <sys/stat.h>

static const double kRecordFps = 30;

@implementation DZRecorder {
  id<MTLDevice> _device;
  CVMetalTextureCacheRef _cache;
  dispatch_queue_t _queue;  // writer state lives here
  AVAssetWriter* _writer;
  AVAssetWriterInput* _input;
  AVAssetWriterInputPixelBufferAdaptor* _adaptor;
  NSString* _path;
  CFTimeInterval _start;
  CMTime _lastTime;
  CVPixelBufferRef _lastFrame;  // repeated at stop, so a still ending keeps its length
  CVPixelBufferRef _pending;    // newest frame of the current 1/30 s slot, not yet written
  CMTime _pendingTime;
  long _pendingSlot;
  BOOL _recording;
  NSString* _snapPath;  // "snap <path>": the next presented frame, as PNG
  _Atomic double _lastPresent;  // CACurrentMediaTime of the latest presented frame
  // DENIZEN_KEEP_FRAMES=1 (`denizen test`): a frame every 0.2 s is kept, the last kRing of
  // them, so "before <ms>" can show the screen as it was when a test failed: by the time
  // the failure is reported, flutter_test has already cleared the screen.
  BOOL _keep;
  CVPixelBufferRef _ring[5];
  CVMetalTextureRef _ringTex[5];
  double _ringTime[5];  // when presented; 0 while empty or being rewritten (read on _queue)
  int _ringNext;
  double _lastKept;
}

static const int kRing = 5;

- (instancetype)initWithDevice:(id<MTLDevice>)device {
  if ((self = [super init])) {
    _device = device;
    _queue = dispatch_queue_create("denizen.recorder", DISPATCH_QUEUE_SERIAL);
    CVMetalTextureCacheCreate(NULL, NULL, device, NULL, &_cache);
    _pixelRatio = 2.625;
    const char* keep = getenv("DENIZEN_KEEP_FRAMES");
    _keep = keep != NULL && *keep != 0 && strcmp(keep, "0") != 0;
  }
  return self;
}

#pragma mark - control

- (void)listenOnControlFile:(NSString*)path {
  struct stat st;
  if (stat(path.fileSystemRepresentation, &st) != 0) mkfifo(path.fileSystemRepresentation, 0600);
  [NSThread detachNewThreadWithBlock:^{
    for (;;) {  // reopen after each writer closes its end
      FILE* f = fopen(path.fileSystemRepresentation, "r");
      if (!f) return;
      char line[4096];
      while (fgets(line, sizeof line, f)) {
        NSString* cmd = [[NSString stringWithUTF8String:line]
            stringByTrimmingCharactersInSet:NSCharacterSet.whitespaceAndNewlineCharacterSet];
        if ([cmd hasPrefix:@"start "]) {
          [self startTo:[cmd substringFromIndex:6]];
        } else if ([cmd isEqualToString:@"stop"]) {
          [self stop];
        } else if ([cmd hasPrefix:@"snap "]) {
          NSString* p = [cmd substringFromIndex:5];
          dispatch_sync(self->_queue, ^{ self->_snapPath = p; });
          if (self.requestFrame) dispatch_async(dispatch_get_main_queue(), self.requestFrame);
        } else if ([cmd hasPrefix:@"before "]) {
          // "before <ms> <path.png>": the newest kept frame presented at least <ms> ago.
          NSString* rest = [cmd substringFromIndex:7];
          NSRange sp = [rest rangeOfString:@" "];
          if (sp.location != NSNotFound) {
            double cutoff = CACurrentMediaTime() - [rest substringToIndex:sp.location].doubleValue / 1000.0;
            [self writeKeptBefore:cutoff to:[rest substringFromIndex:sp.location + 1]];
          }
        } else if ([cmd hasPrefix:@"settle "]) {
          // "settle <ms> [path.png]": block until no frame has been presented for <ms>
          // (at most 10 s), so a capture doesn't catch an animation mid-way; then snap.
          NSArray* parts = [[cmd substringFromIndex:7] componentsSeparatedByString:@" "];
          double quiet = MAX([parts[0] doubleValue], 1) / 1000.0;
          CFTimeInterval began = CACurrentMediaTime();
          while (CACurrentMediaTime() - self->_lastPresent < quiet && CACurrentMediaTime() - began < 10) usleep(10000);
          double waited = (CACurrentMediaTime() - began) * 1000;
          BOOL timedOut = CACurrentMediaTime() - self->_lastPresent < quiet;
          fprintf(stderr, "[denizen] %s after %.0f ms\n", timedOut ? "still animating" : "settled", waited);
          if (parts.count > 1) {
            NSString* p = [[parts subarrayWithRange:NSMakeRange(1, parts.count - 1)] componentsJoinedByString:@" "];
            dispatch_sync(self->_queue, ^{ self->_snapPath = p; });
            if (self.requestFrame) dispatch_async(dispatch_get_main_queue(), self.requestFrame);
          }
        }
      }
      fclose(f);
    }
  }];
}

- (void)startTo:(NSString*)path {
  dispatch_sync(_queue, ^{
    [self finishLocked];
    self->_path = path;
    self->_recording = YES;  // the writer opens on the first frame, which knows the size
    self->_start = 0;
  });
  if (self.requestFrame) dispatch_async(dispatch_get_main_queue(), self.requestFrame);
}

- (void)stop {
  dispatch_sync(_queue, ^{ [self finishLocked]; });
}

#pragma mark - frames

- (void)keepTexture:(id<MTLTexture>)texture commandBuffer:(id<MTLCommandBuffer>)cb at:(double)now {
  int i = _ringNext;
  _ringNext = (i + 1) % kRing;
  dispatch_sync(_queue, ^{ self->_ringTime[i] = 0; });  // a reader skips it until the copy lands
  size_t w = texture.width, h = texture.height;
  if (!_ring[i] || CVPixelBufferGetWidth(_ring[i]) != w || CVPixelBufferGetHeight(_ring[i]) != h) {
    if (_ringTex[i]) CFRelease(_ringTex[i]);
    if (_ring[i]) CVPixelBufferRelease(_ring[i]);
    _ring[i] = NULL;
    _ringTex[i] = NULL;
    NSDictionary* attrs = @{
      (id)kCVPixelBufferMetalCompatibilityKey : @YES,
      (id)kCVPixelBufferIOSurfacePropertiesKey : @{},
    };
    if (CVPixelBufferCreate(NULL, w, h, kCVPixelFormatType_32BGRA, (__bridge CFDictionaryRef)attrs, &_ring[i]) != kCVReturnSuccess) return;
    CVMetalTextureCacheCreateTextureFromImage(NULL, _cache, _ring[i], NULL, MTLPixelFormatBGRA8Unorm, w, h, 0, &_ringTex[i]);
  }
  id<MTLTexture> dst = _ringTex[i] ? CVMetalTextureGetTexture(_ringTex[i]) : nil;
  if (!dst) return;
  id<MTLBlitCommandEncoder> blit = [cb blitCommandEncoder];
  [blit copyFromTexture:texture sourceSlice:0 sourceLevel:0 sourceOrigin:MTLOriginMake(0, 0, 0)
             sourceSize:MTLSizeMake(w, h, 1) toTexture:dst destinationSlice:0 destinationLevel:0
      destinationOrigin:MTLOriginMake(0, 0, 0)];
  [blit endEncoding];
  [cb addCompletedHandler:^(id<MTLCommandBuffer> done) {
    dispatch_async(self->_queue, ^{ self->_ringTime[i] = now; });
  }];
}

- (void)writeKeptBefore:(double)cutoff to:(NSString*)path {
  dispatch_sync(_queue, ^{
    int best = -1;
    for (int i = 0; i < kRing; i++) {
      double t = self->_ringTime[i];
      if (t > 0 && t <= cutoff && (best < 0 || t > self->_ringTime[best])) best = i;
    }
    if (best >= 0) [DZRecorder writePNG:self->_ring[best] to:path];
    fprintf(stderr, "[denizen] %s\n", best >= 0 ? "kept frame written" : "no kept frame that old");
  });
}

- (void)captureTexture:(id<MTLTexture>)texture commandBuffer:(id<MTLCommandBuffer>)cb {
  _lastPresent = CACurrentMediaTime();
  if (_keep && _lastPresent - _lastKept >= 0.2) {
    _lastKept = _lastPresent;
    [self keepTexture:texture commandBuffer:cb at:_lastPresent];
  }
  __block BOOL recording = NO;
  __block NSString* snap = nil;
  dispatch_sync(_queue, ^{
    recording = self->_recording;
    snap = self->_snapPath;
    self->_snapPath = nil;
  });
  if (!recording && !snap) return;

  size_t w = texture.width, h = texture.height;
  NSDictionary* attrs = @{
    (id)kCVPixelBufferMetalCompatibilityKey : @YES,
    (id)kCVPixelBufferIOSurfacePropertiesKey : @{},
  };
  CVPixelBufferRef pb = NULL;
  if (CVPixelBufferCreate(NULL, w, h, kCVPixelFormatType_32BGRA, (__bridge CFDictionaryRef)attrs, &pb) != kCVReturnSuccess) return;
  CVMetalTextureRef mt = NULL;
  CVMetalTextureCacheCreateTextureFromImage(NULL, _cache, pb, NULL, MTLPixelFormatBGRA8Unorm, w, h, 0, &mt);
  id<MTLTexture> dst = mt ? CVMetalTextureGetTexture(mt) : nil;
  if (!dst) {
    if (mt) CFRelease(mt);
    CVPixelBufferRelease(pb);
    return;
  }
  id<MTLBlitCommandEncoder> blit = [cb blitCommandEncoder];
  [blit copyFromTexture:texture
            sourceSlice:0
            sourceLevel:0
           sourceOrigin:MTLOriginMake(0, 0, 0)
             sourceSize:MTLSizeMake(w, h, 1)
              toTexture:dst
       destinationSlice:0
       destinationLevel:0
      destinationOrigin:MTLOriginMake(0, 0, 0)];
  [blit endEncoding];
  CFTimeInterval presented = CACurrentMediaTime();
  [cb addCompletedHandler:^(id<MTLCommandBuffer> done) {
    if (mt) CFRelease(mt);
    if (snap) [DZRecorder writePNG:pb to:snap];
    if (!recording) {
      CVPixelBufferRelease(pb);
      return;
    }
    [self paintStatusBar:pb];
    dispatch_async(self->_queue, ^{
      [self appendLocked:pb at:presented];
      CVPixelBufferRelease(pb);
    });
  }];
}

+ (void)writePNG:(CVPixelBufferRef)pb to:(NSString*)path {
  CVPixelBufferLockBaseAddress(pb, kCVPixelBufferLock_ReadOnly);
  CGColorSpaceRef cs = CGColorSpaceCreateWithName(kCGColorSpaceSRGB);
  CGContextRef ctx = CGBitmapContextCreate(CVPixelBufferGetBaseAddress(pb), CVPixelBufferGetWidth(pb),
                                           CVPixelBufferGetHeight(pb), 8, CVPixelBufferGetBytesPerRow(pb), cs,
                                           kCGImageAlphaNoneSkipFirst | kCGBitmapByteOrder32Little);
  CGImageRef img = ctx ? CGBitmapContextCreateImage(ctx) : NULL;
  CVPixelBufferUnlockBaseAddress(pb, kCVPixelBufferLock_ReadOnly);
  if (img) {
    // Written beside the target and renamed, so a reader never sees half a file.
    NSString* tmp = [path stringByAppendingString:@".part"];
    CGImageDestinationRef dst = CGImageDestinationCreateWithURL(
        (__bridge CFURLRef)[NSURL fileURLWithPath:tmp], (__bridge CFStringRef)@"public.png", 1, NULL);
    if (dst) {
      CGImageDestinationAddImage(dst, img, NULL);
      if (CGImageDestinationFinalize(dst)) rename(tmp.fileSystemRepresentation, path.fileSystemRepresentation);
      CFRelease(dst);
    }
    CGImageRelease(img);
  }
  if (ctx) CGContextRelease(ctx);
  CGColorSpaceRelease(cs);
}

- (void)appendLocked:(CVPixelBufferRef)pb at:(CFTimeInterval)t {
  if (!_recording) return;
  if (!_writer && ![self openLockedWidth:CVPixelBufferGetWidth(pb) height:CVPixelBufferGetHeight(pb)]) {
    _recording = NO;
    return;
  }
  if (_start == 0) _start = t;
  // Footage is cut at 30 fps (Note A Spend's compose.py), so more frames only grow the
  // file. Each 1/30 s slot keeps its newest frame, written when the next slot begins or
  // at stop, so a screen that goes still always ends on its true last frame.
  long slot = (long)floor((t - _start) * kRecordFps);
  if (_pending && slot != _pendingSlot) [self flushPendingLocked];
  if (_pending) CVPixelBufferRelease(_pending);
  _pending = CVPixelBufferRetain(pb);
  _pendingTime = CMTimeMakeWithSeconds(t - _start, 600);
  _pendingSlot = slot;
}

- (void)flushPendingLocked {
  if (!_pending) return;
  CVPixelBufferRef pb = _pending;
  _pending = NULL;
  [self writeLocked:pb at:_pendingTime];
  CVPixelBufferRelease(pb);
}

- (void)writeLocked:(CVPixelBufferRef)pb at:(CMTime)time {
  if (CMTIME_COMPARE_INLINE(time, <=, _lastTime) && CMTIME_IS_VALID(_lastTime)) return;
  if (!_input.readyForMoreMediaData) return;  // drop rather than block the GPU
  if ([_adaptor appendPixelBuffer:pb withPresentationTime:time]) {
    _lastTime = time;
    if (_lastFrame) CVPixelBufferRelease(_lastFrame);
    _lastFrame = CVPixelBufferRetain(pb);
  }
}

- (BOOL)openLockedWidth:(size_t)w height:(size_t)h {
  NSURL* url = [NSURL fileURLWithPath:_path];
  [NSFileManager.defaultManager removeItemAtURL:url error:nil];
  NSError* err = nil;
  _writer = [AVAssetWriter assetWriterWithURL:url fileType:AVFileTypeMPEG4 error:&err];
  if (!_writer) {
    NSLog(@"[denizen] recorder: %@", err);
    return NO;
  }
  NSDictionary* settings = @{
    AVVideoCodecKey : AVVideoCodecTypeH264,
    AVVideoWidthKey : @(w),
    AVVideoHeightKey : @(h),
    AVVideoCompressionPropertiesKey : @{AVVideoAverageBitRateKey : @(20000000)},  // as `screenrecord --bit-rate 20000000`
  };
  _input = [AVAssetWriterInput assetWriterInputWithMediaType:AVMediaTypeVideo outputSettings:settings];
  _input.expectsMediaDataInRealTime = YES;
  _adaptor = [AVAssetWriterInputPixelBufferAdaptor assetWriterInputPixelBufferAdaptorWithAssetWriterInput:_input
                                                                              sourcePixelBufferAttributes:nil];
  [_writer addInput:_input];
  [_writer startWriting];
  [_writer startSessionAtSourceTime:kCMTimeZero];
  _lastTime = kCMTimeInvalid;
  return YES;
}

- (void)finishLocked {
  if (!_recording) return;
  _recording = NO;
  if (!_writer) {
    fprintf(stderr, "[denizen] recording failed %s: no frames were presented\n", _path.UTF8String);
    return;
  }
  [self flushPendingLocked];
  // Repeat the last frame at the stop time: a take that ends on a still screen keeps its length.
  CMTime end = CMTimeMakeWithSeconds(CACurrentMediaTime() - _start, 600);
  if (_lastFrame && _input.readyForMoreMediaData && CMTIME_COMPARE_INLINE(end, >, _lastTime)) {
    [_adaptor appendPixelBuffer:_lastFrame withPresentationTime:end];
  }
  [_input markAsFinished];
  // The video ends at the stop, not one frame-gap later.
  if (CMTIME_COMPARE_INLINE(end, >, kCMTimeZero)) [_writer endSessionAtSourceTime:end];
  dispatch_semaphore_t done = dispatch_semaphore_create(0);
  NSString* path = _path;
  AVAssetWriter* writer = _writer;
  [writer finishWritingWithCompletionHandler:^{ dispatch_semaphore_signal(done); }];
  dispatch_semaphore_wait(done, DISPATCH_TIME_FOREVER);
  if (writer.status == AVAssetWriterStatusCompleted) {
    fprintf(stderr, "[denizen] recorded %s\n", path.UTF8String);
  } else {
    fprintf(stderr, "[denizen] recording failed %s: %s\n", path.UTF8String, writer.error.description.UTF8String);
  }
  if (_lastFrame) CVPixelBufferRelease(_lastFrame);
  _lastFrame = NULL;
  _writer = nil;
  _input = nil;
  _adaptor = nil;
}

#pragma mark - status bar

// Android's demo-mode status bar: the clock at the left, a full battery at the right,
// drawn over the app's own colour in its top padding (the bar is transparent edge to edge).
- (void)paintStatusBar:(CVPixelBufferRef)pb {
  if (_statusBarHeight <= 0) return;
  CVPixelBufferLockBaseAddress(pb, 0);
  size_t w = CVPixelBufferGetWidth(pb), h = CVPixelBufferGetHeight(pb);
  CGColorSpaceRef cs = CGColorSpaceCreateDeviceRGB();
  CGContextRef ctx = CGBitmapContextCreate(CVPixelBufferGetBaseAddress(pb), w, h, 8, CVPixelBufferGetBytesPerRow(pb), cs,
                                           kCGImageAlphaPremultipliedFirst | kCGBitmapByteOrder32Little);
  CGColorSpaceRelease(cs);
  if (ctx) {
    double dp = _pixelRatio, bar = _statusBarHeight;
    CGFloat ink = self.lightStatusIcons ? 1.0 : 0.27;  // Android's dark icons are a soft gray
    CGContextSetRGBFillColor(ctx, ink, ink, ink, 1);
    double mid = h - bar / 2;  // CG's origin is the bottom left
    // Clock.
    CTFontRef font = CTFontCreateUIFontForLanguage(kCTFontUIFontSystem, 14 * dp, NULL);
    CGColorRef color = CGColorCreateGenericRGB(ink, ink, ink, 1);
    NSAttributedString* text = [[NSAttributedString alloc]
        initWithString:@"9:41"
            attributes:@{(id)kCTFontAttributeName : (__bridge id)font, (id)kCTForegroundColorAttributeName : (__bridge id)color}];
    CTLineRef line = CTLineCreateWithAttributedString((CFAttributedStringRef)text);
    CGRect b = CTLineGetImageBounds(line, ctx);
    CGContextSetTextPosition(ctx, 16 * dp, mid - b.size.height / 2 - b.origin.y);
    CTLineDraw(line, ctx);
    CFRelease(line);
    CGColorRelease(color);
    CFRelease(font);
    // Battery: a full cell with its cap on top.
    double bw = 7.5 * dp, bh = 13 * dp, capW = 3.2 * dp, capH = 1.4 * dp;
    double bx = w - 16 * dp - bw, by = mid - bh / 2 - capH / 2;
    CGPathRef cell = CGPathCreateWithRoundedRect(CGRectMake(bx, by, bw, bh), 1.4 * dp, 1.4 * dp, NULL);
    CGContextAddPath(ctx, cell);
    CGContextFillPath(ctx);
    CGPathRelease(cell);
    CGContextFillRect(ctx, CGRectMake(bx + (bw - capW) / 2, by + bh, capW, capH));
    // Gesture navigation handle, over the app at the bottom edge (Android draws it there).
    double hw = 107 * dp, hh = 3 * dp;
    CGContextSetRGBFillColor(ctx, ink, ink, ink, 0.9);
    CGPathRef handle = CGPathCreateWithRoundedRect(CGRectMake((w - hw) / 2, 10.5 * dp, hw, hh), hh / 2, hh / 2, NULL);
    CGContextAddPath(ctx, handle);
    CGContextFillPath(ctx);
    CGPathRelease(handle);
    CGContextRelease(ctx);
  }
  CVPixelBufferUnlockBaseAddress(pb, 0);
}

@end
