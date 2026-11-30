#import "DZCodec.h"

@implementation DZCustomValue
@end
@implementation DZTypedData
@end
@implementation DZMethodCall
@end

// Standard codec tags (flutter/lib/services/message_codecs.dart).
enum {
  kNull = 0, kTrue = 1, kFalse = 2, kInt32 = 3, kInt64 = 4, kLargeInt = 5,
  kFloat64 = 6, kString = 7, kUint8List = 8, kInt32List = 9, kInt64List = 10,
  kFloat64List = 11, kList = 12, kMap = 13, kFloat32List = 14,
};

#pragma mark - writer

static void writeSize(NSMutableData* d, uint32_t size) {
  if (size < 254) {
    uint8_t b = (uint8_t)size;
    [d appendBytes:&b length:1];
  } else if (size <= 0xffff) {
    uint8_t b = 254;
    uint16_t s = (uint16_t)size;
    [d appendBytes:&b length:1];
    [d appendBytes:&s length:2];
  } else {
    uint8_t b = 255;
    [d appendBytes:&b length:1];
    [d appendBytes:&size length:4];
  }
}

static void writeAlign(NSMutableData* d, NSUInteger alignment) {
  NSUInteger mod = d.length % alignment;
  if (mod) {
    uint8_t zeros[8] = {0};
    [d appendBytes:zeros length:alignment - mod];
  }
}

static void writeValue(NSMutableData* d, id value) {
  uint8_t tag;
  if (value == nil || value == [NSNull null]) {
    tag = kNull;
    [d appendBytes:&tag length:1];
  } else if ([value isKindOfClass:[NSNumber class]]) {
    NSNumber* n = value;
    const char* t = n.objCType;
    if (n == (id)kCFBooleanTrue || n == (id)kCFBooleanFalse || strcmp(t, @encode(BOOL)) == 0 ||
        strcmp(t, "c") == 0) {
      tag = n.boolValue ? kTrue : kFalse;
      [d appendBytes:&tag length:1];
    } else if (strcmp(t, "d") == 0 || strcmp(t, "f") == 0) {
      tag = kFloat64;
      double v = n.doubleValue;
      [d appendBytes:&tag length:1];
      writeAlign(d, 8);
      [d appendBytes:&v length:8];
    } else {
      int64_t v = n.longLongValue;
      if (v >= INT32_MIN && v <= INT32_MAX) {
        tag = kInt32;
        int32_t v32 = (int32_t)v;
        [d appendBytes:&tag length:1];
        [d appendBytes:&v32 length:4];
      } else {
        tag = kInt64;
        [d appendBytes:&tag length:1];
        [d appendBytes:&v length:8];
      }
    }
  } else if ([value isKindOfClass:[NSString class]]) {
    NSData* utf8 = [value dataUsingEncoding:NSUTF8StringEncoding];
    tag = kString;
    [d appendBytes:&tag length:1];
    writeSize(d, (uint32_t)utf8.length);
    [d appendData:utf8];
  } else if ([value isKindOfClass:[NSData class]]) {
    tag = kUint8List;
    [d appendBytes:&tag length:1];
    writeSize(d, (uint32_t)[value length]);
    [d appendData:value];
  } else if ([value isKindOfClass:[DZTypedData class]]) {
    DZTypedData* td = value;
    NSUInteger elem = (td.type == kInt32List || td.type == kFloat32List) ? 4 : 8;
    tag = td.type;
    [d appendBytes:&tag length:1];
    writeSize(d, (uint32_t)(td.data.length / elem));
    writeAlign(d, elem);
    [d appendData:td.data];
  } else if ([value isKindOfClass:[NSArray class]]) {
    tag = kList;
    [d appendBytes:&tag length:1];
    writeSize(d, (uint32_t)[value count]);
    for (id item in value) writeValue(d, item);
  } else if ([value isKindOfClass:[NSDictionary class]]) {
    tag = kMap;
    [d appendBytes:&tag length:1];
    writeSize(d, (uint32_t)[value count]);
    [value enumerateKeysAndObjectsUsingBlock:^(id key, id obj, BOOL* stop) {
      writeValue(d, key);
      writeValue(d, obj);
    }];
  } else if ([value isKindOfClass:[DZCustomValue class]]) {
    DZCustomValue* cv = value;
    tag = cv.tag;
    [d appendBytes:&tag length:1];
    writeValue(d, cv.value);
  } else {
    NSLog(@"[denizen] codec: can't encode %@, sending null", [value class]);
    tag = kNull;
    [d appendBytes:&tag length:1];
  }
}

#pragma mark - reader

typedef struct {
  const uint8_t* bytes;
  NSUInteger length;
  NSUInteger pos;
  BOOL failed;
} Reader;

static BOOL need(Reader* r, NSUInteger n) {
  if (r->failed || r->pos + n > r->length) {
    r->failed = YES;
    return NO;
  }
  return YES;
}

static uint32_t readSize(Reader* r) {
  if (!need(r, 1)) return 0;
  uint8_t b = r->bytes[r->pos++];
  if (b < 254) return b;
  if (b == 254) {
    if (!need(r, 2)) return 0;
    uint16_t v;
    memcpy(&v, r->bytes + r->pos, 2);
    r->pos += 2;
    return v;
  }
  if (!need(r, 4)) return 0;
  uint32_t v;
  memcpy(&v, r->bytes + r->pos, 4);
  r->pos += 4;
  return v;
}

static void readAlign(Reader* r, NSUInteger alignment) {
  NSUInteger mod = r->pos % alignment;
  if (mod) r->pos += alignment - mod;
}

static id readValue(Reader* r) {
  if (!need(r, 1)) return nil;
  uint8_t tag = r->bytes[r->pos++];
  switch (tag) {
    case kNull: return [NSNull null];
    case kTrue: return @YES;
    case kFalse: return @NO;
    case kInt32: {
      if (!need(r, 4)) return nil;
      int32_t v;
      memcpy(&v, r->bytes + r->pos, 4);
      r->pos += 4;
      return @(v);
    }
    case kInt64: {
      if (!need(r, 8)) return nil;
      int64_t v;
      memcpy(&v, r->bytes + r->pos, 8);
      r->pos += 8;
      return @(v);
    }
    case kFloat64: {
      readAlign(r, 8);
      if (!need(r, 8)) return nil;
      double v;
      memcpy(&v, r->bytes + r->pos, 8);
      r->pos += 8;
      return @(v);
    }
    case kLargeInt:
    case kString: {
      uint32_t n = readSize(r);
      if (!need(r, n)) return nil;
      NSString* s = [[NSString alloc] initWithBytes:r->bytes + r->pos length:n encoding:NSUTF8StringEncoding];
      r->pos += n;
      return s ?: @"";
    }
    case kUint8List: {
      uint32_t n = readSize(r);
      if (!need(r, n)) return nil;
      NSData* data = [NSData dataWithBytes:r->bytes + r->pos length:n];
      r->pos += n;
      return data;
    }
    case kInt32List:
    case kFloat32List:
    case kInt64List:
    case kFloat64List: {
      NSUInteger elem = (tag == kInt32List || tag == kFloat32List) ? 4 : 8;
      uint32_t n = readSize(r);
      readAlign(r, elem);
      if (!need(r, n * elem)) return nil;
      DZTypedData* td = [DZTypedData new];
      td.type = tag;
      td.data = [NSData dataWithBytes:r->bytes + r->pos length:n * elem];
      r->pos += n * elem;
      return td;
    }
    case kList: {
      uint32_t n = readSize(r);
      NSMutableArray* a = [NSMutableArray arrayWithCapacity:n];
      for (uint32_t i = 0; i < n && !r->failed; i++) [a addObject:readValue(r) ?: [NSNull null]];
      return a;
    }
    case kMap: {
      uint32_t n = readSize(r);
      NSMutableDictionary* m = [NSMutableDictionary dictionaryWithCapacity:n];
      for (uint32_t i = 0; i < n && !r->failed; i++) {
        id k = readValue(r) ?: [NSNull null];
        id v = readValue(r) ?: [NSNull null];
        if (![k conformsToProtocol:@protocol(NSCopying)]) {  // e.g. a custom value: not a usable key
          r->failed = YES;
          break;
        }
        m[k] = v;
      }
      return m;
    }
    default: {
      // Pigeon custom types: tag followed by one encoded value (usually a list).
      DZCustomValue* cv = [DZCustomValue new];
      cv.tag = tag;
      cv.value = readValue(r);
      return cv;
    }
  }
}

@implementation DZStandardCodec
+ (NSData*)encode:(id)value {
  NSMutableData* d = [NSMutableData data];
  writeValue(d, value);
  return d;
}

+ (id)decode:(NSData*)data {
  if (data.length == 0) return nil;
  Reader r = {data.bytes, data.length, 0, NO};
  id v = readValue(&r);
  return r.failed ? nil : v;
}
@end

@implementation DZMethodCodec
+ (DZMethodCall*)decodeStandardCall:(NSData*)data {
  Reader r = {data.bytes, data.length, 0, NO};
  id method = readValue(&r);
  id args = r.pos < r.length ? readValue(&r) : nil;
  if (r.failed || ![method isKindOfClass:[NSString class]]) return nil;
  DZMethodCall* call = [DZMethodCall new];
  call.method = method;
  call.arguments = args == [NSNull null] ? nil : args;
  return call;
}

+ (NSData*)encodeStandardCallMethod:(NSString*)method arguments:(id)args {
  NSMutableData* d = [NSMutableData data];  // one buffer: alignment counts from its start
  writeValue(d, method);
  writeValue(d, args);
  return d;
}

+ (id)decodeStandardEnvelope:(NSData*)data isError:(BOOL*)isError {
  Reader r = {data.bytes, data.length, 0, NO};
  if (r.length == 0) return nil;
  uint8_t tag = ((const uint8_t*)r.bytes)[0];
  r.pos = 1;
  *isError = tag != 0;
  id first = readValue(&r);
  if (r.failed) return nil;
  if (tag == 0) return first;
  NSMutableArray* err = [NSMutableArray arrayWithObject:first ?: [NSNull null]];
  while (r.pos < r.length && !r.failed) [err addObject:readValue(&r) ?: [NSNull null]];
  return err;  // [code, message, details]
}

+ (NSData*)encodeStandardSuccess:(id)result {
  NSMutableData* d = [NSMutableData data];
  uint8_t ok = 0;
  [d appendBytes:&ok length:1];
  writeValue(d, result);
  return d;
}

+ (NSData*)encodeStandardErrorCode:(NSString*)code message:(NSString*)message {
  NSMutableData* d = [NSMutableData data];
  uint8_t err = 1;
  [d appendBytes:&err length:1];
  writeValue(d, code);
  writeValue(d, message);
  writeValue(d, nil);
  return d;
}

+ (DZMethodCall*)decodeJSONCall:(NSData*)data {
  id obj = [NSJSONSerialization JSONObjectWithData:data options:0 error:nil];
  if (![obj isKindOfClass:[NSDictionary class]] || ![obj[@"method"] isKindOfClass:[NSString class]]) return nil;
  DZMethodCall* call = [DZMethodCall new];
  call.method = obj[@"method"];
  id args = obj[@"args"];
  call.arguments = args == [NSNull null] ? nil : args;
  return call;
}

+ (NSData*)encodeJSONSuccess:(id)result {
  return [NSJSONSerialization dataWithJSONObject:@[ result ?: [NSNull null] ] options:0 error:nil];
}

+ (NSData*)encodeJSONCallMethod:(NSString*)method arguments:(id)args {
  return [NSJSONSerialization dataWithJSONObject:@{@"method" : method, @"args" : args ?: [NSNull null]}
                                         options:0
                                           error:nil];
}
@end
