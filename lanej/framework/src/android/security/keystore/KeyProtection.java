package android.security.keystore;

import java.security.KeyStore;

/** How an imported key may be used (setEntry into the Android Keystore). */
public final class KeyProtection implements KeyStore.ProtectionParameter {
    private final int mPurposes;

    private KeyProtection(int purposes) { mPurposes = purposes; }

    public int getPurposes() { return mPurposes; }

    public static final class Builder {
        private final int mPurposes;

        public Builder(int purposes) { mPurposes = purposes; }

        public Builder setBlockModes(String... blockModes) { return this; }
        public Builder setEncryptionPaddings(String... paddings) { return this; }
        public Builder setSignaturePaddings(String... paddings) { return this; }
        public Builder setDigests(String... digests) { return this; }
        public Builder setRandomizedEncryptionRequired(boolean required) { return this; }
        public Builder setUserAuthenticationRequired(boolean required) { return this; }
        public Builder setUserAuthenticationValidityDurationSeconds(int seconds) { return this; }
        public KeyProtection build() { return new KeyProtection(mPurposes); }
    }
}
