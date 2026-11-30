package android.text.method;

import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import java.util.Locale;

/**
 * Accepts the digits 0 to 9, optionally with a sign (only at the start, once) and a decimal point
 * (once), or exactly the characters of a given string. Locale variants accept the ASCII set.
 */
public class DigitsKeyListener extends NumberKeyListener {
    private static final String DIGITS = "0123456789";
    private static final String SIGNS = "-+";
    private static final String DECIMAL_POINTS = ".";
    /** Characters a number field takes; a string beyond them needs a text field. */
    private static final String NUMBER_CHARACTERS = DIGITS + SIGNS + DECIMAL_POINTS;

    private final boolean mSign;
    private final boolean mDecimal;
    private final boolean mStringMode;
    private final boolean mNeedsTextInput;
    private final char[] mAccepted;

    /** @deprecated Android's: use getInstance. */
    @Deprecated
    public DigitsKeyListener() {
        this(false, false);
    }

    /** @deprecated Android's: use getInstance. */
    @Deprecated
    public DigitsKeyListener(boolean sign, boolean decimal) {
        mSign = sign;
        mDecimal = decimal;
        mStringMode = false;
        mNeedsTextInput = false;
        mAccepted = (DIGITS + (sign ? SIGNS : "") + (decimal ? DECIMAL_POINTS : "")).toCharArray();
    }

    public DigitsKeyListener(Locale locale) {
        this(false, false);
    }

    public DigitsKeyListener(Locale locale, boolean sign, boolean decimal) {
        this(sign, decimal);
    }

    private DigitsKeyListener(String accepted) {
        mSign = false;
        mDecimal = false;
        mStringMode = true;
        boolean needsText = false;
        for (int i = 0; i < accepted.length(); i++) {
            if (NUMBER_CHARACTERS.indexOf(accepted.charAt(i)) < 0) {
                needsText = true;
                break;
            }
        }
        mNeedsTextInput = needsText;
        mAccepted = accepted.toCharArray();
    }

    public static DigitsKeyListener getInstance() {
        return new DigitsKeyListener(false, false);
    }

    public static DigitsKeyListener getInstance(boolean sign, boolean decimal) {
        return new DigitsKeyListener(sign, decimal);
    }

    public static DigitsKeyListener getInstance(Locale locale) {
        return new DigitsKeyListener(false, false);
    }

    public static DigitsKeyListener getInstance(Locale locale, boolean sign, boolean decimal) {
        return new DigitsKeyListener(sign, decimal);
    }

    public static DigitsKeyListener getInstance(String accepted) {
        return new DigitsKeyListener(accepted);
    }

    public static DigitsKeyListener getInstance(Locale locale, DigitsKeyListener listener) {
        return listener;
    }

    @Override
    protected char[] getAcceptedChars() {
        return mAccepted;
    }

    @Override
    public int getInputType() {
        if (mNeedsTextInput) return InputType.TYPE_CLASS_TEXT;
        int type = InputType.TYPE_CLASS_NUMBER;
        if (mSign) type |= InputType.TYPE_NUMBER_FLAG_SIGNED;
        if (mDecimal) type |= InputType.TYPE_NUMBER_FLAG_DECIMAL;
        return type;
    }

    /** Then, with a sign or a decimal point allowed: a sign only first and once, one decimal point. */
    @Override
    public CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend) {
        CharSequence out = super.filter(source, start, end, dest, dstart, dend);
        if (mStringMode || (!mSign && !mDecimal)) return out;
        if (out != null) {
            source = out;
            start = 0;
            end = out.length();
        }
        int sign = -1;
        int decimal = -1;
        for (int i = 0; i < dstart; i++) {
            char c = dest.charAt(i);
            if (SIGNS.indexOf(c) >= 0) sign = i;
            else if (DECIMAL_POINTS.indexOf(c) >= 0) decimal = i;
        }
        for (int i = dend; i < dest.length(); i++) {
            char c = dest.charAt(i);
            if (SIGNS.indexOf(c) >= 0) return "";  // nothing goes in front of a sign
            if (DECIMAL_POINTS.indexOf(c) >= 0) decimal = i;
        }
        SpannableStringBuilder stripped = null;
        for (int i = end - 1; i >= start; i--) {
            char c = source.charAt(i);
            boolean strip = false;
            if (SIGNS.indexOf(c) >= 0) {
                if (i != start || dstart != 0 || sign >= 0) strip = true;
                else sign = i;
            } else if (DECIMAL_POINTS.indexOf(c) >= 0) {
                if (decimal >= 0) strip = true;
                else decimal = i;
            }
            if (strip) {
                if (end == start + 1) return "";
                if (stripped == null) stripped = new SpannableStringBuilder(source, start, end);
                stripped.delete(i - start, i + 1 - start);
            }
        }
        if (stripped != null) return stripped;
        return out;
    }
}
