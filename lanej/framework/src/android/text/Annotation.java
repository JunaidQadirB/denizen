package android.text;

/** A key/value pair attached to a range of text (from <annotation> in string resources). */
public class Annotation implements ParcelableSpan {
    private final String mKey;
    private final String mValue;

    public Annotation(String key, String value) {
        mKey = key;
        mValue = value;
    }

    public String getKey() { return mKey; }
    public String getValue() { return mValue; }
    public int getSpanTypeId() { return 18; }
    public int describeContents() { return 0; }
    public void writeToParcel(android.os.Parcel dest, int flags) {
        dest.writeString(mKey);
        dest.writeString(mValue);
    }
}
