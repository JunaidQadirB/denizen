package android.text.method;

import android.text.Editable;
import android.text.InputFilter;
import android.text.Selection;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.view.KeyEvent;
import android.view.View;

/**
 * A key listener for a fixed set of characters (getAcceptedChars). As an InputFilter it drops
 * every other character from typed and pasted text; TextView adds the key listener to the
 * field's filters, as Android's does.
 */
public abstract class NumberKeyListener extends BaseKeyListener implements InputFilter {
    public NumberKeyListener() {}

    /** The characters this listener lets through. */
    protected abstract char[] getAcceptedChars();

    /** The accepted character a key event types, or 0. */
    protected int lookup(KeyEvent event, Spannable content) {
        int c = event.getUnicodeChar();
        return c > 0 && c <= Character.MAX_VALUE && ok(getAcceptedChars(), (char) c) ? c : 0;
    }

    @Override
    public CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend) {
        char[] accept = getAcceptedChars();
        int i;
        for (i = start; i < end; i++) {
            if (!ok(accept, source.charAt(i))) break;
        }
        if (i == end) return null;  // all accepted: keep the source as it is
        if (end - start == 1) return "";  // the one character is refused
        SpannableStringBuilder filtered = new SpannableStringBuilder(source, start, end);
        // Characters before i were all accepted; drop refused ones from the end back to i.
        for (int j = end - start - 1; j >= i - start; j--) {
            if (!ok(accept, filtered.charAt(j))) filtered.delete(j, j + 1);
        }
        return filtered;
    }

    protected static boolean ok(char[] accept, char c) {
        for (int i = accept.length - 1; i >= 0; i--) {
            if (accept[i] == c) return true;
        }
        return false;
    }

    /** Types an accepted character over the selection; Delete as BaseKeyListener; others refused. */
    @Override
    public boolean onKeyDown(View view, Editable content, int keyCode, KeyEvent event) {
        int start = Selection.getSelectionStart(content);
        int end = Selection.getSelectionEnd(content);
        int a = Math.min(start, end);
        int b = Math.max(start, end);
        if (a < 0 || b < 0) {
            a = b = 0;
            Selection.setSelection(content, 0);
        }
        int c = lookup(event, content);
        if (c != 0 && event.getRepeatCount() == 0) {
            content.replace(a, b, String.valueOf((char) c));
            adjustMetaAfterKeypress(content);
            return true;
        }
        return super.onKeyDown(view, content, keyCode, event);
    }
}
