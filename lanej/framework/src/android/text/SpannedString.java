package android.text;

/** Immutable text with immutable spans. */
public final class SpannedString extends SpannableString {
    public SpannedString(CharSequence source) {
        super(source);
    }

    public static SpannedString valueOf(CharSequence source) {
        return source instanceof SpannedString ? (SpannedString) source : new SpannedString(source);
    }
}
