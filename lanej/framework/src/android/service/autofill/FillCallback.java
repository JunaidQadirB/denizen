package android.service.autofill;

/** Where a provider answers a fill request. */
public final class FillCallback {
    /** @hide */
    public FillCallback() {}

    public void onSuccess(FillResponse response) {}
    public void onFailure(CharSequence message) {}
}
