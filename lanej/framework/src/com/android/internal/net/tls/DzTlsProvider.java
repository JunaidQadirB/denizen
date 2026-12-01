package com.android.internal.net.tls;

import java.security.Provider;

/**
 * @hide The TLS provider (libcore's provider slot 1, where AOSP has Conscrypt and the standalone
 * ART tree WolfSSL): SSLContext, TrustManagerFactory and KeyManagerFactory "PKIX", KeyStore
 * "AndroidCAStore". Lookups of other services walk past it first, so building it registers
 * names only; nothing native loads until a TLS connection or the system's certificates are used.
 */
public final class DzTlsProvider extends Provider {
    public static final String NAME = "DenizenTLS";

    public DzTlsProvider() {
        super(NAME, 1.0, "TLS over OpenSSL, certificates checked by macOS");
        String context = DzSslContext.class.getName();
        for (String protocol : new String[] {"TLS", "TLSv1", "TLSv1.1", "TLSv1.2", "TLSv1.3", "SSL", "SSLv3"}) {
            put("SSLContext." + protocol, context);
        }
        put("SSLContext.Default", DzSslContext.Default.class.getName());
        put("TrustManagerFactory.PKIX", DzTrustManagerFactory.class.getName());
        put("Alg.Alias.TrustManagerFactory.X509", "PKIX");
        put("Alg.Alias.TrustManagerFactory.X.509", "PKIX");
        put("Alg.Alias.TrustManagerFactory.SunX509", "PKIX");
        put("KeyManagerFactory.PKIX", DzKeyManager.Factory.class.getName());
        put("Alg.Alias.KeyManagerFactory.X509", "PKIX");
        put("Alg.Alias.KeyManagerFactory.X.509", "PKIX");
        put("Alg.Alias.KeyManagerFactory.SunX509", "PKIX");
        put("KeyStore." + AndroidCAStore.TYPE, AndroidCAStore.class.getName());
    }
}
