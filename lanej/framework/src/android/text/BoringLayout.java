package android.text;

import android.graphics.Paint;

/**
 * A single line of left-to-right text with no line breaks: the fast path Compose and TextView
 * take for short labels. isBoring measures the text; the layout is one line (ellipsized to the
 * given width when asked).
 */
public class BoringLayout extends Layout {
    /** Font metrics plus the text's width. */
    public static class Metrics extends Paint.FontMetricsInt {
        public int width;

        @Override
        public String toString() { return "BoringLayout.Metrics{width=" + width + "}"; }
    }

    public static Metrics isBoring(CharSequence text, TextPaint paint) { return isBoring(text, paint, null); }

    public static Metrics isBoring(CharSequence text, TextPaint paint, Metrics metrics) {
        for (int i = 0, n = text.length(); i < n; i++) {
            char c = text.charAt(i);
            if (c == '\n' || c == '\t' || (c >= 0x0590 && c <= 0x08FF) || (c >= 0xFB1D && c <= 0xFDFF)
                    || (c >= 0xFE70 && c <= 0xFEFF) || c == '‮' || c == '‫') {
                return null;  // line breaks, tabs and right-to-left text need a full layout
            }
        }
        if (text instanceof Spanned && ((Spanned) text).getSpans(0, text.length(), Object.class).length > 0) {
            // Spans may change metrics per character; StaticLayout handles them.
            if (((Spanned) text).getSpans(0, text.length(), android.text.style.MetricAffectingSpan.class).length > 0) return null;
        }
        Metrics m = metrics != null ? metrics : new Metrics();
        paint.getFontMetricsInt(m);
        m.width = (int) Math.ceil(paint.measureText(text, 0, text.length()));
        return m;
    }

    public static Metrics isBoring(CharSequence text, TextPaint paint, TextDirectionHeuristic textDir, Metrics metrics) {
        return isBoring(text, paint, metrics);
    }

    public static Metrics isBoring(CharSequence text, TextPaint paint, TextDirectionHeuristic textDir,
            boolean useFallbackLineSpacing, Metrics metrics) {
        return isBoring(text, paint, metrics);
    }

    public static BoringLayout make(CharSequence source, TextPaint paint, int outerWidth, Alignment align,
            float spacingMult, float spacingAdd, Metrics metrics, boolean includePad) {
        return new BoringLayout(source, paint, outerWidth, align, spacingMult, spacingAdd, metrics, includePad);
    }

    public static BoringLayout make(CharSequence source, TextPaint paint, int outerWidth, Alignment align,
            float spacingMult, float spacingAdd, Metrics metrics, boolean includePad, TextUtils.TruncateAt ellipsize,
            int ellipsizedWidth) {
        return new BoringLayout(source, paint, outerWidth, align, spacingMult, spacingAdd, metrics, includePad,
                ellipsize, ellipsizedWidth);
    }

    public static BoringLayout make(CharSequence source, TextPaint paint, int outerWidth, Alignment align,
            Metrics metrics, boolean includePad, TextUtils.TruncateAt ellipsize, int ellipsizedWidth,
            boolean useFallbackLineSpacing) {
        return new BoringLayout(source, paint, outerWidth, align, 1f, 0f, metrics, includePad, ellipsize,
                ellipsizedWidth);
    }

    public BoringLayout replaceOrMake(CharSequence source, TextPaint paint, int outerWidth, Alignment align,
            float spacingMult, float spacingAdd, Metrics metrics, boolean includePad) {
        return make(source, paint, outerWidth, align, spacingMult, spacingAdd, metrics, includePad);
    }

    public BoringLayout replaceOrMake(CharSequence source, TextPaint paint, int outerWidth, Alignment align,
            float spacingMult, float spacingAdd, Metrics metrics, boolean includePad, TextUtils.TruncateAt ellipsize,
            int ellipsizedWidth) {
        return make(source, paint, outerWidth, align, spacingMult, spacingAdd, metrics, includePad, ellipsize,
                ellipsizedWidth);
    }

    private final int mTextWidth;

    public BoringLayout(CharSequence source, TextPaint paint, int outerwidth, Alignment align, float spacingMult,
            float spacingAdd, Metrics metrics, boolean includePad) {
        this(source, paint, outerwidth, align, spacingMult, spacingAdd, metrics, includePad, null, outerwidth);
    }

    public BoringLayout(CharSequence source, TextPaint paint, int outerwidth, Alignment align, float spacingMult,
            float spacingAdd, Metrics metrics, boolean includePad, TextUtils.TruncateAt ellipsize, int ellipsizedWidth) {
        super(source, paint, outerwidth, align, spacingMult, spacingAdd);
        mLineStarts = new int[] {0};
        mLineEnds = new int[] {source.length()};
        mEllipsisCount = new int[] {0};
        int width = metrics != null ? metrics.width : (int) Math.ceil(paint.measureText(source, 0, source.length()));
        if (ellipsize != null && width > ellipsizedWidth && ellipsizedWidth > 0) {
            // Keep as many characters as fit with the ellipsis; the rest count as ellipsized.
            float ell = paint.measureText("…");
            int keep = source.length();
            while (keep > 0 && paint.measureText(source, 0, keep) + ell > ellipsizedWidth) keep--;
            mEllipsisCount[0] = source.length() - keep;
            width = ellipsizedWidth;
        }
        mTextWidth = width;
    }

    @Override
    public int getEllipsizedWidth() { return mTextWidth; }
}
