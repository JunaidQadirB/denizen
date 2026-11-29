package android.graphics;

/**
 * Drawing state. Text metrics come from Core Text (the macOS backend in the
 * aom-art launcher), in the same units as the canvas (1 px = 1 point).
 */
public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;

    /** Font metrics: ascent is negative (above the baseline), as in Android. */
    public static class FontMetrics {
        public float top;
        public float ascent;
        public float descent;
        public float bottom;
        public float leading;
    }

    private int color = Color.BLACK;
    private float textSize = 12f;
    private Typeface typeface = Typeface.DEFAULT;
    private int flags;

    public Paint() {}

    public Paint(int flags) {
        this.flags = flags;
    }

    public void setColor(int color) { this.color = color; }
    public int getColor() { return color; }
    public void setTextSize(float textSize) { this.textSize = textSize; }
    public float getTextSize() { return textSize; }
    public void setAntiAlias(boolean aa) { flags = aa ? (flags | ANTI_ALIAS_FLAG) : (flags & ~ANTI_ALIAS_FLAG); }
    public int getFlags() { return flags; }

    public Typeface setTypeface(Typeface typeface) {
        this.typeface = typeface == null ? Typeface.DEFAULT : typeface;
        return this.typeface;
    }

    public Typeface getTypeface() { return typeface; }

    int getTypefaceStyle() { return typeface.getStyle(); }

    public float measureText(String text) {
        return nativeMeasureText(text, textSize, typeface.getStyle());
    }

    public float measureText(CharSequence text, int start, int end) {
        return measureText(text.subSequence(start, end).toString());
    }

    public float getFontMetrics(FontMetrics metrics) {
        float[] m = new float[3];
        nativeGetFontMetrics(textSize, typeface.getStyle(), m);
        if (metrics != null) {
            metrics.ascent = m[0];
            metrics.descent = m[1];
            metrics.leading = m[2];
            metrics.top = m[0];
            metrics.bottom = m[1];
        }
        return m[1] - m[0] + m[2];
    }

    public FontMetrics getFontMetrics() {
        FontMetrics fm = new FontMetrics();
        getFontMetrics(fm);
        return fm;
    }

    private static native float nativeMeasureText(String text, float size, int style);
    private static native void nativeGetFontMetrics(float size, int style, float[] out);
}
