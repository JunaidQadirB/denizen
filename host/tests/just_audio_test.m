// clang -fobjc-arc -I.. ../DZCodec.m ../DZJustAudio.m just_audio_test.m -framework Foundation -framework AVFoundation -framework CoreMedia -o just_audio_test && ./just_audio_test
// Plays macOS system sounds at volume 0 through the just_audio protocol.
#import <Foundation/Foundation.h>
#import "DZCodec.h"
#import "DZJustAudio.h"

static int failures = 0;
#define CHECK(cond) do { if (!(cond)) { failures++; fprintf(stderr, "FAIL line %d: %s\n", __LINE__, #cond); } } while (0)

static NSMutableArray* events;  // NSDictionary playback events, or @"error"
static NSString* const kM = @"com.ryanheise.just_audio.methods.p1";

static void spin(double seconds) {
  [NSRunLoop.mainRunLoop runMode:NSDefaultRunLoopMode beforeDate:[NSDate dateWithTimeIntervalSinceNow:seconds]];
}

/// Sends a call; returns its reply value, @"ERROR", @"NOT IMPLEMENTED", or @"PENDING" if
/// no reply came within `wait` seconds (then *later gets the reply when it comes).
static id callWait(DZJustAudio* ja, NSString* channel, NSString* method, NSDictionary* args, double wait,
                   NSMutableArray* later) {
  __block id result = @"PENDING";
  [ja handle:channel
          data:[DZMethodCodec encodeStandardCallMethod:method arguments:args]
         reply:^(NSData* out) {
           id v;
           if (!out) v = @"NOT IMPLEMENTED";
           else {
             BOOL isError = NO;
             id d = [DZMethodCodec decodeStandardEnvelope:out isError:&isError];
             v = isError ? @"ERROR" : (d ?: [NSNull null]);
           }
           result = v;
           [later addObject:v];
         }];
  NSDate* until = [NSDate dateWithTimeIntervalSinceNow:wait];
  while ([result isEqual:@"PENDING"] && [until timeIntervalSinceNow] > 0) spin(0.01);
  return result;
}

static id call(DZJustAudio* ja, NSString* method, NSDictionary* args) {
  return callWait(ja, kM, method, args, 5, nil);
}

static NSDictionary* lastEvent(void) {
  for (id e in events.reverseObjectEnumerator)
    if ([e isKindOfClass:[NSDictionary class]]) return e;
  return nil;
}

static NSDictionary* progressive(NSString* ident, NSString* path) {
  return @{@"type" : @"progressive", @"id" : ident, @"uri" : [@"file://" stringByAppendingString:path], @"headers" : [NSNull null]};
}

static BOOL waitUntil(BOOL (^cond)(void), double seconds) {
  NSDate* until = [NSDate dateWithTimeIntervalSinceNow:seconds];
  while (!cond() && [until timeIntervalSinceNow] > 0) spin(0.01);
  return cond();
}

int main(void) {
  @autoreleasepool {
    events = [NSMutableArray array];
    DZJustAudio* ja = [DZJustAudio new];
    ja.sendEvent = ^(NSString* channel, NSData* env) {
      CHECK([channel isEqualToString:@"com.ryanheise.just_audio.events.p1"]);
      BOOL isError = NO;
      id v = [DZMethodCodec decodeStandardEnvelope:env isError:&isError];
      [events addObject:isError ? @"error" : v];
    };
    CHECK([DZJustAudio handles:kM] && ![DZJustAudio handles:@"xyz.luan/audioplayers"]);
    CHECK([callWait(ja, @"com.ryanheise.just_audio.methods", @"init", @{@"id" : @"p1"}, 1, nil) isEqual:[NSNull null]]);
    CHECK([callWait(ja, @"com.ryanheise.just_audio.methods", @"init", @{@"id" : @"p1"}, 1, nil) isEqual:@"ERROR"]);
    CHECK([callWait(ja, @"com.ryanheise.just_audio.events.p1", @"listen", @{}, 1, nil) isEqual:[NSNull null]]);

    // Unsupported source: load fails.
    NSDictionary* dash = @{@"type" : @"concatenating", @"id" : @"r0", @"useLazyPreparation" : @YES, @"shuffleOrder" : @[ @0 ],
                           @"children" : @[ @{@"type" : @"dash", @"id" : @"d", @"uri" : @"https://example.com/x.mpd"} ]};
    CHECK([call(ja, @"load", @{@"audioSource" : dash}) isEqual:@"ERROR"]);

    // Playlist: Ping (~1.5 s), then Tink clipped to 0.1-0.2 s.
    NSDictionary* clip = @{@"type" : @"clipping", @"id" : @"c", @"start" : @100000, @"end" : @200000,
                           @"child" : progressive(@"tink", @"/System/Library/Sounds/Tink.aiff")};
    NSDictionary* root = @{@"type" : @"concatenating", @"id" : @"root", @"useLazyPreparation" : @YES, @"shuffleOrder" : @[ @0, @1 ],
                           @"children" : @[ progressive(@"ping", @"/System/Library/Sounds/Ping.aiff"), clip ]};
    NSDictionary* loaded = call(ja, @"load", @{@"audioSource" : root, @"initialPosition" : [NSNull null], @"initialIndex" : @0});
    CHECK([loaded isKindOfClass:[NSDictionary class]] && [loaded[@"duration"] longLongValue] > 1000000 &&
          [loaded[@"duration"] longLongValue] < 3000000);
    CHECK([lastEvent()[@"processingState"] isEqual:@3] && [lastEvent()[@"currentIndex"] isEqual:@0]);

    // Play through both at 4x: play replies only when the playlist completes.
    CHECK([call(ja, @"setVolume", @{@"volume" : @0.0}) isKindOfClass:[NSDictionary class]]);
    CHECK([call(ja, @"setSpeed", @{@"speed" : @4.0}) isKindOfClass:[NSDictionary class]]);
    NSMutableArray* playReply = [NSMutableArray array];
    CHECK([callWait(ja, kM, @"play", @{}, 0.1, playReply) isEqual:@"PENDING"]);
    CHECK(waitUntil(^{ return (BOOL)(playReply.count > 0); }, 5));
    BOOL sawSecond = NO;
    for (id e in events)
      if ([e isKindOfClass:[NSDictionary class]] && [e[@"currentIndex"] isEqual:@1]) sawSecond = YES;
    CHECK(sawSecond);
    CHECK([lastEvent()[@"processingState"] isEqual:@4]);  // completed
    CHECK(labs([lastEvent()[@"duration"] longValue] - 100000) < 20000);  // the clip's length

    // play once completed: replies at once (just_audio's own rule).
    CHECK([callWait(ja, kM, @"play", @{}, 1, nil) isKindOfClass:[NSDictionary class]]);
    CHECK([call(ja, @"pause", @{}) isKindOfClass:[NSDictionary class]]);

    // Seek into the first item.
    CHECK([call(ja, @"seek", @{@"position" : @300000, @"index" : @0}) isKindOfClass:[NSDictionary class]]);
    NSDictionary* e = lastEvent();
    CHECK([e[@"currentIndex"] isEqual:@0] && [e[@"processingState"] isEqual:@3]);
    CHECK(labs([e[@"updatePosition"] longValue] - 300000) < 30000);
    CHECK(llabs([e[@"updateTime"] longLongValue] - (int64_t)([NSDate date].timeIntervalSince1970 * 1000)) < 2000);

    // Loop one: still playing item 0 well past its length; pause answers the play.
    CHECK([call(ja, @"setLoopMode", @{@"loopMode" : @1}) isKindOfClass:[NSDictionary class]]);
    [playReply removeAllObjects];
    callWait(ja, kM, @"play", @{}, 0.01, playReply);
    spin(1.0);
    waitUntil(^{ return NO; }, 1.0);  // 2 s at 4x: over five loops of Ping
    CHECK(playReply.count == 0);
    CHECK([lastEvent()[@"currentIndex"] isEqual:@0] && ![lastEvent()[@"processingState"] isEqual:@4]);
    CHECK([call(ja, @"pause", @{}) isKindOfClass:[NSDictionary class]]);
    CHECK(waitUntil(^{ return (BOOL)(playReply.count > 0); }, 1));

    // Playlist edits keep the current item: insert before it, then remove the clip.
    CHECK([call(ja, @"concatenatingInsertAll",
                @{@"id" : @"root", @"index" : @0, @"children" : @[ progressive(@"pop", @"/System/Library/Sounds/Pop.aiff") ],
                  @"shuffleOrder" : @[ @0, @1, @2 ]}) isKindOfClass:[NSDictionary class]]);
    CHECK([lastEvent()[@"currentIndex"] isEqual:@1]);  // Ping moved to 1
    CHECK([call(ja, @"concatenatingRemoveRange", @{@"id" : @"root", @"startIndex" : @2, @"endIndex" : @3, @"shuffleOrder" : @[ @0, @1 ]})
              isKindOfClass:[NSDictionary class]]);
    CHECK([call(ja, @"concatenatingMove", @{@"id" : @"root", @"currentIndex" : @1, @"newIndex" : @0, @"shuffleOrder" : @[ @0, @1 ]})
              isKindOfClass:[NSDictionary class]]);
    CHECK([lastEvent()[@"currentIndex"] isEqual:@0]);  // Ping moved back to 0

    CHECK([call(ja, @"setShuffleMode", @{@"shuffleMode" : @1}) isKindOfClass:[NSDictionary class]]);
    CHECK([call(ja, @"somethingNew", @{}) isEqual:@"NOT IMPLEMENTED"]);
    CHECK([callWait(ja, @"com.ryanheise.just_audio.methods", @"disposePlayer", @{@"id" : @"p1"}, 1, nil) isKindOfClass:[NSDictionary class]]);
    CHECK([call(ja, @"play", @{}) isEqual:@"ERROR"]);
  }
  if (failures) {
    fprintf(stderr, "%d failure(s)\n", failures);
    return 1;
  }
  printf("just_audio_test: ok\n");
  return 0;
}
