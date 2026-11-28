#import "AOMPermissions.h"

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

@interface AOMPermissions () <CLLocationManagerDelegate>
@end

@implementation AOMPermissions {
  CLLocationManager* _location;
  NSMutableArray<void (^)(AOMPermissionStatus)>* _locationWaiters;
}

+ (instancetype)shared {
  static AOMPermissions* p;
  static dispatch_once_t once;
  dispatch_once(&once, ^{ p = [AOMPermissions new]; });
  return p;
}

static AOMPermissionStatus fromAV(AVAuthorizationStatus s) {
  switch (s) {
    case AVAuthorizationStatusAuthorized: return AOMPermissionGranted;
    case AVAuthorizationStatusDenied: return AOMPermissionPermanentlyDenied;
    case AVAuthorizationStatusRestricted: return AOMPermissionRestricted;
    default: return AOMPermissionDenied;
  }
}

static AOMPermissionStatus fromCL(CLAuthorizationStatus s) {
  switch (s) {
    case kCLAuthorizationStatusAuthorizedAlways: return AOMPermissionGranted;
    case kCLAuthorizationStatusDenied: return AOMPermissionPermanentlyDenied;
    case kCLAuthorizationStatusRestricted: return AOMPermissionRestricted;
    default: return AOMPermissionDenied;
  }
}

static AOMPermissionStatus fromEK(EKAuthorizationStatus s) {
  switch (s) {
    case EKAuthorizationStatusFullAccess:
    case EKAuthorizationStatusWriteOnly: return AOMPermissionGranted;
    case EKAuthorizationStatusDenied: return AOMPermissionPermanentlyDenied;
    case EKAuthorizationStatusRestricted: return AOMPermissionRestricted;
    default: return AOMPermissionDenied;
  }
}

static AOMPermissionStatus fromPH(PHAuthorizationStatus s) {
  switch (s) {
    case PHAuthorizationStatusAuthorized: return AOMPermissionGranted;
    case PHAuthorizationStatusLimited: return AOMPermissionLimited;
    case PHAuthorizationStatusDenied: return AOMPermissionPermanentlyDenied;
    case PHAuthorizationStatusRestricted: return AOMPermissionRestricted;
    default: return AOMPermissionDenied;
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

- (AOMPermissionStatus)statusOf:(NSInteger)p {
  switch (p) {
    case kCamera: return fromAV([AVCaptureDevice authorizationStatusForMediaType:AVMediaTypeVideo]);
    case kMicrophone:
    case kSpeech: return fromAV([AVCaptureDevice authorizationStatusForMediaType:AVMediaTypeAudio]);
    case kLocation:
    case kLocationAlways:
    case kLocationWhenInUse: return fromCL([self locationManager].authorizationStatus);
    case kContacts: {
      CNAuthorizationStatus s = [CNContactStore authorizationStatusForEntityType:CNEntityTypeContacts];
      return s == CNAuthorizationStatusAuthorized ? AOMPermissionGranted
             : s == CNAuthorizationStatusDenied   ? AOMPermissionPermanentlyDenied
             : s == CNAuthorizationStatusRestricted ? AOMPermissionRestricted
                                                    : AOMPermissionDenied;
    }
    case kCalendar:
    case kCalendarWriteOnly:
    case kCalendarFullAccess: return fromEK([EKEventStore authorizationStatusForEntityType:EKEntityTypeEvent]);
    case kReminders: return fromEK([EKEventStore authorizationStatusForEntityType:EKEntityTypeReminder]);
    case kPhotos:
    case kPhotosAddOnly:
    case kMediaLibrary: return fromPH([PHPhotoLibrary authorizationStatusForAccessLevel:PHAccessLevelReadWrite]);
    case kPhone:
    case kSms: return AOMPermissionRestricted;  // no telephony on a Mac
    case kNotification: return AOMPermissionDenied;  // only known after asking
    default:
      // Storage, videos/audio files, sensors, bluetooth, battery…: a Mac app
      // needs no runtime grant for these.
      return AOMPermissionGranted;
  }
}

- (void)request:(NSInteger)p done:(void (^)(AOMPermissionStatus))done {
  AOMPermissionStatus current = [self statusOf:p];
  if (current != AOMPermissionDenied && p != kNotification) {
    done(current);
    return;
  }
  void (^onMain)(AOMPermissionStatus) = ^(AOMPermissionStatus s) {
    dispatch_async(dispatch_get_main_queue(), ^{ done(s); });
  };
  void (^answer)(BOOL) = ^(BOOL ok) { onMain(ok ? AOMPermissionGranted : AOMPermissionPermanentlyDenied); };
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
      done(AOMPermissionDenied);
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
  AOMPermissionStatus s = fromCL(manager.authorizationStatus);
  NSArray* waiters = [_locationWaiters copy];
  [_locationWaiters removeAllObjects];
  for (void (^w)(AOMPermissionStatus) in waiters) w(s);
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
