package android.nfc;

/** An NFC tag (never discovered here: there is no NFC hardware). */
public final class Tag implements android.os.Parcelable {
    private Tag() {}
    public byte[] getId() { return new byte[0]; }
    public String[] getTechList() { return new String[0]; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) {}
}
