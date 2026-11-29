package android.service.autofill;

import android.content.IntentSender;

/** Where a provider answers a save request. */
public final class SaveCallback {
    /** @hide */
    public SaveCallback() {}

    public void onSuccess() {}
    public void onSuccess(IntentSender intentSender) {}
    public void onFailure(CharSequence message) {}
}
