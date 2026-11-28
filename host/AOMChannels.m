#import "AOMChannels.h"
#import "AOMCodec.h"
#import "AOMPermissions.h"
#import "AOMCameraX.h"

static NSString* const kPigeon = @"dev.flutter.pigeon.";

@implementation AOMChannels {
  NSString* _dataDir;
  NSString* _prefsPath;
  NSMutableDictionary* _prefs;
  NSMutableSet<NSString*>* _warned;
  AOMCameraX* _cameraX;
}

- (instancetype)initWithDataDir:(NSString*)dataDir {
  if ((self = [super init])) {
    _dataDir = dataDir;
    for (NSString* sub in @[ @"files", @"cache", @"app_flutter", @"shared_prefs" ]) {
      [[NSFileManager defaultManager] createDirectoryAtPath:[dataDir stringByAppendingPathComponent:sub]
                                withIntermediateDirectories:YES
                                                 attributes:nil
                                                      error:nil];
    }
    _prefsPath = [dataDir stringByAppendingPathComponent:@"shared_prefs/FlutterSharedPreferences.plist"];
    _prefs = [NSMutableDictionary dictionaryWithContentsOfFile:_prefsPath] ?: [NSMutableDictionary dictionary];
    _warned = [NSMutableSet set];
    _textInput = [AOMTextInput new];
    _textInput.channels = self;
  }
  return self;
}

#pragma mark - plumbing

- (void)reply:(const FlutterPlatformMessage*)m data:(nullable NSData*)data {
  if (!m->response_handle) return;
  FlutterEngineSendPlatformMessageResponse(_engine, m->response_handle, data.bytes, data.length);
}

- (void)send:(NSString*)channel data:(NSData*)data {
  FlutterPlatformMessage msg = {
      .struct_size = sizeof(FlutterPlatformMessage),
      .channel = channel.UTF8String,
      .message = data.bytes,
      .message_size = data.length,
      .response_handle = NULL,
  };
  FlutterEngineSendPlatformMessage(_engine, &msg);
}

- (void)warnOnce:(NSString*)what {
  if ([_warned containsObject:what]) return;
  [_warned addObject:what];
  NSLog(@"[aom] unhandled: %@", what);
}

- (void)handleMessage:(const FlutterPlatformMessage*)m {
  NSString* channel = @(m->channel);
  NSData* data = [NSData dataWithBytes:m->message length:m->message_size];

  if ([AOMCameraX handles:channel]) {
    if (!_cameraX) _cameraX = [[AOMCameraX alloc] initWithChannels:self];
    [_cameraX handle:channel data:data reply:m->response_handle];
    return;
  }
  if ([channel hasPrefix:kPigeon]) {
    [self reply:m data:[self handlePigeon:channel data:data]];
    return;
  }
  if ([channel isEqualToString:@"flutter/platform"]) {
    AOMMethodCall* call = [AOMMethodCodec decodeJSONCall:data];
    [self reply:m data:call ? [self handlePlatform:call] : nil];
    return;
  }
  if ([channel isEqualToString:@"flutter/textinput"]) {
    AOMMethodCall* call = [AOMMethodCodec decodeJSONCall:data];
    [self reply:m data:call ? [_textInput handleCall:call.method arguments:call.arguments] : nil];
    return;
  }
  if ([channel isEqualToString:@"flutter.baseflow.com/permissions/methods"]) {
    [self handlePermissions:[AOMMethodCodec decodeStandardCall:data] handle:m->response_handle];
    return;
  }
  if ([channel isEqualToString:@"dev.fluttercommunity.plus/package_info"]) {
    NSDictionary* i = self.appInfo;
    [self reply:m
           data:[AOMMethodCodec encodeStandardSuccess:@{
             @"appName" : i[@"title"] ?: @"",
             @"packageName" : i[@"package"] ?: @"",
             @"version" : i[@"version"] ?: @"",
             @"buildNumber" : i[@"build"] ?: @"",
             @"buildSignature" : @"",
           }]];
    return;
  }
  if ([channel isEqualToString:@"flutter/mousecursor"]) {
    AOMMethodCall* call = [AOMMethodCodec decodeStandardCall:data];
    if ([call.method isEqualToString:@"activateSystemCursor"]) {
      NSString* kind = call.arguments[@"kind"];
      NSCursor* c = [kind isEqualToString:@"click"] ? NSCursor.pointingHandCursor
                    : [kind isEqualToString:@"text"] ? NSCursor.IBeamCursor
                                                     : NSCursor.arrowCursor;
      [c set];
    }
    [self reply:m data:[AOMMethodCodec encodeStandardSuccess:nil]];
    return;
  }
  // Channels where silence is the right answer on a desktop.
  static NSSet* quiet;
  static dispatch_once_t once;
  dispatch_once(&once, ^{
    quiet = [NSSet setWithArray:@[
      @"flutter/lifecycle", @"flutter/navigation", @"flutter/system", @"flutter/accessibility",
      @"flutter/restoration", @"flutter/keyboard", @"flutter/menu", @"flutter/backgesture",
      @"flutter/processtext", @"flutter/scribe", @"flutter/spellcheck", @"flutter/undomanager",
      @"flutter/status_bar", @"flutter/settings", @"flutter/localization",
    ]];
  });
  if (![quiet containsObject:channel]) [self warnOnce:channel];
  [self reply:m data:nil];  // Dart sees MissingPluginException / null.
}

#pragma mark - flutter/platform

- (NSData*)handlePlatform:(AOMMethodCall*)call {
  NSString* m = call.method;
  if ([m isEqualToString:@"Clipboard.setData"]) {
    NSString* text = call.arguments[@"text"];
    [NSPasteboard.generalPasteboard clearContents];
    if ([text isKindOfClass:[NSString class]]) [NSPasteboard.generalPasteboard setString:text forType:NSPasteboardTypeString];
    return [AOMMethodCodec encodeJSONSuccess:nil];
  }
  if ([m isEqualToString:@"Clipboard.getData"]) {
    NSString* text = [NSPasteboard.generalPasteboard stringForType:NSPasteboardTypeString];
    return [AOMMethodCodec encodeJSONSuccess:text ? @{@"text" : text} : nil];
  }
  if ([m isEqualToString:@"Clipboard.hasStrings"]) {
    BOOL has = [NSPasteboard.generalPasteboard stringForType:NSPasteboardTypeString].length > 0;
    return [AOMMethodCodec encodeJSONSuccess:@{@"value" : @(has)}];
  }
  if ([m isEqualToString:@"SystemNavigator.pop"]) {
    // Android "back at the root" sends the app to the background.
    [self.window miniaturize:nil];
    return [AOMMethodCodec encodeJSONSuccess:nil];
  }
  if ([m isEqualToString:@"SystemSound.play"]) {
    return [AOMMethodCodec encodeJSONSuccess:nil];
  }
  if ([m isEqualToString:@"SystemChrome.setApplicationSwitcherDescription"]) {
    NSString* label = call.arguments[@"label"];
    if (label.length) self.window.title = label;
    return [AOMMethodCodec encodeJSONSuccess:nil];
  }
  // SystemChrome.*, HapticFeedback.*: accepted, nothing to do on a Mac.
  return [AOMMethodCodec encodeJSONSuccess:nil];
}

#pragma mark - pigeon (Android plugins)

static NSData* pigeonOK(id value) { return [AOMStandardCodec encode:@[ value ?: [NSNull null] ]]; }
static NSData* pigeonError(NSString* code, NSString* msg) {
  return [AOMStandardCodec encode:@[ code, msg ?: [NSNull null], [NSNull null] ]];
}

- (NSData*)handlePigeon:(NSString*)channel data:(NSData*)data {
  // dev.flutter.pigeon.<package>.<Api>.<method>[.<suffix>]
  NSArray* parts = [[channel substringFromIndex:kPigeon.length] componentsSeparatedByString:@"."];
  if (parts.count < 3) return nil;
  NSString* api = [NSString stringWithFormat:@"%@.%@", parts[0], parts[1]];
  NSString* method = parts[2];
  id decoded = [AOMStandardCodec decode:data];
  NSArray* args = [decoded isKindOfClass:[NSArray class]] ? decoded : @[];

  if ([api isEqualToString:@"path_provider_android.PathProviderApi"]) return [self pathProvider:method];
  if ([api isEqualToString:@"shared_preferences_android.SharedPreferencesApi"]) return [self prefs:method args:args];
  if ([api isEqualToString:@"local_auth_android.LocalAuthApi"]) {
    if ([method isEqualToString:@"authenticate"]) return pigeonError(@"NotAvailable", @"No biometrics on this Mac host yet");
    if ([method isEqualToString:@"getEnrolledBiometrics"]) return pigeonOK(@[]);
    return pigeonOK(@NO);  // isDeviceSupported, deviceCanSupportBiometrics, stopAuthentication
  }
  [self warnOnce:channel];
  return nil;
}

- (NSData*)pathProvider:(NSString*)method {
  NSString* path = nil;
  if ([method isEqualToString:@"getTemporaryPath"] || [method isEqualToString:@"getApplicationCachePath"]) {
    path = [_dataDir stringByAppendingPathComponent:@"cache"];
  } else if ([method isEqualToString:@"getApplicationSupportPath"]) {
    path = [_dataDir stringByAppendingPathComponent:@"files"];
  } else if ([method isEqualToString:@"getApplicationDocumentsPath"]) {
    path = [_dataDir stringByAppendingPathComponent:@"app_flutter"];
  } else if ([method isEqualToString:@"getExternalStoragePath"]) {
    path = [_dataDir stringByAppendingPathComponent:@"files"];
  } else if ([method hasPrefix:@"getExternal"]) {
    return pigeonOK(@[ [_dataDir stringByAppendingPathComponent:@"files"] ]);
  }
  if (!path) {
    [self warnOnce:[@"path_provider." stringByAppendingString:method]];
    return pigeonOK(nil);
  }
  return pigeonOK(path);
}

- (NSData*)prefs:(NSString*)method args:(NSArray*)args {
  id a0 = args.count > 0 ? args[0] : nil;
  id a1 = args.count > 1 ? args[1] : nil;
  if ([method isEqualToString:@"getAll"]) {
    NSString* prefix = [a0 isKindOfClass:[NSString class]] ? a0 : @"";
    NSArray* allow = [a1 isKindOfClass:[NSArray class]] ? a1 : nil;
    NSMutableDictionary* out = [NSMutableDictionary dictionary];
    [_prefs enumerateKeysAndObjectsUsingBlock:^(NSString* k, id v, BOOL* stop) {
      if ([k hasPrefix:prefix] && (!allow || [allow containsObject:k])) out[k] = v;
    }];
    return pigeonOK(out);
  }
  if ([method isEqualToString:@"remove"]) {
    [_prefs removeObjectForKey:a0];
  } else if ([method isEqualToString:@"clear"]) {
    NSString* prefix = [a0 isKindOfClass:[NSString class]] ? a0 : @"";
    NSArray* allow = [a1 isKindOfClass:[NSArray class]] ? a1 : nil;
    for (NSString* k in _prefs.allKeys) {
      if ([k hasPrefix:prefix] && (!allow || [allow containsObject:k])) [_prefs removeObjectForKey:k];
    }
  } else if ([method hasPrefix:@"set"] && a0 && a1) {
    _prefs[a0] = a1;  // setBool/setString/setInt/setDouble/set*StringList
  } else {
    [self warnOnce:[@"shared_preferences." stringByAppendingString:method]];
    return pigeonOK(@NO);
  }
  [_prefs writeToFile:_prefsPath atomically:YES];
  return pigeonOK(@YES);
}
@end

#pragma mark - text input

@implementation AOMTextInput {
  NSNumber* _client;
  NSString* _inputAction;
  NSString* _text;
  NSInteger _selBase, _selExtent;
  BOOL _shown;
}

- (BOOL)active {
  return _client != nil;
}

- (NSData*)handleCall:(NSString*)method arguments:(id)args {
  if ([method isEqualToString:@"TextInput.setClient"]) {
    _client = args[0];
    NSDictionary* config = args[1];
    _inputAction = config[@"inputAction"] ?: @"TextInputAction.done";
    _text = @"";
    _selBase = _selExtent = 0;
  } else if ([method isEqualToString:@"TextInput.clearClient"]) {
    _client = nil;
  } else if ([method isEqualToString:@"TextInput.setEditingState"]) {
    NSDictionary* s = args;
    _text = s[@"text"] ?: @"";
    _selBase = [s[@"selectionBase"] integerValue];
    _selExtent = [s[@"selectionExtent"] integerValue];
  } else if ([method isEqualToString:@"TextInput.show"]) {
    _shown = YES;
  } else if ([method isEqualToString:@"TextInput.hide"]) {
    _shown = NO;
  }
  // setEditableSizeAndTransform, setStyle, setMarkedTextRect, setCaretRect,
  // requestAutofill, finishAutofillContext: nothing to do.
  return [AOMMethodCodec encodeJSONSuccess:nil];
}

- (void)sendState {
  if (!_client) return;
  NSDictionary* state = @{
    @"text" : _text,
    @"selectionBase" : @(_selBase),
    @"selectionExtent" : @(_selExtent),
    @"selectionAffinity" : @"TextAffinity.downstream",
    @"selectionIsDirectional" : @NO,
    @"composingBase" : @(-1),
    @"composingExtent" : @(-1),
  };
  [self.channels send:@"flutter/textinput"
                 data:[AOMMethodCodec encodeJSONCallMethod:@"TextInputClient.updateEditingState"
                                                 arguments:@[ _client, state ]]];
}

- (NSRange)selection {
  NSInteger lo = MIN(_selBase, _selExtent), hi = MAX(_selBase, _selExtent);
  lo = MAX(0, MIN(lo, (NSInteger)_text.length));
  hi = MAX(lo, MIN(hi, (NSInteger)_text.length));
  return NSMakeRange(lo, hi - lo);
}

- (void)replaceSelectionWith:(NSString*)s {
  NSRange r = [self selection];
  _text = [_text stringByReplacingCharactersInRange:r withString:s];
  _selBase = _selExtent = r.location + s.length;
  [self sendState];
}

- (void)insertText:(NSString*)text {
  if (_client) [self replaceSelectionWith:text];
}

- (void)pressReturn {
  if (!_client) return;
  [self.channels send:@"flutter/textinput"
                 data:[AOMMethodCodec encodeJSONCallMethod:@"TextInputClient.performAction"
                                                 arguments:@[ _client, _inputAction ]]];
}

- (BOOL)handleKeyDown:(NSEvent*)e {
  if (!_client) return NO;
  NSEventModifierFlags mods = e.modifierFlags & NSEventModifierFlagDeviceIndependentFlagsMask;
  BOOL cmd = (mods & NSEventModifierFlagCommand) != 0;
  BOOL shift = (mods & NSEventModifierFlagShift) != 0;
  NSString* chars = e.charactersIgnoringModifiers.lowercaseString;
  NSRange sel = [self selection];

  if (cmd) {
    if ([chars isEqualToString:@"v"]) {
      NSString* paste = [NSPasteboard.generalPasteboard stringForType:NSPasteboardTypeString];
      if (paste) [self replaceSelectionWith:paste];
    } else if ([chars isEqualToString:@"c"] || [chars isEqualToString:@"x"]) {
      if (sel.length) {
        [NSPasteboard.generalPasteboard clearContents];
        [NSPasteboard.generalPasteboard setString:[_text substringWithRange:sel] forType:NSPasteboardTypeString];
        if ([chars isEqualToString:@"x"]) [self replaceSelectionWith:@""];
      }
    } else if ([chars isEqualToString:@"a"]) {
      _selBase = 0;
      _selExtent = _text.length;
      [self sendState];
    } else {
      return NO;
    }
    return YES;
  }

  switch (e.keyCode) {
    case 51:  // delete (backspace)
      if (sel.length == 0 && sel.location > 0) {
        NSRange prev = [_text rangeOfComposedCharacterSequenceAtIndex:sel.location - 1];
        _selBase = prev.location;
        _selExtent = sel.location;
      }
      [self replaceSelectionWith:@""];
      return YES;
    case 117:  // forward delete
      if (sel.length == 0 && sel.location < _text.length) {
        NSRange next = [_text rangeOfComposedCharacterSequenceAtIndex:sel.location];
        _selBase = sel.location;
        _selExtent = NSMaxRange(next);
      }
      [self replaceSelectionWith:@""];
      return YES;
    case 123:  // left
    case 124: {  // right
      BOOL left = e.keyCode == 123;
      NSInteger pos = _selExtent;
      if (left && pos > 0) pos = [_text rangeOfComposedCharacterSequenceAtIndex:pos - 1].location;
      if (!left && pos < (NSInteger)_text.length) pos = NSMaxRange([_text rangeOfComposedCharacterSequenceAtIndex:pos]);
      _selExtent = pos;
      if (!shift) _selBase = pos;
      [self sendState];
      return YES;
    }
    case 36:  // return
    case 76:  // keypad enter
      if ([_inputAction isEqualToString:@"TextInputAction.newline"] && !shift) {
        [self replaceSelectionWith:@"\n"];
      } else {
        [self.channels send:@"flutter/textinput"
                       data:[AOMMethodCodec encodeJSONCallMethod:@"TextInputClient.performAction"
                                                       arguments:@[ _client, _inputAction ]]];
      }
      return YES;
    case 53:  // escape: let the app see it
      return NO;
  }

  NSString* typed = e.characters;
  if (typed.length == 0) return NO;
  unichar c = [typed characterAtIndex:0];
  if (c < 0x20 || (c >= 0xF700 && c <= 0xF8FF)) return NO;  // control / function keys
  [self replaceSelectionWith:typed];
  return YES;
}
@end

#pragma mark - permissions (permission_handler)

@implementation AOMChannels (Permissions)

- (void)replyHandle:(const FlutterPlatformMessageResponseHandle*)h data:(NSData*)data {
  if (h) FlutterEngineSendPlatformMessageResponse(self.engine, h, data.bytes, data.length);
}

- (void)handlePermissions:(AOMMethodCall*)call handle:(const FlutterPlatformMessageResponseHandle*)h {
  AOMPermissions* p = AOMPermissions.shared;
  NSString* m = call.method;
  if ([m isEqualToString:@"checkPermissionStatus"]) {
    [self replyHandle:h data:[AOMMethodCodec encodeStandardSuccess:@([p statusOf:[call.arguments integerValue]])]];
  } else if ([m isEqualToString:@"checkServiceStatus"]) {
    [self replyHandle:h data:[AOMMethodCodec encodeStandardSuccess:@([p serviceStatusOf:[call.arguments integerValue]])]];
  } else if ([m isEqualToString:@"shouldShowRequestPermissionRationale"]) {
    [self replyHandle:h data:[AOMMethodCodec encodeStandardSuccess:@NO]];
  } else if ([m isEqualToString:@"openAppSettings"]) {
    NSURL* url = [NSURL URLWithString:@"x-apple.systempreferences:com.apple.preference.security?Privacy"];
    [self replyHandle:h data:[AOMMethodCodec encodeStandardSuccess:@([NSWorkspace.sharedWorkspace openURL:url])]];
  } else if ([m isEqualToString:@"requestPermissions"]) {
    // Ask one at a time, like Android's dialog sequence, then answer once.
    NSArray* wanted = [call.arguments isKindOfClass:[NSArray class]] ? call.arguments : @[];
    [self requestPermissions:wanted index:0 results:[NSMutableDictionary dictionary] handle:h];
  } else {
    [self replyHandle:h data:nil];
  }
}

- (void)requestPermissions:(NSArray*)wanted
                     index:(NSUInteger)i
                   results:(NSMutableDictionary*)results
                    handle:(const FlutterPlatformMessageResponseHandle*)h {
  if (i >= wanted.count) {
    [self replyHandle:h data:[AOMMethodCodec encodeStandardSuccess:results]];
    return;
  }
  NSNumber* code = wanted[i];
  [AOMPermissions.shared request:code.integerValue
                            done:^(AOMPermissionStatus s) {
                              results[code] = @(s);
                              [self requestPermissions:wanted index:i + 1 results:results handle:h];
                            }];
}
@end
