package android.text;

import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * Lines of laid-out text. Lines break at '\n' and at spaces to fit the width
 * (long words break anywhere); StaticLayout and TextView's layout both use it.
 */
public abstract class Layout {
    /** Horizontal alignment of lines. */
    public enum Alignment { ALIGN_NORMAL, ALIGN_OPPOSITE, ALIGN_CENTER, ALIGN_LEFT, ALIGN_RIGHT }

    public static final int BREAK_STRATEGY_SIMPLE = 0;
    public static final int BREAK_STRATEGY_HIGH_QUALITY = 1;
    public static final int BREAK_STRATEGY_BALANCED = 2;
    public static final int HYPHENATION_FREQUENCY_NONE = 0;
    public static final int HYPHENATION_FREQUENCY_NORMAL = 1;
    public static final int HYPHENATION_FREQUENCY_FULL = 2;
    public static final int DIR_LEFT_TO_RIGHT = 1;
    public static final int DIR_RIGHT_TO_LEFT = -1;
    public static final int JUSTIFICATION_MODE_NONE = 0;

    private final CharSequence mText;
    private final TextPaint mPaint;
    private final int mWidth;
    private final Alignment mAlignment;
    final float mSpacingMult;
    final float mSpacingAdd;
    int[] mLineStarts = new int[0];
    int[] mLineEnds = new int[0];
    int[] mEllipsisCount = new int[0];

    protected Layout(CharSequence text, TextPaint paint, int width, Alignment align, float spacingMult, float spacingAdd) {
        mText = text;
        mPaint = paint;
        mWidth = width;
        mAlignment = align;
        mSpacingMult = spacingMult;
        mSpacingAdd = spacingAdd;
    }

    public static float getDesiredWidth(CharSequence source, TextPaint paint) {
        return getDesiredWidth(source, 0, source.length(), paint);
    }

    public static float getDesiredWidth(CharSequence source, int start, int end, TextPaint paint) {
        float max = 0;
        for (String line : source.subSequence(start, end).toString().split("\n", -1)) {
            max = Math.max(max, paint.measureText(line));
        }
        return max;
    }

    public final CharSequence getText() { return mText; }
    public final TextPaint getPaint() { return mPaint; }
    public final int getWidth() { return mWidth; }
    public final Alignment getAlignment() { return mAlignment; }
    public final float getSpacingMultiplier() { return mSpacingMult; }
    public final float getSpacingAdd() { return mSpacingAdd; }
    public int getLineCount() { return mLineStarts.length; }
    public int getLineStart(int line) { return line >= mLineStarts.length ? mText.length() : mLineStarts[line]; }
    public int getLineEnd(int line) { return mLineEnds[line]; }
    public int getLineVisibleEnd(int line) { return mLineEnds[line]; }
    public int getEllipsisCount(int line) { return line < mEllipsisCount.length ? mEllipsisCount[line] : 0; }
    public int getEllipsisStart(int line) { return getEllipsisCount(line) > 0 ? mLineEnds[line] - mLineStarts[line] - mEllipsisCount[line] : 0; }
    public int getEllipsizedWidth() { return mWidth; }
    public int getParagraphDirection(int line) { return DIR_LEFT_TO_RIGHT; }
    public boolean isRtlCharAt(int offset) { return false; }
    public int getTopPadding() { return 0; }
    public int getBottomPadding() { return 0; }

    float lineHeight() {
        return mPaint.getFontMetrics(null) * mSpacingMult + mSpacingAdd;
    }

    public int getLineTop(int line) { return Math.round(line * lineHeight()); }
    public int getLineBottom(int line) { return getLineTop(line + 1); }
    public int getLineBaseline(int line) { return getLineTop(line) + Math.round(-mPaint.getFontMetrics().ascent); }
    public int getLineAscent(int line) { return Math.round(mPaint.getFontMetrics().ascent); }
    public int getLineDescent(int line) { return Math.round(mPaint.getFontMetrics().descent); }
    public int getHeight() { return getLineTop(getLineCount()); }

    public int getLineForVertical(int vertical) {
        int line = (int) (vertical / lineHeight());
        return Math.max(0, Math.min(getLineCount() - 1, line));
    }

    public int getLineForOffset(int offset) {
        for (int i = 0; i < mLineStarts.length; i++) if (offset < mLineEnds[i] || i == mLineStarts.length - 1) return i;
        return 0;
    }

    public float getLineWidth(int line) {
        return mPaint.measureText(mText.subSequence(mLineStarts[line], mLineEnds[line]).toString());
    }

    public float getLineMax(int line) { return getLineWidth(line); }

    public float getLineLeft(int line) {
        float w = getLineWidth(line);
        switch (mAlignment) {
            case ALIGN_CENTER: return (mWidth - w) / 2;
            case ALIGN_OPPOSITE:
            case ALIGN_RIGHT: return mWidth - w;
            default: return 0;
        }
    }

    public float getLineRight(int line) { return getLineLeft(line) + getLineWidth(line); }

    public float getPrimaryHorizontal(int offset) {
        int line = getLineForOffset(offset);
        int start = mLineStarts[line];
        return getLineLeft(line) + mPaint.measureText(mText.subSequence(start, Math.max(start, Math.min(offset, mLineEnds[line]))).toString());
    }

    public float getSecondaryHorizontal(int offset) { return getPrimaryHorizontal(offset); }

    public int getOffsetForHorizontal(int line, float horiz) {
        int start = mLineStarts[line];
        int end = mLineEnds[line];
        float left = getLineLeft(line);
        int best = start;
        float bestDist = Float.MAX_VALUE;
        for (int i = start; i <= end; i++) {
            float d = Math.abs(left + mPaint.measureText(mText.subSequence(start, i).toString()) - horiz);
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        return best;
    }

    public final Alignment getParagraphAlignment(int line) { return mAlignment; }
    public final int getParagraphLeft(int line) { return 0; }
    public final int getParagraphRight(int line) { return mWidth; }

    /** The area the selection from start to end covers, as one rect per line. */
    public void getSelectionPath(int start, int end, android.graphics.Path dest) {
        dest.reset();
        if (start == end) return;
        if (end < start) {
            int t = end;
            end = start;
            start = t;
        }
        int first = getLineForOffset(start), last = getLineForOffset(end);
        for (int line = first; line <= last; line++) {
            float l = line == first ? getPrimaryHorizontal(start) : getLineLeft(line);
            float r = line == last ? getPrimaryHorizontal(end) : getLineRight(line);
            dest.addRect(Math.min(l, r), getLineTop(line), Math.max(l, r), getLineBottom(line),
                    android.graphics.Path.Direction.CW);
        }
    }

    public void draw(Canvas canvas) {
        Paint.FontMetrics fm = mPaint.getFontMetrics();
        for (int i = 0; i < getLineCount(); i++) {
            String line = mText.subSequence(mLineStarts[i], mLineEnds[i]).toString();
            canvas.drawText(line, getLineLeft(i), getLineTop(i) - fm.ascent, mPaint);
        }
    }

    /** Breaks text into lines no wider than width (0 or less: no wrapping), up to maxLines. */
    void breakLines(int maxLines, TextUtils.TruncateAt ellipsize) {
        String s = mText.toString();
        java.util.List<int[]> lines = new java.util.ArrayList<>();
        int paraStart = 0;
        while (paraStart <= s.length()) {
            int nl = s.indexOf('\n', paraStart);
            int paraEnd = nl < 0 ? s.length() : nl;
            int lineStart = paraStart;
            while (true) {
                if (mWidth <= 0 || mPaint.measureText(s.substring(lineStart, paraEnd)) <= mWidth) {
                    lines.add(new int[] {lineStart, paraEnd});
                    break;
                }
                int i = lineStart;
                int lastBreak = -1;
                while (i < paraEnd && (i == lineStart || mPaint.measureText(s.substring(lineStart, i + 1)) <= mWidth)) {
                    if (s.charAt(i) == ' ') lastBreak = i;
                    i++;
                }
                if (lastBreak > lineStart) {
                    lines.add(new int[] {lineStart, lastBreak});
                    lineStart = lastBreak + 1;
                } else {
                    lines.add(new int[] {lineStart, i});
                    lineStart = i;
                }
            }
            if (nl < 0) break;
            paraStart = nl + 1;
        }
        int n = Math.min(lines.size(), Math.max(1, maxLines));
        mLineStarts = new int[n];
        mLineEnds = new int[n];
        mEllipsisCount = new int[n];
        for (int i = 0; i < n; i++) {
            mLineStarts[i] = lines.get(i)[0];
            mLineEnds[i] = lines.get(i)[1];
        }
        if (n < lines.size() && ellipsize != null && n > 0) {
            mLineEnds[n - 1] = lines.get(lines.size() - 1)[1];
            mEllipsisCount[n - 1] = 1;
        }
    }
}
