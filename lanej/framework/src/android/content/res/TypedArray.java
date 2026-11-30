package android.content.res;

import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;

/**
 * Resolved attribute values, as Android's TypedArray: one entry per requested
 * attribute (in the order of the sorted attrs array), each already followed
 * through styles, theme attributes and references by libandroidfw's
 * ApplyStyle. Index-based getters match Android; the *Attr helpers take the
 * attribute resource ID instead and are what this framework's widgets use.
 */
public class TypedArray {
    static final int STYLE_NUM_ENTRIES = 7;
    static final int STYLE_TYPE = 0;
    static final int STYLE_DATA = 1;
    static final int STYLE_ASSET_COOKIE = 2;
    static final int STYLE_RESOURCE_ID = 3;
    static final int STYLE_DENSITY = 5;

    private final Resources resources;
    private final Resources.Theme theme;
    private final int[] attrs;
    private final int[] data;
    private final XmlBlock.Parser xml;  // for strings from the element's own pool (cookie -1)

    TypedArray(Resources resources, Resources.Theme theme, int[] attrs, int[] data,
            XmlBlock.Parser xml) {
        this.resources = resources;
        this.theme = theme;
        this.attrs = attrs;
        this.data = data;
        this.xml = xml;
    }

    public Resources getResources() { return resources; }
    public int length() { return attrs.length; }

    public int getIndexCount() {
        int n = 0;
        for (int i = 0; i < attrs.length; i++) {
            if (hasValue(i)) n++;
        }
        return n;
    }

    public int getIndex(int at) {
        int n = 0;
        for (int i = 0; i < attrs.length; i++) {
            if (hasValue(i) && n++ == at) return i;
        }
        return -1;
    }

    /** Index of an attribute resource ID in this array, or -1. */
    public int indexOfAttr(int attr) {
        int lo = 0;
        int hi = attrs.length - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (attrs[mid] < attr) lo = mid + 1;
            else if (attrs[mid] > attr) hi = mid - 1;
            else return mid;
        }
        for (int i = 0; i < attrs.length; i++) {  // apps may pass unsorted arrays
            if (attrs[i] == attr) return i;
        }
        return -1;
    }

    private int type(int index) {
        return index < 0 || index >= attrs.length ? TypedValue.TYPE_NULL
                : data[index * STYLE_NUM_ENTRIES + STYLE_TYPE];
    }

    private int raw(int index, int field) {
        return data[index * STYLE_NUM_ENTRIES + field];
    }

    public int getType(int index) { return type(index); }

    public boolean hasValue(int index) {
        return type(index) != TypedValue.TYPE_NULL;
    }

    public boolean hasValueOrEmpty(int index) {
        return hasValue(index);
    }

    public boolean getValue(int index, TypedValue out) {
        int t = type(index);
        if (t == TypedValue.TYPE_NULL) {
            return false;
        }
        out.type = t;
        out.data = raw(index, STYLE_DATA);
        out.assetCookie = raw(index, STYLE_ASSET_COOKIE);
        out.resourceId = raw(index, STYLE_RESOURCE_ID);
        out.density = raw(index, STYLE_DENSITY);
        out.string = t == TypedValue.TYPE_STRING ? loadString(index) : null;
        return true;
    }

    public TypedValue peekValue(int index) {
        TypedValue v = new TypedValue();
        return getValue(index, v) ? v : null;
    }

    private CharSequence loadString(int index) {
        int cookie = raw(index, STYLE_ASSET_COOKIE);
        int idx = raw(index, STYLE_DATA);
        if (cookie <= 0) {
            return xml != null ? xml.getPooledString(idx) : null;
        }
        return resources.getAssets().getPooledString(cookie, idx);
    }

    public CharSequence getText(int index) {
        int t = type(index);
        if (t == TypedValue.TYPE_NULL) return null;
        if (t == TypedValue.TYPE_STRING) return loadString(index);
        TypedValue v = peekValue(index);
        return v.coerceToString();
    }

    public String getString(int index) {
        CharSequence s = getText(index);
        return s == null ? null : s.toString();
    }

    public String getNonResourceString(int index) {
        return raw(index, STYLE_ASSET_COOKIE) < 0 ? getString(index) : null;
    }

    public boolean getBoolean(int index, boolean defValue) {
        int t = type(index);
        if (t >= TypedValue.TYPE_FIRST_INT && t <= TypedValue.TYPE_LAST_INT) {
            return raw(index, STYLE_DATA) != 0;
        }
        if (t == TypedValue.TYPE_STRING) {
            // As AOSP's XmlUtils.convertValueToBoolean: "true", "TRUE", "True" or a nonzero number.
            String s = getString(index);
            if (s == null) return defValue;
            if (s.equals("1") || s.equals("true") || s.equals("TRUE") || s.equals("True")) return true;
            try {
                return parseXmlInt(s) != 0;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return defValue;
    }

    public int getInt(int index, int defValue) {
        int t = type(index);
        if (t >= TypedValue.TYPE_FIRST_INT && t <= TypedValue.TYPE_LAST_INT) {
            return raw(index, STYLE_DATA);
        }
        if (t == TypedValue.TYPE_STRING) {
            String s = getString(index);
            try {
                return s == null ? defValue : parseXmlInt(s);
            } catch (NumberFormatException e) {
                return defValue;
            }
        }
        return defValue;
    }

    /** AOSP's XmlUtils.convertValueToInt: decimal, 0x/# hex, leading 0 octal, an optional minus. */
    private static int parseXmlInt(String s) {
        s = s.trim();
        int sign = 1, i = 0;
        if (s.startsWith("-")) { sign = -1; i = 1; }
        int base = 10;
        if (s.startsWith("0x", i) || s.startsWith("0X", i)) { i += 2; base = 16; }
        else if (s.startsWith("#", i)) { i += 1; base = 16; }
        else if (s.startsWith("0", i) && s.length() > i + 1) { i += 1; base = 8; }
        return (int) (Long.parseLong(s.substring(i), base) * sign);
    }

    public int getInteger(int index, int defValue) {
        return getInt(index, defValue);
    }

    public float getFloat(int index, float defValue) {
        int t = type(index);
        if (t == TypedValue.TYPE_FLOAT) {
            return Float.intBitsToFloat(raw(index, STYLE_DATA));
        }
        if (t >= TypedValue.TYPE_FIRST_INT && t <= TypedValue.TYPE_LAST_INT) {
            return raw(index, STYLE_DATA);
        }
        if (t == TypedValue.TYPE_STRING) {
            String s = getString(index);
            try {
                return s == null ? defValue : Float.parseFloat(s);
            } catch (NumberFormatException e) {
                return defValue;
            }
        }
        return defValue;
    }

    public int getColor(int index, int defValue) {
        int t = type(index);
        if (t >= TypedValue.TYPE_FIRST_INT && t <= TypedValue.TYPE_LAST_INT) {
            return raw(index, STYLE_DATA);
        }
        if (t == TypedValue.TYPE_STRING) {
            ColorStateList csl = getColorStateList(index);
            return csl != null ? csl.getDefaultColor() : defValue;
        }
        return defValue;
    }

    public ColorStateList getColorStateList(int index) {
        TypedValue v = peekValue(index);
        if (v == null) return null;
        return resources.loadColorStateList(v, theme);
    }

    public float getDimension(int index, float defValue) {
        if (type(index) == TypedValue.TYPE_DIMENSION) {
            return TypedValue.complexToDimension(raw(index, STYLE_DATA), metrics());
        }
        return defValue;
    }

    public int getDimensionPixelOffset(int index, int defValue) {
        if (type(index) == TypedValue.TYPE_DIMENSION) {
            return (int) TypedValue.complexToDimension(raw(index, STYLE_DATA), metrics());
        }
        return defValue;
    }

    public int getDimensionPixelSize(int index, int defValue) {
        if (type(index) == TypedValue.TYPE_DIMENSION) {
            return TypedValue.complexToDimensionPixelSize(raw(index, STYLE_DATA), metrics());
        }
        return defValue;
    }

    /** layout_width/height: an int (match_parent, wrap_content) or a dimension. */
    public int getLayoutDimension(int index, int defValue) {
        int t = type(index);
        if (t >= TypedValue.TYPE_FIRST_INT && t <= TypedValue.TYPE_LAST_INT) {
            return raw(index, STYLE_DATA);
        }
        if (t == TypedValue.TYPE_DIMENSION) {
            return TypedValue.complexToDimensionPixelSize(raw(index, STYLE_DATA), metrics());
        }
        return defValue;
    }

    public int getLayoutDimension(int index, String name) {
        return getLayoutDimension(index, 0);
    }

    public float getFraction(int index, int base, int pbase, float defValue) {
        return type(index) == TypedValue.TYPE_FRACTION
                ? TypedValue.complexToFraction(raw(index, STYLE_DATA), base, pbase) : defValue;
    }

    public int getResourceId(int index, int defValue) {
        int id = hasValue(index) ? raw(index, STYLE_RESOURCE_ID) : 0;
        return id != 0 ? id : defValue;
    }

    public Drawable getDrawable(int index) {
        TypedValue v = peekValue(index);
        if (v == null) return null;
        return resources.loadDrawable(v, theme);
    }

    public CharSequence[] getTextArray(int index) {
        int id = getResourceId(index, 0);
        return id == 0 ? null : resources.getTextArray(id);
    }

    public void recycle() {}

    public String getPositionDescription() { return xml != null ? xml.getPositionDescription() : "<internal>"; }
    public int getChangingConfigurations() { return 0; }

    // ---- by attribute ID (this framework's widgets)

    public boolean hasAttr(int attr) { return hasValue(indexOfAttr(attr)); }
    public CharSequence getTextAttr(int attr) { return getText(indexOfAttr(attr)); }
    public String getStringAttr(int attr) { return getString(indexOfAttr(attr)); }
    public boolean getBooleanAttr(int attr, boolean def) { return getBoolean(indexOfAttr(attr), def); }
    public int getIntAttr(int attr, int def) { return getInt(indexOfAttr(attr), def); }
    public float getFloatAttr(int attr, float def) { return getFloat(indexOfAttr(attr), def); }
    public int getColorAttr(int attr, int def) { return getColor(indexOfAttr(attr), def); }
    public ColorStateList getColorStateListAttr(int attr) { return getColorStateList(indexOfAttr(attr)); }
    public float getDimensionAttr(int attr, float def) { return getDimension(indexOfAttr(attr), def); }
    public int getDimensionPixelSizeAttr(int attr, int def) { return getDimensionPixelSize(indexOfAttr(attr), def); }
    public int getLayoutDimensionAttr(int attr, int def) { return getLayoutDimension(indexOfAttr(attr), def); }
    public int getResourceIdAttr(int attr, int def) { return getResourceId(indexOfAttr(attr), def); }
    public Drawable getDrawableAttr(int attr) { return getDrawable(indexOfAttr(attr)); }

    private DisplayMetrics metrics() { return resources.getDisplayMetrics(); }
}
