package android.text;

/** Text with measurements done ahead; here a SpannableString with its params. */
public class PrecomputedText implements Spannable {
    /** How the text was measured. */
    public static final class Params {
        private final TextPaint mPaint;

        public Params(TextPaint paint) {
            mPaint = paint;
        }

        public TextPaint getTextPaint() { return mPaint; }
        public TextDirectionHeuristic getTextDirection() { return TextDirectionHeuristics.FIRSTSTRONG_LTR; }
        public int getBreakStrategy() { return Layout.BREAK_STRATEGY_SIMPLE; }
        public int getHyphenationFrequency() { return Layout.HYPHENATION_FREQUENCY_NONE; }

        /** Builds Params. */
        public static class Builder {
            private final TextPaint mPaint;

            public Builder(TextPaint paint) {
                mPaint = paint;
            }

            public Builder setBreakStrategy(int strategy) { return this; }
            public Builder setHyphenationFrequency(int frequency) { return this; }
            public Builder setTextDirection(TextDirectionHeuristic textDir) { return this; }
            public Params build() { return new Params(mPaint); }
        }
    }

    private final SpannableString mText;
    private final Params mParams;

    private PrecomputedText(CharSequence text, Params params) {
        mText = new SpannableString(text);
        mParams = params;
    }

    public static PrecomputedText create(CharSequence text, Params params) { return new PrecomputedText(text, params); }
    public Params getParams() { return mParams; }
    public int getParagraphCount() { return 1; }
    public int getParagraphStart(int paraIndex) { return 0; }
    public int getParagraphEnd(int paraIndex) { return mText.length(); }
    @Override public int length() { return mText.length(); }
    @Override public char charAt(int index) { return mText.charAt(index); }
    @Override public CharSequence subSequence(int start, int end) { return mText.subSequence(start, end); }
    @Override public String toString() { return mText.toString(); }
    @Override public void setSpan(Object what, int start, int end, int flags) { mText.setSpan(what, start, end, flags); }
    @Override public void removeSpan(Object what) { mText.removeSpan(what); }
    @Override public <T> T[] getSpans(int start, int end, Class<T> type) { return mText.getSpans(start, end, type); }
    @Override public int getSpanStart(Object tag) { return mText.getSpanStart(tag); }
    @Override public int getSpanEnd(Object tag) { return mText.getSpanEnd(tag); }
    @Override public int getSpanFlags(Object tag) { return mText.getSpanFlags(tag); }
    @Override public int nextSpanTransition(int start, int limit, Class type) { return mText.nextSpanTransition(start, limit, type); }
}
