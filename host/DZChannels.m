#import "DZChannels.h"
#import "DZCodec.h"
#import "DZPermissions.h"
#import "DZCameraX.h"
#import "DZVideo.h"
#import "DZLocalAuth.h"
#import "DZWakelock.h"
#import "DZAudio.h"
#import "DZJustAudio.h"
#import <Metal/Metal.h>
#import "DZPlugin.h"
#import "DZCamera.h"
#import <UniformTypeIdentifiers/UniformTypeIdentifiers.h>

void DZChannelsRegisterForJNI(DZChannels* channels);

static NSString* const kPigeon = @"dev.flutter.pigeon.";

@implementation DZChannels {
  NSString* _prefsPath;
  NSMutableDictionary* _prefs;
  NSMutableDictionary<NSString*, NSMutableDictionary*>* _asyncPrefs;  // store file -> values
  NSMutableSet<NSString*>* _warned;
  DZCameraX* _cameraX;
  DZLocalAuth* _localAuth;
  DZWakelock* _wakelock;
  DZAudio* _audio;
  DZJustAudio* _justAudio;
  DZVideo* _video;
  NSMutableDictionary<NSString*, id<DZMethodPlugin>>* _plugins;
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
    _textInput = [DZTextInput new];
    _textInput.channels = self;
    [self loadPlugins];
    DZChannelsRegisterForJNI(self);
  }
  return self;
}

#pragma mark - plugins

// Plugin classes are looked up by name so each lives in its own file.
- (void)loadPlugins {
  _plugins = [NSMutableDictionary dictionary];
  for (NSString* name in @[ @"DZNotifications", @"DZFilePicker", @"DZShare", @"DZQuietPlugins", @"DZSqflite", @"DZSecureStorage", @"DZDeviceBits", @"DZLocation", @"DZAudioSession" ]) {
    Class cls = NSClassFromString(name);
    if (!cls) continue;
    id<DZMethodPlugin> p = [cls new];
    if ([p respondsToSelector:@selector(setHost:)]) p.host = self;
    for (NSString* ch in p.channels) _plugins[ch] = p;
  }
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
  NSLog(@"[denizen] unhandled: %@", what);
}

- (void)handleMessage:(const FlutterPlatformMessage*)m {
  NSString* channel = @(m->channel);
  NSData* data = [NSData dataWithBytes:m->message length:m->message_size];

  if ([channel isEqualToString:@"plugins.flutter.io/integration_test"]) {
    // A test APK (integration_test run as an app) reports its results here when done.
    // Exit with them, so a script waiting on the process knows how it went.
    DZMethodCall* call = [DZMethodCodec decodeStandardCall:data];
    [self reply:m data:[DZMethodCodec encodeStandardSuccess:nil]];
    if ([call.method isEqualToString:@"allTestsFinished"]) {
      NSDictionary* results = [call.arguments isKindOfClass:[NSDictionary class]] ? call.arguments[@"results"] : nil;
      NSMutableArray* failed = [NSMutableArray array];
      for (NSString* name in results) {
        if (![results[name] isEqual:@"success"]) [failed addObject:name];
      }
      fprintf(stderr, "[denizen] integration tests finished: %lu passed, %lu failed%s%s\n",
              (unsigned long)(results.count - failed.count), (unsigned long)failed.count,
              failed.count ? ": " : "", [failed componentsJoinedByString:@", "].UTF8String);
      int code = failed.count ? 1 : 0;
      dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(0.3 * NSEC_PER_SEC)), dispatch_get_main_queue(), ^{
        DZExitNow(code);
      });
    }
    return;
  }
  id<DZMethodPlugin> plugin = _plugins[channel];
  if (plugin) {
    const FlutterPlatformMessageResponseHandle* handle = m->response_handle;
    DZMethodCall* call = [DZMethodCodec decodeStandardCall:data];
    if (!call) {
      [self reply:m data:nil];
      return;
    }
    __block BOOL replied = NO;
    [plugin handle:call
           channel:channel
             reply:^(NSData* out) {
               if (replied || !handle) return;
               replied = YES;
               FlutterEngineSendPlatformMessageResponse(self.engine, handle, out.bytes, out.length);
             }];
    return;
  }
  if ([DZJustAudio handles:channel]) {
    if (!_justAudio) {
      _justAudio = [DZJustAudio new];
      _justAudio.assetsDir = self.assetsDir;
      __weak DZChannels* weak = self;
      _justAudio.sendEvent = ^(NSString* events, NSData* envelope) { [weak send:events data:envelope]; };
    }
    const FlutterPlatformMessageResponseHandle* handle = m->response_handle;
    [_justAudio handle:channel
                  data:data
                 reply:^(NSData* out) {
                   if (handle) FlutterEngineSendPlatformMessageResponse(self.engine, handle, out.bytes, out ? out.length : 0);
                 }];
    return;
  }
  if ([DZAudio handles:channel]) {
    if (!_audio) {
      _audio = [DZAudio new];
      __weak DZChannels* weak = self;
      _audio.sendEvent = ^(NSString* events, NSData* envelope) { [weak send:events data:envelope]; };
    }
    const FlutterPlatformMessageResponseHandle* handle = m->response_handle;
    [_audio handle:channel
              data:data
             reply:^(NSData* out) {
               if (handle) FlutterEngineSendPlatformMessageResponse(self.engine, handle, out.bytes, out ? out.length : 0);
             }];
    return;
  }
  if ([DZVideo handles:channel]) {
    if (!_video) _video = [[DZVideo alloc] initWithChannels:self device:MTLCreateSystemDefaultDevice()];
    [_video handle:channel data:data reply:m->response_handle];
    return;
  }
  if ([DZCameraX handles:channel]) {
    if (!_cameraX) _cameraX = [[DZCameraX alloc] initWithChannels:self];
    [_cameraX handle:channel data:data reply:m->response_handle];
    return;
  }
  if ([channel hasPrefix:@"dev.flutter.pigeon.image_picker_android.ImagePickerApi."]) {
    [self imagePicker:channel data:data handle:m->response_handle];
    return;
  }
  static NSString* const kLocalAuth = @"dev.flutter.pigeon.local_auth_android.LocalAuthApi.";
  if ([channel hasPrefix:kLocalAuth]) {
    // authenticate answers after the Touch ID or password prompt, so it replies later.
    if (!_localAuth) _localAuth = [DZLocalAuth new];
    NSString* method = [[channel substringFromIndex:kLocalAuth.length] componentsSeparatedByString:@"."].firstObject;
    id decoded = [DZStandardCodec decode:data];
    const FlutterPlatformMessageResponseHandle* handle = m->response_handle;
    [_localAuth handle:method
                  args:[decoded isKindOfClass:[NSArray class]] ? decoded : @[]
                 reply:^(NSData* out) {
                   if (handle) FlutterEngineSendPlatformMessageResponse(self.engine, handle, out.bytes, out.length);
                 }];
    return;
  }
  if ([channel hasPrefix:kPigeon]) {
    [self reply:m data:[self handlePigeon:channel data:data]];
    return;
  }
  if ([channel isEqualToString:@"flutter/platform"]) {
    DZMethodCall* call = [DZMethodCodec decodeJSONCall:data];
    [self reply:m data:call ? [self handlePlatform:call] : nil];
    return;
  }
  if ([channel isEqualToString:@"flutter/textinput"]) {
    DZMethodCall* call = [DZMethodCodec decodeJSONCall:data];
    [self reply:m data:call ? [_textInput handleCall:call.method arguments:call.arguments] : nil];
    return;
  }
  if ([channel isEqualToString:@"flutter.baseflow.com/permissions/methods"]) {
    [self handlePermissions:[DZMethodCodec decodeStandardCall:data] handle:m->response_handle];
    return;
  }
  if ([channel isEqualToString:@"dev.fluttercommunity.plus/package_info"]) {
    NSDictionary* i = self.appInfo;
    [self reply:m
           data:[DZMethodCodec encodeStandardSuccess:@{
             @"appName" : i[@"title"] ?: @"",
             @"packageName" : i[@"package"] ?: @"",
             @"version" : i[@"version"] ?: @"",
             @"buildNumber" : i[@"build"] ?: @"",
             @"buildSignature" : @"",
           }]];
    return;
  }
  if ([channel isEqualToString:@"flutter/mousecursor"]) {
    DZMethodCall* call = [DZMethodCodec decodeStandardCall:data];
    if ([call.method isEqualToString:@"activateSystemCursor"]) {
      NSString* kind = call.arguments[@"kind"];
      NSCursor* c = [kind isEqualToString:@"click"] ? NSCursor.pointingHandCursor
                    : [kind isEqualToString:@"text"] ? NSCursor.IBeamCursor
                                                     : NSCursor.arrowCursor;
      [c set];
    }
    [self reply:m data:[DZMethodCodec encodeStandardSuccess:nil]];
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
      @"flutter/status_bar", @"flutter/settings", @"flutter/localization", @"flutter/isolate",
    ]];
  });
  if (![quiet containsObject:channel]) [self warnOnce:channel];
  [self reply:m data:nil];  // Dart sees MissingPluginException / null.
}

#pragma mark - flutter/platform

- (NSData*)handlePlatform:(DZMethodCall*)call {
  NSString* m = call.method;
  if ([m isEqualToString:@"Clipboard.setData"]) {
    NSString* text = call.arguments[@"text"];
    [NSPasteboard.generalPasteboard clearContents];
    if ([text isKindOfClass:[NSString class]]) [NSPasteboard.generalPasteboard setString:text forType:NSPasteboardTypeString];
    return [DZMethodCodec encodeJSONSuccess:nil];
  }
  if ([m isEqualToString:@"Clipboard.getData"]) {
    NSString* text = [NSPasteboard.generalPasteboard stringForType:NSPasteboardTypeString];
    return [DZMethodCodec encodeJSONSuccess:text ? @{@"text" : text} : nil];
  }
  if ([m isEqualToString:@"Clipboard.hasStrings"]) {
    BOOL has = [NSPasteboard.generalPasteboard stringForType:NSPasteboardTypeString].length > 0;
    return [DZMethodCodec encodeJSONSuccess:@{@"value" : @(has)}];
  }
  if ([m isEqualToString:@"SystemNavigator.pop"]) {
    // Android "back at the root" sends the app to the background.
    [self.window miniaturize:nil];
    return [DZMethodCodec encodeJSONSuccess:nil];
  }
  if ([m isEqualToString:@"SystemSound.play"]) {
    return [DZMethodCodec encodeJSONSuccess:nil];
  }
  if ([m isEqualToString:@"SystemChrome.setApplicationSwitcherDescription"]) {
    NSString* label = call.arguments[@"label"];
    if (label.length) self.window.title = label;
    return [DZMethodCodec encodeJSONSuccess:nil];
  }
  if ([m isEqualToString:@"SystemChrome.setSystemUIOverlayStyle"] && [call.arguments isKindOfClass:[NSDictionary class]]) {
    // Only recordings draw a status bar; they follow the icon brightness the app picks.
    NSString* icons = call.arguments[@"statusBarIconBrightness"];
    if (self.onStatusBarIcons && [icons isKindOfClass:[NSString class]]) self.onStatusBarIcons([icons isEqualToString:@"Brightness.light"]);
    return [DZMethodCodec encodeJSONSuccess:nil];
  }
  // SystemChrome.*, HapticFeedback.*: accepted, nothing to do on a Mac.
  return [DZMethodCodec encodeJSONSuccess:nil];
}

#pragma mark - image_picker

// pickImages/pickVideos/pickMedia(source, options, generalOptions) -> paths.
// Gallery: an open panel; picks are copied into the app cache like Android.
// Camera: a still from the Mac camera.
- (void)imagePicker:(NSString*)channel data:(NSData*)data handle:(const FlutterPlatformMessageResponseHandle*)h {
  NSArray* parts = [channel componentsSeparatedByString:@"."];  // dev.flutter.pigeon.<pkg>.<Api>.<method>[.<suffix>]
  NSString* method = parts.count > 5 ? parts[5] : @"";
  id decoded = [DZStandardCodec decode:data];
  NSArray* args = [decoded isKindOfClass:[NSArray class]] ? decoded : @[];
  void (^done)(NSArray*) = ^(NSArray* paths) {
    NSData* out = [DZStandardCodec encode:@[ paths ?: @[] ]];
    if (h) FlutterEngineSendPlatformMessageResponse(self.engine, h, out.bytes, out.length);
  };
  if ([method isEqualToString:@"retrieveLostResults"]) {
    NSData* out = [DZStandardCodec encode:@[ [NSNull null] ]];
    if (h) FlutterEngineSendPlatformMessageResponse(self.engine, h, out.bytes, out.length);
    return;
  }
  // source = SourceSpecification(tag 136) -> [SourceType(tag 130, index), camera]
  BOOL camera = NO;
  if ([method isEqualToString:@"pickImages"] && args.count) {
    DZCustomValue* spec = [args[0] isKindOfClass:[DZCustomValue class]] ? args[0] : nil;
    NSArray* fields = [spec.value isKindOfClass:[NSArray class]] ? spec.value : @[];
    DZCustomValue* type = fields.count && [fields[0] isKindOfClass:[DZCustomValue class]] ? fields[0] : nil;
    camera = type && [type.value integerValue] == 0;
  }
  NSString* cache = [_dataDir stringByAppendingPathComponent:@"cache/image_picker"];
  [NSFileManager.defaultManager createDirectoryAtPath:cache withIntermediateDirectories:YES attributes:nil error:nil];
  if (camera) {
    DZCamera* cam = DZCamera.shared;
    BOOL wasRunning = cam.running;
    if (!wasRunning) [cam startDevice:nil];
    dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(1.2 * NSEC_PER_SEC)), dispatch_get_main_queue(), ^{
      [cam writeJPEGInto:cache done:^(NSString* path) {
        if (!wasRunning) [cam stop];
        done(path ? @[ path ] : @[]);
      }];
    });
    return;
  }
  BOOL multiple = NO;
  for (id a in args) {
    DZCustomValue* cv = [a isKindOfClass:[DZCustomValue class]] ? a : nil;
    if (cv.tag == 132 && [cv.value isKindOfClass:[NSArray class]] && [cv.value count]) multiple = [cv.value[0] boolValue];
  }
  NSOpenPanel* p = [NSOpenPanel openPanel];
  p.canChooseFiles = YES;
  p.canChooseDirectories = NO;
  p.allowsMultipleSelection = multiple;
  if ([method isEqualToString:@"pickImages"]) p.allowedContentTypes = @[ UTTypeImage ];
  else if ([method isEqualToString:@"pickVideos"]) p.allowedContentTypes = @[ UTTypeMovie ];
  else p.allowedContentTypes = @[ UTTypeImage, UTTypeMovie ];
  [p beginSheetModalForWindow:self.window
            completionHandler:^(NSModalResponse r) {
              if (r != NSModalResponseOK) {
                done(@[]);
                return;
              }
              NSMutableArray* paths = [NSMutableArray array];
              for (NSURL* u in p.URLs) {
                NSString* dst = [cache stringByAppendingPathComponent:
                                           [NSString stringWithFormat:@"%@-%@", NSUUID.UUID.UUIDString, u.lastPathComponent]];
                if ([NSFileManager.defaultManager copyItemAtPath:u.path toPath:dst error:nil]) [paths addObject:dst];
              }
              done(paths);
            }];
}

#pragma mark - pigeon (Android plugins)

static NSData* pigeonOK(id value) { return [DZStandardCodec encode:@[ value ?: [NSNull null] ]]; }

- (NSData*)pigeonReplyFor:(NSString*)channel data:(NSData*)data {
  return [self handlePigeon:channel data:data];
}

- (NSData*)handlePigeon:(NSString*)channel data:(NSData*)data {
  // dev.flutter.pigeon.<package>.<Api>.<method>[.<suffix>]
  NSArray* parts = [[channel substringFromIndex:kPigeon.length] componentsSeparatedByString:@"."];
  if (parts.count < 3) return nil;
  NSString* api = [NSString stringWithFormat:@"%@.%@", parts[0], parts[1]];
  NSString* method = parts[2];
  id decoded = [DZStandardCodec decode:data];
  NSArray* args = [decoded isKindOfClass:[NSArray class]] ? decoded : @[];

  if ([api isEqualToString:@"path_provider_android.PathProviderApi"]) return [self pathProvider:method];
  if ([api isEqualToString:@"shared_preferences_android.SharedPreferencesApi"]) return [self prefs:method args:args];
  if ([api isEqualToString:@"shared_preferences_android.SharedPreferencesAsyncApi"]) return [self asyncPrefs:method args:args];
  if ([api isEqualToString:@"url_launcher_android.UrlLauncherApi"]) return [self urlLauncher:method args:args];
  if ([api isEqualToString:@"wakelock_plus_platform_interface.WakelockPlusApi"]) {
    if (!_wakelock) _wakelock = [DZWakelock new];
    return [_wakelock handle:method args:args];
  }
  [self warnOnce:channel];
  return nil;
}

// url_launcher: links open in the default browser (or the app that owns the
// scheme: mailto:, tel:, maps…). There are no in-app web views or custom tabs.
- (NSData*)urlLauncher:(NSString*)method args:(NSArray*)args {
  NSURL* url = args.count && [args[0] isKindOfClass:[NSString class]] ? [NSURL URLWithString:args[0]] : nil;
  if ([method isEqualToString:@"canLaunchUrl"]) {
    return pigeonOK((url && [NSWorkspace.sharedWorkspace URLForApplicationToOpenURL:url]) ? @YES : @NO);
  }
  if ([method isEqualToString:@"launchUrl"] || [method isEqualToString:@"openUrlInApp"]) {
    return pigeonOK((url && [NSWorkspace.sharedWorkspace openURL:url]) ? @YES : @NO);
  }
  if ([method isEqualToString:@"supportsCustomTabs"]) return pigeonOK(@NO);
  return pigeonOK(nil);  // closeWebView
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

// SharedPreferencesAsync / SharedPreferencesWithCache (shared_preferences 2.3+). The last
// argument is SharedPreferencesPigeonOptions [fileName, useDataStore]. On Android the
// default backend is DataStore, a store separate from the legacy file; with
// useDataStore false it is a SharedPreferences file (the legacy one unless named).
- (NSData*)asyncPrefs:(NSString*)method args:(NSArray*)args {
  NSArray* opts = [args.lastObject isKindOfClass:[NSArray class]] ? args.lastObject : @[];
  NSString* file = opts.count > 0 && [opts[0] isKindOfClass:[NSString class]] ? opts[0] : nil;
  BOOL dataStore = opts.count > 1 ? [opts[1] boolValue] : YES;
  NSString* storeName = dataStore ? @"DataStore" : (file ?: @"FlutterSharedPreferences");
  NSMutableDictionary* store;
  NSString* path;
  if ([storeName isEqualToString:@"FlutterSharedPreferences"]) {
    store = _prefs;
    path = _prefsPath;
  } else {
    NSString* safe = [[storeName componentsSeparatedByCharactersInSet:[NSCharacterSet characterSetWithCharactersInString:@"/:"]]
        componentsJoinedByString:@"_"];
    path = [_dataDir stringByAppendingPathComponent:[NSString stringWithFormat:@"shared_prefs/%@.plist", safe]];
    if (!_asyncPrefs) _asyncPrefs = [NSMutableDictionary dictionary];
    store = _asyncPrefs[path];
    if (!store) store = _asyncPrefs[path] = [NSMutableDictionary dictionaryWithContentsOfFile:path] ?: [NSMutableDictionary dictionary];
  }
  id a0 = args.count > 1 ? args[0] : nil;  // key, or the allow list
  id a1 = args.count > 2 ? args[1] : nil;  // value
  NSArray* allow = [a0 isKindOfClass:[NSArray class]] ? a0 : nil;
  if ([method hasPrefix:@"set"]) {
    if (![a0 isKindOfClass:[NSString class]] || !a1 || a1 == [NSNull null]) return pigeonOK(nil);
    store[a0] = a1;  // setBool/String/Int/Double, setEncodedStringList (a string), setDeprecatedStringList
    [store writeToFile:path atomically:YES];
    return pigeonOK(nil);
  }
  if ([method isEqualToString:@"getAll"] || [method isEqualToString:@"getKeys"]) {
    NSMutableDictionary* out = [NSMutableDictionary dictionary];
    [store enumerateKeysAndObjectsUsingBlock:^(NSString* k, id v, BOOL* stop) {
      if (!allow || [allow containsObject:k]) out[k] = v;
    }];
    return pigeonOK([method isEqualToString:@"getKeys"] ? out.allKeys : out);
  }
  if ([method isEqualToString:@"clear"]) {
    for (NSString* k in store.allKeys)
      if (!allow || [allow containsObject:k]) [store removeObjectForKey:k];
    [store writeToFile:path atomically:YES];
    return pigeonOK(nil);
  }
  if ([method hasPrefix:@"get"] && [a0 isKindOfClass:[NSString class]]) {
    id v = store[a0];
    if ([method isEqualToString:@"getStringList"]) return pigeonOK([v isKindOfClass:[NSArray class]] ? v : nil);
    if ([method isEqualToString:@"getPlatformEncodedStringList"]) return pigeonOK([v isKindOfClass:[NSString class]] ? v : nil);
    if ([method isEqualToString:@"getString"]) return pigeonOK([v isKindOfClass:[NSString class]] ? v : nil);
    return pigeonOK([v isKindOfClass:[NSNumber class]] ? v : nil);  // getBool/getInt/getDouble
  }
  [self warnOnce:[@"shared_preferences_async." stringByAppendingString:method]];
  return pigeonOK(nil);
}
@end

#pragma mark - text input

// The focused Flutter text field's editing state, kept in sync both ways:
// Dart sends setEditingState, macOS input (keys, IMEs, the emoji picker)
// edits it here and we send updateEditingState back. Marked text from an
// IME is Flutter's "composing" range.
@implementation DZTextInput {
  NSNumber* _client;
  NSString* _inputAction;
  NSString* _text;
  NSInteger _selBase, _selExtent;
  NSRange _composing;  // NSNotFound location when none
  NSRect _markedRect;  // in the field's coordinates
  double _transform[16];
}

- (instancetype)init {
  if ((self = [super init])) {
    _text = @"";
    _composing = NSMakeRange(NSNotFound, 0);
    _transform[0] = _transform[5] = _transform[10] = _transform[15] = 1;
  }
  return self;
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
    _composing = NSMakeRange(NSNotFound, 0);
  } else if ([method isEqualToString:@"TextInput.clearClient"]) {
    _client = nil;
  } else if ([method isEqualToString:@"TextInput.setEditingState"]) {
    NSDictionary* s = args;
    _text = s[@"text"] ?: @"";
    _selBase = [s[@"selectionBase"] integerValue];
    _selExtent = [s[@"selectionExtent"] integerValue];
    NSInteger cb = [s[@"composingBase"] integerValue], ce = [s[@"composingExtent"] integerValue];
    _composing = (cb >= 0 && ce > cb) ? NSMakeRange(cb, ce - cb) : NSMakeRange(NSNotFound, 0);
  } else if ([method isEqualToString:@"TextInput.setEditableSizeAndTransform"]) {
    NSArray* t = args[@"transform"];
    if (t.count == 16) for (int i = 0; i < 16; i++) _transform[i] = [t[i] doubleValue];
  } else if ([method isEqualToString:@"TextInput.setMarkedTextRect"] || [method isEqualToString:@"TextInput.setCaretRect"]) {
    NSDictionary* r = args;
    _markedRect = NSMakeRect([r[@"x"] doubleValue], [r[@"y"] doubleValue], [r[@"width"] doubleValue], [r[@"height"] doubleValue]);
  }
  // show, hide, setStyle, requestAutofill, finishAutofillContext: nothing to do.
  return [DZMethodCodec encodeJSONSuccess:nil];
}

- (void)sendState {
  if (!_client) return;
  BOOL composing = _composing.location != NSNotFound;
  NSDictionary* state = @{
    @"text" : _text,
    @"selectionBase" : @(_selBase),
    @"selectionExtent" : @(_selExtent),
    @"selectionAffinity" : @"TextAffinity.downstream",
    @"selectionIsDirectional" : @NO,
    @"composingBase" : @(composing ? (NSInteger)_composing.location : -1),
    @"composingExtent" : @(composing ? (NSInteger)NSMaxRange(_composing) : -1),
  };
  [self.channels send:@"flutter/textinput"
                 data:[DZMethodCodec encodeJSONCallMethod:@"TextInputClient.updateEditingState"
                                                 arguments:@[ _client, state ]]];
}

- (NSRange)selection {
  NSInteger lo = MIN(_selBase, _selExtent), hi = MAX(_selBase, _selExtent);
  lo = MAX(0, MIN(lo, (NSInteger)_text.length));
  hi = MAX(lo, MIN(hi, (NSInteger)_text.length));
  return NSMakeRange(lo, hi - lo);
}

- (NSRange)clamp:(NSRange)r {
  if (r.location == NSNotFound || r.location > _text.length) return NSMakeRange(NSNotFound, 0);
  return NSMakeRange(r.location, MIN(r.length, _text.length - r.location));
}

/// The range new text replaces: the IME's explicit range, else the composing
/// text, else the selection.
- (NSRange)targetFor:(NSRange)replacement {
  NSRange r = [self clamp:replacement];
  if (r.location != NSNotFound) return r;
  r = [self clamp:_composing];
  if (r.location != NSNotFound) return r;
  return [self selection];
}

- (void)replaceSelectionWith:(NSString*)s {
  [self insertText:s replacementRange:NSMakeRange(NSNotFound, 0)];
}

- (void)insertText:(NSString*)text {
  if (_client) [self replaceSelectionWith:text];
}

- (void)insertText:(NSString*)s replacementRange:(NSRange)replacement {
  if (!_client) return;
  NSRange r = [self targetFor:replacement];
  _text = [_text stringByReplacingCharactersInRange:r withString:s];
  _selBase = _selExtent = r.location + s.length;
  _composing = NSMakeRange(NSNotFound, 0);
  [self sendState];
}

- (void)setMarkedText:(NSString*)s selectedRange:(NSRange)sel replacementRange:(NSRange)replacement {
  if (!_client) return;
  NSRange r = [self targetFor:replacement];
  _text = [_text stringByReplacingCharactersInRange:r withString:s];
  _composing = s.length ? NSMakeRange(r.location, s.length) : NSMakeRange(NSNotFound, 0);
  _selBase = r.location + MIN(sel.location, s.length);
  _selExtent = _selBase + MIN(sel.length, s.length - MIN(sel.location, s.length));
  [self sendState];
}

- (void)unmarkText {
  if (_composing.location == NSNotFound) return;
  _composing = NSMakeRange(NSNotFound, 0);
  [self sendState];
}

- (BOOL)hasMarkedText {
  return _composing.location != NSNotFound;
}

- (NSRange)markedRange {
  return _composing;
}

- (NSRange)selectedRange {
  return [self selection];
}

- (NSString*)text {
  return _text;
}

/// Where the IME candidate window should go, in Flutter logical points
/// relative to the view's top-left.
- (NSRect)markedRectInView {
  const double* m = _transform;  // column-major 4x4
  double x = _markedRect.origin.x, y = _markedRect.origin.y;
  double tx = m[0] * x + m[4] * y + m[12], ty = m[1] * x + m[5] * y + m[13];
  return NSMakeRect(tx, ty, MAX(_markedRect.size.width, 1), MAX(_markedRect.size.height, 16));
}

- (void)pressReturn {
  if (!_client) return;
  if ([_inputAction isEqualToString:@"TextInputAction.newline"]) {
    [self replaceSelectionWith:@"\n"];
    return;
  }
  [self.channels send:@"flutter/textinput"
                 data:[DZMethodCodec encodeJSONCallMethod:@"TextInputClient.performAction"
                                                 arguments:@[ _client, _inputAction ]]];
}

- (void)moveBy:(NSInteger)dir extend:(BOOL)extend {
  NSInteger pos = _selExtent;
  if (dir < 0 && pos > 0) pos = [_text rangeOfComposedCharacterSequenceAtIndex:pos - 1].location;
  if (dir > 0 && pos < (NSInteger)_text.length) pos = NSMaxRange([_text rangeOfComposedCharacterSequenceAtIndex:pos]);
  _selExtent = pos;
  if (!extend) _selBase = pos;
  [self sendState];
}

- (void)deleteBy:(NSInteger)dir {
  NSRange sel = [self selection];
  if (sel.length == 0) {
    if (dir < 0 && sel.location > 0) {
      NSRange prev = [_text rangeOfComposedCharacterSequenceAtIndex:sel.location - 1];
      _selBase = prev.location;
      _selExtent = sel.location;
    } else if (dir > 0 && sel.location < _text.length) {
      NSRange next = [_text rangeOfComposedCharacterSequenceAtIndex:sel.location];
      _selBase = sel.location;
      _selExtent = NSMaxRange(next);
    } else {
      return;
    }
  }
  [self replaceSelectionWith:@""];
}

/// AppKit editing commands from interpretKeyEvents. Returns NO for ones we
/// leave alone (Escape, Tab: the app's own key handling sees those).
- (BOOL)doCommand:(SEL)sel {
  if (!_client) return NO;
  NSString* s = NSStringFromSelector(sel);
  if ([s isEqualToString:@"deleteBackward:"] || [s isEqualToString:@"deleteBackwardByDecomposingPreviousCharacter:"]) [self deleteBy:-1];
  else if ([s isEqualToString:@"deleteForward:"]) [self deleteBy:1];
  else if ([s isEqualToString:@"moveLeft:"] || [s isEqualToString:@"moveBackward:"]) [self moveBy:-1 extend:NO];
  else if ([s isEqualToString:@"moveRight:"] || [s isEqualToString:@"moveForward:"]) [self moveBy:1 extend:NO];
  else if ([s isEqualToString:@"moveLeftAndModifySelection:"]) [self moveBy:-1 extend:YES];
  else if ([s isEqualToString:@"moveRightAndModifySelection:"]) [self moveBy:1 extend:YES];
  else if ([s hasPrefix:@"moveToBeginningOf"] || [s isEqualToString:@"moveUp:"]) {
    _selBase = _selExtent = 0;
    [self sendState];
  } else if ([s hasPrefix:@"moveToEndOf"] || [s isEqualToString:@"moveDown:"]) {
    _selBase = _selExtent = _text.length;
    [self sendState];
  } else if ([s isEqualToString:@"insertNewline:"] || [s isEqualToString:@"insertLineBreak:"]) [self pressReturn];
  else if ([s isEqualToString:@"selectAll:"]) {
    _selBase = 0;
    _selExtent = _text.length;
    [self sendState];
  } else return NO;
  return YES;
}

/// Edit-menu actions on the focused field: copy, cut, paste, selectAll.
- (BOOL)performEditAction:(NSString*)action {
  if (!_client) return NO;
  NSRange sel = [self selection];
  if ([action isEqualToString:@"paste"]) {
    NSString* paste = [NSPasteboard.generalPasteboard stringForType:NSPasteboardTypeString];
    if (paste) [self replaceSelectionWith:paste];
  } else if ([action isEqualToString:@"copy"] || [action isEqualToString:@"cut"]) {
    if (sel.length) {
      [NSPasteboard.generalPasteboard clearContents];
      [NSPasteboard.generalPasteboard setString:[_text substringWithRange:sel] forType:NSPasteboardTypeString];
      if ([action isEqualToString:@"cut"]) [self replaceSelectionWith:@""];
    }
  } else if ([action isEqualToString:@"selectAll"]) {
    _selBase = 0;
    _selExtent = _text.length;
    [self sendState];
  } else {
    return NO;
  }
  return YES;
}

/// Cmd shortcuts. The app thinks it runs on Android, where Flutter maps
/// copy/paste to Ctrl, so Cmd-C/V/X/A/Z are answered here.
- (BOOL)handleKeyDown:(NSEvent*)e {
  if (!_client) return NO;
  if (!(e.modifierFlags & NSEventModifierFlagCommand)) return NO;
  NSString* chars = e.charactersIgnoringModifiers.lowercaseString;
  NSDictionary* actions = @{@"v" : @"paste", @"c" : @"copy", @"x" : @"cut", @"a" : @"selectAll"};
  if (actions[chars]) return [self performEditAction:actions[chars]];
  NSRange sel = [self selection];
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
  } else if (e.keyCode == 51) {  // Cmd-Backspace: delete to start
    _selBase = 0;
    _selExtent = sel.location + sel.length;
    [self replaceSelectionWith:@""];
  } else {
    return NO;
  }
  return YES;
}
@end

#pragma mark - permissions (permission_handler)

@implementation DZChannels (Permissions)

- (void)replyHandle:(const FlutterPlatformMessageResponseHandle*)h data:(NSData*)data {
  if (h) FlutterEngineSendPlatformMessageResponse(self.engine, h, data.bytes, data.length);
}

- (void)handlePermissions:(DZMethodCall*)call handle:(const FlutterPlatformMessageResponseHandle*)h {
  DZPermissions* p = DZPermissions.shared;
  NSString* m = call.method;
  if ([m isEqualToString:@"checkPermissionStatus"]) {
    [self replyHandle:h data:[DZMethodCodec encodeStandardSuccess:@([p statusOf:[call.arguments integerValue]])]];
  } else if ([m isEqualToString:@"checkServiceStatus"]) {
    [self replyHandle:h data:[DZMethodCodec encodeStandardSuccess:@([p serviceStatusOf:[call.arguments integerValue]])]];
  } else if ([m isEqualToString:@"shouldShowRequestPermissionRationale"]) {
    [self replyHandle:h data:[DZMethodCodec encodeStandardSuccess:@NO]];
  } else if ([m isEqualToString:@"openAppSettings"]) {
    NSURL* url = [NSURL URLWithString:@"x-apple.systempreferences:com.apple.preference.security?Privacy"];
    [self replyHandle:h data:[DZMethodCodec encodeStandardSuccess:@([NSWorkspace.sharedWorkspace openURL:url])]];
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
    [self replyHandle:h data:[DZMethodCodec encodeStandardSuccess:results]];
    return;
  }
  NSNumber* code = wanted[i];
  [DZPermissions.shared request:code.integerValue
                            done:^(DZPermissionStatus s) {
                              results[code] = @(s);
                              [self requestPermissions:wanted index:i + 1 results:results handle:h];
                            }];
}
@end

#pragma mark - pigeon over JNI

// denizenjni (the fake JVM in libdartjni) answers pigeon "native interop" calls
// by calling this with the channel name the message-channel API would use.
// Returns the result (+1), or sets *errorCode/*errorMessage (+1).
static __weak DZChannels* gJNIChannels;

void DZChannelsRegisterForJNI(DZChannels* channels) { gJNIChannels = channels; }

__attribute__((used, visibility("default"))) CFTypeRef denizen_pigeon_invoke(CFStringRef channel, CFArrayRef args,
                                                                         CFStringRef* errorCode, CFStringRef* errorMessage) {
  DZChannels* ch = gJNIChannels;
  if (!ch) {
    *errorCode = CFBridgingRetain(@"no-host");
    *errorMessage = CFBridgingRetain(@"Denizen host not ready");
    return NULL;
  }
  NSData* request = [DZStandardCodec encode:(__bridge NSArray*)args];
  NSData* reply;
  @synchronized(ch) {
    reply = [ch pigeonReplyFor:(__bridge NSString*)channel data:request];
  }
  id decoded = reply ? [DZStandardCodec decode:reply] : nil;
  if (![decoded isKindOfClass:[NSArray class]]) {
    *errorCode = CFBridgingRetain(@"channel-error");
    *errorMessage = CFBridgingRetain([NSString stringWithFormat:@"No handler for %@", (__bridge NSString*)channel]);
    return NULL;
  }
  NSArray* list = decoded;
  if (list.count > 1) {
    *errorCode = CFBridgingRetain([list[0] description]);
    *errorMessage = CFBridgingRetain(list[1] == [NSNull null] ? @"" : [list[1] description]);
    return NULL;
  }
  id value = list.count ? list[0] : [NSNull null];
  return value == [NSNull null] ? NULL : CFBridgingRetain(value);
}

// Standard message codec for denizenjni (pigeon native interop byte[] buffers).
__attribute__((used, visibility("default"))) CFDataRef denizen_standard_encode(CFTypeRef value) {
  return CFBridgingRetain([DZStandardCodec encode:(__bridge id)value]);
}
__attribute__((used, visibility("default"))) CFTypeRef denizen_standard_decode(CFDataRef data) {
  id v = [DZStandardCodec decode:(__bridge NSData*)data];
  return v ? CFBridgingRetain(v) : NULL;
}
