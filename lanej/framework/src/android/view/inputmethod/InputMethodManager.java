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

    /** No soft keyboards are installed (keyboard apps' setup screens check this list). */
    public java.util.List<InputMethodInfo> getEnabledInputMethodList() { return new java.util.ArrayList<>(); }
    public java.util.List<InputMethodInfo> getInputMethodList() { return new java.util.ArrayList<>(); }
    public void showInputMethodPicker() {}
    public InputMethodSubtype getCurrentInputMethodSubtype() { return null; }
    public void restartInput(View view) {}
    // Editors report their selection and cursor position for the keyboard's candidate
    // window. The Mac's input methods read the focused view directly, so nothing to forward.
    public void updateSelection(View view, int selStart, int selEnd, int candidatesStart, int candidatesEnd) {}
    public void updateCursorAnchorInfo(View view, CursorAnchorInfo info) {}
    public void updateExtractedText(View view, int token, ExtractedText text) {}
    public void startStylusHandwriting(View view) {}
    public boolean isAcceptingText() { return true; }
}
