package android.content.res;

import android.os.ParcelFileDescriptor;
import java.io.Closeable;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/** A range of an open file: an asset's bytes inside a descriptor. */
public class AssetFileDescriptor implements Closeable {
    public static final long UNKNOWN_LENGTH = -1;

    private final ParcelFileDescriptor mFd;
    private final long mStartOffset;
    private final long mLength;

    public AssetFileDescriptor(ParcelFileDescriptor fd, long startOffset, long length) {
        if (fd == null) throw new IllegalArgumentException("fd must not be null");
        mFd = fd;
        mStartOffset = startOffset;
        mLength = length;
    }

    public AssetFileDescriptor(ParcelFileDescriptor fd, long startOffset, long length, android.os.Bundle extras) {
        this(fd, startOffset, length);
    }

    public ParcelFileDescriptor getParcelFileDescriptor() { return mFd; }
    public FileDescriptor getFileDescriptor() { return mFd.getFileDescriptor(); }
    public long getStartOffset() { return mStartOffset; }
    public long getDeclaredLength() { return mLength; }
    public android.os.Bundle getExtras() { return null; }

    /** The length of the range, or of the whole file from the start offset when it's unknown. */
    public long getLength() {
        if (mLength >= 0) return mLength;
        long size = mFd.getStatSize();
        return size >= 0 ? size - mStartOffset : UNKNOWN_LENGTH;
    }

    public FileInputStream createInputStream() throws IOException {
        FileInputStream in = new ParcelFileDescriptor.AutoCloseInputStream(mFd);
        if (mStartOffset > 0) in.getChannel().position(mStartOffset);
        return in;
    }

    public FileOutputStream createOutputStream() throws IOException {
        FileOutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(mFd);
        if (mStartOffset > 0) out.getChannel().position(mStartOffset);
        return out;
    }

    @Override
    public void close() throws IOException { mFd.close(); }

    @Override
    public String toString() {
        return "{AssetFileDescriptor: " + mFd + " start=" + mStartOffset + " len=" + mLength + "}";
    }
}
