package android.graphics;

/** Typeface styles; the macOS backend maps them onto the system UI font. */
public class Typeface {
    public static final int NORMAL = 0;
    public static final int BOLD = 1;
    public static final int ITALIC = 2;
    public static final int BOLD_ITALIC = 3;

    public static final Typeface DEFAULT = new Typeface(NORMAL);
    public static final Typeface DEFAULT_BOLD = new Typeface(BOLD);

    private final int style;

    private Typeface(int style) {
        this.style = style;
    }

    public int getStyle() { return style; }

    public static Typeface defaultFromStyle(int style) {
        return (style & BOLD) != 0 ? DEFAULT_BOLD : DEFAULT;
    }
}
