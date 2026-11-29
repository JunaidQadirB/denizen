package android.view.inputmethod;

import android.view.View;

/** The soft keyboard. A Mac has a hardware keyboard, so showing and hiding do nothing. */
public final class InputMethodManager {
    public static final int SHOW_IMPLICIT = 1;
    public static final int SHOW_FORCED = 2;
    public static final int HIDE_IMPLICIT_ONLY = 1;
    public static final int HIDE_NOT_ALWAYS = 2;

    /** @hide */
    public InputMethodManager() {}

    public boolean showSoftInput(View view, int flags) { return true; }
    public boolean hideSoftInputFromWindow(android.os.IBinder windowToken, int flags) { return true; }
    public boolean hideSoftInputFromWindow(android.os.IBinder windowToken, int flags, android.os.ResultReceiver resultReceiver) { return true; }
    public void toggleSoftInput(int showFlags, int hideFlags) {}
    public boolean isActive(View view) { return view.isFocused(); }
    public boolean isActive() { return true; }
    public void restartInput(View view) {}
}
