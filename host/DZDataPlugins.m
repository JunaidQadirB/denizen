// Data plugins: sqflite (system SQLite), flutter_secure_storage (Keychain),
// connectivity_plus, vibration.
#import <Security/Security.h>
#include <sqlite3.h>

#import "DZChannels.h"
#import "DZPlugin.h"

#pragma mark - sqflite

@interface DZSqflite : NSObject <DZMethodPlugin>
@property(nonatomic, weak) DZChannels* host;
@end

@implementation DZSqflite {
  dispatch_queue_t _q;
  NSMutableDictionary<NSNumber*, NSValue*>* _dbs;  // id -> sqlite3*
  NSMutableDictionary<NSString*, NSNumber*>* _paths;  // path -> id (singleInstance)
  int _nextId;
}

- (instancetype)init {
  if ((self = [super init])) {
    _q = dispatch_queue_create("denizen.sqflite", DISPATCH_QUEUE_SERIAL);
    _dbs = [NSMutableDictionary dictionary];
    _paths = [NSMutableDictionary dictionary];
    _nextId = 1;
  }
  return self;
}

- (NSArray<NSString*>*)channels {
  return @[ @"com.tekartik.sqflite" ];
}

static NSString* dbError(sqlite3* db) { return db ? @(sqlite3_errmsg(db)) : @"database not open"; }

- (sqlite3*)db:(NSDictionary*)a {
  return [_dbs[a[@"id"]] pointerValue];
}

static BOOL bindArgs(sqlite3_stmt* st, NSArray* args) {
  for (NSUInteger i = 0; i < args.count; i++) {
    id v = args[i];
    int idx = (int)i + 1;
    if (v == [NSNull null]) sqlite3_bind_null(st, idx);
    else if ([v isKindOfClass:[NSString class]]) sqlite3_bind_text(st, idx, [v UTF8String], -1, SQLITE_TRANSIENT);
    else if ([v isKindOfClass:[NSData class]]) sqlite3_bind_blob(st, idx, [v bytes], (int)[v length], SQLITE_TRANSIENT);
    else if ([v isKindOfClass:[DZTypedData class]]) sqlite3_bind_blob(st, idx, [[v data] bytes], (int)[[v data] length], SQLITE_TRANSIENT);
    else if ([v isKindOfClass:[NSNumber class]]) {
      const char* t = [v objCType];
      if (!strcmp(t, "d") || !strcmp(t, "f")) sqlite3_bind_double(st, idx, [v doubleValue]);
      else sqlite3_bind_int64(st, idx, [v longLongValue]);
    } else {
      return NO;
    }
  }
  return YES;
}

static id columnValue(sqlite3_stmt* st, int i) {
  switch (sqlite3_column_type(st, i)) {
    case SQLITE_INTEGER: return @(sqlite3_column_int64(st, i));
    case SQLITE_FLOAT: return @(sqlite3_column_double(st, i));
    case SQLITE_TEXT: return @((const char*)sqlite3_column_text(st, i)) ?: @"";
    case SQLITE_BLOB: return [NSData dataWithBytes:sqlite3_column_blob(st, i) length:sqlite3_column_bytes(st, i)];
    default: return [NSNull null];
  }
}

/// Runs one statement. Returns the method's result, or sets *error.
- (id)run:(NSString*)method db:(sqlite3*)db sql:(NSString*)sql args:(NSArray*)args error:(NSString**)error {
  if (!db) {
    *error = @"database not open";
    return nil;
  }
  sqlite3_stmt* st = NULL;
  const char* tail = sql.UTF8String;
  // `execute` may carry several statements; others are single.
  id result = [NSNull null];
  NSMutableArray* rows = nil;
  NSMutableArray* columns = nil;
  while (tail && *tail) {
    if (sqlite3_prepare_v2(db, tail, -1, &st, &tail) != SQLITE_OK) {
      *error = dbError(db);
      return nil;
    }
    if (!st) break;  // trailing whitespace/comment
    if (args.count && !bindArgs(st, args)) {
      sqlite3_finalize(st);
      *error = @"unsupported argument type";
      return nil;
    }
    int rc;
    BOOL isQuery = [method isEqualToString:@"query"];
    if (isQuery && !columns) {
      columns = [NSMutableArray array];
      for (int i = 0; i < sqlite3_column_count(st); i++) [columns addObject:@(sqlite3_column_name(st, i))];
      rows = [NSMutableArray array];
    }
    while ((rc = sqlite3_step(st)) == SQLITE_ROW) {
      if (isQuery) {
        NSMutableArray* row = [NSMutableArray array];
        for (int i = 0; i < sqlite3_column_count(st); i++) [row addObject:columnValue(st, i)];
        [rows addObject:row];
      }
    }
    sqlite3_finalize(st);
    if (rc != SQLITE_DONE) {
      *error = dbError(db);
      return nil;
    }
    if (isQuery) break;
  }
  if ([method isEqualToString:@"query"]) return @{@"columns" : columns ?: @[], @"rows" : rows ?: @[]};
  if ([method isEqualToString:@"insert"]) return sqlite3_changes(db) > 0 ? @(sqlite3_last_insert_rowid(db)) : [NSNull null];
  if ([method isEqualToString:@"update"]) return @(sqlite3_changes(db));
  return result;
}

- (NSString*)databasesPath {
  NSString* p = [self.host.dataDir stringByAppendingPathComponent:@"databases"];
  [NSFileManager.defaultManager createDirectoryAtPath:p withIntermediateDirectories:YES attributes:nil error:nil];
  return p;
}

- (NSString*)resolve:(NSString*)path {
  if (![path isKindOfClass:[NSString class]] || [path isEqualToString:@":memory:"]) return @":memory:";
  return path.isAbsolutePath ? path : [[self databasesPath] stringByAppendingPathComponent:path];
}

- (void)handle:(DZMethodCall*)call channel:(NSString*)channel reply:(DZReply)reply {
  NSString* m = call.method;
  NSDictionary* a = [call.arguments isKindOfClass:[NSDictionary class]] ? call.arguments : @{};
  if ([m isEqualToString:@"getDatabasesPath"]) {
    reply(DZOk([self databasesPath]));
    return;
  }
  if ([m isEqualToString:@"getPlatformVersion"]) {
    reply(DZOk(@"Android 15"));
    return;
  }
  dispatch_async(_q, ^{
    NSData* out = [self handleOnQueue:m args:a];
    dispatch_async(dispatch_get_main_queue(), ^{ reply(out); });
  });
}

- (NSData*)handleOnQueue:(NSString*)m args:(NSDictionary*)a {
  NSString* error = nil;
  if ([m isEqualToString:@"openDatabase"]) {
    NSString* path = [self resolve:a[@"path"]];
    BOOL single = a[@"singleInstance"] == nil || [a[@"singleInstance"] boolValue];
    if (single && ![path isEqualToString:@":memory:"] && _paths[path]) {
      return DZOk(@{@"id" : _paths[path], @"recovered" : @YES});
    }
    if (![path isEqualToString:@":memory:"]) {
      [NSFileManager.defaultManager createDirectoryAtPath:path.stringByDeletingLastPathComponent
                              withIntermediateDirectories:YES attributes:nil error:nil];
    }
    sqlite3* db = NULL;
    int flags = [a[@"readOnly"] boolValue] ? SQLITE_OPEN_READONLY : (SQLITE_OPEN_READWRITE | SQLITE_OPEN_CREATE);
    if (sqlite3_open_v2(path.UTF8String, &db, flags, NULL) != SQLITE_OK) {
      NSString* msg = dbError(db);
      sqlite3_close(db);
      return DZError(@"sqlite_error", [NSString stringWithFormat:@"open_failed %@: %@", path, msg]);
    }
    NSNumber* ident = @(_nextId++);
    _dbs[ident] = [NSValue valueWithPointer:db];
    if (single) _paths[path] = ident;
    return DZOk(@{@"id" : ident});
  }
  if ([m isEqualToString:@"closeDatabase"]) {
    sqlite3* db = [self db:a];
    if (db) sqlite3_close(db);
    [_dbs removeObjectForKey:a[@"id"]];
    for (NSString* p in [_paths allKeysForObject:a[@"id"]]) [_paths removeObjectForKey:p];
    return DZOk(nil);
  }
  if ([@[ @"execute", @"insert", @"update", @"query" ] containsObject:m]) {
    NSArray* args = [a[@"arguments"] isKindOfClass:[NSArray class]] ? a[@"arguments"] : nil;
    id r = [self run:m db:[self db:a] sql:a[@"sql"] args:args error:&error];
    if (error) return DZError(@"sqlite_error", error);
    return DZOk(r == [NSNull null] ? nil : r);
  }
  if ([m isEqualToString:@"batch"]) {
    BOOL noResult = [a[@"noResult"] boolValue], cont = [a[@"continueOnError"] boolValue];
    NSMutableArray* results = [NSMutableArray array];
    for (NSDictionary* op in a[@"operations"]) {
      NSString* err = nil;
      NSArray* args = [op[@"arguments"] isKindOfClass:[NSArray class]] ? op[@"arguments"] : nil;
      id r = [self run:op[@"method"] db:[self db:a] sql:op[@"sql"] args:args error:&err];
      if (err) {
        if (!cont) return DZError(@"sqlite_error", err);
        [results addObject:@{@"error" : @{@"code" : @"sqlite_error", @"message" : err}}];
      } else {
        [results addObject:@{@"result" : r ?: [NSNull null]}];
      }
    }
    return DZOk(noResult ? nil : results);
  }
  if ([m isEqualToString:@"databaseExists"]) {
    return DZOk([NSFileManager.defaultManager fileExistsAtPath:[self resolve:a[@"path"]]] ? @YES : @NO);
  }
  if ([m isEqualToString:@"deleteDatabase"]) {
    NSString* path = [self resolve:a[@"path"]];
    NSNumber* ident = _paths[path];
    if (ident) {
      sqlite3_close([_dbs[ident] pointerValue]);
      [_dbs removeObjectForKey:ident];
      [_paths removeObjectForKey:path];
    }
    for (NSString* suffix in @[ @"", @"-journal", @"-wal", @"-shm" ]) {
      [NSFileManager.defaultManager removeItemAtPath:[path stringByAppendingString:suffix] error:nil];
    }
    return DZOk(nil);
  }
  if ([m isEqualToString:@"readDatabaseBytes"]) {
    return DZOk([NSData dataWithContentsOfFile:[self resolve:a[@"path"]]]);
  }
  if ([m isEqualToString:@"writeDatabaseBytes"]) {
    [a[@"bytes"] writeToFile:[self resolve:a[@"path"]] atomically:YES];
    return DZOk(nil);
  }
  return DZOk(nil);  // options, debug, debugMode, queryCursorNext (all rows are returned at once)
}
@end

#pragma mark - flutter_secure_storage (Keychain)

@interface DZSecureStorage : NSObject <DZMethodPlugin>
@property(nonatomic, weak) DZChannels* host;
@end

@implementation DZSecureStorage

- (NSArray<NSString*>*)channels {
  return @[ @"plugins.it_nomads.com/flutter_secure_storage" ];
}

- (NSString*)service:(NSString*)prefix {
  return [prefix stringByAppendingString:self.host.appInfo[@"package"] ?: @"app"];
}

/// Items saved before the rename from apk-on-mac live under "aom.<package>": move them to
/// "denizen.<package>" once, so an app keeps its secrets. A key already saved under the new
/// name wins; its old copy is dropped.
- (void)moveLegacyItems {
  static BOOL moved;
  if (moved) return;
  moved = YES;
  NSString* oldService = [self service:@"aom."];
  NSString* newService = [self service:@"denizen."];
  NSDictionary* find = @{
    (id)kSecClass : (id)kSecClassGenericPassword, (id)kSecAttrService : oldService,
    (id)kSecReturnAttributes : @YES, (id)kSecMatchLimit : (id)kSecMatchLimitAll,
  };
  CFTypeRef out = NULL;
  if (SecItemCopyMatching((__bridge CFDictionaryRef)find, &out) != errSecSuccess) return;
  for (NSDictionary* item in (__bridge_transfer NSArray*)out) {
    NSString* account = item[(id)kSecAttrAccount];
    if (!account) continue;
    NSDictionary* one = @{(id)kSecClass : (id)kSecClassGenericPassword, (id)kSecAttrService : oldService,
                          (id)kSecAttrAccount : account};
    OSStatus s = SecItemUpdate((__bridge CFDictionaryRef)one,
                               (__bridge CFDictionaryRef) @{(id)kSecAttrService : newService});
    if (s == errSecDuplicateItem) SecItemDelete((__bridge CFDictionaryRef)one);
  }
}

- (NSMutableDictionary*)query:(NSString*)key {
  [self moveLegacyItems];
  NSString* service = [self service:@"denizen."];
  NSMutableDictionary* q = [@{
    (id)kSecClass : (id)kSecClassGenericPassword,
    (id)kSecAttrService : service,
  } mutableCopy];
  // The login keychain: the data-protection keychain needs a signed
  // keychain-access-groups entitlement, which ad-hoc signed apps lack.
  if (key) q[(id)kSecAttrAccount] = key;
  return q;
}

- (void)handle:(DZMethodCall*)call channel:(NSString*)channel reply:(DZReply)reply {
  NSString* m = call.method;
  NSDictionary* a = [call.arguments isKindOfClass:[NSDictionary class]] ? call.arguments : @{};
  NSString* key = [a[@"key"] isKindOfClass:[NSString class]] ? a[@"key"] : nil;
  if ([m isEqualToString:@"write"]) {
    NSData* value = [[a[@"value"] description] dataUsingEncoding:NSUTF8StringEncoding];
    NSMutableDictionary* q = [self query:key];
    SecItemDelete((__bridge CFDictionaryRef)q);
    q[(id)kSecValueData] = value;
    OSStatus s = SecItemAdd((__bridge CFDictionaryRef)q, NULL);
    reply(s == errSecSuccess ? DZOk(nil) : DZError(@"keychain", [NSString stringWithFormat:@"write failed (%d)", (int)s]));
  } else if ([m isEqualToString:@"read"]) {
    NSMutableDictionary* q = [self query:key];
    q[(id)kSecReturnData] = @YES;
    CFTypeRef out = NULL;
    OSStatus s = SecItemCopyMatching((__bridge CFDictionaryRef)q, &out);
    NSData* d = s == errSecSuccess ? CFBridgingRelease(out) : nil;
    reply(DZOk(d ? [[NSString alloc] initWithData:d encoding:NSUTF8StringEncoding] : nil));
  } else if ([m isEqualToString:@"containsKey"]) {
    OSStatus s = SecItemCopyMatching((__bridge CFDictionaryRef)[self query:key], NULL);
    reply(DZOk(s == errSecSuccess ? @YES : @NO));
  } else if ([m isEqualToString:@"delete"]) {
    SecItemDelete((__bridge CFDictionaryRef)[self query:key]);
    reply(DZOk(nil));
  } else if ([m isEqualToString:@"deleteAll"]) {
    SecItemDelete((__bridge CFDictionaryRef)[self query:nil]);
    reply(DZOk(nil));
  } else if ([m isEqualToString:@"readAll"]) {
    NSMutableDictionary* q = [self query:nil];
    q[(id)kSecReturnAttributes] = @YES;
    q[(id)kSecReturnData] = @YES;
    q[(id)kSecMatchLimit] = (id)kSecMatchLimitAll;
    CFTypeRef out = NULL;
    NSMutableDictionary* all = [NSMutableDictionary dictionary];
    if (SecItemCopyMatching((__bridge CFDictionaryRef)q, &out) == errSecSuccess) {
      for (NSDictionary* item in (__bridge_transfer NSArray*)out) {
        NSString* k = item[(id)kSecAttrAccount];
        NSData* v = item[(id)kSecValueData];
        if (k && v) all[k] = [[NSString alloc] initWithData:v encoding:NSUTF8StringEncoding] ?: @"";
      }
    }
    reply(DZOk(all));
  } else {
    reply(DZOk(nil));
  }
}
@end

#pragma mark - connectivity_plus, vibration

@interface DZDeviceBits : NSObject <DZMethodPlugin>
@end

@implementation DZDeviceBits

- (NSArray<NSString*>*)channels {
  return @[ @"dev.fluttercommunity.plus/connectivity", @"vibration", @"dev.fluttercommunity.plus/device_info" ];
}

- (void)handle:(DZMethodCall*)call channel:(NSString*)channel reply:(DZReply)reply {
  NSString* m = call.method;
  if ([channel isEqualToString:@"dev.fluttercommunity.plus/device_info"]) {
    // AndroidDeviceInfo, filled with what this Mac really is.
    NSProcessInfo* pi = NSProcessInfo.processInfo;
    NSDictionary* fs = [NSFileManager.defaultManager attributesOfFileSystemForPath:NSHomeDirectory() error:nil];
    NSString* host = NSHost.currentHost.localizedName ?: @"Mac";
    reply(DZOk(@{
      @"version" : @{
        @"baseOS" : @"", @"codename" : @"REL", @"incremental" : pi.operatingSystemVersionString,
        @"previewSdkInt" : @0, @"release" : @"15", @"sdkInt" : @35, @"securityPatch" : @"2026-11-01",
      },
      @"board" : @"apple-silicon", @"bootloader" : @"unknown", @"brand" : @"Apple", @"device" : @"mac",
      @"display" : pi.operatingSystemVersionString, @"fingerprint" : @"apple/mac/mac:15/denizen",
      @"hardware" : @"arm64", @"host" : host, @"id" : @"denizen", @"manufacturer" : @"Apple", @"model" : @"Mac",
      @"product" : @"mac", @"name" : host, @"tags" : @"release-keys", @"type" : @"user",
      @"isPhysicalDevice" : @YES, @"isLowRamDevice" : @NO,
      @"supportedAbis" : @[ @"arm64-v8a" ], @"systemFeatures" : @[ @"android.hardware.camera", @"android.hardware.touchscreen" ],
      @"physicalRamSize" : @((long long)(pi.physicalMemory / (1024 * 1024))),
      @"availableRamSize" : @((long long)(pi.physicalMemory / (1024 * 1024) / 2)),
      @"totalDiskSize" : fs[NSFileSystemSize] ?: @0, @"freeDiskSize" : fs[NSFileSystemFreeSize] ?: @0,
      @"time" : @((long long)(NSDate.date.timeIntervalSince1970 * 1000)),
    }));
    return;
  }
  if ([channel isEqualToString:@"dev.fluttercommunity.plus/connectivity"]) {
    reply(DZOk(@[ @"wifi" ]));  // check
  } else if ([m hasPrefix:@"has"]) {
    reply(DZOk(@NO));  // hasVibrator, hasAmplitudeControl, hasCustomVibrationsSupport
  } else {
    reply(DZOk(nil));  // vibrate, cancel
  }
}
@end
