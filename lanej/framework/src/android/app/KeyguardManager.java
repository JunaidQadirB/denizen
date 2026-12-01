package android.app;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

/**
 * The lock screen service. The Mac's login is the lock, and an app running here is behind it,
 * already unlocked. There is no Android credential (PIN, pattern) to confirm, so the device is
 * reported as having no secure lock, as Android reports a device with none set: apps that would
 * show the credential screen get a null Intent, which they already handle.
 */
public class KeyguardManager {
    private final Handler mMain = new Handler(Looper.getMainLooper());

    /** @hide */
    public KeyguardManager() {}

    public boolean isDeviceLocked() { return false; }
    public boolean isDeviceSecure() { return false; }
    public boolean isKeyguardLocked() { return false; }
    public boolean isKeyguardSecure() { return false; }
    @Deprecated public boolean inKeyguardRestrictedInputMode() { return false; }

    /** Null, as on Android when isDeviceSecure() is false. */
    @Deprecated
    public Intent createConfirmDeviceCredentialIntent(CharSequence title, CharSequence description) { return null; }

    /** Nothing is locked: the callback hears success on the main thread, as after a dismissal. */
    public void requestDismissKeyguard(Activity activity, KeyguardDismissCallback callback) {
        if (callback != null) mMain.post(callback::onDismissSucceeded);
    }

    @Deprecated
    public KeyguardLock newKeyguardLock(String tag) { return new KeyguardLock(); }

    @Deprecated
    public void exitKeyguardSecurely(OnKeyguardExitResult callback) {
        if (callback != null) mMain.post(() -> callback.onKeyguardExitResult(true));
    }

    /** Told how a requestDismissKeyguard ended. */
    public abstract static class KeyguardDismissCallback {
        public void onDismissError() {}
        public void onDismissSucceeded() {}
        public void onDismissCancelled() {}
    }

    /** The old API to hold the lock screen off; there is none to hold. */
    @Deprecated
    public class KeyguardLock {
        KeyguardLock() {}

        public void disableKeyguard() {}
        public void reenableKeyguard() {}
    }

    @Deprecated
    public interface OnKeyguardExitResult {
        void onKeyguardExitResult(boolean success);
    }
}
