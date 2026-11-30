package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.util.AttributeSet;

/**
 * An AutoCompleteTextView that completes each token of its text (say, each
 * comma-separated address) rather than the whole text. The tokenizer finds
 * the token around the caret; that token is filtered and a completion
 * replaces only it, terminated by the tokenizer.
 */
public class MultiAutoCompleteTextView extends AutoCompleteTextView {
    /** Finds token bounds in text and terminates completed tokens. */
    public interface Tokenizer {
        int findTokenStart(CharSequence text, int cursor);
        int findTokenEnd(CharSequence text, int cursor);
        CharSequence terminateToken(CharSequence text);
    }

    /** Tokens separated by commas, completions terminated by ", ". */
    public static class CommaTokenizer implements Tokenizer {
        @Override
        public int findTokenStart(CharSequence text, int cursor) {
            int i = cursor;
            while (i > 0 && text.charAt(i - 1) != ',') i--;
            while (i < cursor && text.charAt(i) == ' ') i++;
            return i;
        }

        @Override
        public int findTokenEnd(CharSequence text, int cursor) {
            int len = text.length();
            for (int i = cursor; i < len; i++) {
                if (text.charAt(i) == ',') return i;
            }
            return len;
        }

        @Override
        public CharSequence terminateToken(CharSequence text) {
            int i = text.length();
            while (i > 0 && text.charAt(i - 1) == ' ') i--;
            if (i > 0 && text.charAt(i - 1) == ',') return text;
            if (text instanceof Spanned) {
                SpannableString sp = new SpannableString(text + ", ");
                TextUtils.copySpansFrom((Spanned) text, 0, text.length(), Object.class, sp, 0);
                return sp;
            }
            return text + ", ";
        }
    }

    private Tokenizer mTokenizer;

    public MultiAutoCompleteTextView(Context context) {
        this(context, null);
    }

    public MultiAutoCompleteTextView(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.autoCompleteTextViewStyle);
    }

    public MultiAutoCompleteTextView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public MultiAutoCompleteTextView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public void setTokenizer(Tokenizer t) { mTokenizer = t; }

    @Override
    public boolean enoughToFilter() {
        CharSequence text = getText();
        int end = getSelectionEnd();
        if (end < 0 || mTokenizer == null) return false;
        int start = mTokenizer.findTokenStart(text, end);
        return end - start >= getThreshold();
    }

    @Override
    protected void performFiltering(CharSequence text, int keyCode) {
        if (enoughToFilter()) {
            int end = getSelectionEnd();
            int start = mTokenizer.findTokenStart(text, end);
            performFiltering(text, start, end, keyCode);
        } else {
            dismissDropDown();
            Filter f = getAdapterFilter();
            if (f != null) f.filter(null);
        }
    }

    /** Filters the token text[start, end). */
    protected void performFiltering(CharSequence text, int start, int end, int keyCode) {
        Filter f = getAdapterFilter();
        if (f != null) f.filter(text.subSequence(start, end), this);
    }

    private Filter getAdapterFilter() {
        ListAdapter adapter = getAdapter();
        return adapter instanceof Filterable ? ((Filterable) adapter).getFilter() : null;
    }

    /** Replaces the token at the caret with text, terminated, and puts the caret after it. */
    @Override
    protected void replaceText(CharSequence text) {
        clearListSelection();
        CharSequence current = getText();
        int end = getSelectionEnd();
        int start = mTokenizer.findTokenStart(current, end);
        CharSequence token = mTokenizer.terminateToken(text);
        String updated = current.subSequence(0, start).toString() + token + current.subSequence(end, current.length());
        setText(updated);
        setSelection(start + token.length());
    }

    /** Validation runs per token, not on the whole text. */
    @Override
    public void performValidation() {
        Validator v = getValidator();
        if (v == null || mTokenizer == null) return;
        CharSequence text = getText();
        StringBuilder out = new StringBuilder();
        int i = 0;
        boolean changed = false;
        while (i < text.length()) {
            int end = mTokenizer.findTokenEnd(text, i);
            String sub = text.subSequence(i, end).toString();
            String token = sub.trim();
            if (!token.isEmpty() && !v.isValid(token)) {
                out.append(mTokenizer.terminateToken(v.fixText(token)));
                changed = true;
            } else {
                out.append(sub);
                if (end < text.length()) out.append(text.charAt(end));
            }
            i = end + 1;
        }
        if (changed) setText(out.toString());
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return MultiAutoCompleteTextView.class.getName();
    }
}
