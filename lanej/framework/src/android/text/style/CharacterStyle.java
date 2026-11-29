package android.text.style;

import android.text.TextPaint;

/** A span that changes how characters draw. Spans are kept on text; drawing them is not done yet. */
public abstract class CharacterStyle {
    public abstract void updateDrawState(TextPaint tp);

    public static CharacterStyle wrap(CharacterStyle cs) { return cs; }
    public CharacterStyle getUnderlying() { return this; }
}
