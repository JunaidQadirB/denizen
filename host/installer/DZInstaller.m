// Denizen Installer.app: double-click an .apk (or drop it on the Dock icon) to install it
// as a Mac app with the bundled `denizen`. It asks first (what the app is, where it came
// from, that it runs with the user's access) and offers to open it after, never on its own.
#import <AppKit/AppKit.h>
#import <CoreServices/CoreServices.h>
#include <sys/xattr.h>

@interface DZInstallerDelegate : NSObject <NSApplicationDelegate>
@property(nonatomic) BOOL handledFile;
@property(nonatomic, copy) NSString* errorText;  // what the failure alert's copy icon copies
@end

@implementation DZInstallerDelegate

- (void)application:(NSApplication*)app openURLs:(NSArray<NSURL*>*)urls {
  self.handledFile = YES;
  for (NSURL* url in urls) [self install:url];
  [NSApp terminate:nil];
}

/// Runs the bundled denizen with args; returns its output, or nil (status in *status).
- (NSString*)denizen:(NSArray<NSString*>*)args status:(int*)status {
  NSTask* task = [NSTask new];
  task.executableURL = [NSURL fileURLWithPath:[NSBundle.mainBundle pathForResource:@"denizen" ofType:nil]];
  task.arguments = args;
  NSPipe* out = [NSPipe pipe];
  task.standardOutput = out;
  task.standardError = out;
  if (![task launchAndReturnError:nil]) return nil;
  NSData* data = [out.fileHandleForReading readDataToEndOfFile];
  [task waitUntilExit];
  if (status) *status = task.terminationStatus;
  return [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding] ?: @"";
}

/// Where the file came from: the download's site if macOS recorded one (the quarantine flag
/// and "Where from"), else nil for a file that didn't come from the internet.
static NSString* downloadSource(NSURL* apk) {
  if (getxattr(apk.fileSystemRepresentation, "com.apple.quarantine", NULL, 0, 0, 0) < 0) return nil;
  MDItemRef item = MDItemCreateWithURL(NULL, (__bridge CFURLRef)apk);
  NSArray* from = item ? CFBridgingRelease(MDItemCopyAttribute(item, kMDItemWhereFroms)) : nil;
  if (item) CFRelease(item);
  for (NSString* s in from) {
    NSString* host = [NSURL URLWithString:s].host;
    if (host.length) return host;
  }
  return @"the internet";
}

/// Before anything is installed: what the app is, where it came from, and that it will run
/// with this Mac user's access. Nothing installs or launches without a click here.
- (void)install:(NSURL*)apk {
  [NSApp activateIgnoringOtherApps:YES];
  int status = 0;
  NSString* json = [self denizen:@[ @"probe", apk.path, @"--json" ] status:&status];
  NSDictionary* probe = json && status == 0
      ? [NSJSONSerialization JSONObjectWithData:[json dataUsingEncoding:NSUTF8StringEncoding] options:0 error:nil]
      : nil;
  if (![probe isKindOfClass:[NSDictionary class]]) {
    [self fail:apk message:json.length ? json : @"This file isn't an Android app Denizen can read."];
    return;
  }
  NSString* label = [probe[@"label"] isKindOfClass:[NSString class]] ? probe[@"label"] : apk.lastPathComponent;
  NSString* version = [probe[@"versionName"] isKindOfClass:[NSString class]] ? probe[@"versionName"] : nil;
  NSString* package = [probe[@"package"] isKindOfClass:[NSString class]] ? probe[@"package"] : @"";
  NSString* unsupported = [probe[@"unsupportedReason"] isKindOfClass:[NSString class]] ? probe[@"unsupportedReason"] : nil;
  NSString* source = downloadSource(apk);

  NSAlert* a = [NSAlert new];
  a.messageText = [NSString stringWithFormat:@"Install “%@”?", label];
  // The app's own icon, so you can see what you're installing.
  NSString* iconPath = [NSTemporaryDirectory() stringByAppendingPathComponent:
                                                   [NSString stringWithFormat:@"denizen-icon-%@.png", NSUUID.UUID.UUIDString]];
  int iconStatus = 1;
  [self denizen:@[ @"icon", apk.path, iconPath ] status:&iconStatus];
  NSImage* appIcon = iconStatus == 0 ? [[NSImage alloc] initWithContentsOfFile:iconPath] : nil;
  if (appIcon) a.icon = appIcon;
  [NSFileManager.defaultManager removeItemAtPath:iconPath error:nil];
  NSMutableString* info = [NSMutableString stringWithFormat:@"%@%@\n%@", label,
                                                           version.length ? [@" " stringByAppendingString:version] : @"",
                                                           package];
  [info appendFormat:@"\n%@", source ? [NSString stringWithFormat:@"Downloaded from %@.", source]
                                     : @"From a file on this Mac."];
  [info appendString:@"\n\nIt will run with the same access to your files and network as other apps you install. "
                     @"Install only apps you trust."];
  if (unsupported) [info appendFormat:@"\n\n%@", unsupported];
  a.informativeText = info;
  [a addButtonWithTitle:unsupported ? @"Install Anyway" : @"Install"];
  [a addButtonWithTitle:@"Cancel"];
  if ([a runModal] != NSAlertFirstButtonReturn) return;
  [self install:apk force:unsupported != nil];
}

/// force: install an app Denizen knows it can't run yet (Install Anyway / Try Anyway).
- (void)install:(NSURL*)apk force:(BOOL)force {
  NSString* denizen = [NSBundle.mainBundle pathForResource:@"denizen" ofType:nil];
  NSTask* task = [NSTask new];
  task.executableURL = [NSURL fileURLWithPath:denizen];
  task.arguments = force ? @[ @"install", apk.path, @"--force" ] : @[ @"install", apk.path ];
  NSPipe* out = [NSPipe pipe];
  task.standardOutput = out;
  task.standardError = out;
  NSError* err = nil;
  if (![task launchAndReturnError:&err]) {
    [self fail:apk message:err.localizedDescription];
    return;
  }
  NSData* data = [out.fileHandleForReading readDataToEndOfFile];
  [task waitUntilExit];
  NSString* text = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding] ?: @"";
  if (task.terminationStatus != 0) {
    [self fail:apk message:text];
    return;
  }
  // "installed: /path/App.app": offer to open it; it doesn't start on its own.
  for (NSString* line in [text componentsSeparatedByString:@"\n"]) {
    if (![line hasPrefix:@"installed: "]) continue;
    NSURL* appURL = [NSURL fileURLWithPath:[line substringFromIndex:11]];
    NSAlert* done = [NSAlert new];
    done.messageText = [NSString stringWithFormat:@"“%@” is installed",
                                                  appURL.URLByDeletingPathExtension.lastPathComponent];
    done.informativeText = [NSString stringWithFormat:@"It's in %@, so you can open it from Launchpad, Spotlight "
                                                      @"or Raycast like any other app.",
                                                      [appURL.URLByDeletingLastPathComponent.path
                                                          stringByAbbreviatingWithTildeInPath]];
    NSImage* icon = [NSWorkspace.sharedWorkspace iconForFile:appURL.path];
    if (icon) done.icon = icon;
    [done addButtonWithTitle:@"Open"];
    [done addButtonWithTitle:@"Done"];
    if ([done runModal] == NSAlertFirstButtonReturn) {
      // Wait for the launch, or the installer quits (and cancels it) right after this.
      dispatch_semaphore_t launched = dispatch_semaphore_create(0);
      [NSWorkspace.sharedWorkspace openApplicationAtURL:appURL
                                          configuration:[NSWorkspaceOpenConfiguration configuration]
                                      completionHandler:^(NSRunningApplication* app, NSError* error) {
                                        dispatch_semaphore_signal(launched);
                                      }];
      dispatch_semaphore_wait(launched, dispatch_time(DISPATCH_TIME_NOW, 10 * NSEC_PER_SEC));
    }
  }
}

- (void)fail:(NSURL*)apk message:(NSString*)message {
  // Opened from Finder, the installer is not frontmost; without this the alert can
  // open behind other windows and the install looks like it silently did nothing.
  [NSApp activateIgnoringOtherApps:YES];
  NSAlert* a = [NSAlert new];
  a.messageText = [NSString stringWithFormat:@"Couldn't install %@", apk.lastPathComponent];
  // The CLI's "add --force" hint marks an app Denizen knows it can't run yet: here it becomes
  // a Try Anyway button instead of text.
  NSString* hint = @" To try it anyway, add --force.";
  BOOL canForce = [message containsString:hint];
  NSString* text = [message stringByReplacingOccurrencesOfString:hint withString:@""];
  text = [text stringByTrimmingCharactersInSet:NSCharacterSet.whitespaceAndNewlineCharacterSet];
  a.informativeText = text.length ? text : @"Unknown error";
  // A copy icon: the headline (with the APK name) and the reason, as shown, to the clipboard.
  // The alert stays open; the icon turns into a checkmark to say it worked.
  self.errorText = [NSString stringWithFormat:@"%@\n\n%@", a.messageText, a.informativeText];
  NSButton* copy = [NSButton buttonWithImage:[NSImage imageWithSystemSymbolName:@"doc.on.doc"
                                                       accessibilityDescription:@"Copy error"]
                                      target:self
                                      action:@selector(copyError:)];
  copy.bordered = NO;
  copy.toolTip = @"Copy the error";
  copy.frame = NSMakeRect(0, 0, 24, 24);
  a.accessoryView = copy;
  [a addButtonWithTitle:@"OK"];
  if (canForce) [a addButtonWithTitle:@"Try Anyway"];
  if ([a runModal] == NSAlertSecondButtonReturn && canForce) [self install:apk force:YES];
}

- (void)copyError:(NSButton*)sender {
  [NSPasteboard.generalPasteboard clearContents];
  [NSPasteboard.generalPasteboard setString:self.errorText forType:NSPasteboardTypeString];
  sender.image = [NSImage imageWithSystemSymbolName:@"checkmark" accessibilityDescription:@"Copied"];
  sender.toolTip = @"Copied";
}

/// App and Edit menus: without an Edit menu, ⌘C / ⌘A have nothing to trigger in the alerts.
static void installMenus(void) {
  NSMenu* bar = [NSMenu new];
  NSMenuItem* appItem = [bar addItemWithTitle:@"" action:nil keyEquivalent:@""];
  NSMenu* appMenu = [NSMenu new];
  [appMenu addItemWithTitle:@"Quit Denizen Installer" action:@selector(terminate:) keyEquivalent:@"q"];
  appItem.submenu = appMenu;
  NSMenuItem* editItem = [bar addItemWithTitle:@"Edit" action:nil keyEquivalent:@""];
  NSMenu* edit = [[NSMenu alloc] initWithTitle:@"Edit"];
  [edit addItemWithTitle:@"Copy" action:@selector(copy:) keyEquivalent:@"c"];
  [edit addItemWithTitle:@"Select All" action:@selector(selectAll:) keyEquivalent:@"a"];
  editItem.submenu = edit;
  NSApp.mainMenu = bar;
}

- (void)applicationDidFinishLaunching:(NSNotification*)n {
  // Opened directly (no file): explain, then quit.
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(0.3 * NSEC_PER_SEC)), dispatch_get_main_queue(), ^{
    if (self.handledFile) return;
    NSAlert* a = [NSAlert new];
    a.messageText = @"Denizen Installer";
    a.informativeText = @"Double-click an .apk file, or drop one on this app, to install it as a Mac app.\n\n"
                        @"Flutter apps and classic Android-view apps run natively. Jetpack Compose support is early: apps Denizen hasn't verified install with Install Anyway.";
    [a runModal];
    [NSApp terminate:nil];
  });
}
@end

int main(int argc, const char* argv[]) {
  @autoreleasepool {
    NSApplication* app = NSApplication.sharedApplication;
    DZInstallerDelegate* d = [DZInstallerDelegate new];
    app.delegate = d;
    installMenus();
    [app run];
  }
  return 0;
}
