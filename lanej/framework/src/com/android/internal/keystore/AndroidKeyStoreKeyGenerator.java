package com.android.internal.keystore;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.StrongBoxUnavailableException;
import java.io.IOException;
import java.security.InvalidAlgorithmParameterException;
import java.security.ProviderException;
import java.security.SecureRandom;
import java.security.spec.AlgorithmParameterSpec;
import javax.crypto.KeyGeneratorSpi;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

/**
 * @hide KeyGenerator for the Android Keystore: makes a key from a KeyGenParameterSpec and stores
 * it under the spec's alias. There is no secure element, so a StrongBox request fails as on
 * devices without one; user-authentication requirements are accepted but not enforced.
 */
public abstract class AndroidKeyStoreKeyGenerator extends KeyGeneratorSpi {
    private final String mAlgorithm;
    private final int mDefaultBits;
    private KeyGenParameterSpec mSpec;
    private SecureRandom mRandom = new SecureRandom();

    AndroidKeyStoreKeyGenerator(String algorithm, int defaultBits) {
        mAlgorithm = algorithm;
        mDefaultBits = defaultBits;
    }

    @Override
    protected void engineInit(SecureRandom random) {
        throw new UnsupportedOperationException("Cannot initialize without a KeyGenParameterSpec parameter");
    }

    @Override
    protected void engineInit(int keySize, SecureRandom random) {
        throw new UnsupportedOperationException("Cannot initialize without a KeyGenParameterSpec parameter");
    }

    @Override
    protected void engineInit(AlgorithmParameterSpec params, SecureRandom random) throws InvalidAlgorithmParameterException {
        if (!(params instanceof KeyGenParameterSpec)) {
            throw new InvalidAlgorithmParameterException("Cannot initialize without a KeyGenParameterSpec parameter");
        }
        mSpec = (KeyGenParameterSpec) params;
        if (random != null) mRandom = random;
    }

    @Override
    protected SecretKey engineGenerateKey() {
        if (mSpec == null) throw new IllegalStateException("Not initialized");
        if (mSpec.isStrongBoxBacked()) throw new StrongBoxUnavailableException("No StrongBox on this device");
        int bits = mSpec.getKeySize() > 0 ? mSpec.getKeySize() : mDefaultBits;
        if (bits % 8 != 0) throw new ProviderException("Key size must be a multiple of 8: " + bits);
        byte[] key = new byte[bits / 8];
        mRandom.nextBytes(key);
        try {
            KeyStoreFile.put(mSpec.getKeystoreAlias(), mAlgorithm, key);
        } catch (IOException e) {
            throw new ProviderException("Could not store " + mSpec.getKeystoreAlias(), e);
        }
        return new SecretKeySpec(key, mAlgorithm);
    }

    public static final class AES extends AndroidKeyStoreKeyGenerator {
        public AES() { super("AES", 128); }
    }

    public static final class HmacSHA1 extends AndroidKeyStoreKeyGenerator {
        public HmacSHA1() { super("HmacSHA1", 160); }
    }

    public static final class HmacSHA256 extends AndroidKeyStoreKeyGenerator {
        public HmacSHA256() { super("HmacSHA256", 256); }
    }

    public static final class HmacSHA384 extends AndroidKeyStoreKeyGenerator {
        public HmacSHA384() { super("HmacSHA384", 384); }
    }

    public static final class HmacSHA512 extends AndroidKeyStoreKeyGenerator {
        public HmacSHA512() { super("HmacSHA512", 512); }
    }
}
