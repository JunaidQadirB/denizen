package android.text;

/** A span that can be parceled. */
public interface ParcelableSpan extends android.os.Parcelable {
    int getSpanTypeId();
}
