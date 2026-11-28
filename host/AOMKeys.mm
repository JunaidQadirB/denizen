#import "AOMKeys.h"

#include "third_party/flutter_keymap/KeyCodeMap_Internal.h"

static uint64_t physicalKey(unsigned short keyCode) {
  NSNumber* v = flutter::keyCodeToPhysicalKey[@(keyCode)];
  return v ? v.unsignedLongLongValue : (flutter::kMacosPlane | keyCode);
}

static uint64_t logicalKey(NSEvent* e) {
  NSNumber* v = flutter::keyCodeToLogicalKey[@(e.keyCode)];
  if (v) return v.unsignedLongLongValue;
  // Printable keys: the lowercase character, as Flutter's macOS embedding does.
  NSString* chars = e.type == NSEventTypeFlagsChanged ? nil : e.charactersIgnoringModifiers.lowercaseString;
  if (chars.length == 1) {
    unichar c = [chars characterAtIndex:0];
    if (c >= 0x20 && !(c >= 0xF700 && c <= 0xF8FF)) return flutter::kUnicodePlane | c;
  }
  return flutter::kMacosPlane | e.keyCode;
}

/// Is this flagsChanged event a press (YES) or a release (NO)?
static BOOL modifierIsDown(NSEvent* e) {
  NSNumber* flag = flutter::keyCodeToModifierFlag[@(e.keyCode)];
  if (!flag) return NO;
  return (e.modifierFlags & flag.unsignedLongLongValue) != 0;
}

BOOL AOMKeyEventFromNSEvent(NSEvent* e, FlutterKeyEvent* out, char character[8]) {
  memset(out, 0, sizeof(*out));
  out->struct_size = sizeof(FlutterKeyEvent);
  out->timestamp = e.timestamp * 1000000.0;  // microseconds
  out->device_type = kFlutterKeyEventDeviceTypeKeyboard;
  out->physical = physicalKey(e.keyCode);
  out->logical = logicalKey(e);
  character[0] = 0;

  switch (e.type) {
    case NSEventTypeKeyDown: {
      out->type = e.isARepeat ? kFlutterKeyEventTypeRepeat : kFlutterKeyEventTypeDown;
      NSString* chars = e.characters;
      BOOL cmdOrCtrl = (e.modifierFlags & (NSEventModifierFlagCommand | NSEventModifierFlagControl)) != 0;
      if (chars.length && !cmdOrCtrl) {
        unichar c = [chars characterAtIndex:0];
        if (c >= 0x20 && !(c >= 0xF700 && c <= 0xF8FF) && c != 0x7F) {
          strlcpy(character, chars.UTF8String ?: "", 8);
          out->character = character;
        }
      }
      return YES;
    }
    case NSEventTypeKeyUp:
      out->type = kFlutterKeyEventTypeUp;
      return YES;
    case NSEventTypeFlagsChanged:
      // Caps Lock toggles rather than pressing/releasing; skip it, and any
      // flags change that carries no key.
      if (e.keyCode == 0 || e.keyCode == 57) return NO;
      out->type = modifierIsDown(e) ? kFlutterKeyEventTypeDown : kFlutterKeyEventTypeUp;
      return YES;
    default:
      return NO;
  }
}
