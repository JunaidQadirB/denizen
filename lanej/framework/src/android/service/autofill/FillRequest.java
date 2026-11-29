package android.service.autofill;

import android.os.Bundle;
import android.view.inputmethod.InlineSuggestionsRequest;
import java.util.ArrayList;
import java.util.List;

/** A request to fill a screen. */
public final class FillRequest {
    public static final int FLAG_MANUAL_REQUEST = 0x1;

    private final int mId;
    private final List<FillContext> mContexts;
    private final Bundle mClientState;
    private final int mFlags;

    /** @hide */
    public FillRequest(int id, List<FillContext> contexts, Bundle clientState, int flags) {
        mId = id;
        mContexts = new ArrayList<>(contexts);
        mClientState = clientState;
        mFlags = flags;
    }

    public int getId() { return mId; }
    public List<FillContext> getFillContexts() { return mContexts; }
    public Bundle getClientState() { return mClientState; }
    public int getFlags() { return mFlags; }
    public InlineSuggestionsRequest getInlineSuggestionsRequest() { return null; }
}
