package android.view;

/** One keyboard shortcut: a label and a key with modifiers. */
public final class KeyboardShortcutInfo {
    private final CharSequence mLabel;
    private final int mKeycode;
    private final char mBaseCharacter;
    private final int mModifiers;

    public KeyboardShortcutInfo(CharSequence label, int keycode, int modifiers) {
        mLabel = label;
        mKeycode = keycode;
        mBaseCharacter = 0;
        mModifiers = modifiers;
    }

    public KeyboardShortcutInfo(CharSequence label, char baseCharacter, int modifiers) {
        mLabel = label;
        mKeycode = KeyEvent.KEYCODE_UNKNOWN;
        mBaseCharacter = baseCharacter;
        mModifiers = modifiers;
    }

    public CharSequence getLabel() { return mLabel; }
    public int getKeycode() { return mKeycode; }
    public char getBaseCharacter() { return mBaseCharacter; }
    public int getModifiers() { return mModifiers; }
}
