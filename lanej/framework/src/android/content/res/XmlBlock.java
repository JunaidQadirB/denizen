package android.content.res;

import java.io.InputStream;
import java.io.Reader;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * Compiled XML from an APK (AndroidManifest.xml, res/layout/*.xml), parsed by
 * libandroidfw's ResXMLParser through the launcher's natives.
 */
final class XmlBlock {
    // ResXMLParser::event_code_t
    private static final int RES_BAD_DOCUMENT = -1;
    private static final int RES_START_DOCUMENT = 0;
    private static final int RES_END_DOCUMENT = 1;
    private static final int RES_START_NAMESPACE = 0x100;
    private static final int RES_END_NAMESPACE = 0x101;
    private static final int RES_START_TAG = 0x102;
    private static final int RES_END_TAG = 0x103;
    private static final int RES_TEXT = 0x104;

    static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
    static final String RES_AUTO_NS = "http://schemas.android.com/apk/res-auto";

    private XmlBlock() {}

    /** Opens a compiled XML file of the APK; null if it does not exist. */
    static Parser open(AssetManager assets, int cookie, String path) {
        long tree = nativeOpenXmlTree(assets.nativePtr(), cookie, path);
        if (tree == 0) {
            return null;
        }
        return new Parser(assets, tree, path);
    }

    static final class Parser implements XmlResourceParser {
        private final AssetManager assets;
        private final String path;
        private long tree;
        private long parser;
        private int event = START_DOCUMENT;
        private int depth;
        private boolean pendingEndAfterStart;

        Parser(AssetManager assets, long tree, String path) {
            this.assets = assets;
            this.tree = tree;
            this.path = path;
            this.parser = nativeCreateParser(tree);
        }

        private void checkOpen() {
            if (parser == 0) {
                throw new IllegalStateException("XmlResourceParser is closed: " + path);
            }
        }

        @Override
        public void close() {
            if (parser != 0) {
                nativeDestroyParser(parser);
                parser = 0;
            }
            if (tree != 0) {
                nativeDestroyTree(tree);
                tree = 0;
            }
        }

        @Override
        public int next() throws XmlPullParserException {
            checkOpen();
            if (event == END_DOCUMENT) {
                return END_DOCUMENT;
            }
            if (event == END_TAG) {
                depth--;
            }
            while (true) {
                int code = nativeNext(parser);
                switch (code) {
                    case RES_START_NAMESPACE:
                    case RES_END_NAMESPACE:
                        continue;  // Namespaces are resolved through attribute resource IDs.
                    case RES_START_TAG:
                        depth++;
                        return event = START_TAG;
                    case RES_END_TAG:
                        return event = END_TAG;
                    case RES_TEXT:
                        return event = TEXT;
                    case RES_END_DOCUMENT:
                        return event = END_DOCUMENT;
                    case RES_START_DOCUMENT:
                        continue;
                    case RES_BAD_DOCUMENT:
                    default:
                        throw new XmlPullParserException("Corrupt XML binary file " + path
                                + " (event " + code + ")");
                }
            }
        }

        @Override
        public int nextToken() throws XmlPullParserException {
            return next();
        }

        @Override
        public int nextTag() throws XmlPullParserException {
            int type = next();
            if (type == TEXT && isWhitespace()) {
                type = next();
            }
            if (type != START_TAG && type != END_TAG) {
                throw new XmlPullParserException("Expected start or end tag at "
                        + getPositionDescription());
            }
            return type;
        }

        @Override
        public String nextText() throws XmlPullParserException {
            if (event != START_TAG) {
                throw new XmlPullParserException("Precondition: START_TAG at "
                        + getPositionDescription());
            }
            int type = next();
            if (type == TEXT) {
                String text = getText();
                if (next() != END_TAG) {
                    throw new XmlPullParserException("Expected END_TAG at " + getPositionDescription());
                }
                return text;
            }
            if (type == END_TAG) {
                return "";
            }
            throw new XmlPullParserException("Expected TEXT at " + getPositionDescription());
        }

        @Override
        public void require(int type, String namespace, String name) throws XmlPullParserException {
            if (type != event || (name != null && !name.equals(getName()))) {
                throw new XmlPullParserException("Expected " + TYPES[type] + " " + name
                        + " at " + getPositionDescription());
            }
        }

        @Override public int getEventType() { return event; }
        @Override public int getDepth() { return depth; }

        @Override
        public String getName() {
            checkOpen();
            return (event == START_TAG || event == END_TAG) ? nativeGetName(parser) : null;
        }

        @Override
        public String getText() {
            checkOpen();
            return event == TEXT ? nativeGetText(parser) : null;
        }

        @Override
        public char[] getTextCharacters(int[] holderForStartAndLength) {
            String text = getText();
            if (text == null) {
                return null;
            }
            holderForStartAndLength[0] = 0;
            holderForStartAndLength[1] = text.length();
            return text.toCharArray();
        }

        @Override
        public boolean isWhitespace() {
            String text = getText();
            return text != null && text.trim().isEmpty();
        }

        @Override public int getLineNumber() { return parser == 0 ? -1 : nativeGetLineNumber(parser); }
        @Override public int getColumnNumber() { return -1; }

        @Override
        public String getPositionDescription() {
            return "Binary XML file " + path + " line #" + getLineNumber();
        }

        @Override public String getNamespace() { return ""; }
        @Override public String getNamespace(String prefix) { return null; }
        @Override public String getPrefix() { return null; }
        @Override public int getNamespaceCount(int depth) { return 0; }
        @Override public String getNamespacePrefix(int pos) { return null; }
        @Override public String getNamespaceUri(int pos) { return null; }
        @Override public boolean isEmptyElementTag() { return false; }
        @Override public String getInputEncoding() { return null; }
        @Override public boolean getFeature(String name) { return false; }
        @Override public Object getProperty(String name) { return null; }

        @Override
        public void setFeature(String name, boolean state) throws XmlPullParserException {
            throw new XmlPullParserException("Compiled XML has fixed features");
        }

        @Override
        public void setProperty(String name, Object value) throws XmlPullParserException {
            throw new XmlPullParserException("Compiled XML has fixed properties");
        }

        @Override
        public void setInput(Reader in) throws XmlPullParserException {
            throw new XmlPullParserException("Compiled XML parsers are opened by AssetManager");
        }

        @Override
        public void setInput(InputStream inputStream, String inputEncoding)
                throws XmlPullParserException {
            throw new XmlPullParserException("Compiled XML parsers are opened by AssetManager");
        }

        @Override
        public void defineEntityReplacementText(String entityName, String replacementText)
                throws XmlPullParserException {
            throw new XmlPullParserException("Compiled XML has no entities");
        }

        // ---- attributes (valid on START_TAG)

        @Override
        public int getAttributeCount() {
            checkOpen();
            return event == START_TAG ? nativeGetAttributeCount(parser) : -1;
        }

        @Override
        public String getAttributeName(int index) {
            checkOpen();
            return nativeGetAttributeName(parser, index);
        }

        @Override
        public String getAttributeNamespace(int index) {
            int res = getAttributeNameResource(index);
            return (res >>> 24) == 0x01 ? ANDROID_NS : res != 0 ? RES_AUTO_NS : "";
        }

        @Override public String getAttributePrefix(int index) { return null; }
        @Override public String getAttributeType(int index) { return "CDATA"; }
        @Override public boolean isAttributeDefault(int index) { return false; }

        @Override
        public int getAttributeNameResource(int index) {
            checkOpen();
            return nativeGetAttributeNameResource(parser, index);
        }

        int getAttributeDataType(int index) {
            checkOpen();
            return nativeGetAttributeDataType(parser, index);
        }

        int getAttributeData(int index) {
            checkOpen();
            return nativeGetAttributeData(parser, index);
        }

        /** The raw string of an attribute, or null when its value is not a string. */
        String getAttributeRawString(int index) {
            checkOpen();
            return nativeGetAttributeString(parser, index);
        }

        @Override
        public String getAttributeValue(int index) {
            String raw = getAttributeRawString(index);
            if (raw != null) {
                return raw;
            }
            android.util.TypedValue value = new android.util.TypedValue();
            value.type = getAttributeDataType(index);
            value.data = getAttributeData(index);
            if (value.type == android.util.TypedValue.TYPE_REFERENCE) {
                return "@" + value.data;
            }
            CharSequence s = value.coerceToString();
            return s == null ? null : s.toString();
        }

        @Override
        public String getAttributeValue(String namespace, String name) {
            int index = indexOf(namespace, name);
            return index < 0 ? null : getAttributeValue(index);
        }

        int indexOf(String namespace, String name) {
            int count = getAttributeCount();
            for (int i = 0; i < count; i++) {
                if (name.equals(getAttributeName(i))
                        && (namespace == null || namespace.equals(getAttributeNamespace(i)))) {
                    return i;
                }
            }
            return -1;
        }

        /** Index of the attribute whose name is the given attr resource ID, or -1. */
        int indexOfAttr(int attrResId) {
            int count = getAttributeCount();
            for (int i = 0; i < count; i++) {
                if (getAttributeNameResource(i) == attrResId) {
                    return i;
                }
            }
            return -1;
        }

        @Override
        public int getAttributeResourceValue(int index, int defaultValue) {
            return getAttributeDataType(index) == android.util.TypedValue.TYPE_REFERENCE
                    ? getAttributeData(index) : defaultValue;
        }

        @Override
        public int getAttributeIntValue(int index, int defaultValue) {
            int type = getAttributeDataType(index);
            return (type >= android.util.TypedValue.TYPE_FIRST_INT
                    && type <= android.util.TypedValue.TYPE_LAST_INT)
                    ? getAttributeData(index) : defaultValue;
        }

        @Override
        public int getAttributeResourceValue(String namespace, String attribute, int defaultValue) {
            int index = indexOf(namespace, attribute);
            return index < 0 ? defaultValue : getAttributeResourceValue(index, defaultValue);
        }

        @Override
        public int getAttributeIntValue(String namespace, String attribute, int defaultValue) {
            int index = indexOf(namespace, attribute);
            return index < 0 ? defaultValue : getAttributeIntValue(index, defaultValue);
        }

        @Override
        public int getAttributeUnsignedIntValue(int index, int defaultValue) {
            return getAttributeIntValue(index, defaultValue);
        }

        @Override
        public boolean getAttributeBooleanValue(int index, boolean defaultValue) {
            int type = getAttributeDataType(index);
            return (type >= android.util.TypedValue.TYPE_FIRST_INT
                    && type <= android.util.TypedValue.TYPE_LAST_INT)
                    ? getAttributeData(index) != 0 : defaultValue;
        }

        @Override
        public boolean getAttributeBooleanValue(String namespace, String attribute, boolean defaultValue) {
            int index = indexOf(namespace, attribute);
            return index < 0 ? defaultValue : getAttributeBooleanValue(index, defaultValue);
        }

        @Override
        public float getAttributeFloatValue(int index, float defaultValue) {
            return getAttributeDataType(index) == android.util.TypedValue.TYPE_FLOAT
                    ? Float.intBitsToFloat(getAttributeData(index)) : defaultValue;
        }

        @Override
        public float getAttributeFloatValue(String namespace, String attribute, float defaultValue) {
            int index = indexOf(namespace, attribute);
            return index < 0 ? defaultValue : getAttributeFloatValue(index, defaultValue);
        }

        /** The un-namespaced class="..." attribute (the <view class> tag). */
        @Override
        public String getClassAttribute() {
            int index = indexOf("", "class");
            return index < 0 ? null : getAttributeValue(index);
        }

        /** The style="@style/..." attribute's resource ID, or 0. */
        @Override
        public int getStyleAttribute() {
            int index = indexOf("", "style");
            return index < 0 ? 0 : getAttributeResourceValue(index, 0);
        }

        @Override
        public String getIdAttribute() {
            int index = indexOfAttr(Attrs.id);
            return index < 0 ? null : getAttributeValue(index);
        }

        @Override
        public int getIdAttributeResourceValue(int defaultValue) {
            int index = indexOfAttr(Attrs.id);
            return index < 0 ? defaultValue : getAttributeResourceValue(index, defaultValue);
        }

        AssetManager getAssets() { return assets; }

        /** The native ResXMLParser, for ApplyStyle; valid until close(). */
        long nativeParser() {
            checkOpen();
            return parser;
        }

        /** A string from this document's string pool (attribute values with cookie -1). */
        String getPooledString(int index) {
            checkOpen();
            return nativeGetPooledString(parser, index);
        }
    }

    private static final String[] TYPES = XmlPullParser.TYPES;

    private static native long nativeOpenXmlTree(long assetManager, int cookie, String path);
    private static native String nativeGetPooledString(long parser, int index);
    private static native void nativeDestroyTree(long tree);
    private static native long nativeCreateParser(long tree);
    private static native void nativeDestroyParser(long parser);
    private static native int nativeNext(long parser);
    private static native String nativeGetName(long parser);
    private static native String nativeGetText(long parser);
    private static native int nativeGetLineNumber(long parser);
    private static native int nativeGetAttributeCount(long parser);
    private static native String nativeGetAttributeName(long parser, int index);
    private static native int nativeGetAttributeNameResource(long parser, int index);
    private static native int nativeGetAttributeDataType(long parser, int index);
    private static native int nativeGetAttributeData(long parser, int index);
    private static native String nativeGetAttributeString(long parser, int index);
}
