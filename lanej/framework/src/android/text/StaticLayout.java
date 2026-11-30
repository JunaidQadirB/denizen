package android.text;

/** A Layout computed once for fixed text. */
public class StaticLayout extends Layout {
    /** Builds a StaticLayout. */
    public static final class Builder {
        private final CharSequence mText;
        private final int mStart;
        private final int mEnd;
        private final TextPaint mPaint;
        private final int mWidth;
        private Alignment mAlign = Alignment.ALIGN_NORMAL;
        private float mMult = 1f;
        private float mAdd;
        private int mMaxLines = Integer.MAX_VALUE;
        private TextUtils.TruncateAt mEllipsize;

        private Builder(CharSequence source, int start, int end, TextPaint paint, int width) {
            mText = source;
            mStart = start;
            mEnd = end;
            mPaint = paint;
            mWidth = width;
        }

        public static Builder obtain(CharSequence source, int start, int end, TextPaint paint, int width) {
            return new Builder(source, start, end, paint, width);
        }

        public Builder setAlignment(Alignment alignment) { mAlign = alignment; return this; }
        public Builder setLineSpacing(float spacingAdd, float spacingMult) { mAdd = spacingAdd; mMult = spacingMult; return this; }
        public Builder setMaxLines(int maxLines) { mMaxLines = maxLines; return this; }
        public Builder setEllipsize(TextUtils.TruncateAt ellipsize) { mEllipsize = ellipsize; return this; }
        public Builder setEllipsizedWidth(int width) { return this; }
        public Builder setIncludePad(boolean includePad) { return this; }
        public Builder setBreakStrategy(int breakStrategy) { return this; }
        public Builder setHyphenationFrequency(int hyphenationFrequency) { return this; }
        public Builder setTextDirection(TextDirectionHeuristic textDir) { return this; }
        public Builder setJustificationMode(int justificationMode) { return this; }
        public Builder setUseLineSpacingFromFallbacks(boolean useLineSpacingFromFallbacks) { return this; }
        public Builder setIndents(int[] leftIndents, int[] rightIndents) { return this; }
        public Builder setUseBoundsForWidth(boolean useBoundsForWidth) { return this; }
        public Builder setText(CharSequence source) { return new Builder(source, 0, source.length(), mPaint, mWidth); }

        public StaticLayout build() {
            StaticLayout l = new StaticLayout(mText.subSequence(mStart, mEnd), mPaint, mWidth, mAlign, mMult, mAdd);
            l.breakLines(mMaxLines, mEllipsize);
            return l;
        }
    }

    public StaticLayout(CharSequence source, TextPaint paint, int width, Alignment align, float spacingmult,
            float spacingadd, boolean includepad) {
        this(source, paint, width, align, spacingmult, spacingadd);
        breakLines(Integer.MAX_VALUE, null);
    }

    private StaticLayout(CharSequence source, TextPaint paint, int width, Alignment align, float mult, float add) {
        super(source, paint, width, align, mult, add);
    }

    /** @hide A layout for TextView: already broken into the given lines. */
    public static StaticLayout ofLines(CharSequence text, TextPaint paint, int width, Alignment align, int[][] lines,
            float mult, float add) {
        StaticLayout l = new StaticLayout(text, paint, width, align, mult, add);
        l.mLineStarts = new int[lines.length];
        l.mLineEnds = new int[lines.length];
        l.mEllipsisCount = new int[lines.length];
        for (int i = 0; i < lines.length; i++) {
            l.mLineStarts[i] = lines[i][0];
            l.mLineEnds[i] = lines[i][1];
        }
        return l;
    }
}
