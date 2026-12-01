package android.view;

/** A key press from the Mac keyboard, with Android key codes. */
public class KeyEvent extends InputEvent {
    public static final int ACTION_DOWN = 0;
    public static final int ACTION_UP = 1;

    public static final int KEYCODE_UNKNOWN = 0;
    public static final int KEYCODE_BACK = 4;
    public static final int KEYCODE_0 = 7;
    public static final int KEYCODE_DPAD_UP = 19;
    public static final int KEYCODE_DPAD_DOWN = 20;
    public static final int KEYCODE_DPAD_LEFT = 21;
    public static final int KEYCODE_DPAD_RIGHT = 22;
    public static final int KEYCODE_A = 29;
    public static final int KEYCODE_TAB = 61;
    public static final int KEYCODE_SPACE = 62;
    public static final int KEYCODE_ENTER = 66;
    public static final int KEYCODE_DEL = 67;
    public static final int KEYCODE_ESCAPE = 111;
    public static final int KEYCODE_FORWARD_DEL = 112;
    public static final int KEYCODE_MOVE_HOME = 122;
    public static final int KEYCODE_MOVE_END = 123;
    public static final int KEYCODE_NUMPAD_ENTER = 160;

    public static final int META_SHIFT_ON = 0x1;
    public static final int META_ALT_ON = 0x2;
    public static final int META_CTRL_ON = 0x1000;
    public static final int META_META_ON = 0x10000;

    /** Receives key events, as Views and Activities do. */
    public interface Callback {
        boolean onKeyDown(int keyCode, KeyEvent event);
        boolean onKeyLongPress(int keyCode, KeyEvent event);
        boolean onKeyUp(int keyCode, KeyEvent event);
        boolean onKeyMultiple(int keyCode, int count, KeyEvent event);
    }

    private final long downTime;
    private final long eventTime;
    private final int action;
    private final int keyCode;
    private final int unicodeChar;
    private final int metaState;

    public KeyEvent(int action, int code) {
        this(0, 0, action, code, 0, 0);
    }

    public KeyEvent(long downTime, long eventTime, int action, int code, int repeat, int metaState) {
        this(downTime, eventTime, action, code, repeat, metaState, 0);
    }

    /** @hide With the character the Mac produced for the key. */
    public KeyEvent(long downTime, long eventTime, int action, int code, int repeat, int metaState,
            int unicodeChar) {
        this.downTime = downTime;
        this.eventTime = eventTime;
        this.action = action;
        this.keyCode = code;
        this.metaState = metaState;
        this.unicodeChar = unicodeChar;
    }

    public final int getAction() { return action; }
    public final int getKeyCode() { return keyCode; }
    public final int getMetaState() { return metaState; }
    /** The meta state without the lock and sym/function keys, as Android's getModifiers. */
    public final int getModifiers() { return metaState & ~(META_CAPS_LOCK_ON | META_NUM_LOCK_ON | META_SCROLL_LOCK_ON | META_SYM_ON | META_FUNCTION_ON); }
    public int getUnicodeChar() { return unicodeChar; }
    public int getUnicodeChar(int metaState) { return unicodeChar; }
    public final long getDownTime() { return downTime; }
    @Override public final long getEventTime() { return eventTime; }
    public final int getRepeatCount() { return 0; }
    public final boolean isShiftPressed() { return (metaState & META_SHIFT_ON) != 0; }
    public final boolean isCtrlPressed() { return (metaState & META_CTRL_ON) != 0; }
    public final boolean isAltPressed() { return (metaState & META_ALT_ON) != 0; }
    public final boolean isMetaPressed() { return (metaState & META_META_ON) != 0; }
    public final boolean isCanceled() { return false; }
    public final boolean isTracking() { return false; }
    public final void startTracking() {}

    public static final int FLAG_SOFT_KEYBOARD = 0x2;
    public static final int FLAG_FROM_SYSTEM = 0x8;
    public static final int FLAG_LONG_PRESS = 0x80;
    public static final int FLAG_CANCELED = 0x20;
    public static final int META_SHIFT_MASK = 0xc1;
    public static final int META_ALT_MASK = 0x32;
    public static final int META_CTRL_MASK = 0x7000;
    public static final int META_META_MASK = 0x70000;
    public static final int META_FUNCTION_ON = 0x8;
    public static final int META_SYM_ON = 0x4;
    public static final int META_CAPS_LOCK_ON = 0x100000;
    public static final int META_NUM_LOCK_ON = 0x200000;
    public static final int META_SCROLL_LOCK_ON = 0x400000;
    public static final int KEYCODE_MENU = 82;
    public static final int KEYCODE_SEARCH = 84;
    public static final int KEYCODE_HOME = 3;
    public static final int KEYCODE_DPAD_CENTER = 23;
    public static final int KEYCODE_VOLUME_UP = 24;
    public static final int KEYCODE_VOLUME_DOWN = 25;
    public static final int KEYCODE_PAGE_UP = 92;
    public static final int KEYCODE_PAGE_DOWN = 93;
    private static final int MODIFIER_MASK = META_SHIFT_MASK | META_ALT_MASK | META_CTRL_MASK
            | META_META_MASK | META_FUNCTION_ON | META_SYM_ON;

    /** Tracks long presses across a key's down and up. */
    public static class DispatcherState {
        public void reset() {}
        public void reset(Object target) {}
        public void startTracking(KeyEvent event, Object target) {}
        public boolean isTracking(KeyEvent event) { return false; }
        public void performedLongPress(KeyEvent event) {}
        public void handleUpEvent(KeyEvent event) {}
    }

    @Override public final int getDeviceId() { return KeyCharacterMap.VIRTUAL_KEYBOARD; }
    @Override public final int getSource() { return InputDevice.SOURCE_KEYBOARD; }
    public final int getFlags() { return 0; }
    public final int getScanCode() { return 0; }

    public static int getMaxKeyCode() { return KeyCodeLabels.LABELS.length - 1; }

    /** "KEYCODE_A" style label, or the number when the code has none. */
    public static String keyCodeToString(int keyCode) {
        return keyCode >= 0 && keyCode < KeyCodeLabels.LABELS.length
                ? "KEYCODE_" + KeyCodeLabels.LABELS[keyCode] : Integer.toString(keyCode);
    }

    /** The code for a keyCodeToString label ("KEYCODE_" optional) or a number; KEYCODE_UNKNOWN if none. */
    public static int keyCodeFromString(String symbolicName) {
        if (symbolicName == null) throw new NullPointerException("symbolicName must not be null");
        String name = symbolicName.startsWith("KEYCODE_") ? symbolicName.substring(8) : symbolicName;
        for (int i = 0; i < KeyCodeLabels.LABELS.length; i++) {
            if (KeyCodeLabels.LABELS[i].equals(name)) return i;
        }
        try {
            int code = Integer.parseInt(symbolicName, 10);
            return code >= 0 && code <= getMaxKeyCode() ? code : KEYCODE_UNKNOWN;
        } catch (NumberFormatException ex) {
            return KEYCODE_UNKNOWN;
        }
    }
    public final boolean isSystem() { return keyCode == KEYCODE_BACK || keyCode == KEYCODE_HOME || keyCode == KEYCODE_MENU; }
    public final boolean isLongPress() { return false; }
    public final boolean hasNoModifiers() { return metaStateHasNoModifiers(metaState); }
    public final boolean hasModifiers(int modifiers) { return metaStateHasModifiers(metaState, modifiers); }
    public final KeyCharacterMap getKeyCharacterMap() { return KeyCharacterMap.load(getDeviceId()); }
    public boolean isPrintingKey() { return unicodeChar != 0; }
    public final boolean isCapsLockOn() { return (metaState & META_CAPS_LOCK_ON) != 0; }
    public String getCharacters() { return null; }
    public char getDisplayLabel() { return (char) unicodeChar; }
    public static boolean metaStateHasNoModifiers(int metaState) { return (metaState & MODIFIER_MASK) == 0; }

    public static boolean metaStateHasModifiers(int metaState, int modifiers) {
        return (metaState & MODIFIER_MASK) == (modifiers & MODIFIER_MASK);
    }

    public static int normalizeMetaState(int metaState) { return metaState; }
    public static boolean isModifierKey(int keyCode) { return keyCode >= 57 && keyCode <= 60 || keyCode == 113 || keyCode == 114 || keyCode == 117 || keyCode == 118; }
    public static KeyEvent changeAction(KeyEvent event, int action) {
        return new KeyEvent(event.downTime, event.eventTime, action, event.keyCode, 0, event.metaState, event.unicodeChar);
    }

    public final boolean dispatch(Callback receiver, DispatcherState state, Object target) {
        return dispatch(receiver);
    }

    /** Delivers this event to a Callback, as Android's KeyEvent.dispatch. */
    public final boolean dispatch(Callback receiver) {
        return action == ACTION_DOWN ? receiver.onKeyDown(keyCode, this)
                : receiver.onKeyUp(keyCode, this);
    }

    @Override
    public String toString() {
        return "KeyEvent { action=" + action + " keyCode=" + keyCode + " }";
    }
}
