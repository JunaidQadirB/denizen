package android.text.method;

import android.graphics.Rect;
import android.view.View;

/** Transforms a TextView's text for display (password dots, all caps, one line). */
public interface TransformationMethod {
    CharSequence getTransformation(CharSequence source, View view);
    void onFocusChanged(View view, CharSequence sourceText, boolean focused, int direction, Rect previouslyFocusedRect);
}
