package android.content.pm;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.UserHandle;
import java.util.ArrayList;
import java.util.List;

/**
 * What a launcher reads: the launchable activities of installed apps. Each app runs here on
 * its own, so the only installed app an app can see is itself (as PackageManager reports): the
 * list holds this app's launcher activities. There is one user profile, and the app is not the
 * default launcher, so it has no shortcut access, as on Android.
 */
public class LauncherApps {
    public static final String ACTION_CONFIRM_PIN_SHORTCUT = "android.content.pm.action.CONFIRM_PIN_SHORTCUT";
    public static final String ACTION_CONFIRM_PIN_APPWIDGET = "android.content.pm.action.CONFIRM_PIN_APPWIDGET";
    public static final String EXTRA_PIN_ITEM_REQUEST = "android.content.pm.extra.PIN_ITEM_REQUEST";

    private final Context mContext;
    private final List<Callback> mCallbacks = new ArrayList<>();

    /** @hide */
    public LauncherApps(Context context) {
        mContext = context;
    }

    /** The launcher activities of packageName (or of every visible package when null) for user. */
    public List<LauncherActivityInfo> getActivityList(String packageName, UserHandle user) {
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        if (packageName != null) main.setPackage(packageName);
        List<LauncherActivityInfo> out = new ArrayList<>();
        PackageManager pm = mContext.getPackageManager();
        for (ResolveInfo ri : pm.queryIntentActivities(main, 0)) {
            if (ri.activityInfo == null) continue;
            if (packageName != null && !packageName.equals(ri.activityInfo.packageName)) continue;
            out.add(new LauncherActivityInfo(pm, ri.activityInfo, user));
        }
        return out;
    }

    public LauncherActivityInfo resolveActivity(Intent intent, UserHandle user) {
        ResolveInfo ri = mContext.getPackageManager().resolveActivity(intent, 0);
        return ri == null || ri.activityInfo == null ? null
                : new LauncherActivityInfo(mContext.getPackageManager(), ri.activityInfo, user);
    }

    public void startMainActivity(ComponentName component, UserHandle user, Rect sourceBounds, Bundle opts) {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        mContext.startActivity(intent);
    }

    /** Android opens the system's app-details screen; there is none here, so nothing opens. */
    public void startAppDetailsActivity(ComponentName component, UserHandle user, Rect sourceBounds, Bundle opts) {}

    public ApplicationInfo getApplicationInfo(String packageName, int flags, UserHandle user)
            throws PackageManager.NameNotFoundException {
        return mContext.getPackageManager().getApplicationInfo(packageName, flags);
    }

    public boolean isPackageEnabled(String packageName, UserHandle user) {
        try {
            mContext.getPackageManager().getApplicationInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public boolean isActivityEnabled(ComponentName component, UserHandle user) {
        try {
            mContext.getPackageManager().getActivityInfo(component, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public List<UserHandle> getProfiles() {
        List<UserHandle> users = new ArrayList<>();
        users.add(android.os.Process.myUserHandle());
        return users;
    }

    /** Only the default launcher may read shortcuts; this app is not it. */
    public boolean hasShortcutHostPermission() { return false; }

    /** As Android for an app without shortcut access. */
    public List<ShortcutInfo> getShortcuts(ShortcutQuery query, UserHandle user) {
        throw new SecurityException("Caller can't access shortcut information");
    }

    public void pinShortcuts(String packageName, List<String> shortcutIds, UserHandle user) {
        throw new SecurityException("Caller can't access shortcut information");
    }

    public void startShortcut(String packageName, String shortcutId, Rect sourceBounds, Bundle startActivityOptions,
            UserHandle user) {
        throw new SecurityException("Caller can't access shortcut information");
    }

    /** Packages here never change while the app runs, so callbacks are kept but never called. */
    public void registerCallback(Callback callback) {
        synchronized (mCallbacks) {
            if (callback != null && !mCallbacks.contains(callback)) mCallbacks.add(callback);
        }
    }

    public void registerCallback(Callback callback, Handler handler) { registerCallback(callback); }

    public void unregisterCallback(Callback callback) {
        synchronized (mCallbacks) {
            mCallbacks.remove(callback);
        }
    }

    /** Told when packages are added, removed or changed. */
    public abstract static class Callback {
        public Callback() {}

        public abstract void onPackageRemoved(String packageName, UserHandle user);
        public abstract void onPackageAdded(String packageName, UserHandle user);
        public abstract void onPackageChanged(String packageName, UserHandle user);
        public abstract void onPackagesAvailable(String[] packageNames, UserHandle user, boolean replacing);
        public abstract void onPackagesUnavailable(String[] packageNames, UserHandle user, boolean replacing);
        public void onPackagesSuspended(String[] packageNames, UserHandle user) {}
        public void onPackagesSuspended(String[] packageNames, UserHandle user, Bundle launcherExtras) {
            onPackagesSuspended(packageNames, user);
        }
        public void onPackagesUnsuspended(String[] packageNames, UserHandle user) {}
        public void onShortcutsChanged(String packageName, List<ShortcutInfo> shortcuts, UserHandle user) {}
        public void onPackageLoadingProgressChanged(String packageName, UserHandle user, float progress) {}
    }

    /** Which shortcuts getShortcuts returns. */
    public static class ShortcutQuery {
        public static final int FLAG_MATCH_DYNAMIC = 1;
        public static final int FLAG_MATCH_PINNED = 2;
        public static final int FLAG_MATCH_MANIFEST = 8;
        public static final int FLAG_MATCH_CACHED = 16;
        public static final int FLAG_MATCH_PINNED_BY_ANY_LAUNCHER = 1024;

        public ShortcutQuery() {}

        public ShortcutQuery setChangedSince(long changedSince) { return this; }
        public ShortcutQuery setPackage(String packageName) { return this; }
        public ShortcutQuery setShortcutIds(List<String> shortcutIds) { return this; }
        public ShortcutQuery setLocusIds(List<android.content.LocusId> locusIds) { return this; }
        public ShortcutQuery setActivity(ComponentName activity) { return this; }
        public ShortcutQuery setQueryFlags(int queryFlags) { return this; }
    }
}
