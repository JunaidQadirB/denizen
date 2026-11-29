package android.content.pm;

/** The &lt;application&gt; of the running APK. */
public class ApplicationInfo extends PackageItemInfo {
    public static final int FLAG_SYSTEM = 1;
    public static final int FLAG_DEBUGGABLE = 1 << 1;
    public static final int FLAG_HAS_CODE = 1 << 2;
    public static final int FLAG_ALLOW_BACKUP = 1 << 15;
    public static final int FLAG_SUPPORTS_RTL = 1 << 22;
    public static final int FLAG_INSTALLED = 1 << 23;

    public String className;
    public int theme;
    public int flags = FLAG_HAS_CODE | FLAG_INSTALLED;
    public int targetSdkVersion;
    public int minSdkVersion;
    public String dataDir;
    public String deviceProtectedDataDir;
    public String sourceDir;
    public String publicSourceDir;
    public String nativeLibraryDir;
    public String processName;
    public String taskAffinity;
    public String permission;
    public int uid;
    public boolean enabled = true;
    public int category = -1;
    public int descriptionRes;
    public int uiOptions;

    public ApplicationInfo() {}

    public ApplicationInfo(ApplicationInfo orig) {
        super(orig);
        className = orig.className;
        theme = orig.theme;
        flags = orig.flags;
        targetSdkVersion = orig.targetSdkVersion;
        minSdkVersion = orig.minSdkVersion;
        dataDir = orig.dataDir;
        sourceDir = orig.sourceDir;
        publicSourceDir = orig.publicSourceDir;
        nativeLibraryDir = orig.nativeLibraryDir;
        processName = orig.processName;
        uid = orig.uid;
        enabled = orig.enabled;
    }
}
