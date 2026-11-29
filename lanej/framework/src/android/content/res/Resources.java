package android.content.res;

import android.util.DisplayMetrics;
import android.util.TypedValue;

/** Access to an APK's resources. No themes or configuration qualifiers yet (lane J2). */
public class Resources {
    /** Thrown when a resource ID does not exist. */
    public static class NotFoundException extends RuntimeException {
        public NotFoundException(String name) {
            super(name);
        }
    }

    private final AssetManager assets;
    private final DisplayMetrics metrics;

    /** @hide */
    public Resources(AssetManager assets, DisplayMetrics metrics) {
        this.assets = assets;
        this.metrics = metrics;
    }

    public final AssetManager getAssets() { return assets; }
    public DisplayMetrics getDisplayMetrics() { return metrics; }

    public void getValue(int id, TypedValue outValue, boolean resolveRefs) {
        if (!assets.getResourceValue(id, outValue, resolveRefs)) {
            throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id));
        }
    }

    public CharSequence getText(int id) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        if (value.type == TypedValue.TYPE_STRING && value.string != null) {
            return value.string;
        }
        throw new NotFoundException("String resource ID #0x" + Integer.toHexString(id));
    }

    public String getString(int id) {
        return getText(id).toString();
    }

    public String getString(int id, Object... formatArgs) {
        return String.format(getString(id), formatArgs);
    }

    public int getColor(int id) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        if (value.type >= TypedValue.TYPE_FIRST_COLOR_INT
                && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            return value.data;
        }
        throw new NotFoundException("Color resource ID #0x" + Integer.toHexString(id));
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

    public int getIdentifier(String name, String defType, String defPackage) {
        return assets.getResourceIdentifier(name, defType, defPackage);
    }

    /** Opens the compiled XML of a layout (or xml) resource. */
    public XmlResourceParser getLayout(int id) {
        TypedValue value = new TypedValue();
        getValue(id, value, true);
        if (value.type != TypedValue.TYPE_STRING || value.string == null) {
            throw new NotFoundException("Layout resource ID #0x" + Integer.toHexString(id));
        }
        return assets.openXmlResourceParser(value.string.toString());
    }

    public XmlResourceParser getXml(int id) {
        return getLayout(id);
    }

    /**
     * @hide Resolves an attribute of a compiled-XML element: references are
     * followed; false when the element does not have the attribute.
     */
    public boolean resolveAttribute(XmlResourceParser parser, int attrResId, TypedValue out) {
        if (!(parser instanceof XmlBlock.Parser)) {
            return false;
        }
        XmlBlock.Parser p = (XmlBlock.Parser) parser;
        int index = p.indexOfAttr(attrResId);
        if (index < 0) {
            return false;
        }
        out.type = p.getAttributeDataType(index);
        out.data = p.getAttributeData(index);
        out.string = p.getAttributeRawString(index);
        out.resourceId = 0;
        if (out.type == TypedValue.TYPE_REFERENCE && out.data != 0) {
            int ref = out.data;
            getValue(ref, out, true);
            out.resourceId = ref;
        }
        return true;
    }
}
