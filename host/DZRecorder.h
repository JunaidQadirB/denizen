// Records what the host presents to an H.264 file at up to 30 fps, with no window or
// screen capture involved: each presented Metal texture is copied into the video.
// Driven through a control file (a FIFO) one command per line:
//
//   start <path.mp4>    begin a new recording (ends any running one)
//   stop                finish it; the host then prints "[denizen] recorded <path>"
//   snap <path.png>     write the next presented frame as a PNG (adb shell screencap)
//   before <ms> <path>  with DENIZEN_KEEP_FRAMES=1: write the newest frame presented at least
//                       <ms> ago (a test failure's screen, from before flutter_test cleared it)
//   settle <ms> [path]  wait until no frame has been presented for <ms> (at most 10 s),
//                       print "[denizen] settled after N ms", then snap to path if given
//
// For phone-style footage it paints an Android status bar (9:41, battery) over the top
// system-bar padding, in the icon brightness the app asked for.
#import <Foundation/Foundation.h>
#import <Metal/Metal.h>

NS_ASSUME_NONNULL_BEGIN

@interface DZRecorder : NSObject
- (instancetype)initWithDevice:(id<MTLDevice>)device;
/// Height in pixels of the painted status bar (0: none).
@property(nonatomic) double statusBarHeight;
/// Pixels per dp, for sizing the status bar's text and icons.
@property(nonatomic) double pixelRatio;
/// YES when the app asked for light (white) status bar icons.
@property(atomic) BOOL lightStatusIcons;
/// Asks the engine for a frame; a recording starts with one even when the screen is still.
@property(nonatomic, copy, nullable) void (^requestFrame)(void);
/// Reads commands from `path` (created as a FIFO if missing) on a background thread.
- (void)listenOnControlFile:(NSString*)path;
/// Called for every presented frame, before the command buffer is committed.
- (void)captureTexture:(id<MTLTexture>)texture commandBuffer:(id<MTLCommandBuffer>)commandBuffer;
@end

NS_ASSUME_NONNULL_END
