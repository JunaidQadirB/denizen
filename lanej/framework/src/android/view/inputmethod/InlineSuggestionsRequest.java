package android.view.inputmethod;

import android.widget.inline.InlinePresentationSpec;
import java.util.ArrayList;
import java.util.List;

/** A keyboard's request for inline autofill suggestions; none are made here. */
public final class InlineSuggestionsRequest {
    public static final int SUGGESTION_COUNT_UNLIMITED = Integer.MAX_VALUE;

    private final int mMaxSuggestionCount;
    private final List<InlinePresentationSpec> mSpecs;

    /** @hide */
    public InlineSuggestionsRequest(int maxSuggestionCount, List<InlinePresentationSpec> specs) {
        mMaxSuggestionCount = maxSuggestionCount;
        mSpecs = new ArrayList<>(specs);
    }

    public int getMaxSuggestionCount() { return mMaxSuggestionCount; }
    public List<InlinePresentationSpec> getInlinePresentationSpecs() { return mSpecs; }
}
