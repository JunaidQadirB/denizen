package android.app.backup;

import android.os.ParcelFileDescriptor;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** A BackupAgent made of helpers, each under a key. Never called here (see BackupManager). */
public class BackupAgentHelper extends BackupAgent {
    private final Map<String, BackupHelper> mHelpers = new LinkedHashMap<>();

    public BackupAgentHelper() {}

    public void addHelper(String keyPrefix, BackupHelper helper) {
        mHelpers.put(keyPrefix, helper);
    }

    @Override
    public void onBackup(ParcelFileDescriptor oldState, BackupDataOutput data, ParcelFileDescriptor newState)
            throws IOException {
        for (BackupHelper h : mHelpers.values()) h.performBackup(oldState, data, newState);
    }

    @Override
    public void onRestore(BackupDataInput data, int appVersionCode, ParcelFileDescriptor newState) throws IOException {
        for (BackupHelper h : mHelpers.values()) h.writeNewStateDescription(newState);
    }
}
