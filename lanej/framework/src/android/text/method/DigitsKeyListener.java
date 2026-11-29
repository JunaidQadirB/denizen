package android.text.method;

import android.text.Editable;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;

/** Accepts digits (and optionally sign and decimal point). */
public class DigitsKeyListener implements KeyListener {
    private final boolean mSign;
    private final boolean mDecimal;
    private final String mAccepted;

    public DigitsKeyListener() { this(false, false); }

    public DigitsKeyListener(boolean sign, boolean decimal) {
        mSign = sign;
        mDecimal = decimal;
        mAccepted = null;
    }

    private DigitsKeyListener(String accepted) {
        mSign = false;
        mDecimal = false;
        mAccepted = accepted;
    }

    public static DigitsKeyListener getInstance() { return new DigitsKeyListener(); }
    public static DigitsKeyListener getInstance(boolean sign, boolean decimal) { return new DigitsKeyListener(sign, decimal); }
    public static DigitsKeyListener getInstance(String accepted) { return new DigitsKeyListener(accepted); }
    public static DigitsKeyListener getInstance(java.util.Locale locale) { return new DigitsKeyListener(); }

    /** @hide Whether c may be typed. */
    public boolean accepts(char c) {
        if (mAccepted != null) return mAccepted.indexOf(c) >= 0;
        return Character.isDigit(c) || (mSign && c == '-') || (mDecimal && (c == '.' || c == ','));
    }

    @Override
    public int getInputType() {
        int t = InputType.TYPE_CLASS_NUMBER;
        if (mSign) t |= InputType.TYPE_NUMBER_FLAG_SIGNED;
        if (mDecimal) t |= InputType.TYPE_NUMBER_FLAG_DECIMAL;
        return t;
    }

    @Override public boolean onKeyDown(View view, Editable text, int keyCode, KeyEvent event) { return false; }
    @Override public boolean onKeyUp(View view, Editable text, int keyCode, KeyEvent event) { return false; }
    @Override public boolean onKeyOther(View view, Editable text, KeyEvent event) { return false; }
    @Override public void clearMetaKeyState(View view, Editable content, int states) {}
}
