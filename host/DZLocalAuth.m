#import "DZLocalAuth.h"

#import <LocalAuthentication/LocalAuthentication.h>

#import "DZCodec.h"

// Pigeon custom type tags in local_auth_android 2.x's codec.
static const uint8_t kAuthResultCodeTag = 129;
static const uint8_t kAuthClassificationTag = 130;
static const uint8_t kAuthResultTag = 132;

static DZCustomValue* Custom(uint8_t tag, id value) {
  DZCustomValue* v = [DZCustomValue new];
  v.tag = tag;
  v.value = value;
  return v;
}

static NSData* OK(id _Nullable value) { return [DZStandardCodec encode:@[ value ?: [NSNull null] ]]; }

DZAuthCode DZAuthCodeForLAError(NSInteger laError) {
  switch (laError) {
    case LAErrorUserCancel: return DZAuthUserCanceled;
    case LAErrorSystemCancel:
    case LAErrorAppCancel:
    case LAErrorInvalidContext: return DZAuthSystemCanceled;
    case LAErrorUserFallback: return DZAuthNegativeButton;  // "Use Password" with biometrics only
    case LAErrorBiometryNotEnrolled: return DZAuthNotEnrolled;
    case LAErrorBiometryNotAvailable: return DZAuthHardwareUnavailable;
    case LAErrorBiometryLockout: return DZAuthLockedOutTemporarily;
    case LAErrorPasscodeNotSet: return DZAuthNoCredentials;
    default: return DZAuthUnknownError;  // includes LAErrorAuthenticationFailed
  }
}

NSData* DZAuthResultReply(DZAuthCode code, NSString* _Nullable message) {
  return OK(Custom(kAuthResultTag, @[ Custom(kAuthResultCodeTag, @(code)), message ?: [NSNull null] ]));
}

@implementation DZLocalAuth {
  LAContext* _current;  // the prompt on screen, so stopAuthentication can dismiss it
}

static BOOL CanEvaluate(LAPolicy policy) {
  return [[LAContext new] canEvaluatePolicy:policy error:nil];
}

- (void)handle:(NSString*)method args:(NSArray*)args reply:(void (^)(NSData*))reply {
  if ([method isEqualToString:@"isDeviceSupported"]) {
    reply(OK(@(CanEvaluate(LAPolicyDeviceOwnerAuthentication))));
  } else if ([method isEqualToString:@"deviceCanSupportBiometrics"]) {
    LAContext* c = [LAContext new];
    [c canEvaluatePolicy:LAPolicyDeviceOwnerAuthenticationWithBiometrics error:nil];
    // A comparison is an int in C; box it as a BOOL so the codec writes true/false.
    reply(OK(@((BOOL)(c.biometryType != LABiometryTypeNone))));
  } else if ([method isEqualToString:@"getEnrolledBiometrics"]) {
    // Touch ID counts as Android's "strong" class.
    BOOL enrolled = CanEvaluate(LAPolicyDeviceOwnerAuthenticationWithBiometrics);
    reply(OK(enrolled ? @[ Custom(kAuthClassificationTag, @1) ] : @[]));
  } else if ([method isEqualToString:@"stopAuthentication"]) {
    [_current invalidate];
    _current = nil;
    reply(OK(@YES));
  } else if ([method isEqualToString:@"authenticate"]) {
    [self authenticate:args reply:reply];
  } else {
    reply(OK(nil));
  }
}

- (void)authenticate:(NSArray*)args reply:(void (^)(NSData*))reply {
  if (_current) {
    reply(DZAuthResultReply(DZAuthAlreadyInProgress, nil));
    return;
  }
  // args: [AuthOptions(133)[biometricOnly, sensitiveTransaction, sticky], AuthStrings(131)[reason, ...]]
  DZCustomValue* options = args.count > 0 && [args[0] isKindOfClass:[DZCustomValue class]] ? args[0] : nil;
  DZCustomValue* strings = args.count > 1 && [args[1] isKindOfClass:[DZCustomValue class]] ? args[1] : nil;
  NSArray* opt = [options.value isKindOfClass:[NSArray class]] ? options.value : @[];
  NSArray* str = [strings.value isKindOfClass:[NSArray class]] ? strings.value : @[];
  BOOL biometricOnly = opt.count > 0 && [opt[0] isKindOfClass:[NSNumber class]] && [opt[0] boolValue];
  NSString* reason = str.count > 0 && [str[0] isKindOfClass:[NSString class]] && [str[0] length] ? str[0] : nil;

  LAPolicy policy = biometricOnly ? LAPolicyDeviceOwnerAuthenticationWithBiometrics
                                  : LAPolicyDeviceOwnerAuthentication;
  LAContext* context = [LAContext new];
  NSError* error = nil;
  if (![context canEvaluatePolicy:policy error:&error]) {
    reply(DZAuthResultReply(DZAuthCodeForLAError(error.code), error.localizedDescription));
    return;
  }
  _current = context;
  // macOS shows the reason under "<App> is trying to …"; it must not be empty.
  [context evaluatePolicy:policy
          localizedReason:reason ?: @"unlock this app"
                    reply:^(BOOL success, NSError* err) {
                      dispatch_async(dispatch_get_main_queue(), ^{
                        if (self->_current == context) self->_current = nil;
                        reply(success ? DZAuthResultReply(DZAuthSuccess, nil)
                                      : DZAuthResultReply(DZAuthCodeForLAError(err.code), err.localizedDescription));
                      });
                    }];
}

@end
