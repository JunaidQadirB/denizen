// Flutter's StandardMessageCodec and the two method-call envelopes
// (standard and JSON), enough to answer Android plugin channels.
#import <Foundation/Foundation.h>

NS_ASSUME_NONNULL_BEGIN

/// A Dart value the standard codec can't map to Foundation: a pigeon custom
/// type (tag >= 128) we pass through opaquely.
@interface DZCustomValue : NSObject
@property(nonatomic) uint8_t tag;
@property(nonatomic, strong) id value;
@end

/// Typed-data from the standard codec (Uint8List etc.). Uint8List decodes to
/// NSData; the wider lists keep their element type here.
@interface DZTypedData : NSObject
@property(nonatomic) uint8_t type;   // codec tag: 9..12, 14
@property(nonatomic, strong) NSData* data;
@end

@interface DZStandardCodec : NSObject
+ (NSData*)encode:(nullable id)value;
+ (nullable id)decode:(NSData*)data;
@end

@interface DZMethodCall : NSObject
@property(nonatomic, copy) NSString* method;
@property(nonatomic, strong, nullable) id arguments;
@end

@interface DZMethodCodec : NSObject
/// Standard method codec: [method, args].
+ (nullable DZMethodCall*)decodeStandardCall:(NSData*)data;
+ (NSData*)encodeStandardCallMethod:(NSString*)method arguments:(nullable id)args;
/// A reply or event envelope: the value, or [code, message, details] with *isError set.
+ (nullable id)decodeStandardEnvelope:(NSData*)data isError:(BOOL*)isError;
+ (NSData*)encodeStandardSuccess:(nullable id)result;
+ (NSData*)encodeStandardErrorCode:(NSString*)code message:(nullable NSString*)message;
/// JSON method codec: {"method":…, "args":…}.
+ (nullable DZMethodCall*)decodeJSONCall:(NSData*)data;
+ (NSData*)encodeJSONSuccess:(nullable id)result;
+ (NSData*)encodeJSONCallMethod:(NSString*)method arguments:(nullable id)args;
@end

NS_ASSUME_NONNULL_END
