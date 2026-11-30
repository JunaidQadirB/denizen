package android.text.style;

import android.text.TextPaint;

/** Stretches a range horizontally. */
public class ScaleXSpan extends MetricAffectingSpan {
    private final float mProportion;

    public ScaleXSpan(float proportion) { mProportion = proportion; }

    public float getScaleX() { return mProportion; }
    @Override public void updateDrawState(TextPaint ds) { ds.setTextScaleX(ds.getTextScaleX() * mProportion); }
    @Override public void updateMeasureState(TextPaint ds) { updateDrawState(ds); }
}
