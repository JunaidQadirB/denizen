package android.text.style;

import android.text.TextPaint;

/** Scales the text size of a range. */
public class RelativeSizeSpan extends MetricAffectingSpan {
    private final float mProportion;

    public RelativeSizeSpan(float proportion) {
        mProportion = proportion;
    }

    public float getSizeChange() { return mProportion; }
    @Override public void updateDrawState(TextPaint ds) { ds.setTextSize(ds.getTextSize() * mProportion); }
    @Override public void updateMeasureState(TextPaint ds) { updateDrawState(ds); }
}
