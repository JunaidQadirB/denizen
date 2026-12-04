// Plugins answered by macOS system UI: file_picker (NSOpenPanel /
// NSSavePanel), share_plus (NSSharingServicePicker), plus "quiet" plugins
// that have nothing to report on a Mac (incoming share intents, app links).
#import <UniformTypeIdentifiers/UniformTypeIdentifiers.h>

#import "DZChannels.h"
#import "DZPlugin.h"

#pragma mark - file_picker

@interface DZFilePicker : NSObject <DZMethodPlugin>
@property(nonatomic, weak) DZChannels* host;
@end

@implementation DZFilePicker

- (NSArray<NSString*>*)channels {
  return @[ @"miguelruivo.flutter.plugins.filepicker" ];
}

static NSArray<UTType*>* typesFor(NSString* kind, NSArray* extensions) {
  if ([kind isEqualToString:@"image"]) return @[ UTTypeImage ];
  if ([kind isEqualToString:@"video"]) return @[ UTTypeMovie ];
  if ([kind isEqualToString:@"audio"]) return @[ UTTypeAudio ];
  if ([kind isEqualToString:@"media"]) return @[ UTTypeImage, UTTypeMovie ];
  if ([kind isEqualToString:@"custom"] && [extensions isKindOfClass:[NSArray class]]) {
    NSMutableArray* out = [NSMutableArray array];
    for (NSString* ext in extensions) {
      UTType* t = [UTType typeWithFilenameExtension:[ext stringByReplacingOccurrencesOfString:@"." withString:@""]];
      if (t) [out addObject:t];
    }
    return out.count ? out : nil;
  }
  return nil;  // any
}

- (NSDictionary*)fileInfo:(NSURL*)url withData:(BOOL)withData {
  NSNumber* size = nil;
  [url getResourceValue:&size forKey:NSURLFileSizeKey error:nil];
  NSMutableDictionary* d = [@{
    @"path" : url.path,
    @"name" : url.lastPathComponent,
    @"size" : size ?: @0,
    @"identifier" : url.absoluteString,
  } mutableCopy];
  if (withData) {
    NSData* bytes = [NSData dataWithContentsOfURL:url];
    if (bytes) d[@"bytes"] = bytes;
  }
  return d;
}

- (void)handle:(DZMethodCall*)call channel:(NSString*)channel reply:(DZReply)reply {
  NSString* m = call.method;
  NSDictionary* a = [call.arguments isKindOfClass:[NSDictionary class]] ? call.arguments : @{};
  NSWindow* window = self.host.window;

  if ([m isEqualToString:@"dir"]) {
    NSOpenPanel* p = [NSOpenPanel openPanel];
    p.canChooseDirectories = YES;
    p.canChooseFiles = NO;
    p.canCreateDirectories = YES;
    if ([a[@"initialDirectory"] isKindOfClass:[NSString class]]) p.directoryURL = [NSURL fileURLWithPath:a[@"initialDirectory"]];
    [p beginSheetModalForWindow:window
              completionHandler:^(NSModalResponse r) { reply(DZOk(r == NSModalResponseOK ? p.URL.path : nil)); }];
  } else if ([m isEqualToString:@"save"]) {
    NSSavePanel* p = [NSSavePanel savePanel];
    p.canCreateDirectories = YES;
    if ([a[@"fileName"] isKindOfClass:[NSString class]]) p.nameFieldStringValue = a[@"fileName"];
    if ([a[@"initialDirectory"] isKindOfClass:[NSString class]]) p.directoryURL = [NSURL fileURLWithPath:a[@"initialDirectory"]];
    NSData* bytes = [a[@"bytes"] isKindOfClass:[NSData class]] ? a[@"bytes"] : nil;
    [p beginSheetModalForWindow:window
              completionHandler:^(NSModalResponse r) {
                if (r != NSModalResponseOK) {
                  reply(DZOk(nil));
                  return;
                }
                if (bytes) [bytes writeToURL:p.URL atomically:YES];
                reply(DZOk(p.URL.path));
              }];
  } else if ([@[ @"any", @"custom", @"image", @"video", @"audio", @"media" ] containsObject:m]) {
    NSOpenPanel* p = [NSOpenPanel openPanel];
    p.canChooseFiles = YES;
    p.canChooseDirectories = NO;
    p.allowsMultipleSelection = [a[@"allowMultipleSelection"] boolValue];
    NSArray* types = typesFor(m, a[@"allowedExtensions"]);
    if (types) p.allowedContentTypes = types;
    BOOL withData = [a[@"withData"] boolValue];
    [p beginSheetModalForWindow:window
              completionHandler:^(NSModalResponse r) {
                if (r != NSModalResponseOK) {
                  reply(DZOk(nil));  // cancelled
                  return;
                }
                NSMutableArray* files = [NSMutableArray array];
                for (NSURL* u in p.URLs) [files addObject:[self fileInfo:u withData:withData]];
                reply(DZOk(files));
              }];
  } else {
    reply(DZOk(nil));  // clear, releaseSafGrant…
  }
}
@end

#pragma mark - share_plus

@interface DZShare : NSObject <DZMethodPlugin, NSSharingServicePickerDelegate>
@property(nonatomic, weak) DZChannels* host;
@end

@implementation DZShare {
  DZReply _pending;
}

- (NSArray<NSString*>*)channels {
  return @[ @"dev.fluttercommunity.plus/share" ];
}

- (void)handle:(DZMethodCall*)call channel:(NSString*)channel reply:(DZReply)reply {
  NSDictionary* a = [call.arguments isKindOfClass:[NSDictionary class]] ? call.arguments : @{};
  NSMutableArray* items = [NSMutableArray array];
  if ([a[@"text"] isKindOfClass:[NSString class]]) [items addObject:a[@"text"]];
  if ([a[@"uri"] isKindOfClass:[NSString class]]) {
    NSURL* u = [NSURL URLWithString:a[@"uri"]];
    if (u) [items addObject:u];
  }
  for (NSString* path in ([a[@"paths"] isKindOfClass:[NSArray class]] ? a[@"paths"] : @[])) {
    [items addObject:[NSURL fileURLWithPath:path]];
  }
  NSView* view = self.host.window.contentView;
  if (!items.count || !view) {
    reply(DZOk(@"dev.fluttercommunity.plus/share/unavailable"));
    return;
  }
  _pending = reply;
  NSSharingServicePicker* picker = [[NSSharingServicePicker alloc] initWithItems:items];
  picker.delegate = self;
  NSRect anchor = NSMakeRect(NSMidX(view.bounds) - 1, NSMidY(view.bounds) - 1, 2, 2);
  if (a[@"originX"]) {
    anchor = NSMakeRect([a[@"originX"] doubleValue], [a[@"originY"] doubleValue], MAX([a[@"originWidth"] doubleValue], 2),
                        MAX([a[@"originHeight"] doubleValue], 2));
  }
  [picker showRelativeToRect:anchor ofView:view preferredEdge:NSRectEdgeMinY];
}

- (void)sharingServicePicker:(NSSharingServicePicker*)picker didChooseSharingService:(NSSharingService*)service {
  DZReply r = _pending;
  _pending = nil;
  // share_plus reports the chosen target's id; empty means dismissed.
  if (r) r(DZOk(service ? (service.title ?: @"shared") : @""));
}
@end

#pragma mark - quiet plugins

/// Plugins whose Android features don't exist on a Mac. Answering "nothing"
/// keeps apps from throwing MissingPluginException at startup.
@interface DZQuietPlugins : NSObject <DZMethodPlugin>
@end

@implementation DZQuietPlugins

- (NSArray<NSString*>*)channels {
  return @[
    @"receive_sharing_intent/messages", @"receive_sharing_intent/events-media", @"receive_sharing_intent/events-text",
    @"com.llfbandit.app_links/messages", @"com.llfbandit.app_links/events",
    @"plugins.flutter.io/quick_actions_android", @"dev.fluttercommunity.plus/connectivity_status",
    @"plugins.flutter.io/in_app_review", @"flutter_display_mode", @"de.ffuf.in_app_update/methods",
  ];
}

- (void)handle:(DZMethodCall*)call channel:(NSString*)channel reply:(DZReply)reply {
  NSString* m = call.method;
  if ([channel isEqualToString:@"flutter_display_mode"]) {
    // flutter_displaymode: report the Mac display as the one mode.
    NSScreen* screen = NSScreen.mainScreen;
    double scale = screen.backingScaleFactor ?: 2;
    NSDictionary* mode = @{
      @"id" : @1,
      @"width" : @((NSInteger)(screen.frame.size.width * scale)),
      @"height" : @((NSInteger)(screen.frame.size.height * scale)),
      @"refreshRate" : @((double)(screen.maximumFramesPerSecond ?: 60)),
    };
    if ([m isEqualToString:@"getSupportedModes"]) reply(DZOk(@[ mode ]));
    else if ([m hasPrefix:@"get"]) reply(DZOk(mode));
    else reply(DZOk(nil));  // setPreferredMode, setHighRefreshRate…
    return;
  }
  // Nothing for everything: listen/cancel (event streams that never emit), getInitialLink,
  // getLatestLink, reset, setShortcutItems… and receive_sharing_intent's getInitialMedia /
  // getInitialText, whose Android side answers null (nothing shared) or a JSON string; a list
  // made the plugin throw "List<Object?> is not a subtype of String".
  reply(DZOk(nil));
}
@end
