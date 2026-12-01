package android.app.backup;

import java.io.IOException;

/** Where a backup agent writes its entities. No backup runs here, so none is ever handed out. */
public class BackupDataOutput {
    private BackupDataOutput() {}

    public long getQuota() { return 0; }
    public int getTransportFlags() { return 0; }
    public int writeEntityHeader(String key, int dataSize) throws IOException { throw new IOException("no backup in progress"); }
    public int writeEntityData(byte[] data, int size) throws IOException { throw new IOException("no backup in progress"); }
}
