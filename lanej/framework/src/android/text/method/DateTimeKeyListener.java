package android.text.method;

import android.text.InputType;
import java.util.Locale;

/** Accepts what a date and time may hold: digits, a m p : / - and space (ASCII). */
public class DateTimeKeyListener extends NumberKeyListener {
    /** @deprecated Android's: the characters depend on the locale there. */
    @Deprecated
    public static final char[] CHARACTERS = new char[] {
        '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'm', 'p', ':', '/', '-', ' '
    };

    private static DateTimeKeyListener sInstance;

    /** @deprecated Android's: use getInstance. */
    @Deprecated
    public DateTimeKeyListener() {}

    public DateTimeKeyListener(Locale locale) {}

    public static DateTimeKeyListener getInstance() {
        if (sInstance == null) sInstance = new DateTimeKeyListener();
        return sInstance;
    }

    public static DateTimeKeyListener getInstance(Locale locale) {
        return getInstance();
    }

    @Override
    protected char[] getAcceptedChars() {
        return CHARACTERS;
    }

    @Override
    public int getInputType() {
        return InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_NORMAL;
    }
}
