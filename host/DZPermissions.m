#import "DZPermissions.h"

#import <AVFoundation/AVFoundation.h>
#import <Contacts/Contacts.h>
#import <CoreLocation/CoreLocation.h>
#import <EventKit/EventKit.h>
#import <Photos/Photos.h>
#import <UserNotifications/UserNotifications.h>

// permission_handler Permission.value codes.
enum {
  kCalendar = 0, kCamera = 1, kContacts = 2, kLocation = 3, kLocationAlways = 4, kLocationWhenInUse = 5,
  kMediaLibrary = 6, kMicrophone = 7, kPhone = 8, kPhotos = 9, kPhotosAddOnly = 10, kReminders = 11,
  kSms = 13, kSpeech = 14, kStorage = 15, kNotification = 17, kVideos = 32, kAudio = 33,
  kCalendarWriteOnly = 36, kCalendarFullAccess = 37,
};

@interface DZPermissions () <CLLocationManagerDelegate>
@end

@implementation DZPermissions {
  CLLocationManager* _location;
  NSMutableArray<void (^)(DZPermissionStatus)>* _locationWaiters;
}

+ (instancetype)shared {
  static DZPermissions* p;
  static dispatch_once_t once;
  dispatch_once(&once, ^{ p = [DZPermissions new]; });
  return p;
}

static DZPermissionStatus fromAV(AVAuthorizationStatus s) {
  switch (s) {
    case AVAuthorizationStatusAuthorized: return DZPermissionGranted;
    case AVAuthorizationStatusDenied: return DZPermissionPermanentlyDenied;
    case AVAuthorizationStatusRestricted: return DZPermissionRestricted;
    default: return DZPermissionDenied;
  }
}

static DZPermissionStatus fromCL(CLAuthorizationStatus s) {
  switch (s) {
    case kCLAuthorizationStatusAuthorizedAlways: return DZPermissionGranted;
    case kCLAuthorizationStatusDenied: return DZPermissionPermanentlyDenied;
    case kCLAuthorizationStatusRestricted: return DZPermissionRestricted;
    default: return DZPermissionDenied;
  }
}

static DZPermissionStatus fromEK(EKAuthorizationStatus s) {
  switch (s) {
    case EKAuthorizationStatusFullAccess:
    case EKAuthorizationStatusWriteOnly: return DZPermissionGranted;
    case EKAuthorizationStatusDenied: return DZPermissionPermanentlyDenied;
    case EKAuthorizationStatusRestricted: return DZPermissionRestricted;
    default: return DZPermissionDenied;
  }
}

static DZPermissionStatus fromPH(PHAuthorizationStatus s) {
  switch (s) {
    case PHAuthorizationStatusAuthorized: return DZPermissionGranted;
    case PHAuthorizationStatusLimited: return DZPermissionLimited;
    case PHAuthorizationStatusDenied: return DZPermissionPermanentlyDenied;
    case PHAuthorizationStatusRestricted: return DZPermissionRestricted;
    default: return DZPermissionDenied;
  }
}

/// UserNotifications needs a real .app bundle; a bare binary crashes it.
static BOOL inAppBundle(void) {
  return [NSBundle.mainBundle.bundlePath hasSuffix:@".app"];
}

- (CLLocationManager*)locationManager {
  if (!_location) {
    _location = [CLLocationManager new];
    _location.delegate = self;
    _locationWaiters = [NSMutableArray array];
  }
  return _location;
}

- (DZPermissionStatus)statusOf:(NSInteger)p {
  switch (p) {
    case kCamera: return fromAV([AVCaptureDevice authorizationStatusForMediaType:AVMediaTypeVideo]);
    case kMicrophone:
    case kSpeech: return fromAV([AVCaptureDevice authorizationStatusForMediaType:AVMediaTypeAudio]);
    case kLocation:
    case kLocationAlways:
    case kLocationWhenInUse: return fromCL([self locationManager].authorizationStatus);
    case kContacts: {
      CNAuthorizationStatus s = [CNContactStore authorizationStatusForEntityType:CNEntityTypeContacts];
      return s == CNAuthorizationStatusAuthorized ? DZPermissionGranted
             : s == CNAuthorizationStatusDenied   ? DZPermissionPermanentlyDenied
             : s == CNAuthorizationStatusRestricted ? DZPermissionRestricted
                                                    : DZPermissionDenied;
    }
    case kCalendar:
    case kCalendarWriteOnly:
    case kCalendarFullAccess: return fromEK([EKEventStore authorizationStatusForEntityType:EKEntityTypeEvent]);
    case kReminders: return fromEK([EKEventStore authorizationStatusForEntityType:EKEntityTypeReminder]);
    case kPhotos:
    case kPhotosAddOnly:
    case kMediaLibrary: return fromPH([PHPhotoLibrary authorizationStatusForAccessLevel:PHAccessLevelReadWrite]);
    case kPhone:
    case kSms: return DZPermissionRestricted;  // no telephony on a Mac
    case kNotification: return DZPermissionDenied;  // only known after asking
    default:
      // Storage, videos/audio files, sensors, bluetooth, battery…: a Mac app
      // needs no runtime grant for these.
      return DZPermissionGranted;
  }
}

- (void)request:(NSInteger)p done:(void (^)(DZPermissionStatus))done {
  DZPermissionStatus current = [self statusOf:p];
  if (current != DZPermissionDenied && p != kNotification) {
    done(current);
    return;
  }
  void (^onMain)(DZPermissionStatus) = ^(DZPermissionStatus s) {
    dispatch_async(dispatch_get_main_queue(), ^{ done(s); });
  };
  void (^answer)(BOOL) = ^(BOOL ok) { onMain(ok ? DZPermissionGranted : DZPermissionPermanentlyDenied); };
  if (p == kCamera) {
    [AVCaptureDevice requestAccessForMediaType:AVMediaTypeVideo completionHandler:answer];
  } else if (p == kMicrophone || p == kSpeech) {
    [AVCaptureDevice requestAccessForMediaType:AVMediaTypeAudio completionHandler:answer];
  } else if (p == kLocation || p == kLocationAlways || p == kLocationWhenInUse) {
    [self locationManager];
    [_locationWaiters addObject:[done copy]];
    [[self locationManager] requestAlwaysAuthorization];
  } else if (p == kContacts) {
    [[CNContactStore new] requestAccessForEntityType:CNEntityTypeContacts
                                   completionHandler:^(BOOL ok, NSError* e) { answer(ok); }];
  } else if (p == kCalendar || p == kCalendarWriteOnly || p == kCalendarFullAccess) {
    [[EKEventStore new] requestFullAccessToEventsWithCompletion:^(BOOL ok, NSError* e) { answer(ok); }];
  } else if (p == kReminders) {
    [[EKEventStore new] requestFullAccessToRemindersWithCompletion:^(BOOL ok, NSError* e) { answer(ok); }];
  } else if (p == kPhotos || p == kPhotosAddOnly || p == kMediaLibrary) {
    [PHPhotoLibrary requestAuthorizationForAccessLevel:PHAccessLevelReadWrite
                                               handler:^(PHAuthorizationStatus s) { onMain(fromPH(s)); }];
  } else if (p == kNotification) {
    if (!inAppBundle()) {
      done(DZPermissionDenied);
      return;
    }
    [UNUserNotificationCenter.currentNotificationCenter
        requestAuthorizationWithOptions:UNAuthorizationOptionAlert | UNAuthorizationOptionSound | UNAuthorizationOptionBadge
                      completionHandler:^(BOOL ok, NSError* e) { answer(ok); }];
  } else {
    done(current);
  }
}

- (void)locationManagerDidChangeAuthorization:(CLLocationManager*)manager {
  if (manager.authorizationStatus == kCLAuthorizationStatusNotDetermined) return;
  DZPermissionStatus s = fromCL(manager.authorizationStatus);
  NSArray* waiters = [_locationWaiters copy];
  [_locationWaiters removeAllObjects];
  for (void (^w)(DZPermissionStatus) in waiters) w(s);
}

- (NSInteger)serviceStatusOf:(NSInteger)p {
  switch (p) {
    case kLocation:
    case kLocationAlways:
    case kLocationWhenInUse: return CLLocationManager.locationServicesEnabled ? 1 : 0;
    case kPhone:
    case kSms: return 2;
    default: return 2;
  }
}
@end
