package android.content;

import android.content.res.AssetManager;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.util.AttributeSet;

/** The app's view of its environment (the subset lane J needs so far). */
public abstract class Context {
    public static final String LAYOUT_INFLATER_SERVICE = "layout_inflater";
    public static final String WINDOW_SERVICE = "window";
    public static final String CLIPBOARD_SERVICE = "clipboard";
    public static final String INPUT_METHOD_SERVICE = "input_method";
    public static final int MODE_PRIVATE = 0;

    public static final String ACTIVITY_SERVICE = "activity";
    public static final String NOTIFICATION_SERVICE = "notification";
    public static final String AUDIO_SERVICE = "audio";
    public static final String UI_MODE_SERVICE = "uimode";
    public static final String ACCESSIBILITY_SERVICE = "accessibility";
    public static final String AUTOFILL_SERVICE = "autofill";
    public static final String POWER_SERVICE = "power";
    public static final String VIBRATOR_SERVICE = "vibrator";
    public static final String CONNECTIVITY_SERVICE = "connectivity";
    public static final String LOCATION_SERVICE = "location";
    public static final String BATTERY_SERVICE = "batterymanager";
    public static final String ALARM_SERVICE = "alarm";
    public static final String KEYGUARD_SERVICE = "keyguard";
    public static final String SEARCH_SERVICE = "search";
    public static final String SENSOR_SERVICE = "sensor";
    public static final String DISPLAY_SERVICE = "display";
    public static final String USER_SERVICE = "user";
    public static final String TELEPHONY_SERVICE = "phone";
    public static final String DOWNLOAD_SERVICE = "download";
    public static final String JOB_SCHEDULER_SERVICE = "jobscheduler";
    public static final String TEXT_SERVICES_MANAGER_SERVICE = "textservices";
    public static final String AUTOFILL_MANAGER_SERVICE = "autofill";
    public static final String SHORTCUT_SERVICE = "shortcut";
    public static final int MODE_WORLD_READABLE = 1;
    public static final int MODE_WORLD_WRITEABLE = 2;
    public static final int MODE_APPEND = 0x8000;
    public static final int MODE_MULTI_PROCESS = 4;
    public static final int MODE_NO_LOCALIZED_COLLATORS = 0x0010;
    public static final int BIND_AUTO_CREATE = 0x0001;
    public static final int RECEIVER_EXPORTED = 0x2;
    public static final int RECEIVER_NOT_EXPORTED = 0x4;
    public static final int CONTEXT_IGNORE_SECURITY = 0x00000002;
    public static final int CONTEXT_INCLUDE_CODE = 0x00000001;

    public abstract android.content.pm.PackageManager getPackageManager();
    public abstract ContentResolver getContentResolver();
    public abstract android.content.pm.ApplicationInfo getApplicationInfo();
    public abstract String getPackageCodePath();
    public abstract String getPackageResourcePath();
    public abstract SharedPreferences getSharedPreferences(String name, int mode);
    public abstract java.io.FileInputStream openFileInput(String name) throws java.io.FileNotFoundException;
    public abstract java.io.FileOutputStream openFileOutput(String name, int mode) throws java.io.FileNotFoundException;
    public abstract boolean deleteFile(String name);
    public abstract java.io.File getFileStreamPath(String name);
    public abstract String[] fileList();
    public abstract java.io.File getDataDir();
    public abstract java.io.File getNoBackupFilesDir();
    public abstract java.io.File getCodeCacheDir();
    public abstract java.io.File getExternalFilesDir(String type);
    public abstract java.io.File[] getExternalFilesDirs(String type);
    public abstract java.io.File getExternalCacheDir();
    public abstract java.io.File[] getExternalCacheDirs();
    public abstract java.io.File getObbDir();
    public abstract java.io.File getDir(String name, int mode);
    public abstract java.io.File getDatabasePath(String name);
    public abstract boolean deleteDatabase(String name);
    public abstract String[] databaseList();
    public abstract boolean deleteSharedPreferences(String name);
    public abstract Context createConfigurationContext(android.content.res.Configuration overrideConfiguration);
    public abstract Context createPackageContext(String packageName, int flags) throws android.content.pm.PackageManager.NameNotFoundException;
    public abstract Context createDeviceProtectedStorageContext();
    public abstract boolean isDeviceProtectedStorage();
    public abstract int checkPermission(String permission, int pid, int uid);
    public abstract int checkCallingOrSelfPermission(String permission);
    public abstract int checkSelfPermission(String permission);
    public abstract void enforceCallingOrSelfPermission(String permission, String message);
    public abstract Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter);
    public abstract Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, int flags);
    public abstract Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter,
            String broadcastPermission, android.os.Handler scheduler);
    public abstract void unregisterReceiver(BroadcastReceiver receiver);
    public abstract void sendBroadcast(Intent intent);
    public abstract void sendBroadcast(Intent intent, String receiverPermission);
    public abstract ComponentName startService(Intent service);
    public abstract ComponentName startForegroundService(Intent service);
    public abstract boolean stopService(Intent service);
    public abstract boolean bindService(Intent service, ServiceConnection conn, int flags);
    public abstract void unbindService(ServiceConnection conn);
    public abstract void startActivity(Intent intent, android.os.Bundle options);
    public abstract void startActivities(Intent[] intents);
    public abstract String getOpPackageName();
    public abstract java.util.concurrent.Executor getMainExecutor();

    public final <T> T getSystemService(Class<T> serviceClass) {
        String name = getSystemServiceName(serviceClass);
        return name == null ? null : serviceClass.cast(getSystemService(name));
    }

    public String getSystemServiceName(Class<?> serviceClass) {
        switch (serviceClass.getName()) {
            case "android.view.LayoutInflater": return LAYOUT_INFLATER_SERVICE;
            case "android.view.WindowManager": return WINDOW_SERVICE;
            case "android.content.ClipboardManager": return CLIPBOARD_SERVICE;
            case "android.view.inputmethod.InputMethodManager": return INPUT_METHOD_SERVICE;
            case "android.app.UiModeManager": return UI_MODE_SERVICE;
            case "android.view.accessibility.AccessibilityManager": return ACCESSIBILITY_SERVICE;
            case "android.os.Vibrator": return VIBRATOR_SERVICE;
            case "android.app.AlarmManager": return ALARM_SERVICE;
            case "android.os.PowerManager": return POWER_SERVICE;
            case "android.view.autofill.AutofillManager": return AUTOFILL_SERVICE;
            case "android.app.NotificationManager": return NOTIFICATION_SERVICE;
            default: return null;
        }
    }


    public abstract Resources getResources();
    public abstract AssetManager getAssets();
    public abstract String getPackageName();
    public abstract Context getApplicationContext();
    public abstract ClassLoader getClassLoader();
    public abstract Looper getMainLooper();
    public abstract Object getSystemService(String name);
    public abstract java.io.File getFilesDir();
    public abstract java.io.File getCacheDir();
    public abstract Resources.Theme getTheme();
    public abstract void setTheme(int resid);
    public abstract void startActivity(Intent intent);

    public void registerComponentCallbacks(ComponentCallbacks callback) {
        Context app = getApplicationContext();
        if (app != null && app != this) app.registerComponentCallbacks(callback);
    }

    public void unregisterComponentCallbacks(ComponentCallbacks callback) {
        Context app = getApplicationContext();
        if (app != null && app != this) app.unregisterComponentCallbacks(callback);
    }

    public boolean isRestricted() {
        return false;
    }

    public final String getString(int resId) {
        return getResources().getString(resId);
    }

    public final String getString(int resId, Object... formatArgs) {
        return getResources().getString(resId, formatArgs);
    }

    public final CharSequence getText(int resId) {
        return getResources().getText(resId);
    }

    public final int getColor(int id) {
        return getResources().getColor(id, getTheme());
    }

    public final ColorStateList getColorStateList(int id) {
        return getResources().getColorStateList(id, getTheme());
    }

    public final Drawable getDrawable(int id) {
        return getResources().getDrawable(id, getTheme());
    }

    public final TypedArray obtainStyledAttributes(int[] attrs) {
        return getTheme().obtainStyledAttributes(attrs);
    }

    public final TypedArray obtainStyledAttributes(int resid, int[] attrs) {
        return getTheme().obtainStyledAttributes(resid, attrs);
    }

    public final TypedArray obtainStyledAttributes(AttributeSet set, int[] attrs) {
        return getTheme().obtainStyledAttributes(set, attrs, 0, 0);
    }

    public final TypedArray obtainStyledAttributes(AttributeSet set, int[] attrs, int defStyleAttr,
            int defStyleRes) {
        return getTheme().obtainStyledAttributes(set, attrs, defStyleAttr, defStyleRes);
    }
}
