package android.content.pm;

import android.content.ComponentName;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.List;

/**
 * What the running app may ask about installed packages: only itself is
 * installed here. Permissions are granted at install on the Mac, so every
 * check succeeds. Subclassed by the framework (ContextImpl).
 */
public abstract class PackageManager {
    public static final int PERMISSION_GRANTED = 0;
    public static final int PERMISSION_DENIED = -1;
    public static final int GET_ACTIVITIES = 0x00000001;
    public static final int GET_META_DATA = 0x00000080;
    public static final int GET_SIGNATURES = 0x00000040;
    public static final int GET_PERMISSIONS = 0x00001000;
    public static final int MATCH_DEFAULT_ONLY = 0x00010000;
    public static final int MATCH_ALL = 0x00020000;
    public static final int COMPONENT_ENABLED_STATE_DEFAULT = 0;
    public static final int COMPONENT_ENABLED_STATE_ENABLED = 1;
    public static final int COMPONENT_ENABLED_STATE_DISABLED = 2;
    public static final int DONT_KILL_APP = 0x00000001;
    public static final String FEATURE_TOUCHSCREEN = "android.hardware.touchscreen";
    public static final String FEATURE_CAMERA = "android.hardware.camera";
    public static final String FEATURE_LEANBACK = "android.software.leanback";
    public static final String FEATURE_WATCH = "android.hardware.type.watch";
    public static final String FEATURE_PC = "android.hardware.type.pc";

    /** The package or component does not exist. */
    public static class NameNotFoundException extends android.util.AndroidException {
        public NameNotFoundException() {
            super();
        }

        public NameNotFoundException(String name) {
            super(name);
        }
    }

    public abstract PackageInfo getPackageInfo(String packageName, int flags) throws NameNotFoundException;
    public abstract ApplicationInfo getApplicationInfo(String packageName, int flags) throws NameNotFoundException;
    public abstract ActivityInfo getActivityInfo(ComponentName component, int flags) throws NameNotFoundException;
    public abstract ServiceInfo getServiceInfo(ComponentName component, int flags) throws NameNotFoundException;

    public ActivityInfo getReceiverInfo(ComponentName component, int flags) throws NameNotFoundException {
        throw new NameNotFoundException(component.flattenToString());
    }

    public ProviderInfo resolveContentProvider(String authority, int flags) { return null; }

    public static final int SIGNATURE_MATCH = 0;
    public static final int SIGNATURE_NO_MATCH = -3;
    public static final int SIGNATURE_UNKNOWN_PACKAGE = -4;

    /** Only this app is installed here: it matches itself; any other package is unknown. */
    public int[] getPackageGids(String packageName) throws NameNotFoundException {
        getApplicationInfo(packageName, 0);
        return new int[0];
    }

    public int[] getPackageGids(String packageName, int flags) throws NameNotFoundException {
        return getPackageGids(packageName);
    }

    public int checkSignatures(String packageName1, String packageName2) {
        return packageName1 != null && packageName1.equals(packageName2) ? SIGNATURE_MATCH : SIGNATURE_UNKNOWN_PACKAGE;
    }

    public ProviderInfo getProviderInfo(ComponentName component, int flags) throws NameNotFoundException {
        throw new NameNotFoundException(component.flattenToString());
    }
    public abstract List<ResolveInfo> queryIntentActivities(Intent intent, int flags);

    /** The activities for intent; specifics are not ranked first here. */
    public List<ResolveInfo> queryIntentActivityOptions(android.content.ComponentName caller, Intent[] specifics,
            Intent intent, int flags) {
        return queryIntentActivities(intent, flags);
    }
    public abstract ResolveInfo resolveActivity(Intent intent, int flags);
    public abstract Intent getLaunchIntentForPackage(String packageName);
    public abstract Drawable getDrawable(String packageName, int resid, ApplicationInfo appInfo);
    public abstract CharSequence getApplicationLabel(ApplicationInfo info);
    public abstract android.content.res.Resources getResourcesForApplication(ApplicationInfo app) throws NameNotFoundException;

    public android.content.res.Resources getResourcesForApplication(String packageName) throws NameNotFoundException {
        return getResourcesForApplication(getApplicationInfo(packageName, 0));
    }

    public Drawable getApplicationIcon(ApplicationInfo info) { return getDrawable(info.packageName, info.icon, info); }

    public Drawable getApplicationIcon(String packageName) throws NameNotFoundException {
        return getApplicationIcon(getApplicationInfo(packageName, 0));
    }

    public boolean hasSystemFeature(String name) { return FEATURE_PC.equals(name) || FEATURE_TOUCHSCREEN.equals(name); }
    public boolean hasSystemFeature(String name, int version) { return hasSystemFeature(name); }
    public int checkPermission(String permName, String pkgName) { return PERMISSION_GRANTED; }
    public String getInstallerPackageName(String packageName) { return null; }
    public List<ResolveInfo> queryIntentServices(Intent intent, int flags) { return new ArrayList<>(); }
    public List<ResolveInfo> queryIntentContentProviders(Intent intent, int flags) { return new ArrayList<>(); }
    public List<ResolveInfo> queryBroadcastReceivers(Intent intent, int flags) { return new ArrayList<>(); }
    public List<PackageInfo> getInstalledPackages(int flags) { return new ArrayList<>(); }
    public List<ApplicationInfo> getInstalledApplications(int flags) { return new ArrayList<>(); }
    public int getComponentEnabledSetting(ComponentName componentName) { return COMPONENT_ENABLED_STATE_DEFAULT; }
    public void setComponentEnabledSetting(ComponentName componentName, int newState, int flags) {}
    public String[] getPackagesForUid(int uid) { return new String[0]; }
    public boolean isSafeMode() { return false; }
}
