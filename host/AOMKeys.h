// Mac key events -> Flutter's key model (physical + logical key ids), using
// the tables from Flutter's own macOS embedding.
#import <AppKit/AppKit.h>
#import <FlutterEmbedder/FlutterEmbedder.h>

#ifdef __cplusplus
extern "C" {
#endif

/// Fills `out` for a keyDown/keyUp/flagsChanged event. Returns NO if the
/// event carries no key (e.g. a modifier-flags change with no key code).
/// `character` must outlive the call to FlutterEngineSendKeyEvent.
BOOL AOMKeyEventFromNSEvent(NSEvent* event, FlutterKeyEvent* out, char character[8]);

#ifdef __cplusplus
}
#endif
