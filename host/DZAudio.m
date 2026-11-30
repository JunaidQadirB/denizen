#import "DZAudio.h"

#import <AVFoundation/AVFoundation.h>

#import "DZCodec.h"
#import "DZPlugin.h"

static NSString* const kMethods = @"xyz.luan/audioplayers";
static NSString* const kGlobal = @"xyz.luan/audioplayers.global";
static NSString* const kEvents = @"xyz.luan/audioplayers/events/";

typedef NS_ENUM(NSInteger, DZReleaseMode) { DZReleaseRelease, DZReleaseLoop, DZReleaseStop };

#pragma mark - one player

@interface DZAudioPlayer : NSObject
@property(nonatomic, copy) void (^emit)(NSDictionary* event);
@property(nonatomic, copy) void (^emitError)(NSString* code, NSString* message);
@property(nonatomic) DZReleaseMode releaseMode;
@property(nonatomic) float volume;
@property(nonatomic) float rate;
@property(nonatomic, readonly) BOOL prepared;
@end

@implementation DZAudioPlayer {
  AVPlayer* _player;
  AVPlayerItem* _item;
  id _endObserver;
  BOOL _playing;     // the app asked to play; starts once prepared
  int64_t _seekTo;   // ms, applied once prepared; -1 none
}

- (instancetype)init {
  if ((self = [super init])) {
    _player = [AVPlayer new];
    _player.actionAtItemEnd = AVPlayerActionAtItemEndPause;
    _volume = 1;
    _rate = 1;
    _seekTo = -1;
  }
  return self;
}

- (void)dealloc {
  [self setURL:nil];
}

- (void)setURL:(nullable NSURL*)url {
  if (_item) {
    [_item removeObserver:self forKeyPath:@"status"];
    [NSNotificationCenter.defaultCenter removeObserver:_endObserver];
    _endObserver = nil;
  }
  [_player pause];
  _prepared = NO;
  _playing = NO;
  _seekTo = -1;
  _item = url ? [AVPlayerItem playerItemWithURL:url] : nil;
  [_player replaceCurrentItemWithPlayerItem:_item];
  if (!_item) return;
  [_item addObserver:self forKeyPath:@"status" options:NSKeyValueObservingOptionNew context:NULL];
  __weak DZAudioPlayer* weak = self;
  _endObserver = [NSNotificationCenter.defaultCenter addObserverForName:AVPlayerItemDidPlayToEndTimeNotification
                                                                 object:_item
                                                                  queue:NSOperationQueue.mainQueue
                                                             usingBlock:^(NSNotification* n) { [weak completed]; }];
}

- (void)observeValueForKeyPath:(NSString*)keyPath ofObject:(id)object change:(NSDictionary*)change context:(void*)context {
  dispatch_async(dispatch_get_main_queue(), ^{
    if (object != self->_item) return;
    if (self->_item.status == AVPlayerItemStatusReadyToPlay && !self->_prepared) {
      self->_prepared = YES;
      self.emit(@{@"event" : @"audio.onDuration", @"value" : self.duration ?: @0});
      self.emit(@{@"event" : @"audio.onPrepared", @"value" : @YES});
      if (self->_seekTo >= 0) [self seek:self->_seekTo];
      if (self->_playing) [self start];
    } else if (self->_item.status == AVPlayerItemStatusFailed) {
      self->_prepared = NO;
      self.emitError(@"AndroidAudioError", self->_item.error.localizedDescription ?: @"Failed to load the audio source");
    }
  });
}

- (nullable NSNumber*)duration {
  if (!_prepared) return nil;
  CMTime d = _item.duration;
  if (CMTIME_IS_INDEFINITE(d) || !CMTIME_IS_VALID(d)) return nil;  // live stream
  return @((int64_t)llround(CMTimeGetSeconds(d) * 1000));
}

- (nullable NSNumber*)position {
  if (!_prepared) return nil;
  return @((int64_t)llround(CMTimeGetSeconds(_player.currentTime) * 1000));
}

- (void)start {
  _player.volume = _volume;
  [_player playImmediatelyAtRate:_rate];
}

- (void)play {
  if (!_item) return;  // released: the app sets a source again first
  _playing = YES;
  if (_prepared) [self start];
}

- (void)pause {
  _playing = NO;
  [_player pause];
}

- (void)stop {
  if (_releaseMode == DZReleaseRelease) {
    [self setURL:nil];
    return;
  }
  [self pause];
  if (_prepared) [self seek:0];
}

- (void)seek:(int64_t)ms {
  if (!_prepared) {
    _seekTo = ms;
    return;
  }
  _seekTo = -1;
  __weak DZAudioPlayer* weak = self;
  [_player seekToTime:CMTimeMake(ms, 1000)
      toleranceBefore:kCMTimeZero
       toleranceAfter:kCMTimeZero
    completionHandler:^(BOOL finished) {
      dispatch_async(dispatch_get_main_queue(), ^{ weak.emit(@{@"event" : @"audio.onSeekComplete"}); });
    }];
}

- (void)setVolume:(float)volume {
  _volume = volume;
  _player.volume = volume;
}

- (void)setRate:(float)rate {
  _rate = rate;
  if (_player.rate != 0) _player.rate = rate;
}

- (void)completed {
  if (_releaseMode == DZReleaseLoop) {
    [_player seekToTime:kCMTimeZero];
    [self start];
  } else {
    [self stop];
  }
  self.emit(@{@"event" : @"audio.onComplete"});
}

@end

#pragma mark - plugin

@implementation DZAudio {
  NSMutableDictionary<NSString*, DZAudioPlayer*>* _players;
}

+ (BOOL)handles:(NSString*)channel {
  return [channel hasPrefix:kMethods];  // methods, .global, .global/events, /events/<id>
}

- (instancetype)init {
  if ((self = [super init])) _players = [NSMutableDictionary dictionary];
  return self;
}

static NSData* OK(id _Nullable v) { return [DZMethodCodec encodeStandardSuccess:v]; }

/// "ReleaseMode.loop" or "loop" -> mode.
static DZReleaseMode ReleaseModeFrom(id value) {
  NSString* s = [value isKindOfClass:[NSString class]] ? [[value componentsSeparatedByString:@"."].lastObject lowercaseString] : @"";
  if ([s isEqualToString:@"loop"]) return DZReleaseLoop;
  if ([s isEqualToString:@"stop"]) return DZReleaseStop;
  return DZReleaseRelease;
}

- (NSURL*)urlFor:(NSString*)url local:(BOOL)local {
  if ([url hasPrefix:@"file://"]) return [NSURL URLWithString:url];
  if (local || [url hasPrefix:@"/"]) return [NSURL fileURLWithPath:url];
  return [NSURL URLWithString:url];
}

- (DZAudioPlayer*)newPlayer:(NSString*)playerId {
  DZAudioPlayer* p = [DZAudioPlayer new];
  NSString* events = [kEvents stringByAppendingString:playerId];
  __weak DZAudio* weak = self;
  p.emit = ^(NSDictionary* event) {
    if (weak.sendEvent) weak.sendEvent(events, OK(event));
  };
  p.emitError = ^(NSString* code, NSString* message) {
    if (weak.sendEvent) weak.sendEvent(events, [DZMethodCodec encodeStandardErrorCode:code message:message]);
  };
  return p;
}

- (void)handle:(NSString*)channel data:(NSData*)data reply:(void (^)(NSData* _Nullable))reply {
  DZMethodCall* call = [DZMethodCodec decodeStandardCall:data];
  NSString* m = call.method ?: @"";
  NSDictionary* a = [call.arguments isKindOfClass:[NSDictionary class]] ? call.arguments : @{};

  if ([channel hasPrefix:kEvents] || [channel hasSuffix:@"/events"]) {
    reply(OK(nil));  // EventChannel listen / cancel
    return;
  }
  if ([channel isEqualToString:kGlobal]) {
    if ([m isEqualToString:@"init"]) [_players removeAllObjects];
    reply(OK(@1));  // init, setAudioContext, emitLog, emitError
    return;
  }

  NSString* playerId = [a[@"playerId"] isKindOfClass:[NSString class]] ? a[@"playerId"] : nil;
  if (!playerId) {
    reply(OK(nil));
    return;
  }
  if ([m isEqualToString:@"create"]) {
    _players[playerId] = [self newPlayer:playerId];
    reply(OK(@1));
    return;
  }
  DZAudioPlayer* p = _players[playerId];
  if (!p) {
    reply([DZMethodCodec encodeStandardErrorCode:@"AndroidAudioError"
                                         message:@"Player has not yet been created or has already been disposed."]);
    return;
  }
  double num = [a[@"volume"] ?: a[@"playbackRate"] ?: a[@"position"] doubleValue];

  if ([m isEqualToString:@"setSourceUrl"]) {
    NSString* url = [a[@"url"] isKindOfClass:[NSString class]] ? a[@"url"] : nil;
    NSURL* u = url ? [self urlFor:url local:[a[@"isLocal"] boolValue]] : nil;
    if (!u || (u.isFileURL && ![NSFileManager.defaultManager fileExistsAtPath:u.path])) {
      reply([DZMethodCodec encodeStandardErrorCode:@"AndroidAudioError" message:@"Failed to set source."]);
      return;
    }
    [p setURL:u];
  } else if ([m isEqualToString:@"setSourceBytes"]) {
    NSData* bytes = [a[@"bytes"] isKindOfClass:[NSData class]] ? a[@"bytes"] : nil;
    NSString* path = [NSTemporaryDirectory() stringByAppendingPathComponent:[NSUUID UUID].UUIDString];
    if (!bytes || ![bytes writeToFile:path atomically:NO]) {
      reply([DZMethodCodec encodeStandardErrorCode:@"AndroidAudioError" message:@"bytes are required"]);
      return;
    }
    [p setURL:[NSURL fileURLWithPath:path]];
  } else if ([m isEqualToString:@"resume"]) {
    [p play];
  } else if ([m isEqualToString:@"pause"]) {
    [p pause];
  } else if ([m isEqualToString:@"stop"]) {
    [p stop];
  } else if ([m isEqualToString:@"release"]) {
    [p setURL:nil];
  } else if ([m isEqualToString:@"seek"]) {
    [p seek:(int64_t)num];
  } else if ([m isEqualToString:@"setVolume"]) {
    p.volume = (float)num;
  } else if ([m isEqualToString:@"setPlaybackRate"]) {
    p.rate = (float)num;
  } else if ([m isEqualToString:@"setReleaseMode"]) {
    p.releaseMode = ReleaseModeFrom(a[@"releaseMode"]);
  } else if ([m isEqualToString:@"getDuration"]) {
    reply(OK([p duration]));
    return;
  } else if ([m isEqualToString:@"getCurrentPosition"]) {
    reply(OK([p position]));
    return;
  } else if ([m isEqualToString:@"dispose"]) {
    [p setURL:nil];
    [_players removeObjectForKey:playerId];
  } else if (![@[ @"setBalance", @"setPlayerMode", @"setAudioContext", @"emitLog", @"emitError" ] containsObject:m]) {
    reply(nil);  // not implemented
    return;
  }
  reply(OK(@1));
}

@end

#pragma mark - audio_session

/// audio_session (used by just_audio and others): a Mac app always has audio focus, so
/// focus requests succeed, and the Android volume and routing queries get a phone's
/// ordinary answers (normal ringer, speaker, nothing muted).
@interface DZAudioSession : NSObject <DZMethodPlugin>
@end

@implementation DZAudioSession {
  id _configuration;
}

- (NSArray<NSString*>*)channels {
  return @[ @"com.ryanheise.audio_session", @"com.ryanheise.android_audio_manager" ];
}

- (void)handle:(DZMethodCall*)call channel:(NSString*)channel reply:(DZReply)reply {
  NSString* m = call.method;
  NSArray* args = [call.arguments isKindOfClass:[NSArray class]] ? call.arguments : @[];
  if ([m isEqualToString:@"setConfiguration"]) {
    _configuration = args.firstObject == [NSNull null] ? nil : args.firstObject;
    reply(DZOk(nil));
  } else if ([m isEqualToString:@"getConfiguration"]) {
    reply(DZOk(_configuration));
  } else if ([@[ @"requestAudioFocus", @"abandonAudioFocus", @"isSpeakerphoneOn" ] containsObject:m]) {
    reply(DZOk(@YES));
  } else if ([m hasPrefix:@"is"]) {  // isVolumeFixed, isStreamMute, isMicrophoneMute, isMusicActive…
    reply(DZOk(@NO));
  } else if ([m isEqualToString:@"getRingerMode"]) {
    reply(DZOk(@2));  // RINGER_MODE_NORMAL
  } else if ([m isEqualToString:@"getStreamMaxVolume"] || [m isEqualToString:@"getStreamVolume"]) {
    reply(DZOk(@15));
  } else if ([m isEqualToString:@"getStreamVolumeDb"]) {
    reply(DZOk(@0.0));
  } else if ([@[ @"getStreamMinVolume", @"getMode", @"getAllowedCapturePolicy", @"generateAudioSessionId" ] containsObject:m]) {
    reply(DZOk(@0));
  } else if ([m isEqualToString:@"getAvailableCommunicationDevices"] || [m isEqualToString:@"getDevices"] ||
             [m isEqualToString:@"getMicrophones"]) {
    reply(DZOk(@[]));
  } else if ([m isEqualToString:@"getParameters"]) {
    reply(DZOk(@""));
  } else {
    reply(DZOk(nil));  // adjust*/set* volume and routing, sound effects: nothing to change on a Mac
  }
}

@end
