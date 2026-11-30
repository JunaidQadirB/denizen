// clang -fobjc-arc -I.. ../DZCodec.m ../DZWakelock.m wakelock_test.m -framework Foundation -framework IOKit -o wakelock_test && ./wakelock_test
#import <Foundation/Foundation.h>
#import "DZCodec.h"
#import "DZWakelock.h"

static int failures = 0;
#define CHECK(cond) do { if (!(cond)) { failures++; fprintf(stderr, "FAIL line %d: %s\n", __LINE__, #cond); } } while (0)

static NSString* hex(NSData* d) {
  NSMutableString* s = [NSMutableString string];
  const uint8_t* b = d.bytes;
  for (NSUInteger i = 0; i < d.length; i++) [s appendFormat:@"%02x", b[i]];
  return s;
}

static NSData* bytes(NSString* h) {
  NSMutableData* d = [NSMutableData data];
  for (NSUInteger i = 0; i + 1 < h.length; i += 2) {
    uint8_t b = (uint8_t)strtoul([h substringWithRange:NSMakeRange(i, 2)].UTF8String, NULL, 16);
    [d appendBytes:&b length:1];
  }
  return d;
}

static NSString* call(DZWakelock* w, NSString* method, NSString* argsHex) {
  id args = [DZStandardCodec decode:bytes(argsHex)];
  return hex([w handle:method args:[args isKindOfClass:[NSArray class]] ? args : @[]]);
}

int main(void) {
  @autoreleasepool {
    DZWakelock* w = [DZWakelock new];
    // wakelock_plus 1.3 (pigeon 25): ToggleMessage is tag 129, IsEnabledMessage 130.
    CHECK([call(w, @"isEnabled", @"") isEqualToString:@"0c01820c0102"]);  // [IsEnabled([false])]
    CHECK([call(w, @"toggle", @"0c01810c0101") isEqualToString:@"0c0100"]);  // toggle(true) -> [null]
    CHECK(w.holdingAssertion);
    CHECK([call(w, @"isEnabled", @"") isEqualToString:@"0c01820c0101"]);
    CHECK([call(w, @"toggle", @"0c01810c0101") isEqualToString:@"0c0100"]);  // twice: still one assertion
    CHECK([call(w, @"toggle", @"0c01810c0102") isEqualToString:@"0c0100"]);
    CHECK(!w.holdingAssertion);
    CHECK([call(w, @"isEnabled", @"") isEqualToString:@"0c01820c0102"]);

    // Older wakelock_plus (pigeon before 18) numbers them 128 and 129; answer in kind.
    DZWakelock* old = [DZWakelock new];
    CHECK([call(old, @"toggle", @"0c01800c0101") isEqualToString:@"0c0100"]);
    CHECK([call(old, @"isEnabled", @"") isEqualToString:@"0c01810c0101"]);
    [call(old, @"toggle", @"0c01800c0102") length];

    CHECK([w handle:@"bogus" args:@[]] == nil);
  }
  if (failures) {
    fprintf(stderr, "%d failure(s)\n", failures);
    return 1;
  }
  printf("wakelock_test: ok\n");
  return 0;
}
