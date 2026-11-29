package android.app;

import android.content.Intent;

/** The lock screen service. The Mac's login is the lock: an app running here is unlocked. */
public class KeyguardManager {
    /** @hide */
    public KeyguardManager() {}

    public boolean isDeviceLocked() { return false; }
    public boolean isDeviceSecure() { return true; }
    public boolean isKeyguardLocked() { return false; }
    public boolean isKeyguardSecure() { return true; }

    /** Android shows its credential screen; there is none to show here, so none is offered. */
    @Deprecated
    public Intent createConfirmDeviceCredentialIntent(CharSequence title, CharSequence description) { return null; }
}
