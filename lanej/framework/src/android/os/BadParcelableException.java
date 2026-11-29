package android.os;

/** A Parcelable could not be read from a Parcel. */
public class BadParcelableException extends android.util.AndroidRuntimeException {
    public BadParcelableException(String msg) { super(msg); }
    public BadParcelableException(Exception cause) { super(cause); }
}
