package android.text.method;

import android.text.InputType;

/** Accepts what a phone number may hold: digits, # * + - ( ) , / N . space ;. */
public class DialerKeyListener extends NumberKeyListener {
    public static final char[] CHARACTERS = new char[] {
        '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', '#', '*', '+', '-', '(', ')', ',', '/', 'N', '.', ' ', ';'
    };

    private static DialerKeyListener sInstance;

    public static DialerKeyListener getInstance() {
        if (sInstance == null) sInstance = new DialerKeyListener();
        return sInstance;
    }

    @Override
    protected char[] getAcceptedChars() {
        return CHARACTERS;
    }

    @Override
    public int getInputType() {
        return InputType.TYPE_CLASS_PHONE;
    }
}
