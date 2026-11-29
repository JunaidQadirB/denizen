// APK Installer.app: double-click an .apk (or drop it on the Dock icon) to
// install it as a Mac app with the bundled `denizen`, then open it.
#import <AppKit/AppKit.h>

@interface DZInstallerDelegate : NSObject <NSApplicationDelegate>
@property(nonatomic) BOOL handledFile;
@end

@implementation DZInstallerDelegate

- (void)application:(NSApplication*)app openURLs:(NSArray<NSURL*>*)urls {
  self.handledFile = YES;
  for (NSURL* url in urls) [self install:url];
  [NSApp terminate:nil];
}

- (void)install:(NSURL*)apk {
  NSString* denizen = [NSBundle.mainBundle pathForResource:@"denizen" ofType:nil];
  NSTask* task = [NSTask new];
  task.executableURL = [NSURL fileURLWithPath:denizen];
  task.arguments = @[ @"install", apk.path ];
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
  // The CLI's "add --force" hint is for the terminal; there is nothing to add here.
  NSString* text = [message stringByReplacingOccurrencesOfString:@" To try it anyway, add --force." withString:@""];
  text = [text stringByTrimmingCharactersInSet:NSCharacterSet.whitespaceAndNewlineCharacterSet];
  a.informativeText = text.length ? text : @"Unknown error";
  [a runModal];
}

- (void)applicationDidFinishLaunching:(NSNotification*)n {
  // Opened directly (no file): explain, then quit.
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(0.3 * NSEC_PER_SEC)), dispatch_get_main_queue(), ^{
    if (self.handledFile) return;
    NSAlert* a = [NSAlert new];
    a.messageText = @"APK Installer";
    a.informativeText = @"Double-click an .apk file, or drop one on this app, to install it as a Mac app.\n\n"
                        @"Flutter apps run natively. Java/Kotlin apps aren't supported yet.";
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
    [app run];
  }
  return 0;
}
