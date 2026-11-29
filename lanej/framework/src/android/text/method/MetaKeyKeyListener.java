package android.text.method;

import android.text.Editable;
import android.text.Spannable;
import android.view.KeyEvent;
import android.view.View;

/** Tracks shift/alt/sym meta state for key listeners (not sticky here). */
public abstract class MetaKeyKeyListener {
    public static final int META_SHIFT_ON = KeyEvent.META_SHIFT_ON;
    public static final int META_ALT_ON = KeyEvent.META_ALT_ON;
    public static final int META_SYM_ON = KeyEvent.META_SYM_ON;

    public static void adjustMetaAfterKeypress(Spannable content) {}
    public static void resetMetaState(Spannable text) {}
    public static final int getMetaState(CharSequence text) { return 0; }
    public static final int getMetaState(CharSequence text, int meta) { return 0; }
    public boolean onKeyDown(View view, Editable content, int keyCode, KeyEvent event) { return false; }
    public boolean onKeyUp(View view, Editable content, int keyCode, KeyEvent event) { return false; }
    public void clearMetaKeyState(View view, Editable content, int states) {}
}
