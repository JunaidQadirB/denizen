package android.os;

import java.io.File;

/**
 * Storage locations. "External storage" is a directory beside the app's data
 * (under the apps directory, never the Mac user's home), always mounted.
 */
public class Environment {
    /** @hide Set by ActivityThread to the app's external storage root. */
    public static final String EXTERNAL_DIR_PROPERTY = "android.denizen.external_storage";

    public static final String MEDIA_UNKNOWN = "unknown";
    public static final String MEDIA_REMOVED = "removed";
    public static final String MEDIA_UNMOUNTED = "unmounted";
    public static final String MEDIA_MOUNTED = "mounted";
    public static final String MEDIA_MOUNTED_READ_ONLY = "mounted_ro";
    public static final String MEDIA_SHARED = "shared";
    public static String DIRECTORY_MUSIC = "Music";
    public static String DIRECTORY_PODCASTS = "Podcasts";
    public static String DIRECTORY_RINGTONES = "Ringtones";
    public static String DIRECTORY_ALARMS = "Alarms";
    public static String DIRECTORY_NOTIFICATIONS = "Notifications";
    public static String DIRECTORY_PICTURES = "Pictures";
    public static String DIRECTORY_MOVIES = "Movies";
    public static String DIRECTORY_DOWNLOADS = "Download";
    public static String DIRECTORY_DCIM = "DCIM";
    public static String DIRECTORY_DOCUMENTS = "Documents";
    public static String DIRECTORY_SCREENSHOTS = "Screenshots";
    public static String DIRECTORY_AUDIOBOOKS = "Audiobooks";
    public static String DIRECTORY_RECORDINGS = "Recordings";

    public Environment() {}

    public static File getExternalStorageDirectory() {
        String dir = System.getProperty(EXTERNAL_DIR_PROPERTY);
        if (dir == null) throw new IllegalStateException("external storage is not set up (no app is running)");
        File f = new File(dir);
        if (!f.isDirectory() && !f.mkdirs()) android.util.Log.w("Environment", "Cannot create " + f);
        return f;
    }

    public static File getExternalStoragePublicDirectory(String type) {
        return type == null ? getExternalStorageDirectory() : new File(getExternalStorageDirectory(), type);
    }

    public static String getExternalStorageState() { return MEDIA_MOUNTED; }
    public static String getExternalStorageState(File path) { return MEDIA_MOUNTED; }
    public static String getStorageState(File path) { return MEDIA_MOUNTED; }
    public static boolean isExternalStorageRemovable() { return false; }
    public static boolean isExternalStorageRemovable(File path) { return false; }
    public static boolean isExternalStorageEmulated() { return true; }
    public static boolean isExternalStorageEmulated(File path) { return true; }
    public static boolean isExternalStorageLegacy() { return true; }
    public static boolean isExternalStorageManager() { return false; }
    public static File getDataDirectory() { return getExternalStorageDirectory().getParentFile(); }
    public static File getRootDirectory() { return new File("/system"); }
    public static File getDownloadCacheDirectory() { return new File(getDataDirectory(), "cache"); }
    public static File getStorageDirectory() { return getExternalStorageDirectory().getParentFile(); }
}
