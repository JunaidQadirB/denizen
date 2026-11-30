package android.text.method;

import android.text.InputType;
import java.util.Locale;

/** Accepts what a numeric date may hold: digits and / - . (ASCII, whatever the locale). */
public class DateKeyListener extends NumberKeyListener {
    /** @deprecated Android's: the characters depend on the locale there. */
    @Deprecated
    public static final char[] CHARACTERS = new char[] {
        '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', '/', '-', '.'
    };

    private static DateKeyListener sInstance;

    /** @deprecated Android's: use getInstance. */
    @Deprecated
    public DateKeyListener() {}

    public DateKeyListener(Locale locale) {}

    public static DateKeyListener getInstance() {
        if (sInstance == null) sInstance = new DateKeyListener();
        return sInstance;
    }

    public static DateKeyListener getInstance(Locale locale) {
        return getInstance();
    }

    @Override
    protected char[] getAcceptedChars() {
        return CHARACTERS;
    }

    @Override
    public int getInputType() {
        return InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE;
    }
}
