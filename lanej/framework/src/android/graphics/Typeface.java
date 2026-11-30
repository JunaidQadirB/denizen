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

    // ---- the app's own fonts: registered with Core Text once per file, family 3 and up

    private static final java.util.HashMap<String, Typeface> sLoaded = new java.util.HashMap<>();

    private static native int nativeRegisterFont(byte[] data);

    /**
     * @hide A font from a file's bytes; key names the file so it loads once. Bytes that are no
     * font give the default face, with a warning.
     */
    public static Typeface createFromData(String key, byte[] data) {
        synchronized (sLoaded) {
            Typeface t = sLoaded.get(key);
            if (t != null) return t;
            int family = data == null ? -1 : nativeRegisterFont(data);
            if (family < 0) {
                android.util.Log.w("Typeface", "not a font this Mac can read: " + key + "; the default face is used");
                t = DEFAULT;
            } else {
                t = new Typeface(family, 400, false);
            }
            sLoaded.put(key, t);
            return t;
        }
    }

    private static byte[] readAll(java.io.InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        return out.toByteArray();
    }

    /** A font file; a missing file throws, as on Android. */
    public static Typeface createFromFile(String path) {
        if (path == null || !new java.io.File(path).isFile()) throw new RuntimeException("Font not found " + path);
        java.io.File f = new java.io.File(path);
        // The key includes size and time: AndroidX copies each font to the same temp file name.
        String key = "file:" + f.getAbsolutePath() + ":" + f.length() + ":" + f.lastModified();
        synchronized (sLoaded) {
            if (sLoaded.containsKey(key)) return sLoaded.get(key);
        }
        try (java.io.InputStream in = new java.io.FileInputStream(f)) {
            return createFromData(key, readAll(in));
        } catch (java.io.IOException e) {
            throw new RuntimeException("Font not found " + path, e);
        }
    }

    public static Typeface createFromFile(java.io.File file) {
        return createFromFile(file == null ? null : file.getPath());
    }

    /** A font in the APK's assets; a missing one throws, as on Android. */
    public static Typeface createFromAsset(android.content.res.AssetManager mgr, String path) {
        String key = "asset:" + path;
        synchronized (sLoaded) {
            if (sLoaded.containsKey(key)) return sLoaded.get(key);
        }
        try (java.io.InputStream in = mgr.open(path)) {
            return createFromData(key, readAll(in));
        } catch (java.io.IOException e) {
            throw new RuntimeException("Font asset not found " + path);
        }
    }

    /** Typeface.Builder (API 26): a file, an asset or a file descriptor, with weight and italic. */
    public static final class Builder {
        private Typeface base;
        private RuntimeException error;
        private int weight = -1;
        private int italic = -1;
        private String fallback;

        public Builder(java.io.File path) {
            try { base = createFromFile(path); } catch (RuntimeException e) { error = e; }
        }

        public Builder(String path) {
            try { base = createFromFile(path); } catch (RuntimeException e) { error = e; }
        }

        public Builder(java.io.FileDescriptor fd) {
            try (java.io.InputStream in = new java.io.FileInputStream(fd)) {
                base = createFromData("fd:" + System.identityHashCode(fd), readAll(in));
            } catch (java.io.IOException e) {
                error = new RuntimeException(e);
            }
        }

        public Builder(android.content.res.AssetManager mgr, String path) {
            try { base = createFromAsset(mgr, path); } catch (RuntimeException e) { error = e; }
        }

        public Builder setWeight(int w) { weight = w; return this; }
        public Builder setItalic(boolean i) { italic = i ? 1 : 0; return this; }
        public Builder setTtcIndex(int index) { return this; }
        public Builder setFontVariationSettings(String settings) { return this; }
        public Builder setFallback(String familyName) { fallback = familyName; return this; }

        public Typeface build() {
            if (base == null) return fallback != null ? Typeface.create(fallback, NORMAL) : null;
            if (weight < 0 && italic < 0) return base;
            return new Typeface(base.family, weight < 0 ? base.weight : weight, italic < 0 ? base.italic : italic == 1);
        }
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
