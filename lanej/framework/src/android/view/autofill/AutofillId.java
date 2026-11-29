package android.view.autofill;

/** Identifies a view for autofill (no autofill service runs here). */
public final class AutofillId {
    private final int mViewId;

    public AutofillId(int viewId) {
        mViewId = viewId;
    }

    @Override public boolean equals(Object o) { return o instanceof AutofillId && ((AutofillId) o).mViewId == mViewId; }
    @Override public int hashCode() { return mViewId; }
    @Override public String toString() { return Integer.toString(mViewId); }
}
