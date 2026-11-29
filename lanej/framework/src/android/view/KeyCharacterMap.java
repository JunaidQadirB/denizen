package android.view;

/** The keyboard's character map: a full QWERTY keyboard. */
public class KeyCharacterMap {
    public static final int VIRTUAL_KEYBOARD = -1;
    public static final int BUILT_IN_KEYBOARD = 0;
    public static final int NUMERIC = 1;
    public static final int PREDICTIVE = 2;
    public static final int ALPHA = 3;
    public static final int FULL = 4;
    public static final int SPECIAL_FUNCTION = 5;

    private static final KeyCharacterMap FULL_MAP = new KeyCharacterMap();

    private KeyCharacterMap() {}

    public static KeyCharacterMap load(int deviceId) { return FULL_MAP; }
    public int getKeyboardType() { return FULL; }
    public static boolean deviceHasKey(int keyCode) { return true; }
    public boolean isPrintingKey(int keyCode) { return keyCode >= KeyEvent.KEYCODE_0 && keyCode <= 76; }
    public int getModifierBehavior() { return 0; }
}
