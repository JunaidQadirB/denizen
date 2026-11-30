#import "DZWakelock.h"

#import <IOKit/pwr_mgt/IOPMLib.h>

#import "DZCodec.h"

static NSData* OK(id _Nullable value) { return [DZStandardCodec encode:@[ value ?: [NSNull null] ]]; }

@implementation DZWakelock {
  IOPMAssertionID _assertion;
  uint8_t _isEnabledTag;  // IsEnabledMessage's codec tag: ToggleMessage's + 1
}

- (instancetype)init {
  if ((self = [super init])) _isEnabledTag = 130;  // pigeon 25 numbering, until a toggle says otherwise
  return self;
}

- (void)dealloc {
  [self setEnabled:NO];
}

- (BOOL)holdingAssertion {
  return _assertion != kIOPMNullAssertionID;
}

- (void)setEnabled:(BOOL)on {
  if (on && !self.holdingAssertion) {
    IOPMAssertionCreateWithName(kIOPMAssertionTypePreventUserIdleDisplaySleep, kIOPMAssertionLevelOn,
                                CFSTR("An Android app asked to keep the screen on (wakelock)"), &_assertion);
  } else if (!on && self.holdingAssertion) {
    IOPMAssertionRelease(_assertion);
    _assertion = kIOPMNullAssertionID;
  }
}

- (NSData*)handle:(NSString*)method args:(NSArray*)args {
  if ([method isEqualToString:@"toggle"]) {
    DZCustomValue* msg = [args.firstObject isKindOfClass:[DZCustomValue class]] ? args.firstObject : nil;
    NSArray* fields = [msg.value isKindOfClass:[NSArray class]] ? msg.value : @[];
    if (msg) _isEnabledTag = msg.tag + 1;
    [self setEnabled:[fields.firstObject isKindOfClass:[NSNumber class]] && [fields.firstObject boolValue]];
    return OK(nil);
  }
  if ([method isEqualToString:@"isEnabled"]) {
    DZCustomValue* reply = [DZCustomValue new];
    reply.tag = _isEnabledTag;
    reply.value = @[ @(self.holdingAssertion) ];
    return OK(reply);
  }
  return nil;
}

@end
