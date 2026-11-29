package android.text;

import android.graphics.Paint;

/** The Paint a TextView draws with (getPaint() returns the live one). */
public class TextPaint extends Paint {
    public int linkColor;
    public float density = 1f;

    public TextPaint() {}

    public TextPaint(int flags) {
        super(flags);
    }

    public TextPaint(Paint p) {
        super(p);
    }
}
