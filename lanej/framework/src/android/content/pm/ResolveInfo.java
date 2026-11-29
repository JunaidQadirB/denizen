package android.content.pm;

/** An activity that matches an Intent. */
public class ResolveInfo {
    public ActivityInfo activityInfo;
    public int priority;
    public int match;
    public boolean isDefault;

    public CharSequence loadLabel(PackageManager pm) {
        return activityInfo == null ? null : activityInfo.loadLabel(pm);
    }
}
