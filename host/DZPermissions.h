// Android runtime permissions (permission_handler's channel) answered with
// real macOS authorization: asking shows the macOS system prompt.
#import <Foundation/Foundation.h>

NS_ASSUME_NONNULL_BEGIN

/// permission_handler status values.
typedef NS_ENUM(NSInteger, DZPermissionStatus) {
  DZPermissionDenied = 0,
  DZPermissionGranted = 1,
  DZPermissionRestricted = 2,
  DZPermissionLimited = 3,
  DZPermissionPermanentlyDenied = 4,
};

@interface DZPermissions : NSObject
+ (instancetype)shared;
/// `permission` is permission_handler's Permission.value (camera = 1, …).
- (DZPermissionStatus)statusOf:(NSInteger)permission;
- (void)request:(NSInteger)permission done:(void (^)(DZPermissionStatus status))done;
/// 0 disabled, 1 enabled, 2 not applicable.
- (NSInteger)serviceStatusOf:(NSInteger)permission;
@end

NS_ASSUME_NONNULL_END
