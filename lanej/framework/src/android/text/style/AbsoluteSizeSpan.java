package android.text.style;

import android.text.TextPaint;

/** Sets the text size of a range, in pixels (or dips when dip is true). */
public class AbsoluteSizeSpan extends MetricAffectingSpan {
    private final int mSize;
    private final boolean mDip;

    public AbsoluteSizeSpan(int size) { this(size, false); }

    public AbsoluteSizeSpan(int size, boolean dip) {
        mSize = size;
        mDip = dip;
    }

    public int getSize() { return mSize; }
    public boolean getDip() { return mDip; }

    @Override
    public void updateDrawState(TextPaint ds) {
        ds.setTextSize(mDip ? mSize * ds.density : mSize);
    }

    @Override public void updateMeasureState(TextPaint ds) { updateDrawState(ds); }
}
