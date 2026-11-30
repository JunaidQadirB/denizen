#import "DZJustAudio.h"

#import <AVFoundation/AVFoundation.h>

#import "DZCodec.h"

static NSString* const kPrefix = @"com.ryanheise.just_audio.";

// just_audio's ProcessingState ordinals.
typedef NS_ENUM(NSInteger, DZJAState) { DZJAIdle, DZJALoading, DZJABuffering, DZJAReady, DZJACompleted };
// ExoPlayer repeat modes, as just_audio sends them.
typedef NS_ENUM(NSInteger, DZJALoop) { DZJALoopOff = 0, DZJALoopOne = 1, DZJALoopAll = 2 };

typedef void (^DZJAReply)(NSData* _Nullable);

static NSData* OK(id _Nullable v) { return [DZMethodCodec encodeStandardSuccess:v]; }
static NSData* Empty(void) { return OK(@{}); }
static NSData* Fail(NSString* code, NSString* message) { return [DZMethodCodec encodeStandardErrorCode:code message:message]; }

static int64_t MicrosOf(id v) { return [v isKindOfClass:[NSNumber class]] ? [v longLongValue] : -1; }

#pragma mark - playlist items

/// One playable leaf: a URL, optionally clipped (micros; -1 = open).
@interface DZJAItem : NSObject
@property(nonatomic, strong) NSURL* url;
@property(nonatomic, copy) NSDictionary* headers;
@property(nonatomic) int64_t start;
@property(nonatomic) int64_t end;
@property(nonatomic, weak) NSDictionary* source;  // the leaf's source map, to find it again after edits
@end
@implementation DZJAItem
@end

#pragma mark - one player

@interface DZJAPlayer : NSObject
@property(nonatomic, copy) void (^emit)(NSData* envelope);
@property(nonatomic, copy) NSString* (^assetPath)(NSString* uri);
@end

@implementation DZJAPlayer {
  AVPlayer* _player;
  AVPlayerItem* _item;
  id _endObserver;
  NSMutableDictionary* _root;  // the loaded audioSource, children mutable
  NSMutableDictionary<NSString*, NSMutableDictionary*>* _byId;
  NSArray<DZJAItem*>* _items;
  NSInteger _index;
  DZJAState _state;
  DZJALoop _loop;
  BOOL _playing;  // play requested (playWhenReady)
  float _speed;
  int64_t _pendingSeek;  // micros, applied when the item is ready; -1 none
  DZJAReply _loadReply, _playReply, _seekReply;
  NSString* _error;
}

- (instancetype)init {
  if ((self = [super init])) {
    _player = [AVPlayer new];
    _player.actionAtItemEnd = AVPlayerActionAtItemEndPause;
    _speed = 1;
    _pendingSeek = -1;
  }
  return self;
}

- (void)dealloc {
  [self setItem:nil];
}

#pragma mark source tree

- (NSMutableDictionary*)mutableTree:(NSDictionary*)src {
  NSMutableDictionary* m = [src mutableCopy];
  if ([src[@"children"] isKindOfClass:[NSArray class]]) {
    NSMutableArray* kids = [NSMutableArray array];
    for (NSDictionary* c in src[@"children"])
      if ([c isKindOfClass:[NSDictionary class]]) [kids addObject:[self mutableTree:c]];
    m[@"children"] = kids;
  }
  if ([src[@"child"] isKindOfClass:[NSDictionary class]]) m[@"child"] = [self mutableTree:src[@"child"]];
  if ([m[@"id"] isKindOfClass:[NSString class]]) _byId[m[@"id"]] = m;
  return m;
}

/// Appends the leaves of `src` to `out`; returns an error message for an unsupported source.
- (nullable NSString*)flatten:(NSDictionary*)src into:(NSMutableArray<DZJAItem*>*)out start:(int64_t)start end:(int64_t)end {
  NSString* type = src[@"type"];
  if ([type isEqualToString:@"concatenating"]) {
    for (NSDictionary* c in src[@"children"]) {
      NSString* e = [self flatten:c into:out start:-1 end:-1];
      if (e) return e;
    }
    return nil;
  }
  if ([type isEqualToString:@"looping"]) {
    NSInteger count = [src[@"count"] integerValue];
    for (NSInteger i = 0; i < count; i++) {
      NSString* e = [self flatten:src[@"child"] into:out start:-1 end:-1];
      if (e) return e;
    }
    return nil;
  }
  if ([type isEqualToString:@"clipping"]) {
    return [self flatten:src[@"child"] into:out start:MAX(MicrosOf(src[@"start"]), 0) end:MicrosOf(src[@"end"])];
  }
  if ([type isEqualToString:@"progressive"] || [type isEqualToString:@"hls"]) {
    NSString* uri = [src[@"uri"] isKindOfClass:[NSString class]] ? src[@"uri"] : nil;
    NSURL* url = nil;
    if ([uri hasPrefix:@"asset:///"]) url = [NSURL fileURLWithPath:self.assetPath(uri)];
    else if ([uri hasPrefix:@"/"]) url = [NSURL fileURLWithPath:uri];
    else if (uri) url = [NSURL URLWithString:uri];
    if (!url) return @"Missing or malformed audio source URI";
    DZJAItem* item = [DZJAItem new];
    item.url = url;
    item.headers = [src[@"headers"] isKindOfClass:[NSDictionary class]] ? src[@"headers"] : nil;
    item.start = start;
    item.end = end;
    item.source = src;
    [out addObject:item];
    return nil;
  }
  return [NSString stringWithFormat:@"Denizen doesn't play %@ audio sources yet", type ?: @"unknown"];
}

- (nullable NSString*)reflatten {
  NSMutableArray* out = [NSMutableArray array];
  NSString* e = _root ? [self flatten:_root into:out start:-1 end:-1] : nil;
  if (!e) _items = out;
  return e;
}

#pragma mark AVPlayer

- (void)setItem:(nullable DZJAItem*)leaf {
  if (_item) {
    [_item removeObserver:self forKeyPath:@"status"];
    [NSNotificationCenter.defaultCenter removeObserver:_endObserver];
    _endObserver = nil;
  }
  [_player pause];
  _item = nil;
  if (leaf) {
    NSDictionary* opts = leaf.headers.count ? @{@"AVURLAssetHTTPHeaderFieldsKey" : leaf.headers} : nil;
    _item = [AVPlayerItem playerItemWithAsset:[AVURLAsset URLAssetWithURL:leaf.url options:opts]];
    if (leaf.end >= 0) _item.forwardPlaybackEndTime = CMTimeMake(leaf.end, 1000000);
    [_item addObserver:self forKeyPath:@"status" options:NSKeyValueObservingOptionNew context:NULL];
    __weak DZJAPlayer* weak = self;
    _endObserver = [NSNotificationCenter.defaultCenter addObserverForName:AVPlayerItemDidPlayToEndTimeNotification
                                                                   object:_item
                                                                    queue:NSOperationQueue.mainQueue
                                                               usingBlock:^(NSNotification* n) { [weak itemEnded]; }];
  }
  [_player replaceCurrentItemWithPlayerItem:_item];
}

- (DZJAItem*)leaf {
  return _index >= 0 && _index < (NSInteger)_items.count ? _items[_index] : nil;
}

/// Switches to item `index`, at `micros` into it (-1: its start). The item reports ready later.
- (void)goTo:(NSInteger)index at:(int64_t)micros {
  _index = index;
  _pendingSeek = micros;
  if (_state != DZJALoading) _state = DZJABuffering;
  [self setItem:self.leaf];
}

- (void)observeValueForKeyPath:(NSString*)keyPath ofObject:(id)object change:(NSDictionary*)change context:(void*)context {
  dispatch_async(dispatch_get_main_queue(), ^{
    if (object != self->_item) return;
    if (self->_item.status == AVPlayerItemStatusReadyToPlay) [self itemReady];
    else if (self->_item.status == AVPlayerItemStatusFailed) [self failed:self->_item.error.localizedDescription];
  });
}

- (void)itemReady {
  int64_t clip = MAX(self.leaf.start, 0);
  int64_t target = clip + MAX(_pendingSeek, 0);
  _pendingSeek = -1;
  __weak DZJAPlayer* weak = self;
  void (^ready)(void) = ^{
    DZJAPlayer* s = weak;
    if (!s) return;
    s->_state = DZJAReady;
    s->_error = nil;
    if (s->_loadReply) {
      DZJAReply r = s->_loadReply;
      s->_loadReply = nil;
      r(OK(@{@"duration" : s.duration ?: [NSNull null]}));
    }
    if (s->_seekReply) {
      DZJAReply r = s->_seekReply;
      s->_seekReply = nil;
      r(Empty());
    }
    if (s->_playing) [s start];
    [s broadcast];
  };
  if (target > 0) {
    [_player seekToTime:CMTimeMake(target, 1000000)
        toleranceBefore:kCMTimeZero
         toleranceAfter:kCMTimeZero
      completionHandler:^(BOOL finished) { dispatch_async(dispatch_get_main_queue(), ready); }];
  } else {
    ready();
  }
}

- (void)failed:(NSString*)message {
  message = message ?: @"Failed to load the audio source";
  _error = message;
  _state = DZJAIdle;
  self.emit(Fail(@"0", message));
  [self broadcast];
  if (_loadReply) {
    DZJAReply r = _loadReply;
    _loadReply = nil;
    r(Fail(@"0", message));
  }
}

- (void)start {
  [_player playImmediatelyAtRate:_speed];
}

- (void)itemEnded {
  if (_loop == DZJALoopOne) {
    [self goTo:_index at:-1];
  } else if (_index + 1 < (NSInteger)_items.count) {
    [self goTo:_index + 1 at:-1];
  } else if (_loop == DZJALoopAll && _items.count) {
    [self goTo:0 at:-1];
  } else {
    _state = DZJACompleted;
    [self broadcast];
    [self finishPlay];
    return;
  }
  [self broadcast];  // new currentIndex
}

- (void)finishPlay {
  if (_playReply) {
    DZJAReply r = _playReply;
    _playReply = nil;
    r(Empty());
  }
}

#pragma mark state

/// Micros from the item's clip start.
- (int64_t)position {
  if (_state == DZJAIdle || _state == DZJALoading || !_item) return 0;
  int64_t t = (int64_t)llround(CMTimeGetSeconds(_player.currentTime) * 1e6) - MAX(self.leaf.start, 0);
  return MAX(t, 0);
}

- (nullable NSNumber*)duration {
  if (_state == DZJAIdle || _state == DZJALoading || !_item) return nil;
  CMTime d = _item.duration;
  if (!CMTIME_IS_VALID(d) || CMTIME_IS_INDEFINITE(d)) return nil;
  int64_t full = (int64_t)llround(CMTimeGetSeconds(d) * 1e6);
  int64_t end = self.leaf.end >= 0 ? MIN(self.leaf.end, full) : full;
  return @(end - MAX(self.leaf.start, 0));
}

- (NSDictionary*)event {
  int64_t pos = self.position;
  return @{
    @"processingState" : @(_state),
    @"updatePosition" : @(pos),
    @"updateTime" : @((int64_t)([NSDate date].timeIntervalSince1970 * 1000)),
    @"bufferedPosition" : self.duration ?: @(pos),
    @"icyMetadata" : @{},
    @"duration" : self.duration ?: [NSNull null],
    @"currentIndex" : @(_index),
    @"androidAudioSessionId" : [NSNull null],
    @"errorCode" : _error ? @0 : [NSNull null],
    @"errorMessage" : _error ?: [NSNull null],
  };
}

- (void)broadcast {
  self.emit(OK(self.event));
}

#pragma mark calls

- (void)load:(NSDictionary*)a reply:(DZJAReply)reply {
  if (_loadReply) _loadReply(Fail(@"abort", @"Loading interrupted"));
  _loadReply = nil;
  _byId = [NSMutableDictionary dictionary];
  _root = [a[@"audioSource"] isKindOfClass:[NSDictionary class]] ? [self mutableTree:a[@"audioSource"]] : nil;
  NSString* e = [self reflatten];
  if (e || !_items.count) {
    _state = DZJAIdle;
    reply(Fail(@"0", e ?: @"Empty playlist"));
    return;
  }
  _loadReply = reply;
  _state = DZJALoading;
  NSInteger index = [a[@"initialIndex"] isKindOfClass:[NSNumber class]] ? [a[@"initialIndex"] integerValue] : 0;
  [self goTo:MIN(MAX(index, 0), (NSInteger)_items.count - 1) at:MicrosOf(a[@"initialPosition"])];
  [self broadcast];
}

- (void)play:(DZJAReply)reply {
  if (_playing) {
    reply(Empty());
    return;
  }
  if (_playReply) _playReply(Empty());
  _playReply = reply;
  _playing = YES;
  if (_state == DZJACompleted) {
    [self finishPlay];
    return;
  }
  if (_state == DZJAReady) [self start];
  [self broadcast];
}

- (void)pause {
  if (!_playing) return;
  _playing = NO;
  [_player pause];
  [self broadcast];
  [self finishPlay];
}

- (void)seek:(int64_t)micros index:(NSNumber*)index reply:(DZJAReply)reply {
  if (_state == DZJAIdle || _state == DZJALoading) {
    reply(Empty());
    return;
  }
  if (_seekReply) _seekReply(Empty());
  NSInteger to = index ? index.integerValue : _index;
  if (to < 0 || to >= (NSInteger)_items.count) to = _index;
  if (_state == DZJACompleted) _state = DZJAReady;
  if (to != _index) {
    _seekReply = reply;  // answered when the new item is ready
    [self goTo:to at:MAX(micros, 0)];
    [self broadcast];
    return;
  }
  _seekReply = reply;
  __weak DZJAPlayer* weak = self;
  [_player seekToTime:CMTimeMake(MAX(self.leaf.start, 0) + MAX(micros, 0), 1000000)
      toleranceBefore:kCMTimeZero
       toleranceAfter:kCMTimeZero
    completionHandler:^(BOOL finished) {
      dispatch_async(dispatch_get_main_queue(), ^{
        DZJAPlayer* s = weak;
        if (!s || !s->_seekReply) return;
        DZJAReply r = s->_seekReply;
        s->_seekReply = nil;
        if (s->_playing && s->_player.rate == 0) [s start];
        [s broadcast];
        r(Empty());
      });
    }];
}

/// concatenatingInsertAll / RemoveRange / Move on the source with `id` ("" = the root).
- (nullable NSData*)edit:(NSString*)method args:(NSDictionary*)a {
  NSString* ident = [a[@"id"] isKindOfClass:[NSString class]] ? a[@"id"] : @"";
  NSMutableDictionary* node = ident.length ? _byId[ident] : _root;
  NSMutableArray* kids = [node[@"children"] isKindOfClass:[NSMutableArray class]] ? node[@"children"] : nil;
  if (!kids) return Fail(@"0", @"No such concatenating source");
  NSDictionary* current = self.leaf.source;

  if ([method isEqualToString:@"concatenatingInsertAll"]) {
    NSInteger at = MIN(MAX([a[@"index"] integerValue], 0), (NSInteger)kids.count);
    NSMutableArray* add = [NSMutableArray array];
    for (NSDictionary* c in ([a[@"children"] isKindOfClass:[NSArray class]] ? a[@"children"] : @[]))
      if ([c isKindOfClass:[NSDictionary class]]) [add addObject:[self mutableTree:c]];
    [kids insertObjects:add atIndexes:[NSIndexSet indexSetWithIndexesInRange:NSMakeRange(at, add.count)]];
  } else if ([method isEqualToString:@"concatenatingRemoveRange"]) {
    NSInteger from = MAX([a[@"startIndex"] integerValue], 0), to = MIN([a[@"endIndex"] integerValue], (NSInteger)kids.count);
    if (to > from) [kids removeObjectsInRange:NSMakeRange(from, to - from)];
  } else {  // concatenatingMove
    NSInteger from = [a[@"currentIndex"] integerValue], to = [a[@"newIndex"] integerValue];
    if (from >= 0 && from < (NSInteger)kids.count && to >= 0 && to < (NSInteger)kids.count) {
      id moving = kids[from];
      [kids removeObjectAtIndex:from];
      [kids insertObject:moving atIndex:to];
    }
  }
  NSString* e = [self reflatten];
  if (e) return Fail(@"0", e);
  // Keep playing the same item where it now sits; if it was removed, stop at the next one.
  NSInteger found = -1;
  for (NSInteger i = 0; i < (NSInteger)_items.count; i++)
    if (_items[i].source == current) {
      found = i;
      break;
    }
  if (found >= 0) {
    _index = found;
  } else if (_items.count && _state != DZJAIdle) {
    [self goTo:MIN(_index, (NSInteger)_items.count - 1) at:-1];
  } else if (!_items.count) {
    [self setItem:nil];
    _index = 0;
    _state = DZJAIdle;
  }
  [self broadcast];
  return Empty();
}

- (void)handle:(NSString*)m args:(NSDictionary*)a reply:(DZJAReply)reply {
  double num = [a[@"volume"] ?: a[@"speed"] ?: @0 doubleValue];
  if ([m isEqualToString:@"load"]) {
    [self load:a reply:reply];
  } else if ([m isEqualToString:@"play"]) {
    [self play:reply];
  } else if ([m isEqualToString:@"pause"]) {
    [self pause];
    reply(Empty());
  } else if ([m isEqualToString:@"seek"]) {
    [self seek:MicrosOf(a[@"position"]) index:[a[@"index"] isKindOfClass:[NSNumber class]] ? a[@"index"] : nil reply:reply];
  } else if ([m isEqualToString:@"setVolume"]) {
    _player.volume = (float)num;
    reply(Empty());
  } else if ([m isEqualToString:@"setSpeed"]) {
    _speed = (float)num;
    if (_player.rate != 0) _player.rate = _speed;
    [self broadcast];
    reply(Empty());
  } else if ([m isEqualToString:@"setLoopMode"]) {
    _loop = (DZJALoop)[a[@"loopMode"] integerValue];
    reply(Empty());
  } else if ([m hasPrefix:@"concatenating"]) {
    reply([self edit:m args:a]);
  } else if ([m isEqualToString:@"androidEqualizerGetParameters"]) {
    reply(OK(@{@"parameters" : @{@"minDecibels" : @0.0, @"maxDecibels" : @0.0, @"bands" : @[]}}));
  } else if ([@[ @"setPitch", @"setSkipSilence", @"setShuffleMode", @"setShuffleOrder",
                 @"setAutomaticallyWaitsToMinimizeStalling", @"setCanUseNetworkResourcesForLiveStreamingWhilePaused",
                 @"setPreferredPeakBitRate", @"setPreferredForwardBufferDuration", @"setAndroidAudioAttributes",
                 @"audioEffectSetEnabled", @"androidLoudnessEnhancerSetTargetGain", @"androidEqualizerBandSetGain",
                 @"setAllowsExternalPlayback" ] containsObject:m]) {
    reply(Empty());
  } else {
    reply(nil);
  }
}

- (void)dispose {
  [self pause];
  [self setItem:nil];
  if (_loadReply) _loadReply(Fail(@"abort", @"Player disposed"));
  if (_seekReply) _seekReply(Empty());
  _loadReply = _seekReply = nil;
}

@end

#pragma mark - plugin

@implementation DZJustAudio {
  NSMutableDictionary<NSString*, DZJAPlayer*>* _players;
}

+ (BOOL)handles:(NSString*)channel {
  return [channel hasPrefix:kPrefix];
}

- (instancetype)init {
  if ((self = [super init])) _players = [NSMutableDictionary dictionary];
  return self;
}

- (void)handle:(NSString*)channel data:(NSData*)data reply:(void (^)(NSData* _Nullable))reply {
  DZMethodCall* call = [DZMethodCodec decodeStandardCall:data];
  NSString* m = call.method ?: @"";
  NSDictionary* a = [call.arguments isKindOfClass:[NSDictionary class]] ? call.arguments : @{};
  NSString* rest = [channel substringFromIndex:kPrefix.length];

  if ([rest hasPrefix:@"events."] || [rest hasPrefix:@"data."]) {
    reply(OK(nil));  // EventChannel listen / cancel
    return;
  }
  if ([rest isEqualToString:@"methods"]) {
    NSString* ident = [a[@"id"] isKindOfClass:[NSString class]] ? a[@"id"] : nil;
    if ([m isEqualToString:@"init"] && ident) {
      if (_players[ident]) {
        reply(Fail([NSString stringWithFormat:@"Platform player %@ already exists", ident], nil));
        return;
      }
      _players[ident] = [self newPlayer:ident];
      reply(OK(nil));
    } else if ([m isEqualToString:@"disposePlayer"]) {
      [_players[ident ?: @""] dispose];
      if (ident) [_players removeObjectForKey:ident];
      reply(Empty());
    } else if ([m isEqualToString:@"disposeAllPlayers"]) {
      for (DZJAPlayer* p in _players.allValues) [p dispose];
      [_players removeAllObjects];
      reply(Empty());
    } else {
      reply(nil);
    }
    return;
  }
  if ([rest hasPrefix:@"methods."]) {
    DZJAPlayer* p = _players[[rest substringFromIndex:8]];
    if (!p) {
      reply(Fail(@"0", @"No such player"));
      return;
    }
    [p handle:m args:a reply:reply];
    return;
  }
  reply(nil);
}

- (DZJAPlayer*)newPlayer:(NSString*)ident {
  DZJAPlayer* p = [DZJAPlayer new];
  NSString* events = [NSString stringWithFormat:@"%@events.%@", kPrefix, ident];
  __weak DZJustAudio* weak = self;
  p.emit = ^(NSData* envelope) {
    if (weak.sendEvent) weak.sendEvent(events, envelope);
  };
  p.assetPath = ^NSString*(NSString* uri) {
    // asset:///flutter_assets/<key>: the app's unpacked assets
    NSString* key = [uri substringFromIndex:9];
    if ([key hasPrefix:@"flutter_assets/"]) key = [key substringFromIndex:15];
    return [(weak.assetsDir ?: @"") stringByAppendingPathComponent:key];
  };
  return p;
}

@end
