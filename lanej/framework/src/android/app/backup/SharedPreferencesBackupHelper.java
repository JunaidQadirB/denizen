package android.app.backup;

import android.content.Context;
import android.os.ParcelFileDescriptor;

/** Backs up named SharedPreferences files. Backups never run here (see BackupManager). */
public class SharedPreferencesBackupHelper implements BackupHelper {
    private final Context mContext;
    private final String[] mPrefGroups;

    public SharedPreferencesBackupHelper(Context context, String... prefGroups) {
        mContext = context;
        mPrefGroups = prefGroups;
    }

    @Override public void performBackup(ParcelFileDescriptor oldState, BackupDataOutput data, ParcelFileDescriptor newState) {}
    @Override public void restoreEntity(BackupDataInputStream data) {}
    @Override public void writeNewStateDescription(ParcelFileDescriptor newState) {}
}
