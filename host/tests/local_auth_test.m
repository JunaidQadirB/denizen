// clang -fobjc-arc -I.. ../DZCodec.m ../DZLocalAuth.m local_auth_test.m -framework Foundation -framework LocalAuthentication -o local_auth_test && ./local_auth_test
#import <Foundation/Foundation.h>
#import <LocalAuthentication/LocalAuthentication.h>
#import "DZCodec.h"
#import "DZLocalAuth.h"

static int failures = 0;
#define CHECK(cond) do { if (!(cond)) { failures++; fprintf(stderr, "FAIL line %d: %s\n", __LINE__, #cond); } } while (0)

static NSString* hex(NSData* d) {
  NSMutableString* s = [NSMutableString string];
  const uint8_t* b = d.bytes;
  for (NSUInteger i = 0; i < d.length; i++) [s appendFormat:@"%02x", b[i]];
  return s;
}

int main(void) {
  @autoreleasepool {
    // local_auth_android's AuthResultCode indices.
    CHECK(DZAuthCodeForLAError(LAErrorUserCancel) == DZAuthUserCanceled);
    CHECK(DZAuthCodeForLAError(LAErrorSystemCancel) == DZAuthSystemCanceled);
    CHECK(DZAuthCodeForLAError(LAErrorAppCancel) == DZAuthSystemCanceled);
    CHECK(DZAuthCodeForLAError(LAErrorUserFallback) == DZAuthNegativeButton);
    CHECK(DZAuthCodeForLAError(LAErrorBiometryNotEnrolled) == DZAuthNotEnrolled);
    CHECK(DZAuthCodeForLAError(LAErrorBiometryNotAvailable) == DZAuthHardwareUnavailable);
    CHECK(DZAuthCodeForLAError(LAErrorBiometryLockout) == DZAuthLockedOutTemporarily);
    CHECK(DZAuthCodeForLAError(LAErrorPasscodeNotSet) == DZAuthNoCredentials);
    CHECK(DZAuthCodeForLAError(LAErrorAuthenticationFailed) == DZAuthUnknownError);
    CHECK(DZAuthSuccess == 0 && DZAuthUnknownError == 16);

    // Yes/no answers must be codec booleans ([true] or [false]); an integer makes Dart's
    // `as bool` throw and the app decides biometrics are unavailable.
    DZLocalAuth* la = [DZLocalAuth new];
    for (NSString* method in @[ @"isDeviceSupported", @"deviceCanSupportBiometrics", @"stopAuthentication" ]) {
      __block NSString* got = nil;
      [la handle:method args:@[] reply:^(NSData* out) { got = hex(out); }];
      CHECK([got isEqualToString:@"0c0101"] || [got isEqualToString:@"0c0102"]);
      if (!([got isEqualToString:@"0c0101"] || [got isEqualToString:@"0c0102"])) fprintf(stderr, "  %s -> %s\n", method.UTF8String, got.UTF8String);
    }

    // The pigeon reply: [AuthResult(132)[ AuthResultCode(129) 0, null ]].
    CHECK([hex(DZAuthResultReply(DZAuthSuccess, nil)) isEqualToString:@"0c01840c0281030000000000"]);
    // With a message, the second field is that string.
    NSArray* back = [DZStandardCodec decode:DZAuthResultReply(DZAuthUserCanceled, @"no")];
    DZCustomValue* result = back.firstObject;
    CHECK(result.tag == 132);
    DZCustomValue* code = [result.value firstObject];
    CHECK(code.tag == 129 && [code.value integerValue] == DZAuthUserCanceled);
    CHECK([[result.value lastObject] isEqual:@"no"]);
  }
  if (failures) { fprintf(stderr, "%d failure(s)\n", failures); return 1; }
  printf("local_auth: all checks passed\n");
  return 0;
}
