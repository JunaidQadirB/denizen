package android.os;

/** An object that can be written to and restored from a Parcel. */
public interface Parcelable {
    int PARCELABLE_WRITE_RETURN_VALUE = 0x0001;
    int CONTENTS_FILE_DESCRIPTOR = 0x0001;

    int describeContents();
    void writeToParcel(Parcel dest, int flags);

    /** Makes instances from a Parcel. */
    interface Creator<T> {
        T createFromParcel(Parcel source);
        T[] newArray(int size);
    }

    /** A Creator that is told the class loader. */
    interface ClassLoaderCreator<T> extends Creator<T> {
        T createFromParcel(Parcel source, ClassLoader loader);
    }
}
