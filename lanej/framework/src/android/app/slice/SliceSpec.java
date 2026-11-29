package android.app.slice;

/** A slice's format and revision. */
public final class SliceSpec {
    private final String mType;
    private final int mRevision;

    public SliceSpec(String type, int revision) {
        mType = type;
        mRevision = revision;
    }

    public String getType() { return mType; }
    public int getRevision() { return mRevision; }
}
