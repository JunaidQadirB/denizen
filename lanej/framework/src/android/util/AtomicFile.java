package android.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;

/** Writes a file whole: to a ".new" file first, renamed over the base on success. */
public class AtomicFile {
    private final File mBaseName;
    private final File mNewName;

    public AtomicFile(File baseName) {
        mBaseName = baseName;
        mNewName = new File(baseName.getPath() + ".new");
    }

    public File getBaseFile() { return mBaseName; }

    public FileOutputStream startWrite() throws IOException {
        File parent = mNewName.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) throw new IOException("Cannot create " + parent);
        return new FileOutputStream(mNewName);
    }

    public void finishWrite(FileOutputStream str) {
        if (str == null) return;
        try {
            str.getFD().sync();
            str.close();
            if (!mNewName.renameTo(mBaseName)) Log.e("AtomicFile", "Failed to rename " + mNewName + " to " + mBaseName);
        } catch (IOException e) {
            Log.e("AtomicFile", "Failed to finish write", e);
        }
    }

    public void failWrite(FileOutputStream str) {
        if (str == null) return;
        try {
            str.close();
        } catch (IOException e) {
            Log.e("AtomicFile", "Failed to close", e);
        }
        if (!mNewName.delete()) Log.w("AtomicFile", "Failed to delete " + mNewName);
    }

    public FileInputStream openRead() throws FileNotFoundException {
        return new FileInputStream(mBaseName);
    }

    public byte[] readFully() throws IOException {
        return java.nio.file.Files.readAllBytes(mBaseName.toPath());
    }

    public void delete() {
        mNewName.delete();
        mBaseName.delete();
    }
}
