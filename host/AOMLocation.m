// geolocator (Android side) on CoreLocation: permission, service status,
// current/last position, and the position event stream.
#import <CoreLocation/CoreLocation.h>

#import "AOMChannels.h"
#import "AOMPlugin.h"

static NSString* const kMethods = @"flutter.baseflow.com/geolocator_android";
static NSString* const kUpdates = @"flutter.baseflow.com/geolocator_updates_android";
static NSString* const kService = @"flutter.baseflow.com/geolocator_service_updates_android";

@interface AOMLocation : NSObject <AOMMethodPlugin, CLLocationManagerDelegate>
@property(nonatomic, weak) AOMChannels* host;
@end

@implementation AOMLocation {
  CLLocationManager* _lm;
  NSMutableArray<AOMReply>* _positionWaiters;
  NSMutableArray<AOMReply>* _permissionWaiters;
  BOOL _streaming;
}

- (NSArray<NSString*>*)channels {
  return @[ kMethods, kUpdates, kService ];
}

- (CLLocationManager*)lm {
  if (!_lm) {
    _lm = [CLLocationManager new];
    _lm.delegate = self;
    _lm.desiredAccuracy = kCLLocationAccuracyBest;
    _positionWaiters = [NSMutableArray array];
    _permissionWaiters = [NSMutableArray array];
  }
  return _lm;
}

/// geolocator's LocationPermission: 0 denied, 1 deniedForever, 2 whileInUse, 3 always.
- (NSNumber*)permission {
  switch ([self lm].authorizationStatus) {
    case kCLAuthorizationStatusAuthorizedAlways: return @3;
    case kCLAuthorizationStatusDenied:
    case kCLAuthorizationStatusRestricted: return @1;
    default: return @0;
  }
}

static NSDictionary* positionMap(CLLocation* l) {
  return @{
    @"latitude" : @(l.coordinate.latitude),
    @"longitude" : @(l.coordinate.longitude),
    @"timestamp" : @((long long)(l.timestamp.timeIntervalSince1970 * 1000)),
    @"accuracy" : @(l.horizontalAccuracy),
    @"altitude" : @(l.altitude),
    @"altitude_accuracy" : @(MAX(l.verticalAccuracy, 0)),
    @"heading" : @(MAX(l.course, 0)),
    @"heading_accuracy" : @(MAX(l.courseAccuracy, 0)),
    @"speed" : @(MAX(l.speed, 0)),
    @"speed_accuracy" : @(MAX(l.speedAccuracy, 0)),
    @"is_mocked" : @NO,
  };
}

- (void)sendEvent:(id)value {
  // EventChannel events are success envelopes sent on the channel itself.
  [self.host send:kUpdates data:[AOMMethodCodec encodeStandardSuccess:value]];
}

- (void)handle:(AOMMethodCall*)call channel:(NSString*)channel reply:(AOMReply)reply {
  NSString* m = call.method;
  if ([channel isEqualToString:kService]) {
    reply(AOMOk(nil));
    return;
  }
  if ([channel isEqualToString:kUpdates]) {
    if ([m isEqualToString:@"listen"]) {
      _streaming = YES;
      [[self lm] startUpdatingLocation];
    } else if ([m isEqualToString:@"cancel"]) {
      _streaming = NO;
      [_lm stopUpdatingLocation];
    }
    reply(AOMOk(nil));
    return;
  }
  if ([m isEqualToString:@"checkPermission"]) {
    reply(AOMOk([self permission]));
  } else if ([m isEqualToString:@"requestPermission"]) {
    if ([self lm].authorizationStatus != kCLAuthorizationStatusNotDetermined) {
      reply(AOMOk([self permission]));
      return;
    }
    [_permissionWaiters addObject:reply];
    [[self lm] requestAlwaysAuthorization];
  } else if ([m isEqualToString:@"isLocationServiceEnabled"]) {
    reply(AOMOk(CLLocationManager.locationServicesEnabled ? @YES : @NO));
  } else if ([m isEqualToString:@"getLocationAccuracy"]) {
    reply(AOMOk(@([self lm].accuracyAuthorization == CLAccuracyAuthorizationFullAccuracy ? 1 : 0)));
  } else if ([m isEqualToString:@"getLastKnownPosition"]) {
    CLLocation* l = [self lm].location;
    reply(AOMOk(l ? positionMap(l) : nil));
  } else if ([m isEqualToString:@"getCurrentPosition"]) {
    [_positionWaiters addObject:reply];
    [[self lm] requestLocation];
  } else if ([m isEqualToString:@"openAppSettings"] || [m isEqualToString:@"openLocationSettings"]) {
    NSURL* u = [NSURL URLWithString:@"x-apple.systempreferences:com.apple.preference.security?Privacy_LocationServices"];
    reply(AOMOk([NSWorkspace.sharedWorkspace openURL:u] ? @YES : @NO));
  } else {
    reply(AOMOk(nil));
  }
}

#pragma mark CLLocationManagerDelegate

- (void)locationManager:(CLLocationManager*)manager didUpdateLocations:(NSArray<CLLocation*>*)locations {
  CLLocation* l = locations.lastObject;
  if (!l) return;
  NSArray* waiters = [_positionWaiters copy];
  [_positionWaiters removeAllObjects];
  for (AOMReply r in waiters) r(AOMOk(positionMap(l)));
  if (_streaming) [self sendEvent:positionMap(l)];
}

- (void)locationManager:(CLLocationManager*)manager didFailWithError:(NSError*)error {
  NSArray* waiters = [_positionWaiters copy];
  [_positionWaiters removeAllObjects];
  for (AOMReply r in waiters) r(AOMError(@"LOCATION_UPDATE_FAILURE", error.localizedDescription));
}

- (void)locationManagerDidChangeAuthorization:(CLLocationManager*)manager {
  if (manager.authorizationStatus == kCLAuthorizationStatusNotDetermined) return;
  NSArray* waiters = [_permissionWaiters copy];
  [_permissionWaiters removeAllObjects];
  for (AOMReply r in waiters) r(AOMOk([self permission]));
}
@end
