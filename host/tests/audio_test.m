// clang -fobjc-arc -I.. ../DZCodec.m ../DZAudio.m audio_test.m -framework Foundation -framework AVFoundation -framework CoreMedia -framework AppKit -o audio_test && ./audio_test
// Plays a macOS system sound at volume 0 through the audioplayers protocol.
#import <Foundation/Foundation.h>
#import "DZAudio.h"
#import "DZCodec.h"

static int failures = 0;
#define CHECK(cond) do { if (!(cond)) { failures++; fprintf(stderr, "FAIL line %d: %s\n", __LINE__, #cond); } } while (0)

static NSString* const kSound = @"/System/Library/Sounds/Ping.aiff";

static NSMutableArray<NSDictionary*>* events;

static id call(DZAudio* audio, NSString* channel, NSString* method, NSDictionary* args) {
  __block NSData* out = nil;
  __block BOOL replied = NO;
  [audio handle:channel
           data:[DZMethodCodec encodeStandardCallMethod:method arguments:args]
          reply:^(NSData* r) { out = r; replied = YES; }];
  if (!replied) return @"NO REPLY";
  if (!out) return @"NOT IMPLEMENTED";
  BOOL isError = NO;
  id v = [DZMethodCodec decodeStandardEnvelope:out isError:&isError];
  return isError ? @"ERROR" : (v ?: [NSNull null]);
}

static BOOL waitFor(NSString* event, double seconds) {
  NSDate* until = [NSDate dateWithTimeIntervalSinceNow:seconds];
  while ([until timeIntervalSinceNow] > 0) {
    for (NSDictionary* e in events) if ([e[@"event"] isEqual:event]) return YES;
    [NSRunLoop.mainRunLoop runMode:NSDefaultRunLoopMode beforeDate:[NSDate dateWithTimeIntervalSinceNow:0.02]];
  }
  return NO;
}

static NSUInteger count(NSString* event) {
  NSUInteger n = 0;
  for (NSDictionary* e in events) n += [e[@"event"] isEqual:event];
  return n;
}

int main(void) {
  @autoreleasepool {
    events = [NSMutableArray array];
    DZAudio* audio = [DZAudio new];
    __block NSString* lastChannel = nil;
    audio.sendEvent = ^(NSString* channel, NSData* envelope) {
      lastChannel = channel;
      BOOL isError = NO;
      id v = [DZMethodCodec decodeStandardEnvelope:envelope isError:&isError];
      if (!isError) {
        if ([v isKindOfClass:[NSDictionary class]]) [events addObject:v];
      } else {
        [events addObject:@{@"event" : @"error"}];
      }
    };
    NSString* m = @"xyz.luan/audioplayers";
    CHECK([DZAudio handles:m] && [DZAudio handles:@"xyz.luan/audioplayers.global"] &&
          [DZAudio handles:@"xyz.luan/audioplayers/events/p1"] && ![DZAudio handles:@"flutter/platform"]);

    CHECK([call(audio, @"xyz.luan/audioplayers.global", @"init", @{}) isEqual:@1]);
    CHECK([call(audio, @"xyz.luan/audioplayers/events/p1", @"listen", @{}) isEqual:[NSNull null]]);
    CHECK([call(audio, m, @"resume", @{@"playerId" : @"p1"}) isEqual:@"ERROR"]);  // not created yet
    CHECK([call(audio, m, @"create", @{@"playerId" : @"p1"}) isEqual:@1]);
    CHECK([call(audio, m, @"getDuration", @{@"playerId" : @"p1"}) isEqual:[NSNull null]]);  // no source
    CHECK([call(audio, m, @"setSourceUrl", @{@"playerId" : @"p1", @"url" : @"/nope.mp3", @"isLocal" : @YES}) isEqual:@"ERROR"]);

    // Source: prepared and duration events; Ping is about 1.5 s.
    CHECK([call(audio, m, @"setVolume", @{@"playerId" : @"p1", @"volume" : @0.0}) isEqual:@1]);
    CHECK([call(audio, m, @"setSourceUrl", @{@"playerId" : @"p1", @"url" : kSound, @"isLocal" : @YES}) isEqual:@1]);
    CHECK(waitFor(@"audio.onPrepared", 3));
    CHECK([lastChannel isEqualToString:@"xyz.luan/audioplayers/events/p1"]);
    NSNumber* ms = call(audio, m, @"getDuration", @{@"playerId" : @"p1"});
    CHECK([ms isKindOfClass:[NSNumber class]] && ms.integerValue > 500 && ms.integerValue < 5000);
    for (NSDictionary* e in events)
      if ([e[@"event"] isEqual:@"audio.onDuration"]) CHECK([e[@"value"] isEqual:ms]);

    // Play to the end in release mode: complete, then released (no duration).
    CHECK([call(audio, m, @"resume", @{@"playerId" : @"p1"}) isEqual:@1]);
    CHECK(waitFor(@"audio.onComplete", 5));
    CHECK([call(audio, m, @"getDuration", @{@"playerId" : @"p1"}) isEqual:[NSNull null]]);

    // Stop mode at 2x: complete, still prepared, position back at 0.
    [events removeAllObjects];
    CHECK([call(audio, m, @"setReleaseMode", @{@"playerId" : @"p1", @"releaseMode" : @"ReleaseMode.stop"}) isEqual:@1]);
    CHECK([call(audio, m, @"setPlaybackRate", @{@"playerId" : @"p1", @"playbackRate" : @2.0}) isEqual:@1]);
    CHECK([call(audio, m, @"setSourceUrl", @{@"playerId" : @"p1", @"url" : [@"file://" stringByAppendingString:kSound]}) isEqual:@1]);
    CHECK([call(audio, m, @"resume", @{@"playerId" : @"p1"}) isEqual:@1]);  // before prepared: starts once ready
    NSDate* t0 = [NSDate date];
    CHECK(waitFor(@"audio.onComplete", 5));
    double took = -[t0 timeIntervalSinceNow] * 1000;
    CHECK(took < ms.doubleValue * 0.8);  // 2x speed
    NSNumber* pos = call(audio, m, @"getCurrentPosition", @{@"playerId" : @"p1"});
    waitFor(@"audio.onSeekComplete", 2);
    pos = call(audio, m, @"getCurrentPosition", @{@"playerId" : @"p1"});
    CHECK([pos isKindOfClass:[NSNumber class]] && pos.integerValue < 50);

    // Loop mode: completes more than once.
    [events removeAllObjects];
    CHECK([call(audio, m, @"setReleaseMode", @{@"playerId" : @"p1", @"releaseMode" : @"ReleaseMode.loop"}) isEqual:@1]);
    CHECK([call(audio, m, @"setPlaybackRate", @{@"playerId" : @"p1", @"playbackRate" : @4.0}) isEqual:@1]);
    CHECK([call(audio, m, @"resume", @{@"playerId" : @"p1"}) isEqual:@1]);
    NSDate* until = [NSDate dateWithTimeIntervalSinceNow:2.0];
    while ([until timeIntervalSinceNow] > 0 && count(@"audio.onComplete") < 2)
      [NSRunLoop.mainRunLoop runMode:NSDefaultRunLoopMode beforeDate:[NSDate dateWithTimeIntervalSinceNow:0.02]];
    CHECK(count(@"audio.onComplete") >= 2);
    CHECK([call(audio, m, @"pause", @{@"playerId" : @"p1"}) isEqual:@1]);

    // Seek while prepared reports back.
    [events removeAllObjects];
    CHECK([call(audio, m, @"seek", @{@"playerId" : @"p1", @"position" : @300}) isEqual:@1]);
    CHECK(waitFor(@"audio.onSeekComplete", 2));
    pos = call(audio, m, @"getCurrentPosition", @{@"playerId" : @"p1"});
    CHECK([pos isKindOfClass:[NSNumber class]] && labs(pos.integerValue - 300) < 30);

    CHECK([call(audio, m, @"setBalance", @{@"playerId" : @"p1", @"balance" : @0.0}) isEqual:@1]);
    CHECK([call(audio, m, @"somethingNew", @{@"playerId" : @"p1"}) isEqual:@"NOT IMPLEMENTED"]);
    CHECK([call(audio, m, @"dispose", @{@"playerId" : @"p1"}) isEqual:@1]);
    CHECK([call(audio, m, @"resume", @{@"playerId" : @"p1"}) isEqual:@"ERROR"]);
  }
  if (failures) {
    fprintf(stderr, "%d failure(s)\n", failures);
    return 1;
  }
  printf("audio_test: ok\n");
  return 0;
}
