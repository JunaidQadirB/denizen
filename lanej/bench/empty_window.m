// Baseline: an empty 480x800 NSWindow with one flipped view filled white, closed after 300 ms.
#import <AppKit/AppKit.h>
@interface V : NSView @end
@implementation V
- (BOOL)isFlipped { return YES; }
- (void)drawRect:(NSRect)r { [[NSColor whiteColor] setFill]; NSRectFill(r);
  static BOOL once; if (!once) { once = YES; dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 300*NSEC_PER_MSEC), dispatch_get_main_queue(), ^{ [NSApp stop:nil]; [NSApp postEvent:[NSEvent otherEventWithType:NSEventTypeApplicationDefined location:NSZeroPoint modifierFlags:0 timestamp:0 windowNumber:0 context:nil subtype:0 data1:0 data2:0] atStart:YES]; }); } }
@end
int main() { @autoreleasepool {
  [NSApplication sharedApplication]; [NSApp setActivationPolicy:NSApplicationActivationPolicyRegular];
  NSWindow* w = [[NSWindow alloc] initWithContentRect:NSMakeRect(0,0,480,800) styleMask:NSWindowStyleMaskTitled|NSWindowStyleMaskClosable backing:NSBackingStoreBuffered defer:NO];
  w.contentView = [[V alloc] initWithFrame:NSMakeRect(0,0,480,800)]; [w center]; [w makeKeyAndOrderFront:nil];
  [NSApp activateIgnoringOtherApps:YES]; [NSApp run]; } return 0; }
