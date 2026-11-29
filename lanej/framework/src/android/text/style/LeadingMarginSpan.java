package android.text.style;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;

/** A paragraph span that indents lines and may draw in the margin (bullets, quotes). */
public interface LeadingMarginSpan extends ParagraphStyle {
    int getLeadingMargin(boolean first);

    void drawLeadingMargin(Canvas c, Paint p, int x, int dir, int top, int baseline, int bottom, CharSequence text,
            int start, int end, boolean first, Layout layout);

    /** A leading margin for the first lines of a paragraph only. */
    interface LeadingMarginSpan2 extends LeadingMarginSpan, WrapTogetherSpan {
        int getLeadingMarginLineCount();
    }

    /** A fixed indent, one for the first line and one for the rest. */
    class Standard implements LeadingMarginSpan {
        private final int mFirst;
        private final int mRest;

        public Standard(int first, int rest) {
            mFirst = first;
            mRest = rest;
        }

        public Standard(int every) { this(every, every); }

        @Override
        public int getLeadingMargin(boolean first) { return first ? mFirst : mRest; }

        @Override
        public void drawLeadingMargin(Canvas c, Paint p, int x, int dir, int top, int baseline, int bottom,
                CharSequence text, int start, int end, boolean first, Layout layout) {}
    }
}
