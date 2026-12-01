package com.android.org.conscrypt;

import javax.net.ssl.X509KeyManager;
import javax.net.ssl.X509TrustManager;

/**
 * @hide The name of Conscrypt's per-context TLS parameters; see OpenSSLSocketImpl. Holds the
 * managers an SSLContext was initialised with, in the fields OkHttp reads by reflection
 * (x509TrustManager, x509KeyManager).
 */
public final class SSLParametersImpl {
    private final X509KeyManager x509KeyManager;  // may be null
    private final X509TrustManager x509TrustManager;  // may be null

    public SSLParametersImpl(X509KeyManager keyManager, X509TrustManager trustManager) {
        x509KeyManager = keyManager;
        x509TrustManager = trustManager;
    }

    public X509KeyManager getX509KeyManager() {
        return x509KeyManager;
    }

    public X509TrustManager getX509TrustManager() {
        return x509TrustManager;
    }
}
