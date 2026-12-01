package android.app.backup;

import android.content.ContextWrapper;
import android.os.ParcelFileDescriptor;
import java.io.IOException;

/**
 * The agent an app declares (android:backupAgent) to back up its data. Backups never run here
 * (see BackupManager), so the system never calls it.
 */
public abstract class BackupAgent extends ContextWrapper {
    public static final int TYPE_FILE = 1;
    public static final int TYPE_DIRECTORY = 2;
    public static final int TYPE_SYMLINK = 3;
    public static final int FLAG_CLIENT_SIDE_ENCRYPTION_ENABLED = 1;
    public static final int FLAG_DEVICE_TO_DEVICE_TRANSFER = 2;

    public BackupAgent() {
        super(null);
    }

    public void onCreate() {}
    public void onDestroy() {}

    public abstract void onBackup(ParcelFileDescriptor oldState, BackupDataOutput data, ParcelFileDescriptor newState)
            throws IOException;

    public abstract void onRestore(BackupDataInput data, int appVersionCode, ParcelFileDescriptor newState)
            throws IOException;

    public void onRestore(BackupDataInput data, long appVersionCode, ParcelFileDescriptor newState) throws IOException {
        onRestore(data, (int) appVersionCode, newState);
    }

    public void onQuotaExceeded(long backupDataBytes, long quotaBytes) {}
    public void onRestoreFinished() {}
}
