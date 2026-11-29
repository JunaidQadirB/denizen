package android.view;

/**
 * @hide Android's debug checker for input event streams. It is enabled only on debug builds;
 * here it never is, so the checks are empty.
 */
public final class InputEventConsistencyVerifier {
    public static final int FLAG_RAW_DEVICE_INPUT = 1;

    public InputEventConsistencyVerifier(Object caller, int flags) {}
    public InputEventConsistencyVerifier(Object caller, int flags, String logTag) {}

    public static boolean isInstrumentationEnabled() { return false; }

    public void reset() {}
    public void onInputEvent(InputEvent event, int nestingLevel) {}
    public void onKeyEvent(KeyEvent event, int nestingLevel) {}
    public void onTrackballEvent(MotionEvent event, int nestingLevel) {}
    public void onTouchEvent(MotionEvent event, int nestingLevel) {}
    public void onGenericMotionEvent(MotionEvent event, int nestingLevel) {}
    public void onUnhandledEvent(InputEvent event, int nestingLevel) {}
}
