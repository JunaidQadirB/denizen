package android.os.ext;

/** SDK extension versions: none are installed (the runtime reports API 28). */
public final class SdkExtensions {
    public static final int AD_SERVICES = 1000000;

    private SdkExtensions() {}

    public static int getExtensionVersion(int extension) { return 0; }

    public static java.util.Map<Integer, Integer> getAllExtensionVersions() { return java.util.Collections.emptyMap(); }
}
