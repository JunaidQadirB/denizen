package android.text.style;

import android.graphics.Typeface;
import android.text.TextPaint;

/** Bold or italic on a range. */
public class StyleSpan extends MetricAffectingSpan {
    private final int mStyle;

    public StyleSpan(int style) {
        mStyle = style;
    }

    public int getStyle() { return mStyle; }
    @Override public void updateDrawState(TextPaint ds) { ds.setTypeface(Typeface.create(ds.getTypeface(), mStyle)); }
    @Override public void updateMeasureState(TextPaint paint) { updateDrawState(paint); }
}
