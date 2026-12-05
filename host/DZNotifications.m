// flutter_local_notifications (Android side) on UNUserNotificationCenter.
#import <UserNotifications/UserNotifications.h>

#import "DZChannels.h"
#import "DZPlugin.h"

static NSString* const kChannel = @"dexterous.com/flutter/local_notifications";

@interface DZNotifications : NSObject <DZMethodPlugin, UNUserNotificationCenterDelegate>
@property(nonatomic, weak) DZChannels* host;
@end

@implementation DZNotifications {
  NSDictionary* _launchResponse;
  // Outside an .app, notifications shown and scheduled, by identifier (see add:trigger:reply:).
  NSMutableDictionary<NSString*, NSDictionary*>* _shade;
  NSMutableDictionary<NSString*, NSDictionary*>* _pendingShade;
}

- (instancetype)init {
  if ((self = [super init])) {
    _shade = [NSMutableDictionary dictionary];
    _pendingShade = [NSMutableDictionary dictionary];
  }
  return self;
}

+ (void)load {
  // Registered by DZChannels via NSClassFromString; nothing to do here.
}

- (NSArray<NSString*>*)channels {
  return @[ kChannel ];
}

static NSString* identifierFor(id idValue) { return [NSString stringWithFormat:@"denizen-%@", idValue]; }

- (UNUserNotificationCenter*)center {
  return DZInAppBundle() ? UNUserNotificationCenter.currentNotificationCenter : nil;
}

- (UNMutableNotificationContent*)contentFrom:(NSDictionary*)a {
  UNMutableNotificationContent* c = [UNMutableNotificationContent new];
  if ([a[@"title"] isKindOfClass:[NSString class]]) c.title = a[@"title"];
  if ([a[@"body"] isKindOfClass:[NSString class]]) c.body = a[@"body"];
  c.sound = UNNotificationSound.defaultSound;
  NSMutableDictionary* info = [NSMutableDictionary dictionary];
  info[@"id"] = a[@"id"] ?: @0;
  if ([a[@"payload"] isKindOfClass:[NSString class]]) info[@"payload"] = a[@"payload"];
  if ([a[@"title"] isKindOfClass:[NSString class]]) info[@"title"] = a[@"title"];
  if ([a[@"body"] isKindOfClass:[NSString class]]) info[@"body"] = a[@"body"];
  c.userInfo = info;
  return c;
}

/// zonedSchedule: an ISO-8601 date (with offset), optionally repeating on
/// matchDateTimeComponents (0 time, 1 dayOfWeekAndTime, 2 dayOfMonthAndTime,
/// 3 dateAndTime).
- (UNNotificationTrigger*)triggerForSchedule:(NSDictionary*)a {
  NSString* iso = a[@"scheduledDateTimeISO8601"];
  NSISO8601DateFormatter* f = [NSISO8601DateFormatter new];
  f.formatOptions = NSISO8601DateFormatWithInternetDateTime | NSISO8601DateFormatWithFractionalSeconds;
  NSDate* date = [iso isKindOfClass:[NSString class]] ? [f dateFromString:iso] : nil;
  if (!date && [iso isKindOfClass:[NSString class]]) {
    f.formatOptions = NSISO8601DateFormatWithInternetDateTime;
    date = [f dateFromString:iso];
  }
  if (!date) return nil;
  NSCalendar* cal = NSCalendar.currentCalendar;
  NSNumber* match = [a[@"matchDateTimeComponents"] isKindOfClass:[NSNumber class]] ? a[@"matchDateTimeComponents"] : nil;
  NSCalendarUnit units;
  BOOL repeats = match != nil;
  switch (match.integerValue) {
    case 0: units = NSCalendarUnitHour | NSCalendarUnitMinute | NSCalendarUnitSecond; break;
    case 1: units = NSCalendarUnitWeekday | NSCalendarUnitHour | NSCalendarUnitMinute | NSCalendarUnitSecond; break;
    case 2: units = NSCalendarUnitDay | NSCalendarUnitHour | NSCalendarUnitMinute | NSCalendarUnitSecond; break;
    case 3: units = NSCalendarUnitMonth | NSCalendarUnitDay | NSCalendarUnitHour | NSCalendarUnitMinute | NSCalendarUnitSecond; break;
    default: units = 0;
  }
  if (!repeats) {
    units = NSCalendarUnitYear | NSCalendarUnitMonth | NSCalendarUnitDay | NSCalendarUnitHour | NSCalendarUnitMinute |
            NSCalendarUnitSecond;
  }
  NSDateComponents* comps = [cal components:units fromDate:date];
  return [UNCalendarNotificationTrigger triggerWithDateMatchingComponents:comps repeats:repeats];
}

/// periodicallyShow: repeatInterval 0 everyMinute, 1 hourly, 2 daily, 3 weekly.
- (UNNotificationTrigger*)triggerForPeriod:(NSDictionary*)a {
  NSTimeInterval seconds;
  if (a[@"repeatIntervalMilliseconds"]) {
    seconds = [a[@"repeatIntervalMilliseconds"] doubleValue] / 1000.0;
  } else {
    NSArray* table = @[ @60, @3600, @86400, @604800 ];
    NSInteger i = [a[@"repeatInterval"] integerValue];
    seconds = i >= 0 && i < (NSInteger)table.count ? [table[i] doubleValue] : 86400;
  }
  return [UNTimeIntervalNotificationTrigger triggerWithTimeInterval:MAX(seconds, 60) repeats:YES];
}

- (void)add:(NSDictionary*)a trigger:(UNNotificationTrigger*)trigger reply:(DZReply)reply {
  UNUserNotificationCenter* center = [self center];
  if (!center) {
    // Outside an .app (`denizen run`, the device `flutter test` uses) macOS won't show it:
    // keep it in a shade of our own, so getActiveNotifications and pendingNotificationRequests
    // answer as a phone would. Apps often schedule the same reminder several times at start:
    // log each one once.
    NSString* key = identifierFor(a[@"id"] ?: @0);
    NSDictionary* entry = @{
      @"id" : a[@"id"] ?: @0,
      @"title" : a[@"title"] ?: [NSNull null],
      @"body" : a[@"body"] ?: [NSNull null],
      @"payload" : a[@"payload"] ?: [NSNull null],
    };
    if (trigger) {
      _pendingShade[key] = entry;
    } else {
      _shade[key] = entry;
    }
    static NSMutableSet<NSString*>* logged;
    if (!logged) logged = [NSMutableSet set];
    NSString* what = [NSString stringWithFormat:@"%@ — %@", a[@"title"], a[@"body"]];
    if (![logged containsObject:what]) {
      [logged addObject:what];
      NSLog(@"[denizen] notification (not shown: run as an installed .app): %@", what);
    }
    reply(DZOk(nil));
    return;
  }
  UNNotificationRequest* req = [UNNotificationRequest requestWithIdentifier:identifierFor(a[@"id"])
                                                                    content:[self contentFrom:a]
                                                                    trigger:trigger];
  [center addNotificationRequest:req
           withCompletionHandler:^(NSError* error) {
             dispatch_async(dispatch_get_main_queue(), ^{
               if (error) NSLog(@"[denizen] notification failed: %@", error);
               reply(DZOk(nil));
             });
           }];
}

- (void)handle:(DZMethodCall*)call channel:(NSString*)channel reply:(DZReply)reply {
  NSString* m = call.method;
  NSDictionary* a = [call.arguments isKindOfClass:[NSDictionary class]] ? call.arguments : @{};
  UNUserNotificationCenter* center = [self center];

  if ([m isEqualToString:@"initialize"]) {
    center.delegate = self;
    reply(DZOk(@YES));
  } else if ([m isEqualToString:@"getNotificationAppLaunchDetails"]) {
    NSMutableDictionary* r = [@{@"notificationLaunchedApp" : (_launchResponse ? @YES : @NO)} mutableCopy];
    if (_launchResponse) r[@"notificationResponse"] = _launchResponse;
    reply(DZOk(r));
  } else if ([m isEqualToString:@"show"]) {
    [self add:a trigger:nil reply:reply];
  } else if ([m isEqualToString:@"zonedSchedule"]) {
    UNNotificationTrigger* t = [self triggerForSchedule:a];
    if (!t) {
      reply(DZError(@"invalid_schedule", @"Could not read scheduledDateTimeISO8601"));
      return;
    }
    [self add:a trigger:t reply:reply];
  } else if ([m isEqualToString:@"periodicallyShow"] || [m isEqualToString:@"periodicallyShowWithDuration"]) {
    [self add:a trigger:[self triggerForPeriod:a] reply:reply];
  } else if ([m isEqualToString:@"cancel"]) {
    id ident = [call.arguments isKindOfClass:[NSDictionary class]] ? call.arguments[@"id"] : call.arguments;
    NSString* key = identifierFor(ident ?: @0);
    [center removePendingNotificationRequestsWithIdentifiers:@[ key ]];
    [center removeDeliveredNotificationsWithIdentifiers:@[ key ]];
    [_shade removeObjectForKey:key];
    [_pendingShade removeObjectForKey:key];
    reply(DZOk(nil));
  } else if ([m isEqualToString:@"cancelAll"]) {
    [center removeAllPendingNotificationRequests];
    [center removeAllDeliveredNotifications];
    [_shade removeAllObjects];
    [_pendingShade removeAllObjects];
    reply(DZOk(nil));
  } else if ([m isEqualToString:@"cancelAllPendingNotifications"]) {
    [center removeAllPendingNotificationRequests];
    [_pendingShade removeAllObjects];
    reply(DZOk(nil));
  } else if ([m isEqualToString:@"pendingNotificationRequests"] || [m isEqualToString:@"getActiveNotifications"]) {
    if (!center) {
      BOOL pending = [m isEqualToString:@"pendingNotificationRequests"];
      reply(DZOk((pending ? _pendingShade : _shade).allValues));
      return;
    }
    BOOL pending = [m isEqualToString:@"pendingNotificationRequests"];
    void (^answer)(NSArray<UNNotificationRequest*>*) = ^(NSArray<UNNotificationRequest*>* reqs) {
      NSMutableArray* out = [NSMutableArray array];
      for (UNNotificationRequest* r in reqs) {
        NSDictionary* info = r.content.userInfo;
        if (!info[@"id"]) continue;
        [out addObject:@{
          @"id" : info[@"id"],
          @"title" : r.content.title ?: [NSNull null],
          @"body" : r.content.body ?: [NSNull null],
          @"payload" : info[@"payload"] ?: [NSNull null],
        }];
      }
      dispatch_async(dispatch_get_main_queue(), ^{ reply(DZOk(out)); });
    };
    if (pending) {
      [center getPendingNotificationRequestsWithCompletionHandler:answer];
    } else {
      [center getDeliveredNotificationsWithCompletionHandler:^(NSArray<UNNotification*>* ns) {
        NSMutableArray* reqs = [NSMutableArray array];
        for (UNNotification* n in ns) [reqs addObject:n.request];
        answer(reqs);
      }];
    }
  } else if ([m isEqualToString:@"requestNotificationsPermission"] || [m isEqualToString:@"areNotificationsEnabled"]) {
    if (!center) {
      reply(DZOk(@YES));  // they go to our own shade (see add:trigger:reply:), as on a phone that allowed them
      return;
    }
    if ([m isEqualToString:@"areNotificationsEnabled"]) {
      [center getNotificationSettingsWithCompletionHandler:^(UNNotificationSettings* s) {
        BOOL ok = s.authorizationStatus == UNAuthorizationStatusAuthorized ||
                  s.authorizationStatus == UNAuthorizationStatusProvisional;
        dispatch_async(dispatch_get_main_queue(), ^{ reply(DZOk(@(ok))); });
      }];
    } else {
      [center requestAuthorizationWithOptions:UNAuthorizationOptionAlert | UNAuthorizationOptionSound | UNAuthorizationOptionBadge
                            completionHandler:^(BOOL granted, NSError* e) {
                              dispatch_async(dispatch_get_main_queue(), ^{ reply(DZOk(@(granted))); });
                            }];
    }
  } else if ([m isEqualToString:@"canScheduleExactNotifications"] || [m isEqualToString:@"requestExactAlarmsPermission"] ||
             [m isEqualToString:@"requestFullScreenIntentPermission"] || [m isEqualToString:@"hasNotificationPolicyAccess"] ||
             [m isEqualToString:@"requestNotificationPolicyAccess"]) {
    reply(DZOk(@YES));  // no such restrictions on a Mac
  } else if ([m isEqualToString:@"getNotificationChannels"]) {
    reply(DZOk(@[]));
  } else if ([m isEqualToString:@"openAppNotificationSettings"]) {
    [NSWorkspace.sharedWorkspace openURL:[NSURL URLWithString:@"x-apple.systempreferences:com.apple.Notifications-Settings.extension"]];
    reply(DZOk(@YES));
  } else {
    // createNotificationChannel, deleteNotificationChannel, foreground
    // services…: nothing to do on a Mac.
    reply(DZOk(nil));
  }
}

#pragma mark UNUserNotificationCenterDelegate

- (void)userNotificationCenter:(UNUserNotificationCenter*)center
       willPresentNotification:(UNNotification*)notification
         withCompletionHandler:(void (^)(UNNotificationPresentationOptions))done {
  done(UNNotificationPresentationOptionBanner | UNNotificationPresentationOptionSound | UNNotificationPresentationOptionList);
}

- (void)userNotificationCenter:(UNUserNotificationCenter*)center
    didReceiveNotificationResponse:(UNNotificationResponse*)response
             withCompletionHandler:(void (^)(void))done {
  NSDictionary* info = response.notification.request.content.userInfo;
  NSDictionary* r = @{
    @"notificationId" : info[@"id"] ?: @0,
    @"payload" : info[@"payload"] ?: [NSNull null],
    @"notificationResponseType" : @0,  // selectedNotification
  };
  dispatch_async(dispatch_get_main_queue(), ^{
    [NSApp activateIgnoringOtherApps:YES];
    if (self.host.engine) {
      NSMutableData* d = [NSMutableData dataWithData:[DZStandardCodec encode:@"didReceiveNotificationResponse"]];
      [d appendData:[DZStandardCodec encode:r]];
      [self.host send:kChannel data:d];
    } else {
      self->_launchResponse = r;
    }
  });
  done();
}
@end
