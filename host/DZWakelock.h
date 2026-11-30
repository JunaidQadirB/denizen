// wakelock_plus's WakelockPlusApi on the Mac: "keep the screen on" holds an IOKit
// power assertion that stops the display (and so the Mac) from idling to sleep.
#import <Foundation/Foundation.h>

NS_ASSUME_NONNULL_BEGIN

@interface DZWakelock : NSObject
@property(nonatomic, readonly) BOOL holdingAssertion;
/// One WakelockPlusApi call (toggle, isEnabled); the encoded pigeon reply, nil if unknown.
- (nullable NSData*)handle:(NSString*)method args:(NSArray*)args;
@end

NS_ASSUME_NONNULL_END
