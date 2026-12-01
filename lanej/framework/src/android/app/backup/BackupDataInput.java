package android.app.backup;

import java.io.IOException;

/** A restore's entities. No restore runs here, so none is ever handed out. */
public class BackupDataInput {
    private BackupDataInput() {}

    public boolean readNextHeader() throws IOException { return false; }
    public String getKey() { throw new IllegalStateException("no entity"); }
    public int getDataSize() { throw new IllegalStateException("no entity"); }
    public int readEntityData(byte[] data, int offset, int size) throws IOException { throw new IOException("no entity"); }
    public void skipEntityData() throws IOException {}
}
