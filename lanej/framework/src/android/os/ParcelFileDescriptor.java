package android.os;

import java.io.Closeable;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;

/** An open file, as content providers hand them out (openFile). */
public class ParcelFileDescriptor implements Closeable {
    public static final int MODE_READ_ONLY = 0x10000000;
    public static final int MODE_WRITE_ONLY = 0x20000000;
    public static final int MODE_READ_WRITE = 0x30000000;
    public static final int MODE_CREATE = 0x08000000;
    public static final int MODE_TRUNCATE = 0x04000000;
    public static final int MODE_APPEND = 0x02000000;

    private final RandomAccessFile mFile;

    private ParcelFileDescriptor(RandomAccessFile file) {
        mFile = file;
    }

    public static ParcelFileDescriptor open(File file, int mode) throws FileNotFoundException {
        if ((mode & MODE_READ_WRITE) == 0) throw new IllegalArgumentException("Bad mode: " + mode);
        boolean write = (mode & MODE_WRITE_ONLY) != 0;
        if (write && (mode & MODE_CREATE) == 0 && !file.exists()) throw new FileNotFoundException(file.getPath());
        RandomAccessFile raf = new RandomAccessFile(file, write ? "rw" : "r");
        try {
            if ((mode & MODE_TRUNCATE) != 0) raf.setLength(0);
            if ((mode & MODE_APPEND) != 0) raf.seek(raf.length());
        } catch (IOException e) {
            try {
                raf.close();
            } catch (IOException ignored) {
                // the open failed already; that is the error to report
            }
            throw new FileNotFoundException(file.getPath() + ": " + e.getMessage());
        }
        return new ParcelFileDescriptor(raf);
    }

    /** "r", "w", "wt", "wa", "rw", "rwt", as ContentResolver.openFileDescriptor takes them. */
    public static int parseMode(String mode) {
        switch (mode) {
            case "r": return MODE_READ_ONLY;
            case "w":
            case "wt": return MODE_WRITE_ONLY | MODE_CREATE | MODE_TRUNCATE;
            case "wa": return MODE_WRITE_ONLY | MODE_CREATE | MODE_APPEND;
            case "rw": return MODE_READ_WRITE | MODE_CREATE;
            case "rwt": return MODE_READ_WRITE | MODE_CREATE | MODE_TRUNCATE;
            default: throw new IllegalArgumentException("Bad mode: " + mode);
        }
    }

    public FileDescriptor getFileDescriptor() {
        try {
            return mFile.getFD();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public long getStatSize() {
        try {
            return mFile.length();
        } catch (IOException e) {
            return -1;
        }
    }

    @Override
    public void close() throws IOException {
        mFile.close();
    }

    public static class AutoCloseInputStream extends FileInputStream {
        private final ParcelFileDescriptor mPfd;

        public AutoCloseInputStream(ParcelFileDescriptor pfd) {
            super(pfd.getFileDescriptor());
            mPfd = pfd;
        }

        @Override
        public void close() throws IOException {
            try {
                super.close();
            } finally {
                mPfd.close();
            }
        }
    }

    public static class AutoCloseOutputStream extends FileOutputStream {
        private final ParcelFileDescriptor mPfd;

        public AutoCloseOutputStream(ParcelFileDescriptor pfd) {
            super(pfd.getFileDescriptor());
            mPfd = pfd;
        }

        @Override
        public void close() throws IOException {
            try {
                super.close();
            } finally {
                mPfd.close();
            }
        }
    }
}
