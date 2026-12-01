package com.android.internal.net.tls;

import java.security.InvalidAlgorithmParameterException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import javax.net.ssl.ManagerFactoryParameters;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactorySpi;

/**
 * @hide TrustManagerFactory "PKIX": init((KeyStore) null), or with the "AndroidCAStore" store,
 * gives the system's trust; any other KeyStore gives a trust manager that trusts only the
 * certificates in it (every entry's certificate, as Conscrypt takes them).
 */
public final class DzTrustManagerFactory extends TrustManagerFactorySpi {
    private TrustManager[] mManagers;

    public DzTrustManagerFactory() {}

    @Override
    protected void engineInit(KeyStore ks) throws KeyStoreException {
        if (ks == null || AndroidCAStore.TYPE.equals(ks.getType())) {
            mManagers = new TrustManager[] {new DzTrustManager()};
            return;
        }
        List<X509Certificate> anchors = new ArrayList<>();
        for (Enumeration<String> aliases = ks.aliases(); aliases.hasMoreElements(); ) {
            Certificate cert = ks.getCertificate(aliases.nextElement());
            if (cert instanceof X509Certificate) anchors.add((X509Certificate) cert);
        }
        try {
            mManagers = new TrustManager[] {new DzTrustManager(anchors.toArray(new X509Certificate[0]))};
        } catch (CertificateException e) {
            throw new KeyStoreException("a trusted certificate cannot be encoded", e);
        }
    }

    @Override
    protected void engineInit(ManagerFactoryParameters spec) throws InvalidAlgorithmParameterException {
        throw new InvalidAlgorithmParameterException("ManagerFactoryParameters are not supported; use init(KeyStore)");
    }

    @Override
    protected TrustManager[] engineGetTrustManagers() {
        if (mManagers == null) throw new IllegalStateException("TrustManagerFactory is not initialized");
        return mManagers.clone();
    }
}
