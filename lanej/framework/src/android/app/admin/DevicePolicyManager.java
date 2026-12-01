package android.app.admin;

import android.content.ComponentName;
import java.util.List;

/**
 * Device administration. No app can become a device admin here (the Mac's own management is
 * not Android's), so none is active: queries answer as for an app whose admin the user never
 * enabled, and the actions that need an active admin throw SecurityException, as on Android.
 */
public class DevicePolicyManager {
    public static final String ACTION_ADD_DEVICE_ADMIN = "android.app.action.ADD_DEVICE_ADMIN";
    public static final String ACTION_SET_NEW_PASSWORD = "android.app.action.SET_NEW_PASSWORD";
    public static final String ACTION_START_ENCRYPTION = "android.app.action.START_ENCRYPTION";
    public static final String ACTION_DEVICE_POLICY_MANAGER_STATE_CHANGED =
            "android.app.action.DEVICE_POLICY_MANAGER_STATE_CHANGED";
    public static final String EXTRA_DEVICE_ADMIN = "android.app.extra.DEVICE_ADMIN";
    public static final String EXTRA_ADD_EXPLANATION = "android.app.extra.ADD_EXPLANATION";
    public static final int PASSWORD_QUALITY_UNSPECIFIED = 0;
    public static final int PASSWORD_QUALITY_BIOMETRIC_WEAK = 0x8000;
    public static final int PASSWORD_QUALITY_SOMETHING = 0x10000;
    public static final int PASSWORD_QUALITY_NUMERIC = 0x20000;
    public static final int PASSWORD_QUALITY_NUMERIC_COMPLEX = 0x30000;
    public static final int PASSWORD_QUALITY_ALPHABETIC = 0x40000;
    public static final int PASSWORD_QUALITY_ALPHANUMERIC = 0x50000;
    public static final int PASSWORD_QUALITY_COMPLEX = 0x60000;
    public static final int PASSWORD_COMPLEXITY_NONE = 0;
    public static final int PASSWORD_COMPLEXITY_LOW = 0x10000;
    public static final int PASSWORD_COMPLEXITY_MEDIUM = 0x30000;
    public static final int PASSWORD_COMPLEXITY_HIGH = 0x50000;
    public static final int ENCRYPTION_STATUS_UNSUPPORTED = 0;
    public static final int ENCRYPTION_STATUS_INACTIVE = 1;
    public static final int ENCRYPTION_STATUS_ACTIVATING = 2;
    public static final int ENCRYPTION_STATUS_ACTIVE = 3;
    public static final int ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY = 4;
    public static final int ENCRYPTION_STATUS_ACTIVE_PER_USER = 5;
    public static final int KEYGUARD_DISABLE_FEATURES_NONE = 0;
    public static final int KEYGUARD_DISABLE_WIDGETS_ALL = 1;
    public static final int KEYGUARD_DISABLE_SECURE_CAMERA = 2;
    public static final int KEYGUARD_DISABLE_SECURE_NOTIFICATIONS = 4;
    public static final int KEYGUARD_DISABLE_FINGERPRINT = 32;
    public static final int KEYGUARD_DISABLE_FEATURES_ALL = 0x7fffffff;
    public static final int WIPE_EXTERNAL_STORAGE = 1;
    public static final int WIPE_RESET_PROTECTION_DATA = 2;
    public static final int RESET_PASSWORD_REQUIRE_ENTRY = 1;
    public static final int FLAG_EVICT_CREDENTIAL_ENCRYPTION_KEY = 1;

    /** @hide */
    public DevicePolicyManager() {}

    public boolean isAdminActive(ComponentName admin) { return false; }
    /** Null when no admin is active, as on Android. */
    public List<ComponentName> getActiveAdmins() { return null; }
    public boolean isDeviceOwnerApp(String packageName) { return false; }
    public boolean isProfileOwnerApp(String packageName) { return false; }
    public boolean isDeviceManaged() { return false; }
    public boolean isLockTaskPermitted(String pkg) { return false; }
    public boolean isDeviceIdAttestationSupported() { return false; }
    public boolean getCameraDisabled(ComponentName admin) { return false; }
    public boolean getScreenCaptureDisabled(ComponentName admin) { return false; }
    public int getKeyguardDisabledFeatures(ComponentName admin) { return KEYGUARD_DISABLE_FEATURES_NONE; }
    public int getPasswordQuality(ComponentName admin) { return PASSWORD_QUALITY_UNSPECIFIED; }
    public int getPasswordMinimumLength(ComponentName admin) { return 0; }
    public int getPasswordComplexity() { return PASSWORD_COMPLEXITY_NONE; }
    public int getCurrentFailedPasswordAttempts() { return 0; }
    public int getMaximumFailedPasswordsForWipe(ComponentName admin) { return 0; }
    public long getMaximumTimeToLock(ComponentName admin) { return 0; }
    public boolean isActivePasswordSufficient() { return true; }
    /** Android's own storage encryption does not exist here. */
    public int getStorageEncryptionStatus() { return ENCRYPTION_STATUS_UNSUPPORTED; }
    public boolean getStorageEncryption(ComponentName admin) { return false; }
    public void removeActiveAdmin(ComponentName admin) {}
    public boolean hasGrantedPolicy(ComponentName admin, int usesPolicy) {
        throw notActive(admin);
    }

    public void lockNow() { throw notActive(null); }
    public void lockNow(int flags) { throw notActive(null); }
    public void wipeData(int flags) { throw notActive(null); }
    public boolean resetPassword(String password, int flags) { throw notActive(null); }
    public void setCameraDisabled(ComponentName admin, boolean disabled) { throw notActive(admin); }
    public void setKeyguardDisabledFeatures(ComponentName admin, int which) { throw notActive(admin); }
    public void setMaximumTimeToLock(ComponentName admin, long timeMs) { throw notActive(admin); }
    public void setMaximumFailedPasswordsForWipe(ComponentName admin, int num) { throw notActive(admin); }
    public void setPasswordQuality(ComponentName admin, int quality) { throw notActive(admin); }
    public void setPasswordMinimumLength(ComponentName admin, int length) { throw notActive(admin); }
    public int setStorageEncryption(ComponentName admin, boolean encrypt) { throw notActive(admin); }

    private static SecurityException notActive(ComponentName admin) {
        return new SecurityException(admin == null ? "No active admin owned by uid " + android.os.Process.myUid()
                : "Admin " + admin + " does not own the profile");
    }
}
