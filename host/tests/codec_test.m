// clang -fobjc-arc -I.. ../AOMCodec.m codec_test.m -framework Foundation -o codec_test && ./codec_test
#import <Foundation/Foundation.h>
#import "AOMCodec.h"

static int failures = 0;
#define CHECK(cond, ...) do { if (!(cond)) { failures++; fprintf(stderr, "FAIL line %d: %s\n", __LINE__, #cond); } } while (0)

static NSString* hex(NSData* d) {
  NSMutableString* s = [NSMutableString string];
  const uint8_t* b = d.bytes;
  for (NSUInteger i = 0; i < d.length; i++) [s appendFormat:@"%02x", b[i]];
  return s;
}

int main(void) {
  @autoreleasepool {
    // Known encodings (match Flutter's StandardMessageCodec).
    CHECK([hex([AOMStandardCodec encode:nil]) isEqualToString:@"00"]);
    CHECK([hex([AOMStandardCodec encode:@YES]) isEqualToString:@"01"]);
    CHECK([hex([AOMStandardCodec encode:@NO]) isEqualToString:@"02"]);
    CHECK([hex([AOMStandardCodec encode:@1]) isEqualToString:@"0301000000"]);
    CHECK([hex([AOMStandardCodec encode:@(1LL << 40)]) isEqualToString:@"040000000000010000"]);
    CHECK([hex([AOMStandardCodec encode:@[ @"x" ]]) isEqualToString:@"0c01070178"]);
    // float64 is aligned to 8 after the tag: tag + 7 pad + 8 bytes.
    CHECK([hex([AOMStandardCodec encode:@1.5]) isEqualToString:@"0600000000000000000000000000f83f"], @"%@", hex([AOMStandardCodec encode:@1.5]));

    // Round trips.
    NSDictionary* m = @{@"flutter.k" : @"v", @"n" : @42, @"d" : @2.25, @"l" : @[ @"a", @"b" ], @"b" : @YES};
    id back = [AOMStandardCodec decode:[AOMStandardCodec encode:m]];
    CHECK([back isEqual:m], @"%@", back);
    NSString* longS = [@"" stringByPaddingToLength:300 withString:@"z" startingAtIndex:0];
    CHECK([[AOMStandardCodec decode:[AOMStandardCodec encode:longS]] isEqual:longS]);

    // Standard method call: ["getAll", ["flutter.", null]]
    NSMutableData* call = [NSMutableData dataWithData:[AOMStandardCodec encode:@"getAll"]];
    [call appendData:[AOMStandardCodec encode:@[ @"flutter.", [NSNull null] ]]];
    AOMMethodCall* c = [AOMMethodCodec decodeStandardCall:call];
    CHECK([c.method isEqualToString:@"getAll"] && [c.arguments count] == 2);

    // Truncated input decodes to nil, not a crash.
    static const uint8_t truncated[] = {7, 5, 0x61, 0x62};
    NSData* truncatedData = [NSData dataWithBytes:truncated length:sizeof truncated];
    CHECK([AOMStandardCodec decode:truncatedData] == nil);

    // JSON envelopes.
    AOMMethodCall* j = [AOMMethodCodec decodeJSONCall:[@"{\"method\":\"TextInput.show\",\"args\":null}" dataUsingEncoding:NSUTF8StringEncoding]];
    CHECK([j.method isEqualToString:@"TextInput.show"] && j.arguments == nil);
    CHECK([[[NSString alloc] initWithData:[AOMMethodCodec encodeJSONSuccess:nil] encoding:NSUTF8StringEncoding] isEqualToString:@"[null]"]);

    if (failures) { NSLog(@"%d failure(s)", failures); return 1; }
    puts("codec: all tests passed");
  }
  return 0;
}
