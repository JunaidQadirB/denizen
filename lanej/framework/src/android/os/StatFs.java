package android.os;

import android.system.ErrnoException;
import android.system.Os;
import android.system.StructStatVfs;

/** Space on the file system holding a path (statvfs). */
public class StatFs {
    private StructStatVfs mStat;

    public StatFs(String path) {
        mStat = statvfs(path);
    }

    public void restat(String path) {
        mStat = statvfs(path);
    }

    private static StructStatVfs statvfs(String path) {
        try {
            return Os.statvfs(path);
        } catch (ErrnoException e) {
            throw new IllegalArgumentException("Invalid path: " + path, e);
        }
    }

    @Deprecated public int getBlockSize() { return (int) mStat.f_frsize; }
    public long getBlockSizeLong() { return mStat.f_frsize; }
    @Deprecated public int getBlockCount() { return (int) mStat.f_blocks; }
    public long getBlockCountLong() { return mStat.f_blocks; }
    @Deprecated public int getFreeBlocks() { return (int) mStat.f_bfree; }
    public long getFreeBlocksLong() { return mStat.f_bfree; }
    public long getFreeBytes() { return mStat.f_bfree * mStat.f_frsize; }
    @Deprecated public int getAvailableBlocks() { return (int) mStat.f_bavail; }
    public long getAvailableBlocksLong() { return mStat.f_bavail; }
    public long getAvailableBytes() { return mStat.f_bavail * mStat.f_frsize; }
    public long getTotalBytes() { return mStat.f_blocks * mStat.f_frsize; }
}
