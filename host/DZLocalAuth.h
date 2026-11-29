// local_auth_android's LocalAuthApi on the Mac: Touch ID through LocalAuthentication,
// with the Mac's login password as the fallback (Android's "device credential").
#import <Foundation/Foundation.h>

NS_ASSUME_NONNULL_BEGIN

/// local_auth_android 2.x AuthResultCode, by index.
typedef NS_ENUM(NSInteger, DZAuthCode) {
  DZAuthSuccess = 0,
  DZAuthNegativeButton = 1,
  DZAuthUserCanceled = 2,
  DZAuthSystemCanceled = 3,
  DZAuthTimeout = 4,
  DZAuthAlreadyInProgress = 5,
  DZAuthNoCredentials = 8,
  DZAuthNoHardware = 9,
  DZAuthHardwareUnavailable = 10,
  DZAuthNotEnrolled = 11,
  DZAuthLockedOutTemporarily = 12,
  DZAuthLockedOutPermanently = 13,
  DZAuthUnknownError = 16,
};

/// The AuthResultCode for an LAError code.
DZAuthCode DZAuthCodeForLAError(NSInteger laError);

/// The pigeon reply carrying AuthResult(code, message).
NSData* DZAuthResultReply(DZAuthCode code, NSString* _Nullable message);

@interface DZLocalAuth : NSObject
/// One LocalAuthApi call; `reply` gets the encoded pigeon reply, possibly later.
- (void)handle:(NSString*)method args:(NSArray*)args reply:(void (^)(NSData*))reply;
@end

NS_ASSUME_NONNULL_END
