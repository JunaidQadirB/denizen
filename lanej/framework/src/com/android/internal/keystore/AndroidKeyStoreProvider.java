package com.android.internal.keystore;

import java.security.Provider;

/** @hide The "AndroidKeyStore" provider: the keystore and its secret-key generators. */
public final class AndroidKeyStoreProvider extends Provider {
    public static final String NAME = "AndroidKeyStore";

    public AndroidKeyStoreProvider() {
        super(NAME, 1.0, "Android KeyStore security provider (app-private file storage)");
        put("KeyStore." + NAME, AndroidKeyStoreSpi.class.getName());
        String generator = AndroidKeyStoreKeyGenerator.class.getName();
        put("KeyGenerator.AES", generator + "$AES");
        put("KeyGenerator.HmacSHA1", generator + "$HmacSHA1");
        put("KeyGenerator.HmacSHA256", generator + "$HmacSHA256");
        put("KeyGenerator.HmacSHA384", generator + "$HmacSHA384");
        put("KeyGenerator.HmacSHA512", generator + "$HmacSHA512");
    }
}
