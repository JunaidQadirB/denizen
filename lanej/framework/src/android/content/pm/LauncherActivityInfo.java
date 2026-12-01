package android.content.pm;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;

/** A launchable activity, as LauncherApps lists it: its component, label, icon and app. */
public class LauncherActivityInfo {
    private final PackageManager mPm;
    private final ActivityInfo mActivityInfo;
    private final UserHandle mUser;

    LauncherActivityInfo(PackageManager pm, ActivityInfo info, UserHandle user) {
        mPm = pm;
        mActivityInfo = info;
        mUser = user != null ? user : android.os.Process.myUserHandle();
    }

    public ComponentName getComponentName() { return new ComponentName(mActivityInfo.packageName, mActivityInfo.name); }
    public UserHandle getUser() { return mUser; }
    public String getName() { return mActivityInfo.name; }
    public ActivityInfo getActivityInfo() { return mActivityInfo; }
    public ApplicationInfo getApplicationInfo() { return mActivityInfo.applicationInfo; }

    /** The activity's label, else its app's. */
    public CharSequence getLabel() {
        CharSequence label = mActivityInfo.loadLabel(mPm);
        if ((label == null || label.toString().equals(mActivityInfo.name)) && mActivityInfo.applicationInfo != null) {
            CharSequence appLabel = mPm.getApplicationLabel(mActivityInfo.applicationInfo);
            if (appLabel != null) return appLabel;
        }
        return label;
    }

    /** The activity's icon, else its app's; density is accepted (resources pick the display's). */
    public Drawable getIcon(int density) {
        int res = mActivityInfo.getIconResource();
        Drawable d = res != 0 ? mPm.getDrawable(mActivityInfo.packageName, res, mActivityInfo.applicationInfo) : null;
        if (d == null && mActivityInfo.applicationInfo != null) d = mPm.getApplicationIcon(mActivityInfo.applicationInfo);
        return d;
    }

    /** There are no work profiles here, so the badged icon is the icon. */
    public Drawable getBadgedIcon(int density) { return getIcon(density); }

    public long getFirstInstallTime() {
        try {
            return mPm.getPackageInfo(mActivityInfo.packageName, 0).firstInstallTime;
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }
}
