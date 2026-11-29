package android.view.autofill;

import android.graphics.Rect;
import android.view.View;

/**
 * Autofill. No autofill service runs on the Mac side, so autofill is off: the notifications
 * views send are accepted and nothing is ever filled in.
 */
public final class AutofillManager {
    public static final int FLAG_MANUAL_REQUEST = 0x1;
    public static final String EXTRA_ASSIST_STRUCTURE = "android.view.autofill.extra.ASSIST_STRUCTURE";
    public static final String EXTRA_AUTHENTICATION_RESULT = "android.view.autofill.extra.AUTHENTICATION_RESULT";

    /** Told about an autofill UI the service would show. */
    public abstract static class AutofillCallback {
        public static final int EVENT_INPUT_SHOWN = 1;
        public static final int EVENT_INPUT_HIDDEN = 2;
        public static final int EVENT_INPUT_UNAVAILABLE = 3;

        public void onAutofillEvent(View view, int event) {}
        public void onAutofillEvent(View view, int virtualId, int event) {}
    }

    /** @hide */
    public AutofillManager() {}

    public boolean isEnabled() { return false; }
    public boolean isAutofillSupported() { return false; }
    public boolean hasEnabledAutofillServices() { return false; }
    public boolean isFieldClassificationEnabled() { return false; }
    public android.content.ComponentName getAutofillServiceComponentName() { return null; }
    public void requestAutofill(View view) {}
    public void requestAutofill(View view, int virtualId, Rect absBounds) {}
    public void notifyViewEntered(View view) {}
    public void notifyViewEntered(View view, int virtualId, Rect absBounds) {}
    public void notifyViewExited(View view) {}
    public void notifyViewExited(View view, int virtualId) {}
    public void notifyViewVisibilityChanged(View view, boolean isVisible) {}
    public void notifyViewVisibilityChanged(View view, int virtualId, boolean isVisible) {}
    public void notifyValueChanged(View view) {}
    public void notifyValueChanged(View view, int virtualId, AutofillValue value) {}
    public void notifyViewClicked(View view) {}
    public void notifyViewClicked(View view, int virtualId) {}
    public void commit() {}
    public void cancel() {}
    public void disableAutofillServices() {}
    public void registerCallback(AutofillCallback callback) {}
    public void unregisterCallback(AutofillCallback callback) {}
}
