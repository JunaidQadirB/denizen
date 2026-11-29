package android.text.style;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;

/** A span that draws something in place of the text it covers. */
public abstract class ReplacementSpan extends MetricAffectingSpan {
    private CharSequence mContentDescription;

    public ReplacementSpan() {}

    /** The width the replacement takes; fm, when not null, is set to its vertical extent. */
    public abstract int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm);

    public abstract void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y,
            int bottom, Paint paint);

    public CharSequence getContentDescription() { return mContentDescription; }
    public void setContentDescription(CharSequence contentDescription) { mContentDescription = contentDescription; }

    @Override
    public void updateMeasureState(TextPaint p) {}

    @Override
    public void updateDrawState(TextPaint ds) {}
}
