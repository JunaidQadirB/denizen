package android.graphics;

/**
 * Drawing state. Text metrics come from Core Text (the macOS backend in the
 * denizen-art launcher), in the same units as the canvas (1 px = 1 point).
 */
public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;
    public static final int FILTER_BITMAP_FLAG = 2;
    public static final int DITHER_FLAG = 4;
    public static final int UNDERLINE_TEXT_FLAG = 8;
    public static final int STRIKE_THRU_TEXT_FLAG = 16;
    public static final int FAKE_BOLD_TEXT_FLAG = 32;
    public static final int LINEAR_TEXT_FLAG = 64;
    public static final int SUBPIXEL_TEXT_FLAG = 128;

    /** Integer font metrics. */
    public static class FontMetricsInt {
        public int top;
        public int ascent;
        public int descent;
        public int bottom;
        public int leading;
    }

    public void setFlags(int flags) { this.flags = flags; }
    public void setUnderlineText(boolean underline) { setFlag(UNDERLINE_TEXT_FLAG, underline); }
    public final boolean isUnderlineText() { return (flags & UNDERLINE_TEXT_FLAG) != 0; }
    public void setStrikeThruText(boolean strike) { setFlag(STRIKE_THRU_TEXT_FLAG, strike); }
    public final boolean isStrikeThruText() { return (flags & STRIKE_THRU_TEXT_FLAG) != 0; }
    public void setFakeBoldText(boolean fakeBold) { setFlag(FAKE_BOLD_TEXT_FLAG, fakeBold); }
    public final boolean isFakeBoldText() { return (flags & FAKE_BOLD_TEXT_FLAG) != 0; }
    public void setDither(boolean dither) { setFlag(DITHER_FLAG, dither); }
    public void setFilterBitmap(boolean filter) { setFlag(FILTER_BITMAP_FLAG, filter); }
    public void setSubpixelText(boolean subpixel) {}
    public void setLinearText(boolean linear) {}
    public final boolean isAntiAlias() { return (flags & ANTI_ALIAS_FLAG) != 0; }
    private void setFlag(int f, boolean on) { flags = on ? flags | f : flags & ~f; }
    public void reset() { set(new Paint()); }
    public float getTextScaleX() { return 1f; }
    public void setTextScaleX(float scaleX) {}
    public float getTextSkewX() { return 0f; }
    public void setTextSkewX(float skewX) {}
    public float getLetterSpacing() { return 0f; }
    public void setLetterSpacing(float letterSpacing) {}
    public String getFontFeatureSettings() { return null; }
    public void setFontFeatureSettings(String settings) {}
    public String getFontVariationSettings() { return null; }
    public boolean setFontVariationSettings(String settings) { return false; }
    public java.util.Locale getTextLocale() { return java.util.Locale.getDefault(); }
    public void setTextLocale(java.util.Locale locale) {}
    public android.os.LocaleList getTextLocales() { return android.os.LocaleList.getDefault(); }
    public void setTextLocales(android.os.LocaleList locales) {}
    public boolean isElegantTextHeight() { return false; }
    public void setElegantTextHeight(boolean elegant) {}
    public ColorFilter setColorFilter(ColorFilter filter) { colorFilter = filter; return filter; }
    public ColorFilter getColorFilter() { return colorFilter; }
    public Shader setShader(Shader shader) { this.shader = shader; return shader; }
    public Shader getShader() { return shader; }
    public Xfermode setXfermode(Xfermode xfermode) {
        this.xfermode = xfermode;
        blendMode = null;
        return xfermode;
    }
    public Xfermode getXfermode() { return xfermode; }
    public void setBlendMode(BlendMode mode) {
        blendMode = mode;
        xfermode = null;
    }
    public BlendMode getBlendMode() { return blendMode; }
    public PathEffect setPathEffect(PathEffect effect) { pathEffect = effect; return effect; }
    public PathEffect getPathEffect() { return pathEffect; }
    public static final int HINTING_OFF = 0;
    public static final int HINTING_ON = 1;
    public void setHinting(int mode) { hinting = mode; }
    public int getHinting() { return hinting; }
    public final boolean isFilterBitmap() { return (flags & FILTER_BITMAP_FLAG) != 0; }
    public final boolean isDither() { return (flags & DITHER_FLAG) != 0; }
    public final boolean isSubpixelText() { return (flags & SUBPIXEL_TEXT_FLAG) != 0; }
    public final boolean isLinearText() { return (flags & LINEAR_TEXT_FLAG) != 0; }
    public boolean hasGlyph(String string) { return string != null && !string.isEmpty(); }
    public float getShadowLayerRadius() { return 0f; }
    public boolean hasShadowLayer() { return false; }

    /** @hide The Porter-Duff mode drawing composites with: from the blend mode or xfermode. */
    PorterDuff.Mode compositeMode() {
        if (blendMode != null) return blendMode.toPorterDuffMode();
        if (xfermode instanceof PorterDuffXfermode) return ((PorterDuffXfermode) xfermode).mMode;
        return PorterDuff.Mode.SRC_OVER;
    }

    /**
     * @hide The color a shape is filled with: the paint's color, through a tinting color filter
     * (SRC_IN and SRC_ATOP replace the color, keeping its alpha) or a color matrix filter.
     */
    int effectiveColor() {
        float[] matrix = colorFilter == null ? null : colorFilter.colorMatrixArray();
        if (matrix != null) return ColorMatrixPixels.apply(matrix, color);
        ColorFilter f = colorFilter instanceof BlendModeColorFilter ? ((BlendModeColorFilter) colorFilter).toPorterDuff() : colorFilter;
        if (f instanceof PorterDuffColorFilter) {
            PorterDuffColorFilter pd = (PorterDuffColorFilter) f;
            PorterDuff.Mode m = pd.getMode();
            if (m == PorterDuff.Mode.SRC_IN || m == PorterDuff.Mode.SRC_ATOP || m == PorterDuff.Mode.SRC) {
                int a = (Color.alpha(color) * Color.alpha(pd.getColor())) / 255;
                return (pd.getColor() & 0x00FFFFFF) | (a << 24);
            }
        }
        return color;
    }
    public void setShadowLayer(float radius, float dx, float dy, int shadowColor) {}
    public void clearShadowLayer() {}
    public void setARGB(int a, int r, int g, int b) { setColor((a << 24) | (r << 16) | (g << 8) | b); }
    public float descent() { FontMetrics fm = getFontMetrics(); return fm.descent; }
    public float ascent() { FontMetrics fm = getFontMetrics(); return fm.ascent; }
    public float getFontSpacing() { return getFontMetrics(null); }

    public int getFontMetricsInt(FontMetricsInt fmi) {
        FontMetrics fm = getFontMetrics();
        if (fmi != null) {
            fmi.top = (int) Math.floor(fm.top);
            fmi.ascent = Math.round(fm.ascent);
            fmi.descent = Math.round(fm.descent);
            fmi.bottom = (int) Math.ceil(fm.bottom);
            fmi.leading = Math.round(fm.leading);
        }
        return Math.round(fm.descent) - Math.round(fm.ascent) + Math.round(fm.leading);
    }

    public FontMetricsInt getFontMetricsInt() {
        FontMetricsInt fmi = new FontMetricsInt();
        getFontMetricsInt(fmi);
        return fmi;
    }

    public void getTextBounds(char[] text, int index, int count, Rect bounds) {
        getTextBounds(new String(text, index, count), 0, count, bounds);
    }

    public void getTextBounds(CharSequence text, int start, int end, Rect bounds) {
        getTextBounds(text.toString(), start, end, bounds);
    }

    public void getTextBounds(String text, int start, int end, Rect bounds) {
        FontMetrics fm = getFontMetrics();
        bounds.set(0, Math.round(fm.ascent), (int) Math.ceil(measureText(text.substring(start, end))), Math.round(fm.descent));
    }

    public int breakText(CharSequence text, int start, int end, boolean measureForwards, float maxWidth, float[] measuredWidth) {
        String s = text.subSequence(start, end).toString();
        int n = 0;
        while (n < s.length() && measureText(s.substring(0, n + 1)) <= maxWidth) n++;
        if (measuredWidth != null && measuredWidth.length > 0) measuredWidth[0] = measureText(s.substring(0, n));
        return n;
    }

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

    /** Line ends for strokes. */
    public enum Cap { BUTT, ROUND, SQUARE }

    /** Corners for strokes. */
    public enum Join { MITER, ROUND, BEVEL }

    private int color = Color.BLACK;
    private Style style = Style.FILL;
    private float strokeWidth = 0f;
    private Align textAlign = Align.LEFT;
    private Cap cap = Cap.BUTT;
    private Join join = Join.MITER;
    private float miter = 4;
    private float textSize = 12f;
    private Typeface typeface = Typeface.DEFAULT;
    private int flags;
    private ColorFilter colorFilter;
    private Shader shader;
    private Xfermode xfermode;
    private BlendMode blendMode;
    private PathEffect pathEffect;
    private int hinting = HINTING_ON;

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
    public void setStrokeCap(Cap cap) { this.cap = cap; }
    public Cap getStrokeCap() { return cap; }
    public void setStrokeJoin(Join join) { this.join = join; }
    public Join getStrokeJoin() { return join; }
    public void setStrokeMiter(float miter) { this.miter = miter; }
    public float getStrokeMiter() { return miter; }

    public Paint(Paint other) {
        set(other);
    }

    public void set(Paint other) {
        color = other.color;
        style = other.style;
        strokeWidth = other.strokeWidth;
        textAlign = other.textAlign;
        cap = other.cap;
        join = other.join;
        miter = other.miter;
        textSize = other.textSize;
        typeface = other.typeface;
        flags = other.flags;
        colorFilter = other.colorFilter;
        shader = other.shader;
        xfermode = other.xfermode;
        blendMode = other.blendMode;
        pathEffect = other.pathEffect;
        hinting = other.hinting;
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

    public float measureText(String text, int start, int end) {
        return measureText(text.substring(start, end));
    }

    public float measureText(char[] text, int index, int count) {
        return measureText(new String(text, index, count));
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
