package android.text;

/** The standard direction heuristics; text is laid out left to right here. */
public class TextDirectionHeuristics {
    private static final class Fixed implements TextDirectionHeuristic {
        private final boolean mRtl;

        Fixed(boolean rtl) {
            mRtl = rtl;
        }

        @Override public boolean isRtl(char[] array, int start, int count) { return mRtl; }
        @Override public boolean isRtl(CharSequence cs, int start, int count) { return mRtl; }
    }

    public static final TextDirectionHeuristic LTR = new Fixed(false);
    public static final TextDirectionHeuristic RTL = new Fixed(true);
    public static final TextDirectionHeuristic FIRSTSTRONG_LTR = new Fixed(false);
    public static final TextDirectionHeuristic FIRSTSTRONG_RTL = new Fixed(false);
    public static final TextDirectionHeuristic ANYRTL_LTR = new Fixed(false);
    public static final TextDirectionHeuristic LOCALE = new Fixed(false);

    private TextDirectionHeuristics() {}
}
