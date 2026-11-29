package android.service.autofill;

import android.app.slice.Slice;
import android.widget.inline.InlinePresentationSpec;

/** How a dataset looks as an inline (keyboard) suggestion. */
public final class InlinePresentation {
    private final Slice mSlice;
    private final InlinePresentationSpec mSpec;
    private final boolean mPinned;

    public InlinePresentation(Slice slice, InlinePresentationSpec inlinePresentationSpec, boolean pinned) {
        mSlice = slice;
        mSpec = inlinePresentationSpec;
        mPinned = pinned;
    }

    public Slice getSlice() { return mSlice; }
    public InlinePresentationSpec getInlinePresentationSpec() { return mSpec; }
    public boolean isPinned() { return mPinned; }
}
