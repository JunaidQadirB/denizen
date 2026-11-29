package android.view;

/** A key press from the Mac keyboard, with Android key codes. */
public class KeyEvent {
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
    public int getUnicodeChar() { return unicodeChar; }
    public int getUnicodeChar(int metaState) { return unicodeChar; }
    public final long getDownTime() { return downTime; }
    public final long getEventTime() { return eventTime; }
    public final int getRepeatCount() { return 0; }
    public final boolean isShiftPressed() { return (metaState & META_SHIFT_ON) != 0; }
    public final boolean isCtrlPressed() { return (metaState & META_CTRL_ON) != 0; }
    public final boolean isAltPressed() { return (metaState & META_ALT_ON) != 0; }
    public final boolean isMetaPressed() { return (metaState & META_META_ON) != 0; }
    public final boolean isCanceled() { return false; }
    public final boolean isTracking() { return false; }
    public final void startTracking() {}

    /** Delivers this event to a Callback, as Android's KeyEvent.dispatch. */
    public final boolean dispatch(Callback receiver, Object state, Object target) {
        return action == ACTION_DOWN ? receiver.onKeyDown(keyCode, this)
                : receiver.onKeyUp(keyCode, this);
    }

    public final boolean dispatch(Callback receiver) {
        return dispatch(receiver, null, null);
    }

    @Override
    public String toString() {
        return "KeyEvent { action=" + action + " keyCode=" + keyCode + " }";
    }
}
