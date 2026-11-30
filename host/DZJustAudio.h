// just_audio (Android side, 0.10) on AVPlayer. The Android plugin wraps ExoPlayer; this
// keeps its wire behaviour: playlists of progressive/HLS sources (nested concatenating,
// clipping and looping sources flatten into one list of items, as ExoPlayer's windows do),
// loop modes, playback events on com.ryanheise.just_audio.events.<id>, and a `play` call
// that replies only once playback pauses or completes.
//
// Not supported: DASH and silence sources (load fails with an error), shuffle (accepted,
// plays in order), pitch, skip-silence and the Android audio effects (accepted, no effect).
#import <Foundation/Foundation.h>

NS_ASSUME_NONNULL_BEGIN

@interface DZJustAudio : NSObject
/// Sends one event-channel message (an encoded success or error envelope).
@property(nonatomic, copy, nullable) void (^sendEvent)(NSString* channel, NSData* envelope);
/// The app's unpacked flutter_assets, for asset:///flutter_assets/<key> sources.
@property(nonatomic, copy, nullable) NSString* assetsDir;
+ (BOOL)handles:(NSString*)channel;
/// One standard-codec method call. `reply` may run later (load, play, seek) and gets nil
/// for a method this doesn't implement.
- (void)handle:(NSString*)channel data:(NSData*)data reply:(void (^)(NSData* _Nullable))reply;
@end

NS_ASSUME_NONNULL_END
