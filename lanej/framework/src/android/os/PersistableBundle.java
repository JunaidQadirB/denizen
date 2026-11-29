package android.os;

/** A Bundle of only persistable values (here the same in-memory map). */
public final class PersistableBundle extends BaseBundle implements Cloneable, Parcelable {
    public static final PersistableBundle EMPTY = new PersistableBundle();

    public static final Parcelable.Creator<PersistableBundle> CREATOR = new Parcelable.Creator<PersistableBundle>() {
        @Override public PersistableBundle createFromParcel(Parcel in) { return (PersistableBundle) in.readValue(null); }
        @Override public PersistableBundle[] newArray(int size) { return new PersistableBundle[size]; }
    };

    public PersistableBundle() {}

    public PersistableBundle(PersistableBundle other) {
        super(other);
    }

    public void putPersistableBundle(String key, PersistableBundle value) { mMap.put(key, value); }
    public PersistableBundle getPersistableBundle(String key) { return typed(key, PersistableBundle.class); }

    @Override public Object clone() { return new PersistableBundle(this); }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) { dest.writeValue(this); }
}
