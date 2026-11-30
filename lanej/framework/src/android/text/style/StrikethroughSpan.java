package android.text.style;

import android.text.TextPaint;

/** Strikes a range through. */
public class StrikethroughSpan extends CharacterStyle implements UpdateAppearance {
    public StrikethroughSpan() {}
    @Override public void updateDrawState(TextPaint ds) { ds.setStrikeThruText(true); }
}
