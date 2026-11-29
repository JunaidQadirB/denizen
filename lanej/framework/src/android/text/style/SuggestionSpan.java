package android.text.style;

import android.text.TextPaint;

/** Spelling suggestions on a range (none are made here). */
public class SuggestionSpan extends CharacterStyle {
    public static final int FLAG_EASY_CORRECT = 0x0001;
    public static final int FLAG_MISSPELLED = 0x0002;

    public SuggestionSpan(android.content.Context context, String[] suggestions, int flags) {}
    @Override public void updateDrawState(TextPaint tp) {}
}
