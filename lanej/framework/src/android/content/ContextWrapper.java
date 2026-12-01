package android.content;

import android.content.res.AssetManager;
import android.content.res.Resources;
import android.os.Looper;

/** A Context that delegates to another (its base). */
public class ContextWrapper extends Context {
    private Context base;

    public ContextWrapper(Context base) {
        this.base = base;
    }

    protected void attachBaseContext(Context base) {
        if (this.base != null) {
            throw new IllegalStateException("Base context already set");
        }
        this.base = base;
    }

    public Context getBaseContext() { return base; }

    @Override public Resources getResources() { return base.getResources(); }
    @Override public AssetManager getAssets() { return base.getAssets(); }
    @Override public String getPackageName() { return base.getPackageName(); }
    @Override public Context getApplicationContext() { return base.getApplicationContext(); }
    @Override public ClassLoader getClassLoader() { return base.getClassLoader(); }
    @Override public Looper getMainLooper() { return base.getMainLooper(); }
    @Override public Object getSystemService(String name) { return base.getSystemService(name); }
    @Override public java.io.File getFilesDir() { return base.getFilesDir(); }
    @Override public java.io.File getCacheDir() { return base.getCacheDir(); }
    @Override public Resources.Theme getTheme() { return base.getTheme(); }
    @Override public void setTheme(int resid) { base.setTheme(resid); }
    @Override public void startActivity(Intent intent) { base.startActivity(intent); }
    @Override public android.content.pm.PackageManager getPackageManager() { return base.getPackageManager(); }
    @Override public ContentResolver getContentResolver() { return base.getContentResolver(); }
    @Override public android.content.pm.ApplicationInfo getApplicationInfo() { return base.getApplicationInfo(); }
    @Override public String getPackageCodePath() { return base.getPackageCodePath(); }
    @Override public String getPackageResourcePath() { return base.getPackageResourcePath(); }
    @Override public SharedPreferences getSharedPreferences(String name, int mode) { return base.getSharedPreferences(name, mode); }
    @Override public java.io.FileInputStream openFileInput(String name) throws java.io.FileNotFoundException { return base.openFileInput(name); }
    @Override public java.io.FileOutputStream openFileOutput(String name, int mode) throws java.io.FileNotFoundException { return base.openFileOutput(name, mode); }
    @Override public boolean deleteFile(String name) { return base.deleteFile(name); }
    @Override public java.io.File getFileStreamPath(String name) { return base.getFileStreamPath(name); }
    @Override public android.database.sqlite.SQLiteDatabase openOrCreateDatabase(String name, int mode,
            android.database.sqlite.SQLiteDatabase.CursorFactory factory) {
        return base.openOrCreateDatabase(name, mode, factory);
    }
    @Override public android.database.sqlite.SQLiteDatabase openOrCreateDatabase(String name, int mode,
            android.database.sqlite.SQLiteDatabase.CursorFactory factory, android.database.DatabaseErrorHandler errorHandler) {
        return base.openOrCreateDatabase(name, mode, factory, errorHandler);
    }
    @Override public String[] fileList() { return base.fileList(); }
    @Override public java.io.File getDataDir() { return base.getDataDir(); }
    @Override public java.io.File getNoBackupFilesDir() { return base.getNoBackupFilesDir(); }
    @Override public java.io.File getCodeCacheDir() { return base.getCodeCacheDir(); }
    @Override public java.io.File getExternalFilesDir(String type) { return base.getExternalFilesDir(type); }
    @Override public java.io.File[] getExternalFilesDirs(String type) { return base.getExternalFilesDirs(type); }
    @Override public java.io.File getExternalCacheDir() { return base.getExternalCacheDir(); }
    @Override public java.io.File[] getExternalCacheDirs() { return base.getExternalCacheDirs(); }
    @Override public java.io.File getObbDir() { return base.getObbDir(); }
    @Override public java.io.File getDir(String name, int mode) { return base.getDir(name, mode); }
    @Override public java.io.File getDatabasePath(String name) { return base.getDatabasePath(name); }
    @Override public boolean deleteDatabase(String name) { return base.deleteDatabase(name); }
    @Override public String[] databaseList() { return base.databaseList(); }
    @Override public boolean deleteSharedPreferences(String name) { return base.deleteSharedPreferences(name); }
    @Override public Context createConfigurationContext(android.content.res.Configuration overrideConfiguration) { return base.createConfigurationContext(overrideConfiguration); }
    @Override public Context createPackageContext(String packageName, int flags) throws android.content.pm.PackageManager.NameNotFoundException { return base.createPackageContext(packageName, flags); }
    @Override public Context createDeviceProtectedStorageContext() { return base.createDeviceProtectedStorageContext(); }
    @Override public boolean isDeviceProtectedStorage() { return base.isDeviceProtectedStorage(); }
    @Override public int checkPermission(String permission, int pid, int uid) { return base.checkPermission(permission, pid, uid); }
    @Override public int checkCallingOrSelfPermission(String permission) { return base.checkCallingOrSelfPermission(permission); }
    @Override public int checkSelfPermission(String permission) { return base.checkSelfPermission(permission); }
    @Override public void enforceCallingOrSelfPermission(String permission, String message) { base.enforceCallingOrSelfPermission(permission, message); }
    @Override public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter) { return base.registerReceiver(receiver, filter); }
    @Override public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, int flags) { return base.registerReceiver(receiver, filter, flags); }
    @Override public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, String broadcastPermission, android.os.Handler scheduler) { return base.registerReceiver(receiver, filter, broadcastPermission, scheduler); }
    @Override public void unregisterReceiver(BroadcastReceiver receiver) { base.unregisterReceiver(receiver); }
    @Override public void sendBroadcast(Intent intent) { base.sendBroadcast(intent); }
    @Override public void sendBroadcast(Intent intent, String receiverPermission) { base.sendBroadcast(intent, receiverPermission); }
    @Override public void sendStickyBroadcast(Intent intent) { base.sendStickyBroadcast(intent); }
    @Override public void removeStickyBroadcast(Intent intent) { base.removeStickyBroadcast(intent); }
    @Override public ComponentName startService(Intent service) { return base.startService(service); }
    @Override public ComponentName startForegroundService(Intent service) { return base.startForegroundService(service); }
    @Override public boolean stopService(Intent service) { return base.stopService(service); }
    @Override public boolean bindService(Intent service, ServiceConnection conn, int flags) { return base.bindService(service, conn, flags); }
    @Override public void unbindService(ServiceConnection conn) { base.unbindService(conn); }
    @Override public void startActivity(Intent intent, android.os.Bundle options) { base.startActivity(intent, options); }
    @Override public void startActivities(Intent[] intents) { base.startActivities(intents); }
    @Override public void startActivities(Intent[] intents, android.os.Bundle options) { base.startActivities(intents, options); }
    @Override public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, String broadcastPermission,
            android.os.Handler scheduler, int flags) {
        return base.registerReceiver(receiver, filter, broadcastPermission, scheduler, flags);
    }
    @Override public android.view.Display getDisplay() { return base.getDisplay(); }
    @Override public boolean isUiContext() { return base.isUiContext(); }
    @Override public java.io.File[] getExternalMediaDirs() { return base.getExternalMediaDirs(); }
    @Override public void grantUriPermission(String toPackage, android.net.Uri uri, int modeFlags) { base.grantUriPermission(toPackage, uri, modeFlags); }
    @Override public void revokeUriPermission(android.net.Uri uri, int modeFlags) { base.revokeUriPermission(uri, modeFlags); }
    @Override public String getOpPackageName() { return base.getOpPackageName(); }
    @Override public java.util.concurrent.Executor getMainExecutor() { return base.getMainExecutor(); }
}
