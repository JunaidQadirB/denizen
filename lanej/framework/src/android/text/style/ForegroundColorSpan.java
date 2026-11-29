package android.text.style;

import android.text.TextPaint;

/** A span that sets a color on its range. */
public class ForegroundColorSpan extends CharacterStyle implements UpdateAppearance {
    private final int mValue;

    public ForegroundColorSpan(int color) {
        mValue = color;
    }

    public int getForegroundColor() { return mValue; }

    @Override
    public void updateDrawState(TextPaint ds) {
        ds.setColor(mValue);
    }
}
