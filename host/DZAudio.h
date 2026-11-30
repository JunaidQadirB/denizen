// audioplayers (Android side, audioplayers_android 5.x) on AVPlayer: one AVPlayer per
// playerId, events on xyz.luan/audioplayers/events/<playerId> as the Android plugin
// sends them (audio.onPrepared, audio.onDuration, audio.onComplete, audio.onSeekComplete).
#import <Foundation/Foundation.h>

NS_ASSUME_NONNULL_BEGIN

@interface DZAudio : NSObject
/// Sends one event-channel message (an encoded success or error envelope).
@property(nonatomic, copy, nullable) void (^sendEvent)(NSString* channel, NSData* envelope);
+ (BOOL)handles:(NSString*)channel;
/// One standard-codec method call; `reply` gets the encoded envelope (nil: not implemented).
- (void)handle:(NSString*)channel data:(NSData*)data reply:(void (^)(NSData* _Nullable))reply;
@end

NS_ASSUME_NONNULL_END
