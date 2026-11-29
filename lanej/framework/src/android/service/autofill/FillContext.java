package android.service.autofill;

import android.app.assist.AssistStructure;

/** The screen state one fill request saw. */
public final class FillContext {
    private final int mRequestId;
    private final AssistStructure mStructure;

    /** @hide */
    public FillContext(int requestId, AssistStructure structure) {
        mRequestId = requestId;
        mStructure = structure;
    }

    public int getRequestId() { return mRequestId; }
    public AssistStructure getStructure() { return mStructure; }
}
