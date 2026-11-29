package android.content.pm;

/** A manifest component (activity, service, receiver, provider). */
public class ComponentInfo extends PackageItemInfo {
    public ApplicationInfo applicationInfo;
    public String processName;
    public boolean enabled = true;
    public boolean exported;
    public int descriptionRes;

    public ComponentInfo() {}

    public ComponentInfo(ComponentInfo orig) {
        super(orig);
        applicationInfo = orig.applicationInfo;
        processName = orig.processName;
        enabled = orig.enabled;
        exported = orig.exported;
    }

    public boolean isEnabled() { return enabled && (applicationInfo == null || applicationInfo.enabled); }
    public final int getIconResource() { return icon != 0 ? icon : applicationInfo != null ? applicationInfo.icon : 0; }
}
