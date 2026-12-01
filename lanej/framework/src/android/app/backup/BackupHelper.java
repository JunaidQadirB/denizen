package android.app.backup;

import android.os.ParcelFileDescriptor;

/** One part of a BackupAgentHelper's backup. */
public interface BackupHelper {
    void performBackup(ParcelFileDescriptor oldState, BackupDataOutput data, ParcelFileDescriptor newState);
    void restoreEntity(BackupDataInputStream data);
    void writeNewStateDescription(ParcelFileDescriptor newState);
}
