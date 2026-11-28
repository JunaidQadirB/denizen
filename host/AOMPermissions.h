// Android runtime permissions (permission_handler's channel) answered with
// real macOS authorization: asking shows the macOS system prompt.
#import <Foundation/Foundation.h>

NS_ASSUME_NONNULL_BEGIN

/// permission_handler status values.
typedef NS_ENUM(NSInteger, AOMPermissionStatus) {
  AOMPermissionDenied = 0,
  AOMPermissionGranted = 1,
  AOMPermissionRestricted = 2,
  AOMPermissionLimited = 3,
  AOMPermissionPermanentlyDenied = 4,
};

@interface AOMPermissions : NSObject
+ (instancetype)shared;
/// `permission` is permission_handler's Permission.value (camera = 1, …).
- (AOMPermissionStatus)statusOf:(NSInteger)permission;
- (void)request:(NSInteger)permission done:(void (^)(AOMPermissionStatus status))done;
/// 0 disabled, 1 enabled, 2 not applicable.
- (NSInteger)serviceStatusOf:(NSInteger)permission;
@end

NS_ASSUME_NONNULL_END
