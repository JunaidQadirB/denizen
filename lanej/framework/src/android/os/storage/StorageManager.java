package android.os.storage;

import android.os.Environment;
import java.io.File;
import java.io.FileDescriptor;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Storage volumes and space. One volume, the primary shared storage at the app's external
 * storage directory; space figures are the Mac disk's, as File reports them.
 */
public class StorageManager {
    public static final UUID UUID_DEFAULT = UUID.fromString("41217664-9172-527a-b3d5-edabb50a7d69");
    public static final String ACTION_MANAGE_STORAGE = "android.os.storage.action.MANAGE_STORAGE";
    public static final String ACTION_CLEAR_APP_CACHE = "android.os.storage.action.CLEAR_APP_CACHE";
    public static final String EXTRA_UUID = "android.os.storage.extra.UUID";
    public static final String EXTRA_REQUESTED_BYTES = "android.os.storage.extra.REQUESTED_BYTES";
    public static final int FLAG_ALLOCATE_AGGRESSIVE = 1;

    /** @hide Created by ContextImpl. */
    public StorageManager() {}

    private StorageVolume primary() { return new StorageVolume(Environment.getExternalStorageDirectory()); }

    public List<StorageVolume> getStorageVolumes() { return Collections.singletonList(primary()); }
    public List<StorageVolume> getRecentStorageVolumes() { return getStorageVolumes(); }
    public StorageVolume getPrimaryStorageVolume() { return primary(); }

    /** The volume holding file: the primary one when file is under it, else null. */
    public StorageVolume getStorageVolume(File file) {
        StorageVolume v = primary();
        try {
            String root = v.getDirectory().getCanonicalPath();
            String path = file.getCanonicalPath();
            return path.equals(root) || path.startsWith(root + File.separator) ? v : null;
        } catch (IOException e) {
            return null;
        }
    }

    public StorageVolume getStorageVolume(android.net.Uri uri) { return primary(); }

    public UUID getUuidForPath(File path) throws IOException {
        if (!path.exists()) throw new java.io.FileNotFoundException(path.getPath());
        return UUID_DEFAULT;
    }

    public long getAllocatableBytes(UUID storageUuid) throws IOException {
        return Environment.getExternalStorageDirectory().getUsableSpace();
    }

    public long getAllocatableBytes(UUID storageUuid, int flags) throws IOException { return getAllocatableBytes(storageUuid); }

    public void allocateBytes(UUID storageUuid, long bytes) throws IOException {
        if (bytes > getAllocatableBytes(storageUuid)) {
            throw new IOException("Failed to allocate " + bytes + " bytes; only " + getAllocatableBytes(storageUuid) + " available");
        }
    }

    public void allocateBytes(FileDescriptor fd, long bytes) throws IOException {
        allocateBytes(UUID_DEFAULT, bytes);
    }

    public long getCacheQuotaBytes(UUID storageUuid) throws IOException { return getAllocatableBytes(storageUuid) / 10; }
    public long getCacheSizeBytes(UUID storageUuid) throws IOException { return 0; }
    public boolean isEncrypted(File file) { return true; }
    public static boolean isEncrypted() { return true; }
    public boolean isCacheBehaviorGroup(File path) { return false; }
    public boolean isCacheBehaviorTombstone(File path) { return false; }
    public void setCacheBehaviorGroup(File path, boolean group) {}
    public void setCacheBehaviorTombstone(File path, boolean tombstone) {}
    public boolean isAllocationSupported(FileDescriptor fd) { return false; }
    public boolean isCheckpointSupported() { return false; }

    /** OBBs are not mounted here; Android reports failure through the listener. */
    public boolean mountObb(String rawPath, String key, OnObbStateChangeListener listener) {
        if (listener != null) listener.onObbStateChange(rawPath, OnObbStateChangeListener.ERROR_INTERNAL);
        return false;
    }

    public boolean unmountObb(String rawPath, boolean force, OnObbStateChangeListener listener) { return false; }
    public boolean isObbMounted(String rawPath) { return false; }
    public String getMountedObbPath(String rawPath) { return null; }

    public void registerStorageVolumeCallback(java.util.concurrent.Executor executor, StorageVolumeCallback callback) {}
    public void unregisterStorageVolumeCallback(StorageVolumeCallback callback) {}

    public static class StorageVolumeCallback {
        public StorageVolumeCallback() {}
        public void onStateChanged(StorageVolume volume) {}
    }
}
