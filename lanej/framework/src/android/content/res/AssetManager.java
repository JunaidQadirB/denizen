package android.content.res;

import android.util.TypedValue;

/**
 * Resources and files of the framework resource APK and the app's APK,
 * through libandroidfw's AssetManager2 in the launcher. Cookies name the APK a
 * value came from (strings and files are looked up in that APK).
 */
public final class AssetManager {
    private final long nativePtr;
    private final String apkPath;

    /** @hide Loads the framework resources then the app's APK. */
    public AssetManager(String frameworkResPath, String apkPath) {
        this.apkPath = apkPath;
        this.nativePtr = nativeCreate(new String[] {frameworkResPath, apkPath});
        if (nativePtr == 0) {
            throw new IllegalArgumentException("Cannot load APK assets from " + apkPath);
        }
    }

    long nativePtr() { return nativePtr; }

    /** @hide */
    public String getApkPath() { return apkPath; }

    // --- The APK's assets/ directory, read straight from its zip. ---

    public static final int ACCESS_UNKNOWN = 0;
    public static final int ACCESS_RANDOM = 1;
    public static final int ACCESS_STREAMING = 2;
    public static final int ACCESS_BUFFER = 3;

    private java.util.zip.ZipFile zip;

    private synchronized java.util.zip.ZipFile zip() throws java.io.IOException {
        if (zip == null) zip = new java.util.zip.ZipFile(apkPath);
        return zip;
    }

    private static String assetPath(String fileName) {
        while (fileName.startsWith("/")) fileName = fileName.substring(1);
        return "assets/" + fileName;
    }

    public java.io.InputStream open(String fileName) throws java.io.IOException {
        return open(fileName, ACCESS_STREAMING);
    }

    public java.io.InputStream open(String fileName, int accessMode) throws java.io.IOException {
        return openEntry(assetPath(fileName), fileName);
    }

    /** A file anywhere in the APK (e.g. "res/raw/x.ogg"), as Android's openNonAsset. */
    public java.io.InputStream openNonAsset(String fileName) throws java.io.IOException {
        return openEntry(fileName, fileName);
    }

    private java.io.InputStream openEntry(String path, String name) throws java.io.IOException {
        java.util.zip.ZipFile z = zip();
        java.util.zip.ZipEntry e = z.getEntry(path);
        if (e == null || e.isDirectory()) throw new java.io.FileNotFoundException(name);
        return z.getInputStream(e);
    }

    /** The names directly under an assets/ directory ("" for the top), files and directories. */
    public String[] list(String path) throws java.io.IOException {
        String dir = assetPath(path);
        if (!dir.endsWith("/")) dir += "/";
        java.util.TreeSet<String> names = new java.util.TreeSet<>();
        java.util.Enumeration<? extends java.util.zip.ZipEntry> entries = zip().entries();
        while (entries.hasMoreElements()) {
            String n = entries.nextElement().getName();
            if (!n.startsWith(dir) || n.length() == dir.length()) continue;
            String rest = n.substring(dir.length());
            int slash = rest.indexOf('/');
            names.add(slash < 0 ? rest : rest.substring(0, slash));
        }
        return names.toArray(new String[0]);
    }

    /**
     * A file descriptor for an uncompressed asset; compressed ones throw FileNotFoundException,
     * as on Android. The asset is copied out to a temporary file the descriptor reads.
     */
    public AssetFileDescriptor openFd(String fileName) throws java.io.IOException {
        return openEntryFd(assetPath(fileName), fileName);
    }

    public AssetFileDescriptor openNonAssetFd(String fileName) throws java.io.IOException {
        return openEntryFd(fileName, fileName);
    }

    private AssetFileDescriptor openEntryFd(String path, String name) throws java.io.IOException {
        java.util.zip.ZipFile z = zip();
        java.util.zip.ZipEntry e = z.getEntry(path);
        if (e == null || e.isDirectory()) throw new java.io.FileNotFoundException(name);
        if (e.getMethod() != java.util.zip.ZipEntry.STORED) {
            throw new java.io.FileNotFoundException(
                    "This file can not be opened as a file descriptor; it is probably compressed");
        }
        java.io.File tmp = java.io.File.createTempFile("asset", null);
        try {
            try (java.io.InputStream in = z.getInputStream(e);
                    java.io.OutputStream out = new java.io.FileOutputStream(tmp)) {
                byte[] buf = new byte[65536];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            }
            android.os.ParcelFileDescriptor pfd =
                    android.os.ParcelFileDescriptor.open(tmp, android.os.ParcelFileDescriptor.MODE_READ_ONLY);
            return new AssetFileDescriptor(pfd, 0, e.getSize());
        } finally {
            tmp.delete();  // an open descriptor keeps the data
        }
    }

    public void close() {}

    /** @hide Device configuration used to pick resources (density, SDK, screen in dp). */
    public void setConfiguration(int densityDpi, int sdkVersion, int screenWidthDp,
            int screenHeightDp) {
        nativeSetConfiguration(nativePtr, densityDpi, sdkVersion, screenWidthDp, screenHeightDp);
    }

    boolean getResourceValue(int resid, TypedValue outValue, boolean resolveRefs) {
        if (!nativeGetResourceValue(nativePtr, resid, outValue, resolveRefs)) {
            return false;
        }
        if (outValue.type == TypedValue.TYPE_STRING) {
            outValue.string = getPooledString(outValue.assetCookie, outValue.data);
        }
        return true;
    }

    /** The string at index in the value string pool of the APK named by cookie. */
    CharSequence getPooledString(int cookie, int index) {
        return nativeGetPooledString(nativePtr, cookie, index);
    }

    /**
     * Android's lookup: name may carry its own "package:" and "type/" (an "@" prefix is
     * dropped); a part neither the name nor the defaults give means no match (0), as on Android.
     */
    int getResourceIdentifier(String name, String defType, String defPackage) {
        if (name == null || name.isEmpty()) return 0;
        if (name.charAt(0) == '@') name = name.substring(1);
        String pkg = defPackage, type = defType, entry = name;
        int colon = entry.indexOf(':');
        if (colon >= 0) {
            pkg = entry.substring(0, colon);
            entry = entry.substring(colon + 1);
        }
        int slash = entry.indexOf('/');
        if (slash >= 0) {
            type = entry.substring(0, slash);
            entry = entry.substring(slash + 1);
        }
        if (type == null || type.isEmpty() || pkg == null || pkg.isEmpty() || entry.isEmpty()) {
            // A bare number ("@0x7f010001" or "2130771969") is its own id.
            try {
                return entry.startsWith("0x") ? (int) Long.parseLong(entry.substring(2), 16) : Integer.parseInt(entry);
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return nativeGetResourceIdentifier(nativePtr, entry, type, pkg);
    }

    String getResourceName(int resid) {
        return nativeGetResourceName(nativePtr, resid);
    }

    /** Values of an array resource, each resolved; null if resid is not an array. */
    TypedValue[] getArrayValues(int resid) {
        int[] raw = nativeGetArray(nativePtr, resid);
        if (raw == null) {
            return null;
        }
        TypedValue[] values = new TypedValue[raw.length / 4];
        for (int i = 0; i < values.length; i++) {
            TypedValue v = new TypedValue();
            v.type = raw[i * 4];
            v.data = raw[i * 4 + 1];
            v.assetCookie = raw[i * 4 + 2];
            v.resourceId = raw[i * 4 + 3];
            if (v.type == TypedValue.TYPE_STRING) {
                v.string = getPooledString(v.assetCookie, v.data);
            }
            values[i] = v;
        }
        return values;
    }

    /**
     * Cookies are Android's Java cookies: 1 + the APK's index, so the framework
     * resources are 1 and the app is 2; 0 or less means none (strings then come
     * from the XML document's own pool, files from the first APK that has them).
     */
    static final int APP_COOKIE = 2;
    /** Any APK: the first one that has the file. */
    static final int ANY_COOKIE = 0;

    /** Opens a compiled XML file of the APK named by cookie (ANY_COOKIE: the first that has it). */
    XmlBlock.Parser openXmlBlock(int cookie, String fileName) {
        XmlBlock.Parser parser = XmlBlock.open(this, cookie, fileName);
        if (parser == null) {
            throw new Resources.NotFoundException("No compiled XML " + fileName);
        }
        return parser;
    }

    /** Opens a compiled XML file in the app's APK, e.g. "AndroidManifest.xml". */
    public XmlResourceParser openXmlResourceParser(String fileName) {
        return openXmlBlock(APP_COOKIE, fileName);
    }

    /** The bytes of a file (e.g. a PNG) in the APK named by cookie. */
    byte[] readFile(int cookie, String fileName) {
        byte[] bytes = nativeReadFile(nativePtr, cookie, fileName);
        if (bytes == null) {
            throw new Resources.NotFoundException("No file " + fileName);
        }
        return bytes;
    }

    // Themes (android::Theme).
    long newTheme() { return nativeThemeCreate(nativePtr); }
    static void themeApplyStyle(long theme, int resid, boolean force) { nativeThemeApplyStyle(theme, resid, force); }
    static void themeCopy(long dst, long src) { nativeThemeCopy(dst, src); }

    boolean themeGetAttribute(long theme, int attr, TypedValue out, boolean resolve) {
        if (!nativeThemeGetAttribute(nativePtr, theme, attr, out, resolve)) {
            return false;
        }
        if (out.type == TypedValue.TYPE_STRING) {
            out.string = getPooledString(out.assetCookie, out.data);
        }
        return true;
    }

    /**
     * Android's obtainStyledAttributes: resolves attrs (sorted ascending) from the
     * element (parser, may be 0), defStyleAttr, defStyleRes and the theme.
     * outValues gets 7 ints per attr (type, data, cookie, resource ID,
     * changing configurations, density, source style).
     */
    static void applyStyle(long theme, long parser, int defStyleAttr, int defStyleRes, int[] attrs,
            int[] outValues, int[] outIndices) {
        nativeApplyStyle(theme, parser, defStyleAttr, defStyleRes, attrs, outValues, outIndices);
    }

    /** Resources.obtainAttributes: the element's own values only, no theme. */
    boolean retrieveAttributes(long parser, int[] attrs, int[] outValues, int[] outIndices) {
        return nativeRetrieveAttributes(nativePtr, parser, attrs, outValues, outIndices);
    }

    private static native long nativeCreate(String[] apkPaths);
    private static native void nativeSetConfiguration(long ptr, int densityDpi, int sdkVersion,
            int screenWidthDp, int screenHeightDp);
    private static native boolean nativeGetResourceValue(long ptr, int resid, TypedValue outValue,
            boolean resolveRefs);
    private static native String nativeGetPooledString(long ptr, int cookie, int index);
    private static native int nativeGetResourceIdentifier(long ptr, String name, String defType,
            String defPackage);
    private static native String nativeGetResourceName(long ptr, int resid);
    private static native int[] nativeGetArray(long ptr, int resid);
    private static native int[] nativeGetBagKeys(long ptr, int resid);

    /** The keys of a bag resource (a plurals' quantity attributes), in getArrayValues' order. */
    int[] getBagKeys(int resid) { return nativeGetBagKeys(nativePtr, resid); }
    private static native byte[] nativeReadFile(long ptr, int cookie, String fileName);
    private static native long nativeThemeCreate(long ptr);
    private static native void nativeThemeApplyStyle(long theme, int resid, boolean force);
    private static native void nativeThemeCopy(long dst, long src);
    private static native boolean nativeThemeGetAttribute(long ptr, long theme, int attr,
            TypedValue out, boolean resolve);
    private static native void nativeApplyStyle(long theme, long parser, int defStyleAttr,
            int defStyleRes, int[] attrs, int[] outValues, int[] outIndices);
    private static native boolean nativeRetrieveAttributes(long ptr, long parser, int[] attrs,
            int[] outValues, int[] outIndices);
}
