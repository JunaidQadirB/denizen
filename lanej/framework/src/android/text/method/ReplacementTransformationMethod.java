package android.text.method;

import android.graphics.Rect;
import android.view.View;

/** Replaces some characters with others for display. */
public abstract class ReplacementTransformationMethod implements TransformationMethod {
    protected abstract char[] getOriginal();
    protected abstract char[] getReplacement();

    @Override
    public CharSequence getTransformation(CharSequence source, View v) {
        char[] orig = getOriginal();
        char[] repl = getReplacement();
        char[] out = source.toString().toCharArray();
        for (int i = 0; i < out.length; i++) {
            for (int j = 0; j < orig.length; j++) if (out[i] == orig[j]) out[i] = repl[j];
        }
        return new String(out);
    }

    @Override
    public void onFocusChanged(View view, CharSequence sourceText, boolean focused, int direction, Rect previouslyFocusedRect) {}
}
