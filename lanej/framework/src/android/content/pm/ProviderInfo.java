package android.content.pm;

/** A &lt;provider&gt; of the running APK. */
public class ProviderInfo extends ComponentInfo {
    public String authority;
    public boolean grantUriPermissions;
    public boolean multiprocess;
    public int initOrder;

    public ProviderInfo() {}
}
