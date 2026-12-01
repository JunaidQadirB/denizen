package com.android.org.conscrypt;

import javax.net.ssl.SSLSocketFactory;

/**
 * @hide The name of Android's platform SSLSocketFactory class (Conscrypt's); see OpenSSLSocketImpl.
 * This runtime's socket factory extends it. OkHttp reads its sslParameters field, by reflection,
 * to find the trust manager of a factory an app passed without one
 * (OkHttpClient.Builder.sslSocketFactory(factory)), as it does on Android.
 */
public abstract class OpenSSLSocketFactoryImpl extends SSLSocketFactory {
    /** Read by reflection; never null. */
    private final SSLParametersImpl sslParameters;

    protected OpenSSLSocketFactoryImpl(SSLParametersImpl sslParameters) {
        if (sslParameters == null) throw new NullPointerException("sslParameters == null");
        this.sslParameters = sslParameters;
    }
}
