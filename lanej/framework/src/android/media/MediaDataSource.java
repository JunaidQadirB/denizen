package android.media;

import java.io.Closeable;
import java.io.IOException;

/** Media bytes an app supplies itself. */
public abstract class MediaDataSource implements Closeable {
    public MediaDataSource() {}

    public abstract int readAt(long position, byte[] buffer, int offset, int size) throws IOException;

    public abstract long getSize() throws IOException;
}
