package android.security.keystore;

import java.security.spec.AlgorithmParameterSpec;

/** What an Android Keystore key generator makes: the alias, purposes, size and modes. */
public final class KeyGenParameterSpec implements AlgorithmParameterSpec {
    private final String mKeystoreAlias;
    private final int mPurposes;
    private final int mKeySize;
    private final String[] mBlockModes;
    private final String[] mEncryptionPaddings;
    private final String[] mDigests;
    private final boolean mUserAuthenticationRequired;
    private final int mUserAuthenticationValidityDurationSeconds;
    private final boolean mStrongBoxBacked;
    private final boolean mRandomizedEncryptionRequired;

    private KeyGenParameterSpec(Builder b) {
        mKeystoreAlias = b.mKeystoreAlias;
        mPurposes = b.mPurposes;
        mKeySize = b.mKeySize;
        mBlockModes = b.mBlockModes.clone();
        mEncryptionPaddings = b.mEncryptionPaddings.clone();
        mDigests = b.mDigests.clone();
        mUserAuthenticationRequired = b.mUserAuthenticationRequired;
        mUserAuthenticationValidityDurationSeconds = b.mUserAuthenticationValidityDurationSeconds;
        mStrongBoxBacked = b.mStrongBoxBacked;
        mRandomizedEncryptionRequired = b.mRandomizedEncryptionRequired;
    }

    public String getKeystoreAlias() { return mKeystoreAlias; }
    public int getPurposes() { return mPurposes; }
    /** The requested size in bits, or -1 for the algorithm's default. */
    public int getKeySize() { return mKeySize; }
    public String[] getBlockModes() { return mBlockModes.clone(); }
    public String[] getEncryptionPaddings() { return mEncryptionPaddings.clone(); }
    public String[] getDigests() { return mDigests.clone(); }
    public boolean isDigestsSpecified() { return mDigests.length > 0; }
    public boolean isUserAuthenticationRequired() { return mUserAuthenticationRequired; }
    public int getUserAuthenticationValidityDurationSeconds() { return mUserAuthenticationValidityDurationSeconds; }
    public boolean isStrongBoxBacked() { return mStrongBoxBacked; }
    public boolean isRandomizedEncryptionRequired() { return mRandomizedEncryptionRequired; }

    public static final class Builder {
        private final String mKeystoreAlias;
        private final int mPurposes;
        private int mKeySize = -1;
        private String[] mBlockModes = new String[0];
        private String[] mEncryptionPaddings = new String[0];
        private String[] mDigests = new String[0];
        private boolean mUserAuthenticationRequired;
        private int mUserAuthenticationValidityDurationSeconds;
        private boolean mStrongBoxBacked;
        private boolean mRandomizedEncryptionRequired = true;

        public Builder(String keystoreAlias, int purposes) {
            if (keystoreAlias == null || keystoreAlias.isEmpty()) throw new IllegalArgumentException("keystoreAlias must not be empty");
            mKeystoreAlias = keystoreAlias;
            mPurposes = purposes;
        }

        public Builder setKeySize(int keySize) {
            if (keySize < 0) throw new IllegalArgumentException("keySize < 0");
            mKeySize = keySize;
            return this;
        }

        public Builder setBlockModes(String... blockModes) { mBlockModes = blockModes.clone(); return this; }
        public Builder setEncryptionPaddings(String... paddings) { mEncryptionPaddings = paddings.clone(); return this; }
        public Builder setSignaturePaddings(String... paddings) { return this; }
        public Builder setDigests(String... digests) { mDigests = digests.clone(); return this; }
        public Builder setRandomizedEncryptionRequired(boolean required) { mRandomizedEncryptionRequired = required; return this; }
        public Builder setUserAuthenticationRequired(boolean required) { mUserAuthenticationRequired = required; return this; }

        public Builder setUserAuthenticationValidityDurationSeconds(int seconds) {
            mUserAuthenticationValidityDurationSeconds = seconds;
            return this;
        }

        public Builder setUserAuthenticationParameters(int timeout, int type) {
            mUserAuthenticationValidityDurationSeconds = timeout;
            return this;
        }

        public Builder setInvalidatedByBiometricEnrollment(boolean invalidate) { return this; }
        public Builder setUnlockedDeviceRequired(boolean required) { return this; }
        public Builder setIsStrongBoxBacked(boolean backed) { mStrongBoxBacked = backed; return this; }
        public Builder setKeyValidityStart(java.util.Date startDate) { return this; }
        public Builder setKeyValidityEnd(java.util.Date endDate) { return this; }
        public Builder setAlgorithmParameterSpec(AlgorithmParameterSpec spec) { return this; }
        public Builder setAttestationChallenge(byte[] challenge) { return this; }
        public Builder setCertificateSubject(javax.security.auth.x500.X500Principal subject) { return this; }

        public KeyGenParameterSpec build() { return new KeyGenParameterSpec(this); }
    }
}
