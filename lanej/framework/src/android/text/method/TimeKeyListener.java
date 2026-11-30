package android.text.method;

import android.text.InputType;
import java.util.Locale;

/** Accepts what a time may hold: digits, a m p and : (ASCII, whatever the locale). */
public class TimeKeyListener extends NumberKeyListener {
    /** @deprecated Android's: the characters depend on the locale there. */
    @Deprecated
    public static final char[] CHARACTERS = new char[] {
        '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'm', 'p', ':'
    };

    private static TimeKeyListener sInstance;

    /** @deprecated Android's: use getInstance. */
    @Deprecated
    public TimeKeyListener() {}

    public TimeKeyListener(Locale locale) {}

    public static TimeKeyListener getInstance() {
        if (sInstance == null) sInstance = new TimeKeyListener();
        return sInstance;
    }

    public static TimeKeyListener getInstance(Locale locale) {
        return getInstance();
    }

    @Override
    protected char[] getAcceptedChars() {
        return CHARACTERS;
    }

    @Override
    public int getInputType() {
        return InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_TIME;
    }
}
