package android.text.method;

import android.text.Editable;
import android.text.Selection;
import android.view.KeyEvent;
import android.view.View;

/** A KeyListener that deletes: Delete removes the selection or the character before the caret. */
public abstract class BaseKeyListener extends MetaKeyKeyListener implements KeyListener {
    public BaseKeyListener() {}

    /** Deletes the selection, or the character before the caret. Returns whether text changed. */
    public boolean backspace(View view, Editable content, int keyCode, KeyEvent event) {
        return delete(content, false);
    }

    /** Deletes the selection, or the character after the caret. Returns whether text changed. */
    public boolean forwardDelete(View view, Editable content, int keyCode, KeyEvent event) {
        return delete(content, true);
    }

    private static boolean delete(Editable content, boolean forward) {
        int start = Selection.getSelectionStart(content);
        int end = Selection.getSelectionEnd(content);
        if (start < 0 || end < 0) return false;
        int a = Math.min(start, end);
        int b = Math.max(start, end);
        if (a == b) {
            if (forward) {
                if (b >= content.length()) return false;
                b = Character.offsetByCodePoints(content, b, 1);
            } else {
                if (a == 0) return false;
                a = Character.offsetByCodePoints(content, a, -1);
            }
        }
        content.delete(a, b);
        Selection.setSelection(content, a);
        return true;
    }

    @Override
    public boolean onKeyDown(View view, Editable content, int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DEL:
                return backspace(view, content, keyCode, event);
            case KeyEvent.KEYCODE_FORWARD_DEL:
                return forwardDelete(view, content, keyCode, event);
            default:
                return super.onKeyDown(view, content, keyCode, event);
        }
    }

    @Override
    public boolean onKeyOther(View view, Editable content, KeyEvent event) {
        return false;
    }
}
