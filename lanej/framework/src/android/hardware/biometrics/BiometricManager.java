package android.hardware.biometrics;

/** Biometric sign-in. Touch ID is not offered to apps yet, so no hardware is reported. */
public class BiometricManager {
    public static final int BIOMETRIC_SUCCESS = 0;
    public static final int BIOMETRIC_ERROR_HW_UNAVAILABLE = 1;
    public static final int BIOMETRIC_ERROR_NONE_ENROLLED = 11;
    public static final int BIOMETRIC_ERROR_NO_HARDWARE = 12;
    public static final int BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED = 15;

    /** Which kinds of sign-in an app asks about. */
    public interface Authenticators {
        int BIOMETRIC_STRONG = 0x000F;
        int BIOMETRIC_WEAK = 0x00FF;
        int DEVICE_CREDENTIAL = 1 << 15;
    }

    /** @hide */
    public BiometricManager() {}

    @Deprecated public int canAuthenticate() { return BIOMETRIC_ERROR_NO_HARDWARE; }
    public int canAuthenticate(int authenticators) { return BIOMETRIC_ERROR_NO_HARDWARE; }
}
