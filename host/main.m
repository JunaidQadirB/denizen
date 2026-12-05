// denizen-host: runs a Flutter APK's Dart AOT snapshot (libapp.so) on macOS
// through the bare Flutter embedder API. No Java, no Android framework.
//
//   denizen-host --aot <libapp.so> --assets <flutter_assets> --icu <icudtl.dat>
//            --data <app data dir> [--title <name>] [--quit-after-first-frame]
//
// Built against a debug engine (runtime <rev>-debug), it runs a debug APK instead: no --aot,
// the JIT VM loads flutter_assets/kernel_blob.bin, and --engine-args "<flags>" passes engine
// switches (--vm-service-port=0, --start-paused, ...) as Android's FlutterActivity would.
#import <AppKit/AppKit.h>
#import <CoreText/CoreText.h>
#import <Metal/Metal.h>
#import <QuartzCore/QuartzCore.h>
#import <stdatomic.h>

#import "DZCamera.h"
#import "DZVideo.h"
#import "DZChannels.h"
#import "DZRecorder.h"
#import "DZCodec.h"
#import "DZKeys.h"
#import <FlutterEmbedder/FlutterEmbedder.h>

static CFTimeInterval gStart;
static double sinceStartMs(void) { return (CACurrentMediaTime() - gStart) * 1000.0; }

#pragma mark - view

@interface DZHostView : NSView <NSTextInputClient>
@property(nonatomic) FLUTTER_API_SYMBOL(FlutterEngine) engine;
@property(nonatomic, weak) DZChannels* channels;
@property(nonatomic, readonly) CAMetalLayer* metalLayer;
/// --surface WxH@ratio (pixels): fixed metrics instead of the window's; 0 = follow the window.
@property(nonatomic) double surfaceWidth, surfaceHeight, surfaceRatio;
/// --insets top,bottom (pixels): system-bar padding for a --surface.
@property(nonatomic) double insetTop, insetBottom;
- (void)sendMetrics;
- (void)keyNotHandled:(NSEvent*)event;
@end

@implementation DZHostView {
  BOOL _touchDown;
  BOOL _panning;
  double _panX, _panY, _zoom;
}

- (instancetype)initWithFrame:(NSRect)frame device:(id<MTLDevice>)device {
  if ((self = [super initWithFrame:frame])) {
    self.wantsLayer = YES;
    _metalLayer = [CAMetalLayer layer];
    _metalLayer.device = device;
    _metalLayer.pixelFormat = MTLPixelFormatBGRA8Unorm;
    _metalLayer.framebufferOnly = NO;
    _metalLayer.contentsGravity = kCAGravityTopLeft;
    _metalLayer.needsDisplayOnBoundsChange = YES;
    self.layer = _metalLayer;
    self.layerContentsRedrawPolicy = NSViewLayerContentsRedrawDuringViewResize;
  }
  return self;
}

- (BOOL)acceptsFirstResponder { return YES; }
- (BOOL)isFlipped { return YES; }

- (double)scale { return self.window.backingScaleFactor ?: 2.0; }

- (void)sendMetrics {
  if (!_engine) return;
  double s = [self scale];
  NSSize size = self.bounds.size;
  _metalLayer.contentsScale = s;
  if (_surfaceWidth > 0) {
    // --surface: a fixed phone-sized surface, whatever the window, so the app lays out
    // exactly as on that phone (recordings). Insets arrive as system-bar padding.
    _metalLayer.drawableSize = CGSizeMake(_surfaceWidth, _surfaceHeight);
    FlutterWindowMetricsEvent e = {
        .struct_size = sizeof(FlutterWindowMetricsEvent),
        .width = (size_t)_surfaceWidth,
        .height = (size_t)_surfaceHeight,
        .pixel_ratio = _surfaceRatio,
        .physical_view_inset_top = _insetTop,
        .physical_view_inset_bottom = _insetBottom,
    };
    FlutterEngineSendWindowMetricsEvent(_engine, &e);
    return;
  }
  _metalLayer.drawableSize = CGSizeMake(size.width * s, size.height * s);
  FlutterWindowMetricsEvent e = {
      .struct_size = sizeof(FlutterWindowMetricsEvent),
      .width = (size_t)(size.width * s),
      .height = (size_t)(size.height * s),
      .pixel_ratio = s,
  };
  FlutterEngineSendWindowMetricsEvent(_engine, &e);
}

- (void)setFrameSize:(NSSize)newSize {
  [super setFrameSize:newSize];
  [self sendMetrics];
}

- (void)viewDidChangeBackingProperties {
  [super viewDidChangeBackingProperties];
  [self sendMetrics];
}

// Android apps expect fingers: clicks and drags are touches, so lists
// drag-scroll and drawers swipe like on a phone.
- (void)sendTouch:(FlutterPointerPhase)phase event:(NSEvent*)event {
  if (!_engine) return;
  NSPoint p = [self convertPoint:event.locationInWindow fromView:nil];
  double s = [self scale];
  FlutterPointerEvent e = {
      .struct_size = sizeof(FlutterPointerEvent),
      .phase = phase,
      .timestamp = (size_t)(FlutterEngineGetCurrentTime() / 1000),
      .x = p.x * s,
      .y = p.y * s,
      .device = 1,
      .device_kind = kFlutterPointerDeviceKindTouch,
  };
  FlutterEngineSendPointerEvent(_engine, &e, 1);
}

- (void)mouseDown:(NSEvent*)event {
  [self.window makeFirstResponder:self];
  _touchDown = YES;
  [self sendTouch:kDown event:event];
}

- (void)mouseDragged:(NSEvent*)event {
  if (_touchDown) [self sendTouch:kMove event:event];
}

- (void)mouseUp:(NSEvent*)event {
  if (!_touchDown) return;
  _touchDown = NO;
  [self sendTouch:kUp event:event];
}

- (void)sendPointer:(FlutterPointerEvent)e {
  if (!_engine) return;
  e.struct_size = sizeof(FlutterPointerEvent);
  e.timestamp = (size_t)(FlutterEngineGetCurrentTime() / 1000);
  FlutterEngineSendPointerEvent(_engine, &e, 1);
}

- (NSPoint)physical:(NSEvent*)event {
  NSPoint p = [self convertPoint:event.locationInWindow fromView:nil];
  double s = [self scale];
  return NSMakePoint(p.x * s, p.y * s);
}

// Trackpad: two-finger scrolls become Flutter trackpad pan gestures, so the
// app applies its own scroll physics and fling (macOS momentum events are
// skipped). Mouse wheels stay discrete scroll signals.
- (void)scrollWheel:(NSEvent*)event {
  NSPoint p = [self physical:event];
  double s = [self scale];
  if (event.hasPreciseScrollingDeltas && (event.phase != NSEventPhaseNone || event.momentumPhase != NSEventPhaseNone)) {
    if (event.momentumPhase != NSEventPhaseNone) return;
    FlutterPointerEvent e = {.x = p.x, .y = p.y, .device = 3, .device_kind = kFlutterPointerDeviceKindTrackpad, .scale = 1};
    if (event.phase == NSEventPhaseBegan || event.phase == NSEventPhaseMayBegin) {
      _panX = _panY = 0;
      e.phase = kPanZoomStart;
      [self sendPointer:e];
      _panning = YES;
      return;
    }
    if (event.phase == NSEventPhaseChanged && _panning) {
      _panX += event.scrollingDeltaX * s;
      _panY += event.scrollingDeltaY * s;
      e.phase = kPanZoomUpdate;
      e.pan_x = _panX;
      e.pan_y = _panY;
      [self sendPointer:e];
      return;
    }
    if ((event.phase == NSEventPhaseEnded || event.phase == NSEventPhaseCancelled) && _panning) {
      _panning = NO;
      e.phase = kPanZoomEnd;
      [self sendPointer:e];
    }
    return;
  }
  double k = event.hasPreciseScrollingDeltas ? s : 40.0 * s;
  FlutterPointerEvent e = {
      .phase = kHover, .x = p.x, .y = p.y, .device = 2,
      .signal_kind = kFlutterPointerSignalKindScroll,
      .scroll_delta_x = -event.scrollingDeltaX * k,
      .scroll_delta_y = -event.scrollingDeltaY * k,
      .device_kind = kFlutterPointerDeviceKindMouse,
  };
  [self sendPointer:e];
}

// Pinch to zoom (maps, photos).
- (void)magnifyWithEvent:(NSEvent*)event {
  NSPoint p = [self physical:event];
  FlutterPointerEvent e = {.x = p.x, .y = p.y, .device = 4, .device_kind = kFlutterPointerDeviceKindTrackpad, .scale = 1};
  if (event.phase == NSEventPhaseBegan) {
    _zoom = 1;
    e.phase = kPanZoomStart;
  } else if (event.phase == NSEventPhaseChanged) {
    _zoom *= 1 + event.magnification;
    e.phase = kPanZoomUpdate;
    e.scale = _zoom;
  } else if (event.phase == NSEventPhaseEnded || event.phase == NSEventPhaseCancelled) {
    e.phase = kPanZoomEnd;
  } else {
    return;
  }
  [self sendPointer:e];
}

// Hover (tooltips, hover effects, cursors) as a mouse that never presses.
- (void)updateTrackingAreas {
  [super updateTrackingAreas];
  for (NSTrackingArea* t in self.trackingAreas) [self removeTrackingArea:t];
  [self addTrackingArea:[[NSTrackingArea alloc] initWithRect:self.bounds
                                                     options:NSTrackingMouseMoved | NSTrackingMouseEnteredAndExited |
                                                             NSTrackingActiveInKeyWindow | NSTrackingInVisibleRect
                                                       owner:self
                                                    userInfo:nil]];
}

- (void)mouseMoved:(NSEvent*)event {
  if (_touchDown) return;
  NSPoint p = [self physical:event];
  [self sendPointer:(FlutterPointerEvent){.phase = kHover, .x = p.x, .y = p.y, .device = 2, .device_kind = kFlutterPointerDeviceKindMouse}];
}

- (void)mouseExited:(NSEvent*)event {
  NSPoint p = [self physical:event];
  [self sendPointer:(FlutterPointerEvent){.phase = kRemove, .x = p.x, .y = p.y, .device = 2, .device_kind = kFlutterPointerDeviceKindMouse}];
}

// Right-click = long press, Android's "context" gesture.
- (void)rightMouseDown:(NSEvent*)event {
  [self.window makeFirstResponder:self];
  NSPoint p = [self physical:event];
  FlutterPointerEvent e = {.x = p.x, .y = p.y, .device = 5, .device_kind = kFlutterPointerDeviceKindTouch};
  e.phase = kDown;
  [self sendPointer:e];
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(0.6 * NSEC_PER_SEC)), dispatch_get_main_queue(), ^{
    FlutterPointerEvent up = e;
    up.phase = kUp;
    [self sendPointer:up];
  });
}

// Mouse back button (button 3) = Android Back.
- (void)otherMouseDown:(NSEvent*)event {
  if (event.buttonNumber == 3) {
    [_channels send:@"flutter/navigation" data:[DZMethodCodec encodeJSONCallMethod:@"popRoute" arguments:nil]];
  }
}

#pragma mark keyboard

// Every key goes to Flutter's keyboard first (shortcuts, focus, games).
// Keys it doesn't handle go to the macOS input system, which drives the
// focused text field through NSTextInputClient (IMEs, accents, emoji).
typedef struct {
  __unsafe_unretained DZHostView* view;
  NSEvent* __unsafe_unretained event;
} PendingKey;

static void onKeyHandled(bool handled, void* user_data) {
  NSArray* pair = CFBridgingRelease(user_data);
  DZHostView* view = pair[0];
  NSEvent* event = pair[1];
  if (!handled) dispatch_async(dispatch_get_main_queue(), ^{ [view keyNotHandled:event]; });
}

- (void)sendKey:(NSEvent*)event {
  if (!_engine) return;
  FlutterKeyEvent k;
  char character[8];
  if (!DZKeyEventFromNSEvent(event, &k, character)) return;
  void* ud = (void*)CFBridgingRetain(@[ self, event ]);
  if (FlutterEngineSendKeyEvent(_engine, &k, onKeyHandled, ud) != kSuccess) {
    CFBridgingRelease(ud);
    if (event.type == NSEventTypeKeyDown) [self keyNotHandled:event];
  }
}

- (void)keyNotHandled:(NSEvent*)event {
  if (event.type != NSEventTypeKeyDown) return;
  DZTextInput* ti = _channels.textInput;
  if ([ti handleKeyDown:event]) return;
  if (ti.active) {
    [self interpretKeyEvents:@[ event ]];
    return;
  }
  if (event.keyCode == 53) {  // Escape = Android Back
    [_channels send:@"flutter/navigation" data:[DZMethodCodec encodeJSONCallMethod:@"popRoute" arguments:nil]];
  }
}

- (void)keyDown:(NSEvent*)event { [self sendKey:event]; }
- (void)keyUp:(NSEvent*)event { [self sendKey:event]; }
- (void)flagsChanged:(NSEvent*)event { [self sendKey:event]; }

#pragma mark Edit menu

- (void)copy:(id)sender { [_channels.textInput performEditAction:@"copy"]; }
- (void)cut:(id)sender { [_channels.textInput performEditAction:@"cut"]; }
- (void)paste:(id)sender { [_channels.textInput performEditAction:@"paste"]; }
- (void)selectAll:(id)sender { [_channels.textInput performEditAction:@"selectAll"]; }
- (void)goBack:(id)sender {
  [_channels send:@"flutter/navigation" data:[DZMethodCodec encodeJSONCallMethod:@"popRoute" arguments:nil]];
}
- (BOOL)validateMenuItem:(NSMenuItem*)item {
  SEL a = item.action;
  if (a == @selector(copy:) || a == @selector(cut:) || a == @selector(paste:) || a == @selector(selectAll:))
    return _channels.textInput.active;
  return YES;
}

#pragma mark NSTextInputClient

- (void)insertText:(id)string replacementRange:(NSRange)range {
  NSString* s = [string isKindOfClass:[NSAttributedString class]] ? [string string] : string;
  [_channels.textInput insertText:s replacementRange:range];
}

- (void)setMarkedText:(id)string selectedRange:(NSRange)sel replacementRange:(NSRange)range {
  NSString* s = [string isKindOfClass:[NSAttributedString class]] ? [string string] : string;
  [_channels.textInput setMarkedText:s selectedRange:sel replacementRange:range];
}

- (void)unmarkText { [_channels.textInput unmarkText]; }
- (BOOL)hasMarkedText { return [_channels.textInput hasMarkedText]; }
- (NSRange)markedRange { return [_channels.textInput markedRange]; }
- (NSRange)selectedRange { return [_channels.textInput selectedRange]; }
- (NSArray<NSAttributedStringKey>*)validAttributesForMarkedText { return @[]; }
- (NSUInteger)characterIndexForPoint:(NSPoint)point { return NSNotFound; }

- (NSAttributedString*)attributedSubstringForProposedRange:(NSRange)range actualRange:(NSRangePointer)actual {
  NSString* text = _channels.textInput.text;
  if (range.location == NSNotFound || range.location > text.length) return nil;
  range.length = MIN(range.length, text.length - range.location);
  if (actual) *actual = range;
  return [[NSAttributedString alloc] initWithString:[text substringWithRange:range]];
}

- (NSRect)firstRectForCharacterRange:(NSRange)range actualRange:(NSRangePointer)actual {
  NSRect r = [_channels.textInput markedRectInView];  // flipped view points
  NSRect inWindow = [self convertRect:r toView:nil];
  return [self.window convertRectToScreen:inWindow];
}

- (void)doCommandBySelector:(SEL)selector {
  if (![_channels.textInput doCommand:selector] && selector == @selector(cancelOperation:)) {
    [_channels send:@"flutter/navigation" data:[DZMethodCodec encodeJSONCallMethod:@"popRoute" arguments:nil]];
  }
}
@end

#pragma mark - engine glue (C callbacks)

typedef struct {
  __unsafe_unretained DZHostView* view;
  __unsafe_unretained DZChannels* channels;
  id<MTLCommandQueue> __unsafe_unretained queue;
  BOOL quitAfterFirstFrame;
  BOOL firstFramePresented;
} HostState;

static HostState gHost;
static FLUTTER_API_SYMBOL(FlutterEngine) gEngine;
static NSString* gTestScript;  // --test-input, see runTestInput()
static DZRecorder* gRecorder;   // --record-control, see DZRecorder.h

// Vsync: the engine asks for a frame (onVsync), we hold its baton and
// release it on the display's next refresh (CADisplayLink, up to 120 Hz).
static _Atomic intptr_t gPendingBaton;
static _Atomic bool gLinkTicking;  // until the link runs, answer vsync at once
static void onVsync(void* user_data, intptr_t baton) {
  static int n;
  if (++n == 1) fprintf(stderr, "[denizen] vsync: first request at %.0f ms\n", sinceStartMs());
  atomic_store(&gPendingBaton, baton);
  // Covered or hidden windows get no display-link ticks; answer by timer
  // after 20 ms so the app keeps drawing (like Android in the background).
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 20 * NSEC_PER_MSEC), dispatch_get_main_queue(), ^{
    if (atomic_load(&gPendingBaton) != baton) return;
    intptr_t b = atomic_exchange(&gPendingBaton, 0);
    if (!b) return;
    uint64_t now = FlutterEngineGetCurrentTime();
    FlutterEngineOnVsync(gEngine, b, now, now + 16666666);
  });
  if (!atomic_load(&gLinkTicking)) {
    dispatch_async(dispatch_get_main_queue(), ^{
      intptr_t b = atomic_exchange(&gPendingBaton, 0);
      if (!b) return;
      uint64_t now = FlutterEngineGetCurrentTime();
      FlutterEngineOnVsync(gEngine, b, now, now + 8333333);
    });
  }
}

static void sendTestTouch(FlutterPointerPhase phase, double x, double y) {
  double s = gHost.view.window.backingScaleFactor ?: 2.0;
  FlutterPointerEvent e = {
      .struct_size = sizeof(FlutterPointerEvent),
      .phase = phase,
      .timestamp = (size_t)(FlutterEngineGetCurrentTime() / 1000),
      .x = x * s,
      .y = y * s,
      .device = 9,
      .device_kind = kFlutterPointerDeviceKindTouch,
  };
  FlutterEngineSendPointerEvent(gEngine, &e, 1);
}

// Scripted input for tests, in view points from the top-left, one step
// every 400 ms: "x,y" taps, "x,y>x2,y2" drags, "wait" pauses, "esc" is Back.
// Example: --test-input "380,840;wait;5,400>300,400"
static void runTestInput(void) {
  NSArray* steps = [gTestScript componentsSeparatedByString:@";"];
  double t = 0.3;
  for (NSString* raw in steps) {
    NSString* step = [raw stringByTrimmingCharactersInSet:NSCharacterSet.whitespaceCharacterSet];
    dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(t * NSEC_PER_SEC)), dispatch_get_main_queue(), ^{
      fprintf(stderr, "[denizen] test input: %s\n", step.UTF8String);
      if ([step hasPrefix:@"keys:"] || [step isEqualToString:@"backspace"]) {
        // Real NSEvents through the full keyboard path.
        NSString* text = [step isEqualToString:@"backspace"] ? @"\x7f" : [step substringFromIndex:5];
        for (NSUInteger i = 0; i < text.length; i++) {
          NSString* ch = [text substringWithRange:NSMakeRange(i, 1)];
          unsigned short code = [ch isEqualToString:@"\x7f"] ? 51 : [ch isEqualToString:@" "] ? 49 : 0;
          NSEventType types[2] = {NSEventTypeKeyDown, NSEventTypeKeyUp};
          for (int k = 0; k < 2; k++) {
            NSEventType type = types[k];
            NSEvent* e = [NSEvent keyEventWithType:type location:NSZeroPoint modifierFlags:0 timestamp:NSProcessInfo.processInfo.systemUptime
                                      windowNumber:gHost.view.window.windowNumber context:nil characters:ch
                       charactersIgnoringModifiers:ch isARepeat:NO keyCode:code];
            type == NSEventTypeKeyDown ? [gHost.view keyDown:e] : [gHost.view keyUp:e];
          }
        }
        return;
      }
      if ([step hasPrefix:@"pan:"]) {
        // pan:x,y,dx,dy — a two-finger trackpad pan (points).
        NSArray* v = [[step substringFromIndex:4] componentsSeparatedByString:@","];
        if (v.count != 4) return;
        double sc = gHost.view.window.backingScaleFactor ?: 2.0;
        double x = [v[0] doubleValue] * sc, y = [v[1] doubleValue] * sc, dx = [v[2] doubleValue] * sc, dy = [v[3] doubleValue] * sc;
        FlutterPointerEvent e = {.struct_size = sizeof(FlutterPointerEvent), .x = x, .y = y, .device = 3,
                                 .device_kind = kFlutterPointerDeviceKindTrackpad, .scale = 1};
        e.phase = kPanZoomStart;
        e.timestamp = (size_t)(FlutterEngineGetCurrentTime() / 1000);
        FlutterEngineSendPointerEvent(gEngine, &e, 1);
        for (int i = 1; i <= 10; i++) {
          usleep(16000);
          e.phase = kPanZoomUpdate;
          e.pan_x = dx * i / 10;
          e.pan_y = dy * i / 10;
          e.timestamp = (size_t)(FlutterEngineGetCurrentTime() / 1000);
          FlutterEngineSendPointerEvent(gEngine, &e, 1);
        }
        e.phase = kPanZoomEnd;
        e.timestamp = (size_t)(FlutterEngineGetCurrentTime() / 1000);
        FlutterEngineSendPointerEvent(gEngine, &e, 1);
        return;
      }
      if ([step hasPrefix:@"rclick:"]) {
        NSArray* v = [[step substringFromIndex:7] componentsSeparatedByString:@","];
        if (v.count != 2) return;
        sendTestTouch(kDown, [v[0] doubleValue], [v[1] doubleValue]);
        dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(0.6 * NSEC_PER_SEC)), dispatch_get_main_queue(), ^{
          sendTestTouch(kUp, [v[0] doubleValue], [v[1] doubleValue]);
        });
        return;
      }
      if ([step hasPrefix:@"marked:"]) {
        // An IME composing sequence: "marked:abc" shows marked text, "marked:" commits.
        NSString* s = [step substringFromIndex:7];
        if (s.length) [gHost.view setMarkedText:s selectedRange:NSMakeRange(s.length, 0) replacementRange:NSMakeRange(NSNotFound, 0)];
        else [gHost.view unmarkText];
        return;
      }
      if ([step hasPrefix:@"type:"]) {
        [gHost.channels.textInput insertText:[step substringFromIndex:5]];
        return;
      }
      if ([step isEqualToString:@"enter"]) {
        [gHost.channels.textInput pressReturn];
        return;
      }
      if ([step isEqualToString:@"esc"]) {
        [gHost.channels send:@"flutter/navigation"
                        data:[DZMethodCodec encodeJSONCallMethod:@"popRoute" arguments:nil]];
        return;
      }
      NSArray* ends = [step componentsSeparatedByString:@">"];
      NSArray* a = [ends.firstObject componentsSeparatedByString:@","];
      if (a.count != 2) return;
      double x = [a[0] doubleValue], y = [a[1] doubleValue];
      sendTestTouch(kDown, x, y);
      if (ends.count == 2) {
        NSArray* b = [ends[1] componentsSeparatedByString:@","];
        double x2 = [b[0] doubleValue], y2 = [b[1] doubleValue];
        for (int i = 1; i <= 12; i++) {
          double f = i / 12.0;
          usleep(16000);
          sendTestTouch(kMove, x + (x2 - x) * f, y + (y2 - y) * f);
        }
        x = x2;
        y = y2;
      }
      usleep(40000);
      sendTestTouch(kUp, x, y);
    });
    t += [step isEqualToString:@"wait"] ? 1.0 : 0.4;
  }
}

static void releaseDrawable(void* ud) { CFBridgingRelease(ud); }

static FlutterMetalTexture getNextDrawable(void* user_data, const FlutterFrameInfo* info) {
  FlutterMetalTexture t = {.struct_size = sizeof(FlutterMetalTexture)};
  CAMetalLayer* layer = gHost.view.metalLayer;
  if (info && (layer.drawableSize.width != info->size.width || layer.drawableSize.height != info->size.height)) {
    layer.drawableSize = CGSizeMake(info->size.width, info->size.height);
  }
  id<CAMetalDrawable> drawable = [layer nextDrawable];
  if (!drawable) return t;
  t.texture_id = (int64_t)(uintptr_t)(__bridge void*)drawable;
  t.texture = (__bridge FlutterMetalTextureHandle)drawable.texture;
  t.user_data = (__bridge_retained void*)drawable;
  t.destruction_callback = releaseDrawable;
  return t;
}

static bool presentDrawable(void* user_data, const FlutterMetalTexture* texture) {
  id<CAMetalDrawable> drawable = (__bridge id<CAMetalDrawable>)texture->user_data;
  id<MTLCommandBuffer> cb = [gHost.queue commandBuffer];
  [gRecorder captureTexture:drawable.texture commandBuffer:cb];
  [cb presentDrawable:drawable];
  [cb commit];
  if (!gHost.firstFramePresented) {
    gHost.firstFramePresented = YES;
    double ms = sinceStartMs();
    fprintf(stderr, "[denizen] first frame presented at %.0f ms\n", ms);
    if (gTestScript.length) dispatch_async(dispatch_get_main_queue(), ^{ runTestInput(); });
    if (gHost.quitAfterFirstFrame) {
      dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(0.5 * NSEC_PER_SEC)), dispatch_get_main_queue(), ^{
        DZExitNow(0);
      });
    }
  }
  return true;
}

static bool externalTextureFrame(void* user_data, int64_t texture_id, size_t width, size_t height,
                                 FlutterMetalExternalTexture* out) {
  return [DZTextures copyFrameForTexture:texture_id width:width height:height to:out];
}

static bool runsOnMain(void* user_data) { return NSThread.isMainThread; }

static void postToMain(FlutterTask task, uint64_t target_nanos, void* user_data) {
  uint64_t now = FlutterEngineGetCurrentTime();
  int64_t delay = target_nanos > now ? (int64_t)(target_nanos - now) : 0;
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, delay), dispatch_get_main_queue(), ^{
    FlutterEngineRunTask(gEngine, &task);
  });
}

static void onPlatformMessage(const FlutterPlatformMessage* message, void* user_data) {
  [gHost.channels handleMessage:message];
}

static void onLog(const char* tag, const char* message, void* user_data) {
  fprintf(stderr, "[%s] %s\n", tag, message);
}

#pragma mark - app

// DENIZEN_HEADLESS=1 (Tests/flutter-gate.sh): no Dock icon, no focus, window off screen.
static BOOL Headless(void) {
  static int headless = -1;
  if (headless < 0) {
    const char* v = getenv("DENIZEN_HEADLESS");
    headless = v != NULL && *v != 0 && strcmp(v, "0") != 0;
  }
  return headless;
}

// DENIZEN_BACKGROUND=1 (set by `denizen test`): the window shows without taking focus,
// so a test run doesn't pull the user out of what they're typing in every time an app starts.
static BOOL Background(void) {
  const char* v = getenv("DENIZEN_BACKGROUND");
  return v != NULL && *v != 0 && strcmp(v, "0") != 0;
}

// AppKit pulls a titled window back until part of it is on a screen; a headless window
// keeps whatever frame it is given.
@interface DZHeadlessWindow : NSWindow
@end
@implementation DZHeadlessWindow
- (NSRect)constrainFrameRect:(NSRect)frameRect toScreen:(NSScreen*)screen {
  return frameRect;
}
@end

@interface DZAppDelegate : NSObject <NSApplicationDelegate, NSWindowDelegate>
@property(nonatomic, strong) NSDictionary<NSString*, NSString*>* options;
@property(nonatomic, strong) NSWindow* window;
@property(nonatomic, strong) DZHostView* view;
@property(nonatomic, strong) DZChannels* channels;
@property(nonatomic, strong) id<MTLDevice> device;
@property(nonatomic, strong) id<MTLCommandQueue> queue;
@property(nonatomic, copy) NSString* lifecycle;
@end

@implementation DZAppDelegate

- (void)applicationDidFinishLaunching:(NSNotification*)note {
  NSDictionary* o = self.options;
  _device = MTLCreateSystemDefaultDevice();
  _queue = [_device newCommandQueue];

  NSRect frame = NSMakeRect(0, 0, 412, 860);
  _window = [[(Headless() ? [DZHeadlessWindow class] : [NSWindow class]) alloc] initWithContentRect:frame
                                        styleMask:NSWindowStyleMaskTitled | NSWindowStyleMaskClosable |
                                                  NSWindowStyleMaskMiniaturizable | NSWindowStyleMaskResizable
                                          backing:NSBackingStoreBuffered
                                            defer:NO];
  _window.title = o[@"title"] ?: @"Denizen";
  _window.delegate = self;
  _window.minSize = NSMakeSize(320, 480);
  [_window center];
  [self buildMenu];
  _view = [[DZHostView alloc] initWithFrame:frame device:_device];
  _window.contentView = _view;
  // --surface 1080x2424@2.625 --insets 141,63: lay out as that phone does (recordings).
  NSArray* surface = [o[@"surface"] componentsSeparatedByCharactersInSet:[NSCharacterSet characterSetWithCharactersInString:@"x@"]];
  if (surface.count == 3 && [surface[0] doubleValue] > 0 && [surface[1] doubleValue] > 0 && [surface[2] doubleValue] > 0) {
    _view.surfaceWidth = [surface[0] doubleValue];
    _view.surfaceHeight = [surface[1] doubleValue];
    _view.surfaceRatio = [surface[2] doubleValue];
    NSArray* insets = [o[@"insets"] componentsSeparatedByString:@","];
    if (insets.count == 2) {
      _view.insetTop = [insets[0] doubleValue];
      _view.insetBottom = [insets[1] doubleValue];
    }
    // The window shows the surface at its own size in points.
    double sc = _window.backingScaleFactor ?: 2.0;
    [_window setContentSize:NSMakeSize(_view.surfaceWidth / sc, _view.surfaceHeight / sc)];
  }

  _channels = [[DZChannels alloc] initWithDataDir:o[@"data"]];
  _channels.window = _window;
  _channels.appInfo = o;
  _channels.assetsDir = o[@"assets"];
  _view.channels = _channels;

  gHost.view = _view;
  gHost.channels = _channels;
  gHost.queue = _queue;
  gHost.quitAfterFirstFrame = o[@"quit-after-first-frame"] != nil;
  if (o[@"record-control"]) {
    gRecorder = [[DZRecorder alloc] initWithDevice:_device];
    gRecorder.statusBarHeight = _view.insetTop;
    gRecorder.pixelRatio = _view.surfaceRatio ?: (_window.backingScaleFactor ?: 2.0);
    _channels.onStatusBarIcons = ^(BOOL light) { gRecorder.lightStatusIcons = light; };
    gRecorder.requestFrame = ^{ if (gEngine) FlutterEngineScheduleFrame(gEngine); };
    [gRecorder listenOnControlFile:o[@"record-control"]];
  }
  gTestScript = o[@"test-input"];

  if (![self startEngine]) {
    [NSApp terminate:nil];
    return;
  }
  if (!Headless()) [self restoreWindowFrame];
  if (Background()) {
    [_window orderFrontRegardless];  // on screen, but the app the user is in keeps the keyboard
  } else {
    [_window makeKeyAndOrderFront:nil];
  }
  if (Headless()) {
    NSRect all = NSZeroRect;
    for (NSScreen* s in NSScreen.screens) all = NSUnionRect(all, s.frame);
    [_window setFrameOrigin:NSMakePoint(NSMaxX(all) + 4000, NSMaxY(all) + 4000)];
  }
  [self sendLifecycle:@"AppLifecycleState.resumed"];
  [_window makeFirstResponder:_view];
  if (!Headless() && !Background()) [NSApp activateIgnoringOtherApps:YES];
}

- (BOOL)startEngine {
  NSDictionary* o = self.options;
  FlutterEngineAOTData aot = NULL;
  FlutterEngineResult r;
  if (o[@"aot"]) {
    FlutterEngineAOTDataSource source = {.type = kFlutterEngineAOTDataSourceTypeElfPath,
                                         .elf_path = [o[@"aot"] UTF8String]};
    r = FlutterEngineCreateAOTData(&source, &aot);
    if (r != kSuccess) {
      fprintf(stderr, "[denizen] could not load the Dart snapshot %s (error %d)\n", source.elf_path, r);
      return NO;
    }
    fprintf(stderr, "[denizen] snapshot loaded at %.0f ms\n", sinceStartMs());
  } else if (FlutterEngineRunsAOTCompiledDartCode()) {
    fprintf(stderr, "[denizen] this is a release runtime: a debug APK (kernel_blob.bin) needs the -debug runtime\n");
    return NO;
  } else {
    fprintf(stderr, "[denizen] debug: JIT from %s/kernel_blob.bin\n", [o[@"assets"] UTF8String]);
  }

  FlutterRendererConfig renderer = {.type = kMetal};
  renderer.metal.struct_size = sizeof(FlutterMetalRendererConfig);
  renderer.metal.device = (__bridge FlutterMetalDeviceHandle)_device;
  renderer.metal.present_command_queue = (__bridge FlutterMetalCommandQueueHandle)_queue;
  renderer.metal.get_next_drawable_callback = getNextDrawable;
  renderer.metal.present_drawable_callback = presentDrawable;
  renderer.metal.external_texture_frame_callback = externalTextureFrame;

  static FlutterTaskRunnerDescription platformRunner;
  platformRunner = (FlutterTaskRunnerDescription){
      .struct_size = sizeof(FlutterTaskRunnerDescription),
      .runs_task_on_current_thread_callback = runsOnMain,
      .post_task_callback = postToMain,
      .identifier = 1,
  };
  static FlutterCustomTaskRunners runners;
  runners = (FlutterCustomTaskRunners){
      .struct_size = sizeof(FlutterCustomTaskRunners),
      .platform_task_runner = &platformRunner,
  };

  // --impeller opts into Impeller (Metal). Off by default: Android builds
  // ship shaders without Metal variants, which Skia doesn't need.
  static const char* argv[64];
  int argc = 0;
  argv[argc++] = "denizen-host";
  if (o[@"impeller"]) argv[argc++] = "--enable-impeller";
  for (NSString* a in [o[@"engine-args"] componentsSeparatedByString:@" "]) {
    if (a.length && argc < 64) argv[argc++] = strdup(a.UTF8String);
  }
  FlutterProjectArgs args = {
      .struct_size = sizeof(FlutterProjectArgs),
      .assets_path = [o[@"assets"] UTF8String],
      .icu_data_path = [o[@"icu"] UTF8String],
      .command_line_argc = argc,
      .command_line_argv = argv,
      .platform_message_callback = onPlatformMessage,
      .custom_task_runners = &runners,
      .aot_data = aot,
      .log_message_callback = onLog,
      .log_tag = "flutter",
      .vsync_callback = onVsync,
  };

  r = FlutterEngineRun(FLUTTER_ENGINE_VERSION, &renderer, &args, NULL, &gEngine);
  if (r != kSuccess) {
    fprintf(stderr, "[denizen] FlutterEngineRun failed (error %d)\n", r);
    return NO;
  }
  fprintf(stderr, "[denizen] engine running at %.0f ms\n", sinceStartMs());
  _view.engine = gEngine;
  [[DZCamera shared] attachEngine:gEngine device:_device];
  [self startVsync];
  _channels.engine = gEngine;
  [self sendLocale];
  [self sendSettings];
  [_view sendMetrics];
  // Follow macOS light/dark mode changes live.
  [NSApp addObserver:self forKeyPath:@"effectiveAppearance" options:0 context:NULL];
  return YES;
}

- (void)startVsync {
  CADisplayLink* link = [_view displayLinkWithTarget:self selector:@selector(tick:)];
  link.preferredFrameRateRange = CAFrameRateRangeMake(30, 120, 120);
  [link addToRunLoop:NSRunLoop.mainRunLoop forMode:NSRunLoopCommonModes];
  NSScreen* screen = _window.screen ?: NSScreen.mainScreen;
  FlutterEngineDisplay display = {
      .struct_size = sizeof(FlutterEngineDisplay),
      .display_id = 0,
      .single_display = true,
      .refresh_rate = (double)(screen.maximumFramesPerSecond ?: 60),
  };
  FlutterEngineNotifyDisplayUpdate(gEngine, kFlutterEngineDisplaysUpdateTypeStartup, &display, 1);
  fprintf(stderr, "[denizen] vsync: display link, %ld Hz screen\n", (long)screen.maximumFramesPerSecond);
}

- (void)tick:(CADisplayLink*)link {
  atomic_store(&gLinkTicking, true);
  static int ticks;
  if (++ticks == 1) fprintf(stderr, "[denizen] vsync: first tick at %.0f ms (pending=%d)\n", sinceStartMs(), atomic_load(&gPendingBaton) != 0);
  intptr_t baton = atomic_exchange(&gPendingBaton, 0);
  if (!baton) return;
  // CADisplayLink times are on CACurrentMediaTime's clock (mach, excludes
  // sleep); the engine uses its own monotonic clock. Rebase onto the engine.
  uint64_t engineNow = FlutterEngineGetCurrentTime();
  double mediaNow = CACurrentMediaTime();
  int64_t start = (int64_t)engineNow - (int64_t)((mediaNow - link.timestamp) * 1e9);
  int64_t target = start + (int64_t)((link.targetTimestamp - link.timestamp) * 1e9);
  if (start < 0) start = 0;
  FlutterEngineOnVsync(gEngine, baton, (uint64_t)start, (uint64_t)target);
}

- (void)observeValueForKeyPath:(NSString*)keyPath ofObject:(id)object change:(NSDictionary*)change context:(void*)context {
  if ([keyPath isEqualToString:@"effectiveAppearance"]) {
    dispatch_async(dispatch_get_main_queue(), ^{ [self sendSettings]; });
  }
}

- (void)sendLocale {
  NSLocale* loc = NSLocale.currentLocale;
  FlutterLocale l = {
      .struct_size = sizeof(FlutterLocale),
      .language_code = loc.languageCode.UTF8String ?: "en",
      .country_code = loc.countryCode.UTF8String,
  };
  const FlutterLocale* list[] = {&l};
  FlutterEngineUpdateLocales(gEngine, list, 1);
}

- (void)sendSettings {
  BOOL dark = [[NSApp.effectiveAppearance bestMatchFromAppearancesWithNames:@[
    NSAppearanceNameAqua, NSAppearanceNameDarkAqua
  ]] isEqualToString:NSAppearanceNameDarkAqua];
  // --appearance light|dark: fixed, whatever the Mac uses (recordings match a phone's setting).
  NSString* forced = self.options[@"appearance"];
  if ([forced isEqualToString:@"light"]) dark = NO;
  if ([forced isEqualToString:@"dark"]) dark = YES;
  NSDictionary* s = @{
    @"textScaleFactor" : @1.0,
    @"alwaysUse24HourFormat" : @NO,
    @"platformBrightness" : dark ? @"dark" : @"light",
  };
  [_channels send:@"flutter/settings" data:[NSJSONSerialization dataWithJSONObject:s options:0 error:nil]];
}

- (BOOL)applicationShouldTerminateAfterLastWindowClosed:(NSApplication*)app { return YES; }

- (void)applicationWillTerminate:(NSNotification*)note {
  [self sendLifecycle:@"AppLifecycleState.paused"];
  [self sendLifecycle:@"AppLifecycleState.detached"];
  [self saveWindowFrame];
  if (gEngine) FlutterEngineShutdown(gEngine);
}

#pragma mark lifecycle

// Android lifecycle as Flutter sees it: resumed (focused), inactive (window
// not key), hidden/paused (minimized or app hidden). Apps save state on
// paused, so this matters for data safety.
- (void)sendLifecycle:(NSString*)state {
  if (!gEngine || [state isEqualToString:_lifecycle]) return;
  _lifecycle = state;
  fprintf(stderr, "[denizen] lifecycle: %s\n", state.UTF8String);
  [_channels send:@"flutter/lifecycle" data:[state dataUsingEncoding:NSUTF8StringEncoding]];
}

- (void)windowDidBecomeKey:(NSNotification*)n { [self sendLifecycle:@"AppLifecycleState.resumed"]; }
- (void)windowDidResignKey:(NSNotification*)n { [self sendLifecycle:@"AppLifecycleState.inactive"]; }
- (void)windowWillMiniaturize:(NSNotification*)n {
  [self sendLifecycle:@"AppLifecycleState.hidden"];
  [self sendLifecycle:@"AppLifecycleState.paused"];
}
- (void)windowDidDeminiaturize:(NSNotification*)n {
  [self sendLifecycle:@"AppLifecycleState.hidden"];
  [self sendLifecycle:@"AppLifecycleState.inactive"];
}
- (void)applicationDidHide:(NSNotification*)n {
  [self sendLifecycle:@"AppLifecycleState.hidden"];
  [self sendLifecycle:@"AppLifecycleState.paused"];
}
- (void)applicationDidUnhide:(NSNotification*)n {
  [self sendLifecycle:@"AppLifecycleState.hidden"];
  [self sendLifecycle:@"AppLifecycleState.inactive"];
}

#pragma mark window frame

// Each app remembers its window size and position (in its data folder).
- (NSString*)frameFile {
  NSString* data = self.options[@"data"];
  return data ? [data stringByAppendingPathComponent:@".denizen-window"] : nil;
}

- (void)saveWindowFrame {
  if (Headless()) return;  // an off-screen test frame must not become the app's remembered one
  NSString* f = [self frameFile];
  if (f && _window) [NSStringFromRect(_window.frame) writeToFile:f atomically:YES encoding:NSUTF8StringEncoding error:nil];
}

- (BOOL)restoreWindowFrame {
  NSString* s = [NSString stringWithContentsOfFile:[self frameFile] encoding:NSUTF8StringEncoding error:nil];
  if (!s) return NO;
  NSRect r = NSRectFromString(s);
  if (r.size.width < 200 || r.size.height < 200) return NO;
  // Only if it is still on a connected screen.
  for (NSScreen* screen in NSScreen.screens) {
    if (NSIntersectsRect(screen.visibleFrame, r)) {
      [_window setFrame:r display:NO];
      return YES;
    }
  }
  return NO;
}

- (void)windowDidEndLiveResize:(NSNotification*)n { [self saveWindowFrame]; }
- (void)windowDidMove:(NSNotification*)n { [self saveWindowFrame]; }

#pragma mark menu

- (void)buildMenu {
  NSString* name = self.options[@"title"] ?: @"App";
  NSMenu* bar = [NSMenu new];

  NSMenu* app = [[NSMenu alloc] initWithTitle:name];
  [app addItemWithTitle:[@"About " stringByAppendingString:name] action:@selector(orderFrontStandardAboutPanel:) keyEquivalent:@""];
  [app addItem:NSMenuItem.separatorItem];
  [app addItemWithTitle:[@"Hide " stringByAppendingString:name] action:@selector(hide:) keyEquivalent:@"h"];
  NSMenuItem* others = [app addItemWithTitle:@"Hide Others" action:@selector(hideOtherApplications:) keyEquivalent:@"h"];
  others.keyEquivalentModifierMask = NSEventModifierFlagCommand | NSEventModifierFlagOption;
  [app addItemWithTitle:@"Show All" action:@selector(unhideAllApplications:) keyEquivalent:@""];
  [app addItem:NSMenuItem.separatorItem];
  [app addItemWithTitle:[@"Quit " stringByAppendingString:name] action:@selector(terminate:) keyEquivalent:@"q"];
  [[bar addItemWithTitle:name action:nil keyEquivalent:@""] setSubmenu:app];

  NSMenu* edit = [[NSMenu alloc] initWithTitle:@"Edit"];
  [edit addItemWithTitle:@"Undo" action:@selector(undo:) keyEquivalent:@"z"];
  NSMenuItem* redo = [edit addItemWithTitle:@"Redo" action:@selector(redo:) keyEquivalent:@"z"];
  redo.keyEquivalentModifierMask = NSEventModifierFlagCommand | NSEventModifierFlagShift;
  [edit addItem:NSMenuItem.separatorItem];
  [edit addItemWithTitle:@"Cut" action:@selector(cut:) keyEquivalent:@"x"];
  [edit addItemWithTitle:@"Copy" action:@selector(copy:) keyEquivalent:@"c"];
  [edit addItemWithTitle:@"Paste" action:@selector(paste:) keyEquivalent:@"v"];
  [edit addItemWithTitle:@"Select All" action:@selector(selectAll:) keyEquivalent:@"a"];
  [edit addItem:NSMenuItem.separatorItem];
  NSMenuItem* emoji = [edit addItemWithTitle:@"Emoji & Symbols" action:@selector(orderFrontCharacterPalette:) keyEquivalent:@" "];
  emoji.keyEquivalentModifierMask = NSEventModifierFlagCommand | NSEventModifierFlagControl;
  [[bar addItemWithTitle:@"Edit" action:nil keyEquivalent:@""] setSubmenu:edit];

  NSMenu* nav = [[NSMenu alloc] initWithTitle:@"Go"];
  [nav addItemWithTitle:@"Back" action:@selector(goBack:) keyEquivalent:@"["];
  [[bar addItemWithTitle:@"Go" action:nil keyEquivalent:@""] setSubmenu:nav];

  NSMenu* win = [[NSMenu alloc] initWithTitle:@"Window"];
  [win addItemWithTitle:@"Minimize" action:@selector(performMiniaturize:) keyEquivalent:@"m"];
  [win addItemWithTitle:@"Zoom" action:@selector(performZoom:) keyEquivalent:@""];
  [win addItemWithTitle:@"Close" action:@selector(performClose:) keyEquivalent:@"w"];
  [[bar addItemWithTitle:@"Window" action:nil keyEquivalent:@""] setSubmenu:win];
  NSApp.windowsMenu = win;

  NSApp.mainMenu = bar;
}
@end

static NSDictionary* parseOptions(int argc, const char* argv[]) {
  NSMutableDictionary* o = [NSMutableDictionary dictionary];
  for (int i = 1; i < argc; i++) {
    NSString* a = @(argv[i]);
    if (![a hasPrefix:@"--"]) continue;
    NSString* key = [a substringFromIndex:2];
    NSRange eq = [key rangeOfString:@"="];
    if (eq.location != NSNotFound) {  // --key=value: the value may itself start with "--"
      o[[key substringToIndex:eq.location]] = [key substringFromIndex:eq.location + 1];
    } else if (i + 1 < argc && ![@(argv[i + 1]) hasPrefix:@"--"]) {
      o[key] = @(argv[++i]);
    } else {
      o[key] = @"1";
    }
  }
  return o;
}

// Inside an installed .app, options come from Contents/Resources/denizen.json
// (keys as on the command line, without the dashes).
static NSDictionary* bundleOptions(void) {
  NSString* path = [NSBundle.mainBundle pathForResource:@"denizen" ofType:@"json"];
  if (!path) return nil;
  NSData* data = [NSData dataWithContentsOfFile:path];
  id obj = data ? [NSJSONSerialization JSONObjectWithData:data options:0 error:nil] : nil;
  return [obj isKindOfClass:[NSDictionary class]] ? obj : nil;
}

// Android's locale name is language_REGION ("en_PK"), and the device reports that
// (persist.sys.locale). On a Mac set to English (US) with the region Pakistan, the Dart VM's
// Platform.localeName is the first preferred language, "en-US" (or the locale identifier,
// "en_US@rg=pkzzzz"), so an app taking the country from it (Note A Spend's currency) finds US.
// Give this process the Android form in both places before anything reads the locale.
static void UseAndroidLocaleName(void) {
  NSString* ident = CFBridgingRelease(CFPreferencesCopyAppValue(CFSTR("AppleLocale"), kCFPreferencesCurrentApplication));
  if (![ident isKindOfClass:NSString.class]) return;
  NSRange at = [ident rangeOfString:@"@"];
  if (at.location == NSNotFound) at = NSMakeRange(ident.length, 0);
  NSString* base = [ident substringToIndex:at.location];
  NSRange us = [base rangeOfString:@"_" options:NSBackwardsSearch];
  NSString* lang = us.location == NSNotFound ? base : [base substringToIndex:us.location];
  NSString* name = base;
  NSString* region = us.location == NSNotFound ? nil : [base substringFromIndex:us.location + 1];
  if (at.location < ident.length) {
    for (NSString* kv in [[ident substringFromIndex:at.location + 1] componentsSeparatedByString:@";"]) {
      if ([kv hasPrefix:@"rg="] && kv.length >= 5) region = [kv substringWithRange:NSMakeRange(3, 2)].uppercaseString;
    }
  }
  if (region.length) name = [NSString stringWithFormat:@"%@_%@", lang, region];
  NSUserDefaults* d = NSUserDefaults.standardUserDefaults;
  NSMutableDictionary* args = [[d volatileDomainForName:NSArgumentDomain] mutableCopy] ?: [NSMutableDictionary new];
  args[@"AppleLocale"] = name;
  // The first preferred language, in the same region ("en-US" -> "en-PK"); the rest stay.
  NSMutableArray* langs = [CFBridgingRelease(CFPreferencesCopyAppValue(CFSTR("AppleLanguages"), kCFPreferencesCurrentApplication)) mutableCopy];
  if ([langs isKindOfClass:NSMutableArray.class] && langs.count > 0 && region.length) {
    NSString* first = langs[0];
    NSRange dash = [first rangeOfString:@"-" options:NSBackwardsSearch];
    NSString* firstLang = (dash.location != NSNotFound && first.length - dash.location == 3) ? [first substringToIndex:dash.location] : first;
    langs[0] = [NSString stringWithFormat:@"%@-%@", firstLang, region];
    args[@"AppleLanguages"] = langs;
  }
  [d setVolatileDomain:args forName:NSArgumentDomain];
}

int main(int argc, const char* argv[]) {
  gStart = CACurrentMediaTime();
  @autoreleasepool {
    UseAndroidLocaleName();
    NSMutableDictionary* o = [parseOptions(argc, argv) mutableCopy];
    BOOL fromBundle = !o[@"assets"];  // a debug run has no --aot, but always --assets
    if (fromBundle) [o addEntriesFromDictionary:bundleOptions() ?: @{}];

    // Installed .app launched from Finder/Dock: log to
    // ~/Library/Logs/Denizen/<package>.log, keeping the previous run.
    if (fromBundle && !isatty(STDERR_FILENO) && !getenv("DENIZEN_REEXEC")) {
      NSString* dir = [NSHomeDirectory() stringByAppendingPathComponent:@"Library/Logs/Denizen"];
      [NSFileManager.defaultManager createDirectoryAtPath:dir withIntermediateDirectories:YES attributes:nil error:nil];
      NSString* log = [dir stringByAppendingPathComponent:[NSString stringWithFormat:@"%@.log", o[@"package"] ?: @"app"]];
      NSString* old = [log stringByAppendingString:@".1"];
      [NSFileManager.defaultManager removeItemAtPath:old error:nil];
      [NSFileManager.defaultManager moveItemAtPath:log toPath:old error:nil];
      freopen(log.fileSystemRepresentation, "a", stderr);
      freopen(log.fileSystemRepresentation, "a", stdout);
      setvbuf(stderr, NULL, _IOLBF, 0);
    }

    // denizenjni (fake JVM for jnigen plugins) reads these.
    if (o[@"data"]) setenv("DENIZEN_DATA_DIR", [o[@"data"] fileSystemRepresentation], 1);
    // A debug app (no AOT snapshot) runs in the JIT VM, whose FFI calls already use Apple's
    // ABI: native substitutes must not apply their Android-ABI shims (see jni/denizenjni_abi.c).
    if (!o[@"aot"]) setenv("DENIZEN_DART_JIT", "1", 1);
    else unsetenv("DENIZEN_DART_JIT");
    if (o[@"package"]) setenv("DENIZEN_PACKAGE", [o[@"package"] UTF8String], 1);

    // Native-library substitutes are found by dyld through
    // DYLD_LIBRARY_PATH, which only takes effect at process start: set it
    // and re-exec ourselves once.
    NSString* native = o[@"native"];
    if (native.length && !getenv("DENIZEN_REEXEC")) {
      setenv("DYLD_LIBRARY_PATH", native.UTF8String, 1);
      setenv("DENIZEN_REEXEC", "1", 1);
      execv(NSProcessInfo.processInfo.arguments.firstObject.fileSystemRepresentation ?: argv[0], (char* const*)argv);
      perror("[denizen] re-exec failed; continuing without substitutes");
    }
    if (o[@"icon"]) {
      NSImage* icon = [[NSImage alloc] initWithContentsOfFile:o[@"icon"]];
      if (icon) NSApplication.sharedApplication.applicationIconImage = icon;
    }

    // Android's system font (Roboto), shipped beside icudtl.dat: apps assume it is there.
    NSString* fonts = [[o[@"icu"] stringByDeletingLastPathComponent] stringByAppendingPathComponent:@"fonts"];
    for (NSString* f in [NSFileManager.defaultManager contentsOfDirectoryAtPath:fonts error:nil]) {
      if (![f.pathExtension isEqualToString:@"ttf"]) continue;
      NSURL* url = [NSURL fileURLWithPath:[fonts stringByAppendingPathComponent:f]];
      CTFontManagerRegisterFontsForURL((__bridge CFURLRef)url, kCTFontManagerScopeProcess, NULL);
    }
    for (NSString* k in @[ @"aot", @"assets", @"icu", @"data" ]) {
      BOOL debugApp = [k isEqualToString:@"aot"] && o[@"assets"] &&
          [NSFileManager.defaultManager fileExistsAtPath:[o[@"assets"] stringByAppendingPathComponent:@"kernel_blob.bin"]];
      if (!o[k] && !debugApp) {
        fprintf(stderr, "usage: denizen-host --aot <libapp.so> --assets <flutter_assets> --icu <icudtl.dat> --data <dir> [--title <name>]\n");
        return 2;
      }
    }
    NSApplication* app = NSApplication.sharedApplication;
    if (Headless()) [app setActivationPolicy:NSApplicationActivationPolicyAccessory];
    // SIGTERM/SIGINT (logout, kill, Ctrl-C) quit through the normal path, so
    // the app gets its paused/detached lifecycle and can save state.
    static dispatch_source_t sigSources[2];
    int sigs[2] = {SIGTERM, SIGINT};
    for (int i = 0; i < 2; i++) {
      signal(sigs[i], SIG_IGN);
      sigSources[i] = dispatch_source_create(DISPATCH_SOURCE_TYPE_SIGNAL, sigs[i], 0, dispatch_get_main_queue());
      dispatch_source_set_event_handler(sigSources[i], ^{ [NSApp terminate:nil]; });
      dispatch_resume(sigSources[i]);
    }
    app.activationPolicy = NSApplicationActivationPolicyRegular;
    DZAppDelegate* delegate = [DZAppDelegate new];
    delegate.options = o;
    app.delegate = delegate;
    [app run];
  }
  return 0;
}
