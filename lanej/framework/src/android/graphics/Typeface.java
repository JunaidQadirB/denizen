package android.graphics;

/**
 * A font: a family (sans-serif, serif or monospace), a weight and italic.
 * The macOS backend maps sans-serif onto the system UI font, serif onto New
 * York and monospace onto SF Mono.
 */
public class Typeface {
    public static final int NORMAL = 0;
    public static final int BOLD = 1;
    public static final int ITALIC = 2;
    public static final int BOLD_ITALIC = 3;

    static final int FAMILY_SANS = 0;
    static final int FAMILY_SERIF = 1;
    static final int FAMILY_MONO = 2;

    public static final Typeface DEFAULT = new Typeface(FAMILY_SANS, 400, false);
    public static final Typeface DEFAULT_BOLD = new Typeface(FAMILY_SANS, 700, false);
    public static final Typeface SANS_SERIF = DEFAULT;
    public static final Typeface SERIF = new Typeface(FAMILY_SERIF, 400, false);
    public static final Typeface MONOSPACE = new Typeface(FAMILY_MONO, 400, false);

    private final int family;
    private final int weight;
    private final boolean italic;

    private Typeface(int family, int weight, boolean italic) {
        this.family = family;
        this.weight = weight;
        this.italic = italic;
    }

    /** NORMAL, BOLD, ITALIC or BOLD_ITALIC (weights from 600 count as bold). */
    public int getStyle() {
        return (weight >= 600 ? BOLD : 0) | (italic ? ITALIC : 0);
    }

    public final boolean isBold() { return weight >= 600; }
    public final boolean isItalic() { return italic; }
    public int getWeight() { return weight; }

    /**
     * @hide The launcher's font key: bits 0-1 the style, bits 4-7 weight/100,
     * bits 8-9 the family.
     */
    public int nativeKey() {
        return (italic ? ITALIC : 0) | ((weight / 100) << 4) | (family << 8);
    }

    public static Typeface defaultFromStyle(int style) {
        return create(DEFAULT, style);
    }

    public static Typeface create(Typeface family, int style) {
        Typeface base = family == null ? DEFAULT : family;
        int w = (style & BOLD) != 0 ? Math.max(700, base.weight) : base.weight;
        return new Typeface(base.family, w, (style & ITALIC) != 0 || base.italic);
    }

    public static Typeface create(Typeface family, int weight, boolean italic) {
        return new Typeface(family == null ? FAMILY_SANS : family.family, weight, italic);
    }

    /** Android's font family names: sans-serif[-light|-medium|-black|-condensed], serif, monospace. */
    /**
     * A font file. Custom font files are not loaded yet: an existing file
     * gives the default face (with a warning), a missing one throws as on Android.
     */
    public static Typeface createFromFile(String path) {
        if (path == null || !new java.io.File(path).isFile()) throw new RuntimeException("Font not found " + path);
        android.util.Log.w("Typeface", "custom font " + path + " is drawn in the default face");
        return DEFAULT;
    }

    public static Typeface createFromFile(java.io.File file) {
        return createFromFile(file == null ? null : file.getPath());
    }

    public static Typeface create(String familyName, int style) {
        return create(familyFor(familyName), style);
    }

    /** @hide */
    public static Typeface familyFor(String name) {
        if (name == null) return DEFAULT;
        String n = name.toLowerCase(java.util.Locale.ROOT);
        if (n.contains("mono") || n.equals("courier")) return MONOSPACE;
        if (n.startsWith("serif") || n.contains("georgia")) return SERIF;
        if (n.endsWith("-thin")) return new Typeface(FAMILY_SANS, 100, false);
        if (n.endsWith("-light")) return new Typeface(FAMILY_SANS, 300, false);
        if (n.endsWith("-medium")) return new Typeface(FAMILY_SANS, 500, false);
        if (n.endsWith("-black")) return new Typeface(FAMILY_SANS, 900, false);
        return DEFAULT;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Typeface && ((Typeface) o).nativeKey() == nativeKey();
    }

    @Override
    public int hashCode() { return nativeKey(); }
}
