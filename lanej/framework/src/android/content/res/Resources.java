package android.content.res;

import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Access to the app's and the framework's resources: values, arrays, layouts,
 * drawables and color state lists, styled through Themes (libandroidfw's
 * Theme and ApplyStyle do the resolution).
 */
public class Resources {
    /** Thrown when a resource ID does not exist. */
    public static class NotFoundException extends RuntimeException {
        public NotFoundException() {
            super();
        }

        public NotFoundException(String name) {
            super(name);
        }

        public NotFoundException(String name, Exception cause) {
            super(name, cause);
        }
    }

    /** A set of attribute values applied from styles; one per Context. */
    public final class Theme {
        private final long nativeTheme;

        Theme() {
            nativeTheme = assets.newTheme();
        }

        public void applyStyle(int resId, boolean force) {
            AssetManager.themeApplyStyle(nativeTheme, resId, force);
        }

        public void setTo(Theme other) {
            AssetManager.themeCopy(nativeTheme, other.nativeTheme);
        }

        public Resources getResources() {
            return Resources.this;
        }

        /** Re-resolves the theme after a configuration change; ours never goes stale. */
        public void rebase() {}

        public int getChangingConfigurations() { return 0; }

        public TypedArray obtainStyledAttributes(int[] attrs) {
            return obtainStyledAttributes(null, attrs, 0, 0);
        }

        public TypedArray obtainStyledAttributes(int resId, int[] attrs) {
            return obtainStyledAttributes(null, attrs, 0, resId);
        }

        public TypedArray obtainStyledAttributes(AttributeSet set, int[] attrs, int defStyleAttr,
                int defStyleRes) {
            XmlBlock.Parser parser = set instanceof XmlBlock.Parser ? (XmlBlock.Parser) set : null;
            int[] data = new int[attrs.length * TypedArray.STYLE_NUM_ENTRIES];
            int[] indices = new int[attrs.length + 1];
            AssetManager.applyStyle(nativeTheme, parser != null ? parser.nativeParser() : 0,
                    defStyleAttr, defStyleRes, attrs, data, indices);
            return new TypedArray(Resources.this, this, attrs, data, parser);
        }

        public boolean resolveAttribute(int resid, TypedValue outValue, boolean resolveRefs) {
            return assets.themeGetAttribute(nativeTheme, resid, outValue, resolveRefs);
        }
    }

    private final AssetManager assets;
    private final DisplayMetrics metrics;
    private final Map<Long, Drawable.ConstantState> drawableCache = new HashMap<>();
    private final Configuration configuration = new Configuration();

    public Configuration getConfiguration() { return configuration; }

    /** Configuration and metrics are fixed while an app runs here; the new values are recorded. */
    @Deprecated
    public void updateConfiguration(Configuration config, DisplayMetrics metrics) {
        if (config != null) configuration.setTo(config);
        if (metrics != null && metrics != this.metrics) this.metrics.setTo(metrics);
    }

    public static Resources getSystem() {
        return sSystem;
    }

    private static Resources sSystem;

    /** @hide */
    public Resources(AssetManager assets, DisplayMetrics metrics) {
        this.assets = assets;
        this.metrics = metrics;
        if (sSystem == null) sSystem = this;
    }

    /** Resources over the same assets (AndroidX's ResourcesWrapper subclasses this). */
    public Resources(AssetManager assets, DisplayMetrics metrics, Configuration config) {
        this.assets = assets;
        this.metrics = metrics;
        if (config != null) configuration.setTo(config);
    }

    public final AssetManager getAssets() { return assets; }
    public DisplayMetrics getDisplayMetrics() { return metrics; }

    public final Theme newTheme() {
        return new Theme();
    }

    public void getValue(int id, TypedValue outValue, boolean resolveRefs) {
        if (!assets.getResourceValue(id, outValue, resolveRefs)) {
            throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id));
        }
    }

    public TypedArray obtainAttributes(AttributeSet set, int[] attrs) {
        return obtainAttributes(null, set, attrs);
    }

    /** The element's attributes resolved against theme (or without one when theme is null). */
    TypedArray obtainAttributes(Theme theme, AttributeSet set, int[] attrs) {
        if (theme != null) {
            return theme.obtainStyledAttributes(set, attrs, 0, 0);
        }
        XmlBlock.Parser parser = (XmlBlock.Parser) set;
        int[] data = new int[attrs.length * TypedArray.STYLE_NUM_ENTRIES];
        int[] indices = new int[attrs.length + 1];
        assets.retrieveAttributes(parser.nativeParser(), attrs, data, indices);
        return new TypedArray(this, null, attrs, data, parser);
    }

    public CharSequence getText(int id) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        if (value.type == TypedValue.TYPE_STRING && value.string != null) {
            return value.string;
        }
        throw new NotFoundException("String resource ID #0x" + Integer.toHexString(id));
    }

    public CharSequence getText(int id, CharSequence def) {
        TypedValue value = new TypedValue();
        if (assets.getResourceValue(id, value, true) && value.string != null) {
            return value.string;
        }
        return def;
    }

    public String getString(int id) {
        return getText(id).toString();
    }

    // ^attr-private/quantity keys of a <plurals> bag.
    private static final int QUANTITY_OTHER = 0x01000004;
    private static final int QUANTITY_ZERO = 0x01000005;
    private static final int QUANTITY_ONE = 0x01000006;

    /**
     * A plurals string for a quantity. The choice follows English rules ("one" for 1, else
     * "other"), which also covers languages without a separate singular; zero/two/few/many
     * aren't distinguished yet.
     */
    public CharSequence getQuantityText(int id, int quantity) {
        TypedValue[] values = assets.getArrayValues(id);
        int[] keys = assets.getBagKeys(id);
        if (values == null || keys == null) {
            throw new NotFoundException("Plural resource ID #0x" + Integer.toHexString(id));
        }
        int want = quantity == 1 ? QUANTITY_ONE : QUANTITY_OTHER;
        CharSequence other = null;
        for (int i = 0; i < keys.length && i < values.length; i++) {
            CharSequence s = values[i].string;
            if (keys[i] == want && s != null) return s;
            if (keys[i] == QUANTITY_OTHER) other = s;
        }
        if (other != null) return other;
        for (TypedValue v : values) if (v.string != null) return v.string;
        throw new NotFoundException("Plural resource ID #0x" + Integer.toHexString(id) + " quantity=" + quantity);
    }

    public String getQuantityString(int id, int quantity) {
        return getQuantityText(id, quantity).toString();
    }

    public String getQuantityString(int id, int quantity, Object... formatArgs) {
        return String.format(getQuantityString(id, quantity), formatArgs);
    }

    public String getString(int id, Object... formatArgs) {
        return String.format(getString(id), formatArgs);
    }

    public CharSequence[] getTextArray(int id) {
        TypedValue[] values = assets.getArrayValues(id);
        if (values == null) {
            throw new NotFoundException("Array resource ID #0x" + Integer.toHexString(id));
        }
        CharSequence[] out = new CharSequence[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = values[i].coerceToString();
        }
        return out;
    }

    public String[] getStringArray(int id) {
        CharSequence[] text = getTextArray(id);
        String[] out = new String[text.length];
        for (int i = 0; i < text.length; i++) {
            out[i] = text[i] == null ? null : text[i].toString();
        }
        return out;
    }

    /** An array resource as a TypedArray (one entry per item, each already resolved). */
    public TypedArray obtainTypedArray(int id) {
        TypedValue[] values = assets.getArrayValues(id);
        if (values == null) {
            throw new NotFoundException("Array resource ID #0x" + Integer.toHexString(id));
        }
        int[] attrs = new int[values.length];
        int[] data = new int[values.length * TypedArray.STYLE_NUM_ENTRIES];
        for (int i = 0; i < values.length; i++) {
            attrs[i] = i;
            int o = i * TypedArray.STYLE_NUM_ENTRIES;
            data[o] = values[i].type;
            data[o + 1] = values[i].data;
            data[o + 2] = values[i].assetCookie;
            data[o + 3] = values[i].resourceId;
        }
        return new TypedArray(this, null, attrs, data, null);
    }

    public int[] getIntArray(int id) {
        TypedValue[] values = assets.getArrayValues(id);
        if (values == null) {
            throw new NotFoundException("Array resource ID #0x" + Integer.toHexString(id));
        }
        int[] out = new int[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = values[i].data;
        }
        return out;
    }

    public int getColor(int id) {
        return getColor(id, null);
    }

    public int getColor(int id, Theme theme) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        if (value.type >= TypedValue.TYPE_FIRST_INT && value.type <= TypedValue.TYPE_LAST_INT) {
            return value.data;
        }
        ColorStateList csl = loadColorStateList(value, theme);
        if (csl != null) {
            return csl.getDefaultColor();
        }
        throw new NotFoundException("Color resource ID #0x" + Integer.toHexString(id));
    }

    public ColorStateList getColorStateList(int id) {
        return getColorStateList(id, null);
    }

    public ColorStateList getColorStateList(int id, Theme theme) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        ColorStateList csl = loadColorStateList(value, theme);
        if (csl == null) {
            throw new NotFoundException("Color resource ID #0x" + Integer.toHexString(id));
        }
        return csl;
    }

    public float getDimension(int id) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        if (value.type == TypedValue.TYPE_DIMENSION) {
            return TypedValue.complexToDimension(value.data, metrics);
        }
        throw new NotFoundException("Dimension resource ID #0x" + Integer.toHexString(id));
    }

    public int getDimensionPixelSize(int id) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        if (value.type == TypedValue.TYPE_DIMENSION) {
            return TypedValue.complexToDimensionPixelSize(value.data, metrics);
        }
        throw new NotFoundException("Dimension resource ID #0x" + Integer.toHexString(id));
    }

    public int getDimensionPixelOffset(int id) {
        return (int) getDimension(id);
    }

    public int getInteger(int id) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        if (value.type >= TypedValue.TYPE_FIRST_INT && value.type <= TypedValue.TYPE_LAST_INT) {
            return value.data;
        }
        throw new NotFoundException("Integer resource ID #0x" + Integer.toHexString(id));
    }

    public boolean getBoolean(int id) {
        return getInteger(id) != 0;
    }

    public Drawable getDrawable(int id) {
        return getDrawable(id, null);
    }

    public Drawable getDrawable(int id, Theme theme) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        Drawable d = loadDrawable(value, theme);
        if (d == null) {
            throw new NotFoundException("Drawable resource ID #0x" + Integer.toHexString(id));
        }
        return d;
    }

    /** The drawable as resolved for the display's density (another density's variant is not picked). */
    public Drawable getDrawableForDensity(int id, int density) { return getDrawable(id, null); }
    public Drawable getDrawableForDensity(int id, int density, Theme theme) { return getDrawable(id, theme); }

    public int getIdentifier(String name, String defType, String defPackage) {
        return assets.getResourceIdentifier(name, defType, defPackage);
    }

    public String getResourceName(int resid) {
        String name = assets.getResourceName(resid);
        if (name == null) {
            throw new NotFoundException("Unable to find resource ID #0x" + Integer.toHexString(resid));
        }
        return name;
    }

    public String getResourceEntryName(int resid) {
        String name = getResourceName(resid);
        return name.substring(name.lastIndexOf('/') + 1);
    }

    /** "drawable", "string", ...: the middle part of "package:type/entry". */
    public String getResourceTypeName(int resid) {
        String name = getResourceName(resid);
        int colon = name.indexOf(':');
        int slash = name.indexOf('/', colon + 1);
        return name.substring(colon + 1, slash < 0 ? name.length() : slash);
    }

    public String getResourcePackageName(int resid) {
        String name = getResourceName(resid);
        int colon = name.indexOf(':');
        return colon < 0 ? "" : name.substring(0, colon);
    }

    /**
     * A font resource: a font file (res/font/x.ttf) or a font-family XML, whose first font
     * with a matching weight and style (or simply the first) is loaded.
     */
    public android.graphics.Typeface getFont(int id) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        if (value.type != TypedValue.TYPE_STRING || value.string == null) {
            throw new NotFoundException("Font resource ID #0x" + Integer.toHexString(id));
        }
        String file = value.string.toString();
        if (file.endsWith(".xml")) {
            try (XmlResourceParser p = assets.openXmlBlock(value.assetCookie, file)) {
                int type;
                while ((type = p.next()) != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                    if (type != org.xmlpull.v1.XmlPullParser.START_TAG || !"font".equals(p.getName())) continue;
                    for (int i = 0; i < p.getAttributeCount(); i++) {
                        if ("font".equals(p.getAttributeName(i))) {
                            int ref = p.getAttributeResourceValue(i, 0);
                            if (ref != 0 && ref != id) return getFont(ref);
                        }
                    }
                }
            } catch (NotFoundException e) {
                throw e;
            } catch (Exception e) {
                throw new NotFoundException("Font resource ID #0x" + Integer.toHexString(id), e);
            }
            // A downloadable font (a provider query): not available here; the default face.
            return android.graphics.Typeface.DEFAULT;
        }
        return android.graphics.Typeface.createFromData(file, assets.readFile(value.assetCookie, file));
    }

    public InputStream openRawResource(int id) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        if (value.type != TypedValue.TYPE_STRING || value.string == null) {
            throw new NotFoundException("Raw resource ID #0x" + Integer.toHexString(id));
        }
        return new ByteArrayInputStream(assets.readFile(value.assetCookie, value.string.toString()));
    }

    /**
     * A descriptor for a raw resource (res/raw/x.ogg), for MediaPlayer and SoundPool. Android
     * gives the APK's descriptor at the file's offset; here the file is copied out to a temporary
     * file (AssetManager.openNonAssetFd), which also serves a compressed one.
     */
    public AssetFileDescriptor openRawResourceFd(int id) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        if (value.type != TypedValue.TYPE_STRING || value.string == null) {
            throw new NotFoundException("Raw resource ID #0x" + Integer.toHexString(id));
        }
        String file = value.string.toString();
        try {
            return assets.openNonAssetFd(file);
        } catch (java.io.IOException notStored) {
            // Compressed, or in the framework's resources: copy the bytes out.
            try {
                java.io.File tmp = java.io.File.createTempFile("raw", null);
                try {
                    try (java.io.OutputStream out = new java.io.FileOutputStream(tmp)) {
                        out.write(assets.readFile(value.assetCookie, file));
                    }
                    android.os.ParcelFileDescriptor pfd =
                            android.os.ParcelFileDescriptor.open(tmp, android.os.ParcelFileDescriptor.MODE_READ_ONLY);
                    return new AssetFileDescriptor(pfd, 0, tmp.length());
                } finally {
                    tmp.delete();  // an open descriptor keeps the data
                }
            } catch (java.io.IOException e) {
                NotFoundException nf = new NotFoundException("Raw resource ID #0x" + Integer.toHexString(id));
                nf.initCause(e);
                throw nf;
            }
        }
    }

    /** Opens the compiled XML of a layout (or xml) resource. */
    public XmlResourceParser getLayout(int id) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        if (value.type != TypedValue.TYPE_STRING || value.string == null) {
            throw new NotFoundException("Layout resource ID #0x" + Integer.toHexString(id));
        }
        return assets.openXmlBlock(value.assetCookie, value.string.toString());
    }

    public XmlResourceParser getXml(int id) {
        return getLayout(id);
    }

    public XmlResourceParser getAnimation(int id) {
        return getLayout(id);
    }

    // ---- loading of file-backed values (drawables, color state lists)

    /** @hide A drawable from a resolved value: a color or a file (.xml / .png). */
    public Drawable loadDrawable(TypedValue value, Theme theme) {
        if (value.type >= TypedValue.TYPE_FIRST_COLOR_INT
                && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            return new android.graphics.drawable.ColorDrawable(value.data);
        }
        if (value.type != TypedValue.TYPE_STRING || value.string == null) {
            return null;
        }
        String file = value.string.toString();
        try {
            if (file.endsWith(".xml")) {
                XmlResourceParser parser = assets.openXmlBlock(value.assetCookie, file);
                try {
                    return Drawable.createFromXml(this, parser, theme);
                } finally {
                    parser.close();
                }
            }
            long key = ((long) value.assetCookie << 32) | (value.resourceId & 0xffffffffL);
            Drawable.ConstantState cached = value.resourceId != 0 ? drawableCache.get(key) : null;
            if (cached != null) {
                return cached.newDrawable(this);
            }
            byte[] bytes = assets.readFile(value.assetCookie, file);
            Drawable d = Drawable.createFromImageBytes(this, bytes, value.density);
            if (d != null && value.resourceId != 0 && d.getConstantState() != null) {
                drawableCache.put(key, d.getConstantState());
            }
            return d;
        } catch (Exception e) {
            throw new NotFoundException("File " + file + " from drawable resource ID #0x"
                    + Integer.toHexString(value.resourceId), e);
        }
    }

    /** @hide A color state list from a resolved value: a color or a <selector> file. */
    public ColorStateList loadColorStateList(TypedValue value, Theme theme) {
        if (value.type >= TypedValue.TYPE_FIRST_INT && value.type <= TypedValue.TYPE_LAST_INT) {
            return ColorStateList.valueOf(value.data);
        }
        if (value.type != TypedValue.TYPE_STRING || value.string == null
                || !value.string.toString().endsWith(".xml")) {
            return null;
        }
        XmlResourceParser parser = assets.openXmlBlock(value.assetCookie, value.string.toString());
        try {
            return ColorStateList.inflate(this, parser, theme);
        } catch (Exception e) {
            throw new NotFoundException("Color state list " + value.string, e);
        } finally {
            parser.close();
        }
    }
}
