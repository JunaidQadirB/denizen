package android.app.backup;

import android.content.Context;

/**
 * Android's cloud backup. Nothing is backed up from here (an app's data lives in its folder on
 * the Mac, which the Mac's own backups cover), so telling it data changed does nothing and
 * restores have nothing to restore.
 */
public class BackupManager {
    public static final int SUCCESS = 0;
    public static final int ERROR_BACKUP_NOT_ALLOWED = -2001;
    public static final int ERROR_PACKAGE_NOT_FOUND = -2002;
    public static final int ERROR_TRANSPORT_ABORTED = -1000;

    private final Context mContext;

    public BackupManager(Context context) {
        mContext = context;
    }

    public void dataChanged() {}
    public static void dataChanged(String packageName) {}

    /** No restore set exists: -1, as Android returns when the restore cannot start. */
    @Deprecated
    public int requestRestore(RestoreObserver observer) { return -1; }

    public boolean isBackupEnabled() { return false; }
}
