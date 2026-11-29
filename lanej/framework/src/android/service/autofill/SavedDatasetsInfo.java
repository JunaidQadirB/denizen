package android.service.autofill;

/** How many saved items of one kind a provider holds. */
public final class SavedDatasetsInfo {
    public static final String TYPE_OTHER = "other";
    public static final String TYPE_PASSWORDS = "passwords";

    private final String mType;
    private final int mCount;

    public SavedDatasetsInfo(String type, int count) {
        mType = type;
        mCount = count;
    }

    public String getType() { return mType; }
    public int getCount() { return mCount; }
}
