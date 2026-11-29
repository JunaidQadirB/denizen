package android.hardware.biometrics;

import android.content.Context;
import android.content.DialogInterface;
import android.os.CancellationSignal;
import java.util.concurrent.Executor;

/** The system's biometric sign-in sheet. There is no biometric hardware for apps here: every attempt errors. */
public class BiometricPrompt {
    public static final int BIOMETRIC_ERROR_HW_UNAVAILABLE = 1;
    public static final int BIOMETRIC_ERROR_CANCELED = 5;
    public static final int BIOMETRIC_ERROR_USER_CANCELED = 10;
    public static final int BIOMETRIC_ERROR_NO_BIOMETRICS = 11;
    public static final int BIOMETRIC_ERROR_HW_NOT_PRESENT = 12;
    public static final int AUTHENTICATION_RESULT_TYPE_BIOMETRIC = 2;

    private BiometricPrompt() {}

    public void authenticate(CancellationSignal cancel, Executor executor, AuthenticationCallback callback) {
        executor.execute(() -> callback.onAuthenticationError(BIOMETRIC_ERROR_HW_NOT_PRESENT, "No biometric hardware"));
    }

    public void authenticate(CryptoObject crypto, CancellationSignal cancel, Executor executor, AuthenticationCallback callback) {
        authenticate(cancel, executor, callback);
    }

    public abstract static class AuthenticationCallback {
        public AuthenticationCallback() {}

        public void onAuthenticationError(int errorCode, CharSequence errString) {}
        public void onAuthenticationHelp(int helpCode, CharSequence helpString) {}
        public void onAuthenticationSucceeded(AuthenticationResult result) {}
        public void onAuthenticationFailed() {}
    }

    public static class AuthenticationResult {
        private final CryptoObject mCryptoObject;

        AuthenticationResult(CryptoObject crypto) { mCryptoObject = crypto; }

        public CryptoObject getCryptoObject() { return mCryptoObject; }
        public int getAuthenticationType() { return AUTHENTICATION_RESULT_TYPE_BIOMETRIC; }
    }

    public static final class CryptoObject {
        private final Object mCrypto;

        public CryptoObject(java.security.Signature signature) { mCrypto = signature; }
        public CryptoObject(javax.crypto.Cipher cipher) { mCrypto = cipher; }
        public CryptoObject(javax.crypto.Mac mac) { mCrypto = mac; }

        public java.security.Signature getSignature() { return mCrypto instanceof java.security.Signature ? (java.security.Signature) mCrypto : null; }
        public javax.crypto.Cipher getCipher() { return mCrypto instanceof javax.crypto.Cipher ? (javax.crypto.Cipher) mCrypto : null; }
        public javax.crypto.Mac getMac() { return mCrypto instanceof javax.crypto.Mac ? (javax.crypto.Mac) mCrypto : null; }
    }

    public static class Builder {
        public Builder(Context context) {}

        public Builder setTitle(CharSequence title) { return this; }
        public Builder setSubtitle(CharSequence subtitle) { return this; }
        public Builder setDescription(CharSequence description) { return this; }
        public Builder setNegativeButton(CharSequence text, Executor executor, DialogInterface.OnClickListener listener) { return this; }
        public Builder setConfirmationRequired(boolean requireConfirmation) { return this; }
        public Builder setDeviceCredentialAllowed(boolean allowed) { return this; }
        public Builder setAllowedAuthenticators(int authenticators) { return this; }
        public BiometricPrompt build() { return new BiometricPrompt(); }
    }
}
