package android.app.backup;

import android.content.Context;
import android.os.ParcelFileDescriptor;

/** Backs up named files in the app's files folder. Backups never run here (see BackupManager). */
public class FileBackupHelper implements BackupHelper {
    private final Context mContext;
    private final String[] mFiles;

    public FileBackupHelper(Context context, String... files) {
        mContext = context;
        mFiles = files;
    }

    @Override public void performBackup(ParcelFileDescriptor oldState, BackupDataOutput data, ParcelFileDescriptor newState) {}
    @Override public void restoreEntity(BackupDataInputStream data) {}
    @Override public void writeNewStateDescription(ParcelFileDescriptor newState) {}
}
