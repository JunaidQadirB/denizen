package android.content.pm;

/** What the manifest says about the running APK. */
public class PackageInfo {
    public String packageName;
    public String versionName;
    @Deprecated public int versionCode;
    public ApplicationInfo applicationInfo;
    public ActivityInfo[] activities;
    public String[] requestedPermissions;
    public long firstInstallTime;
    public long lastUpdateTime;
    public String sharedUserId;
    public Signature[] signatures;

    public long getLongVersionCode() { return versionCode & 0xffffffffL; }
    public void setLongVersionCode(long longVersionCode) { versionCode = (int) longVersionCode; }
}
