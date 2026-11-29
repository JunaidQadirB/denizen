package android.service.autofill;

import android.os.Bundle;
import java.util.ArrayList;
import java.util.List;

/** A request to save what the user typed. */
public final class SaveRequest {
    private final List<FillContext> mContexts;
    private final Bundle mClientState;

    /** @hide */
    public SaveRequest(List<FillContext> contexts, Bundle clientState) {
        mContexts = new ArrayList<>(contexts);
        mClientState = clientState;
    }

    public List<FillContext> getFillContexts() { return mContexts; }
    public Bundle getClientState() { return mClientState; }
}
