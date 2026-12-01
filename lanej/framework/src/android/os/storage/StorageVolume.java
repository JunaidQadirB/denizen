package android.os.storage;

import android.content.Context;
import android.content.Intent;
import android.os.Environment;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.UserHandle;
import java.io.File;
import java.util.UUID;

/** A storage volume. There is one: the primary, emulated shared storage (the app's external storage). */
public final class StorageVolume implements Parcelable {
    public static final String EXTRA_STORAGE_VOLUME = "android.os.storage.extra.STORAGE_VOLUME";

    private final File mPath;

    StorageVolume(File path) { mPath = path; }

    public File getDirectory() { return mPath; }
    /** @hide but widely reflected on: the volume's root path. */
    public String getPath() { return mPath.getPath(); }
    public String getDescription(Context context) { return "Internal shared storage"; }
    public boolean isPrimary() { return true; }
    public boolean isRemovable() { return false; }
    public boolean isEmulated() { return true; }
    public String getUuid() { return null; }
    public UUID getStorageUuid() { return StorageManager.UUID_DEFAULT; }
    public String getMediaStoreVolumeName() { return android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY; }
    public String getState() { return Environment.MEDIA_MOUNTED; }
    public UserHandle getOwner() { return android.os.Process.myUserHandle(); }

    /** Picking a folder needs a documents UI, which is not available; the Intent is Android's. */
    public Intent createOpenDocumentTreeIntent() {
        return new Intent("android.intent.action.OPEN_DOCUMENT_TREE");
    }

    @Deprecated public Intent createAccessIntent(String directoryName) { return null; }

    @Override public boolean equals(Object obj) { return obj instanceof StorageVolume && ((StorageVolume) obj).mPath.equals(mPath); }
    @Override public int hashCode() { return mPath.hashCode(); }
    @Override public String toString() { return getDescription(null); }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) { dest.writeString(mPath.getPath()); }

    public static final Creator<StorageVolume> CREATOR = new Creator<StorageVolume>() {
        @Override public StorageVolume createFromParcel(Parcel in) { return new StorageVolume(new File(in.readString())); }
        @Override public StorageVolume[] newArray(int size) { return new StorageVolume[size]; }
    };
}
