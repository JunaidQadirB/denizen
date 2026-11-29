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

    /** How shapes are drawn. */
    public enum Style { FILL, STROKE, FILL_AND_STROKE }

    /** Horizontal text alignment relative to the drawText x. */
    public enum Align { LEFT, CENTER, RIGHT }

    private int color = Color.BLACK;
    private Style style = Style.FILL;
    private float strokeWidth = 0f;
    private Align textAlign = Align.LEFT;
    private float textSize = 12f;
    private Typeface typeface = Typeface.DEFAULT;
    private int flags;

    public Paint() {}

    public Paint(int flags) {
        this.flags = flags;
    }

    public void setColor(int color) { this.color = color; }
    public void setAlpha(int a) { color = (color & 0x00FFFFFF) | ((a & 0xff) << 24); }
    public int getAlpha() { return color >>> 24; }
    public void setStyle(Style style) { this.style = style; }
    public Style getStyle() { return style; }
    public void setStrokeWidth(float width) { strokeWidth = width; }
    public float getStrokeWidth() { return strokeWidth; }
    public void setTextAlign(Align align) { textAlign = align; }
    public Align getTextAlign() { return textAlign; }

    public Paint(Paint other) {
        set(other);
    }

    public void set(Paint other) {
        color = other.color;
        style = other.style;
        strokeWidth = other.strokeWidth;
        textAlign = other.textAlign;
        textSize = other.textSize;
        typeface = other.typeface;
        flags = other.flags;
    }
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

    int getTypefaceStyle() { return typeface.nativeKey(); }

    public float measureText(String text) {
        return nativeMeasureText(text, textSize, typeface.nativeKey());
    }

    public float measureText(CharSequence text, int start, int end) {
        return measureText(text.subSequence(start, end).toString());
    }

    public float getFontMetrics(FontMetrics metrics) {
        float[] m = new float[3];
        nativeGetFontMetrics(textSize, typeface.nativeKey(), m);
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
