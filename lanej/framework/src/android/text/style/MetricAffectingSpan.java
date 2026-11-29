package android.text.style;

import android.text.TextPaint;

/** A span that changes text metrics (size, typeface). */
public abstract class MetricAffectingSpan extends CharacterStyle implements UpdateLayout {
    public abstract void updateMeasureState(TextPaint textPaint);
}
