package android.text.method;

import android.graphics.Rect;
import android.view.View;

/** Shows every character as a dot. */
public class PasswordTransformationMethod implements TransformationMethod {
    private static final PasswordTransformationMethod INSTANCE = new PasswordTransformationMethod();

    public static PasswordTransformationMethod getInstance() { return INSTANCE; }

    @Override
    public CharSequence getTransformation(CharSequence source, View view) {
        char[] dots = new char[source.length()];
        java.util.Arrays.fill(dots, '•');
        return new String(dots);
    }

    @Override
    public void onFocusChanged(View view, CharSequence sourceText, boolean focused, int direction, Rect previouslyFocusedRect) {}
}
