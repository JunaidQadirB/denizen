package android.text.style;

import android.text.TextPaint;

/** A span that sets a color on its range. */
public class BackgroundColorSpan extends CharacterStyle implements UpdateAppearance {
    private final int mValue;

    public BackgroundColorSpan(int color) {
        mValue = color;
    }

    public int getBackgroundColor() { return mValue; }

    @Override
    public void updateDrawState(TextPaint ds) {
        ds.bgColor = mValue;
    }
}
