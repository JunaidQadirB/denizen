package android.app;

import android.content.BroadcastReceiver;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.accessibility.AccessibilityManager;
import android.view.inputmethod.InputMethodManager;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * The real Context behind Application and every Activity. Files live under
 * the app's data directory in Android's layout (files/, cache/,
 * shared_prefs/, databases/, app_&lt;name&gt;/); "external" storage is a
 * directory beside them.
 */
final class ContextImpl extends Context {
    private static final String TAG = "ContextImpl";

    private final Resources resources;
    private final String packageName;
    private final ClassLoader classLoader;
    private final File dataDir;
    private final String apkPath;
    private int themeResource;
    private Resources.Theme theme;
    private Context applicationContext;
    private LayoutInflater inflater;
    private ClipboardManager clipboard;
    private InputMethodManager inputMethod;
    private UiModeManager uiMode;
    private AccessibilityManager accessibility;
    private ContentResolver contentResolver;
    private NotificationManager notifications;
    private android.os.Vibrator vibrator;
    private AlarmManager alarms;
    private android.os.PowerManager power;
    private ActivityManager activityManager;
    private android.app.job.JobScheduler jobScheduler;
    private android.net.ConnectivityManager connectivity;
    private android.view.autofill.AutofillManager autofill;
    private final Map<String, SharedPreferencesImpl> preferences = new HashMap<>();

    ContextImpl(Resources resources, String packageName, ClassLoader classLoader, File dataDir,
            String apkPath, int themeResource) {
        this.resources = resources;
        this.packageName = packageName;
        this.classLoader = classLoader;
        this.dataDir = dataDir;
        this.apkPath = apkPath;
        this.themeResource = themeResource;
    }

    void setApplicationContext(Context app) { applicationContext = app; }

    /** The application's theme (manifest, else the target-SDK default). */
    int themeResource() { return themeResource; }

    private static ActivityThread thread() { return ActivityThread.current(); }

    @Override public Resources getResources() { return resources; }
    @Override public AssetManager getAssets() { return resources.getAssets(); }
    @Override public String getPackageName() { return packageName; }
    @Override public String getOpPackageName() { return packageName; }
    @Override public Context getApplicationContext() { return applicationContext; }
    @Override public ClassLoader getClassLoader() { return classLoader; }
    @Override public Looper getMainLooper() { return Looper.getMainLooper(); }
    @Override public PackageManager getPackageManager() { return thread().packageManager(); }
    @Override public ApplicationInfo getApplicationInfo() { return thread().applicationInfo(); }
    @Override public String getPackageCodePath() { return apkPath; }
    @Override public String getPackageResourcePath() { return apkPath; }

    @Override
    public Executor getMainExecutor() {
        Handler h = new Handler(Looper.getMainLooper());
        return h::post;
    }

    @Override
    public synchronized ContentResolver getContentResolver() {
        if (contentResolver == null) contentResolver = new ContentResolver(this);
        return contentResolver;
    }

    @Override
    public Resources.Theme getTheme() {
        if (theme == null) {
            theme = resources.newTheme();
            theme.applyStyle(themeResource, true);
        }
        return theme;
    }

    @Override
    public void setTheme(int resid) {
        themeResource = resid;
        theme = null;
    }

    // ---------------------------------------------------------------- activities, services, broadcasts

    /** From a non-Activity context (no caller to return a result to). */
    @Override
    public void startActivity(Intent intent) {
        thread().startActivity(null, intent, -1);
    }

    @Override public void startActivity(Intent intent, Bundle options) { startActivity(intent); }

    @Override
    public void startActivities(Intent[] intents) {
        for (Intent i : intents) startActivity(i);
    }

    @Override
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter) {
        return thread().registerReceiver(this, receiver, filter);
    }

    @Override
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, int flags) {
        return registerReceiver(receiver, filter);
    }

    @Override
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, String permission,
            Handler scheduler) {
        return registerReceiver(receiver, filter);
    }

    @Override public void unregisterReceiver(BroadcastReceiver receiver) { thread().unregisterReceiver(receiver); }
    @Override public void sendBroadcast(Intent intent) { thread().sendBroadcast(intent); }
    @Override public void sendBroadcast(Intent intent, String receiverPermission) { sendBroadcast(intent); }
    @Override public void sendStickyBroadcast(Intent intent) { thread().sendStickyBroadcast(intent); }
    @Override public void removeStickyBroadcast(Intent intent) { thread().removeStickyBroadcast(intent); }

    @Override public ComponentName startService(Intent service) { return thread().startService(service); }
    @Override public ComponentName startForegroundService(Intent service) { return startService(service); }
    @Override public boolean stopService(Intent service) { return thread().stopService(service); }
    @Override public boolean bindService(Intent service, ServiceConnection conn, int flags) { return thread().bindService(service, conn); }
    @Override public void unbindService(ServiceConnection conn) { thread().unbindService(conn); }

    // ---------------------------------------------------------------- permissions

    @Override public int checkPermission(String permission, int pid, int uid) { return PackageManager.PERMISSION_GRANTED; }
    @Override public int checkCallingOrSelfPermission(String permission) { return PackageManager.PERMISSION_GRANTED; }
    @Override public int checkSelfPermission(String permission) { return PackageManager.PERMISSION_GRANTED; }
    @Override public void enforceCallingOrSelfPermission(String permission, String message) {}

    // ---------------------------------------------------------------- contexts

    @Override public Context createConfigurationContext(Configuration overrideConfiguration) { return this; }

    @Override
    public Context createPackageContext(String name, int flags) throws PackageManager.NameNotFoundException {
        if (packageName.equals(name)) return this;
        throw new PackageManager.NameNotFoundException(name);
    }

    @Override public Context createDeviceProtectedStorageContext() { return this; }
    @Override public boolean isDeviceProtectedStorage() { return false; }

    // ---------------------------------------------------------------- services

    @Override
    public synchronized Object getSystemService(String name) {
        switch (name) {
            case LAYOUT_INFLATER_SERVICE:
                if (inflater == null) inflater = LayoutInflater.create(this);
                return inflater;
            case CLIPBOARD_SERVICE:
                if (clipboard == null) clipboard = new ClipboardManager();
                return clipboard;
            case INPUT_METHOD_SERVICE:
                if (inputMethod == null) inputMethod = new InputMethodManager();
                return inputMethod;
            case UI_MODE_SERVICE:
                if (uiMode == null) uiMode = new UiModeManager();
                return uiMode;
            case ACCESSIBILITY_SERVICE:
                if (accessibility == null) accessibility = new AccessibilityManager();
                return accessibility;
            case NOTIFICATION_SERVICE:
                if (notifications == null) notifications = new NotificationManager();
                return notifications;
            case AUTOFILL_SERVICE:
                if (autofill == null) autofill = new android.view.autofill.AutofillManager();
                return autofill;
            case JOB_SCHEDULER_SERVICE:
                if (jobScheduler == null) jobScheduler = android.app.job.JobScheduler.create();
                return jobScheduler;
            case CONNECTIVITY_SERVICE:
                if (connectivity == null) connectivity = new android.net.ConnectivityManager();
                return connectivity;
            case ACTIVITY_SERVICE:
                if (activityManager == null) activityManager = new ActivityManager();
                return activityManager;
            case POWER_SERVICE:
                if (power == null) power = new android.os.PowerManager();
                return power;
            case ALARM_SERVICE:
                if (alarms == null) alarms = new AlarmManager();
                return alarms;
            case VIBRATOR_SERVICE:
                if (vibrator == null) vibrator = new android.os.Vibrator.None();
                return vibrator;
            case WINDOW_SERVICE:
                return thread().windowManager();
            default:
                return simpleService(name);
        }
    }

    private final java.util.Map<String, Object> simpleServices = new java.util.HashMap<>();

    /** Services with no state shared with the rest of the framework: made once per context, on first use. */
    private synchronized Object simpleService(String name) {
        Object service = simpleServices.get(name);
        if (service != null) return service;
        switch (name) {
            case LOCATION_SERVICE: service = new android.location.LocationManager(); break;
            case AUDIO_SERVICE: service = new android.media.AudioManager(); break;
            case USER_SERVICE: service = new android.os.UserManager(); break;
            case TELEPHONY_SERVICE: service = new android.telephony.TelephonyManager(); break;
            case KEYGUARD_SERVICE: service = new KeyguardManager(); break;
            case APP_OPS_SERVICE: service = new AppOpsManager(); break;
            case LOCALE_SERVICE: service = new LocaleManager(); break;
            case ROLE_SERVICE: service = new android.app.role.RoleManager(); break;
            case APPWIDGET_SERVICE: service = android.appwidget.AppWidgetManager.getInstance(this); break;
            case SHORTCUT_SERVICE: service = new android.content.pm.ShortcutManager(); break;
            case BIOMETRIC_SERVICE: service = new android.hardware.biometrics.BiometricManager(); break;
            case INPUT_SERVICE: service = new android.hardware.input.InputManager(); break;
            case SENSOR_SERVICE: service = android.hardware.SensorManager.create(); break;
            case PRINT_SERVICE: service = new android.print.PrintManager(); break;
            case BATTERY_SERVICE: service = new android.os.BatteryManager(); break;
            case SEARCH_SERVICE: service = new SearchManager(); break;
            case WIFI_SERVICE: service = new android.net.wifi.WifiManager(); break;
            case BLUETOOTH_SERVICE: service = new android.bluetooth.BluetoothManager(); break;
            case LAUNCHER_APPS_SERVICE: service = new android.content.pm.LauncherApps(this); break;
            case DEVICE_POLICY_SERVICE: service = new android.app.admin.DevicePolicyManager(); break;
            case RESTRICTIONS_SERVICE: service = new android.content.RestrictionsManager(); break;
            case NSD_SERVICE: service = new android.net.nsd.NsdManager(); break;
            case TELEPHONY_SUBSCRIPTION_SERVICE: service = new android.telephony.SubscriptionManager(); break;
            case MEDIA_SESSION_SERVICE: service = new android.media.session.MediaSessionManager(); break;
            case USB_SERVICE: service = new android.hardware.usb.UsbManager(); break;
            case WALLPAPER_SERVICE: service = WallpaperManager.getInstance(this); break;
            case STORAGE_SERVICE: service = new android.os.storage.StorageManager(); break;
            case "camera": service = new android.hardware.camera2.CameraManager(); break;
            case "nfc": service = new android.nfc.NfcManager(); break;
            default: return null;
        }
        simpleServices.put(name, service);
        return service;
    }

    // ---------------------------------------------------------------- files

    @Override public File getDataDir() { return ensureDir(dataDir); }
    @Override public File getFilesDir() { return ensureDir(new File(dataDir, "files")); }
    @Override public File getCacheDir() { return ensureDir(new File(dataDir, "cache")); }
    @Override public File getCodeCacheDir() { return ensureDir(new File(dataDir, "code_cache")); }
    @Override public File getNoBackupFilesDir() { return ensureDir(new File(dataDir, "no_backup")); }
    @Override public File getExternalFilesDir(String type) { return ensureDir(new File(new File(dataDir, "external/files"), type == null ? "" : type)); }
    @Override public File[] getExternalFilesDirs(String type) { return new File[] {getExternalFilesDir(type)}; }
    @Override public File getExternalCacheDir() { return ensureDir(new File(dataDir, "external/cache")); }
    @Override public File[] getExternalCacheDirs() { return new File[] {getExternalCacheDir()}; }
    @Override public File getObbDir() { return ensureDir(new File(dataDir, "external/obb")); }
    @Override public File getDir(String name, int mode) { return ensureDir(new File(dataDir, "app_" + name)); }
    @Override public File getFileStreamPath(String name) { return new File(getFilesDir(), checkName(name)); }

    @Override
    public FileInputStream openFileInput(String name) throws FileNotFoundException {
        return new FileInputStream(getFileStreamPath(name));
    }

    @Override
    public FileOutputStream openFileOutput(String name, int mode) throws FileNotFoundException {
        return new FileOutputStream(getFileStreamPath(name), (mode & MODE_APPEND) != 0);
    }

    @Override public boolean deleteFile(String name) { return getFileStreamPath(name).delete(); }

    /** name is a file in the app's databases directory, or an absolute path (as Android allows). */
    @Override
    public File getDatabasePath(String name) {
        if (name.startsWith(File.separator)) {
            File f = new File(name);
            ensureDir(f.getParentFile());
            return f;
        }
        if (name.indexOf(File.separatorChar) >= 0) {
            throw new IllegalArgumentException("File " + name + " contains a path separator");
        }
        return new File(ensureDir(new File(dataDir, "databases")), name);
    }

    @Override
    public android.database.sqlite.SQLiteDatabase openOrCreateDatabase(String name, int mode,
            android.database.sqlite.SQLiteDatabase.CursorFactory factory) {
        return openOrCreateDatabase(name, mode, factory, null);
    }

    @Override
    public android.database.sqlite.SQLiteDatabase openOrCreateDatabase(String name, int mode,
            android.database.sqlite.SQLiteDatabase.CursorFactory factory, android.database.DatabaseErrorHandler errorHandler) {
        int flags = android.database.sqlite.SQLiteDatabase.CREATE_IF_NECESSARY;
        if ((mode & MODE_ENABLE_WRITE_AHEAD_LOGGING) != 0) flags |= android.database.sqlite.SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING;
        if ((mode & MODE_NO_LOCALIZED_COLLATORS) != 0) flags |= android.database.sqlite.SQLiteDatabase.NO_LOCALIZED_COLLATORS;
        return android.database.sqlite.SQLiteDatabase.openDatabase(getDatabasePath(name).getPath(), factory, flags, errorHandler);
    }

    @Override
    public boolean deleteDatabase(String name) {
        return android.database.sqlite.SQLiteDatabase.deleteDatabase(getDatabasePath(name));
    }

    @Override
    public String[] databaseList() {
        String[] names = new File(dataDir, "databases").list();
        return names == null ? new String[0] : names;
    }

    @Override
    public String[] fileList() {
        String[] list = getFilesDir().list();
        return list == null ? new String[0] : list;
    }

    @Override
    public SharedPreferences getSharedPreferences(String name, int mode) {
        String key = name == null ? "null" : name;
        synchronized (preferences) {
            SharedPreferencesImpl p = preferences.get(key);
            if (p == null) {
                p = new SharedPreferencesImpl(new File(new File(dataDir, "shared_prefs"), key + ".xml"));
                preferences.put(key, p);
            }
            return p;
        }
    }

    @Override
    public boolean deleteSharedPreferences(String name) {
        synchronized (preferences) {
            preferences.remove(name);
        }
        File f = new File(new File(dataDir, "shared_prefs"), name + ".xml");
        return !f.exists() || f.delete();
    }

    private static String checkName(String name) {
        if (name.indexOf(File.separatorChar) >= 0) {
            throw new IllegalArgumentException("File " + name + " contains a path separator");
        }
        return name;
    }

    private static File ensureDir(File dir) {
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IllegalStateException("Cannot create " + dir);
        }
        return dir;
    }
}
