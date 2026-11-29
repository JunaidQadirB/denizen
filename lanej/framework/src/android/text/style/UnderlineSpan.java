package android.text.style;

import android.text.TextPaint;

/** Underlines a range. */
public class UnderlineSpan extends CharacterStyle implements UpdateAppearance {
    @Override public void updateDrawState(TextPaint ds) { ds.setUnderlineText(true); }
}
