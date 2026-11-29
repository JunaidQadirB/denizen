package android.content;

/** An id linking related app state (a conversation) across surfaces. */
public final class LocusId {
    private final String mId;

    public LocusId(String id) {
        if (id == null || id.isEmpty()) throw new IllegalArgumentException("id cannot be empty");
        mId = id;
    }

    public String getId() { return mId; }

    @Override
    public boolean equals(Object o) { return o instanceof LocusId && ((LocusId) o).mId.equals(mId); }

    @Override
    public int hashCode() { return mId.hashCode(); }
}
