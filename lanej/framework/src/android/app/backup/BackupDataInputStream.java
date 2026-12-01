package android.app.backup;

import java.io.InputStream;

/** One restored entity, as a stream. No restore runs here, so none is ever handed out. */
public class BackupDataInputStream extends InputStream {
    private BackupDataInputStream() {}

    public String getKey() { return null; }
    public int size() { return 0; }

    @Override
    public int read() { return -1; }
}
