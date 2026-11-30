// Denizen Installer.app: double-click an .apk (or drop it on the Dock icon) to
// install it as a Mac app with the bundled `denizen`, then open it.
#import <AppKit/AppKit.h>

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

- (void)install:(NSURL*)apk {
  [self install:apk force:NO];
}

/// force: install an app Denizen knows it can't run yet (the alert's Try Anyway).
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
  // "installed: /path/App.app"
  for (NSString* line in [text componentsSeparatedByString:@"\n"]) {
    if ([line hasPrefix:@"installed: "]) {
      NSURL* appURL = [NSURL fileURLWithPath:[line substringFromIndex:11]];
      [NSWorkspace.sharedWorkspace openApplicationAtURL:appURL
                                          configuration:[NSWorkspaceOpenConfiguration configuration]
                                      completionHandler:nil];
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
                        @"Flutter apps and classic Android-view apps run natively. Jetpack Compose apps aren't supported yet.";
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
