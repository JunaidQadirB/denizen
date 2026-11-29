package android.content.res;

import android.util.TypedValue;

/**
 * The APK's resources (resources.arsc) and files, through libandroidfw's
 * AssetManager2 in the launcher. One instance per loaded APK; it lives as long
 * as the process.
 */
public final class AssetManager {
    private final long nativePtr;
    private final String apkPath;

    /** @hide Opens the APK at apkPath; throws if it is not a readable APK. */
    public AssetManager(String apkPath) {
        this.apkPath = apkPath;
        this.nativePtr = nativeCreate(apkPath);
        if (nativePtr == 0) {
            throw new IllegalArgumentException("Cannot load APK assets from " + apkPath);
        }
    }

    long nativePtr() { return nativePtr; }

    /** @hide */
    public String getApkPath() { return apkPath; }

    /** Resolves resid (following references when resolveRefs) into outValue; false if absent. */
    boolean getResourceValue(int resid, TypedValue outValue, boolean resolveRefs) {
        return nativeGetResourceValue(nativePtr, resid, outValue, resolveRefs);
    }

    int getResourceIdentifier(String name, String defType, String defPackage) {
        return nativeGetResourceIdentifier(nativePtr, name, defType, defPackage);
    }

    /** Opens a compiled XML file in the APK, e.g. "AndroidManifest.xml". */
    public XmlResourceParser openXmlResourceParser(String fileName) {
        XmlResourceParser parser = XmlBlock.open(this, fileName);
        if (parser == null) {
            throw new IllegalArgumentException("No compiled XML " + fileName + " in " + apkPath);
        }
        return parser;
    }

    private static native long nativeCreate(String apkPath);
    private static native boolean nativeGetResourceValue(long ptr, int resid, TypedValue outValue,
            boolean resolveRefs);
    private static native int nativeGetResourceIdentifier(long ptr, String name, String defType,
            String defPackage);
}
