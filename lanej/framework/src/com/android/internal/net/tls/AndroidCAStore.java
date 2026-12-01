package com.android.internal.net.tls;

import java.io.InputStream;
import java.io.OutputStream;
import java.security.Key;
import java.security.KeyStoreException;
import java.security.KeyStoreSpi;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @hide KeyStore "AndroidCAStore": the system's trusted CA certificates, read only. On Android
 * these are the system CA store's files; here they are the Mac's system roots. Aliases are named
 * as Android names them, "system:" and the certificate subject's OpenSSL hash (8 hex digits),
 * "." and a counter for subjects that share a hash. This runtime has no user-added CAs.
 */
public final class AndroidCAStore extends KeyStoreSpi {
    static final String TYPE = "AndroidCAStore";

    private Map<String, X509Certificate> mCerts;  // alias -> certificate, after engineLoad

    public AndroidCAStore() {}

    @Override
    public void engineLoad(InputStream stream, char[] password) throws java.io.IOException, CertificateException {
        if (stream != null) throw new IllegalArgumentException("AndroidCAStore is loaded from the system, not a stream");
        X509Certificate[] anchors;
        try {
            anchors = DzTrustManager.systemAnchors();
        } catch (KeyStoreException e) {
            throw new java.io.IOException(e.getMessage(), e);
        }
        Map<String, X509Certificate> certs = new LinkedHashMap<>();
        for (X509Certificate cert : anchors) {
            String base = String.format("system:%08x.", NativeTls.subjectHash(cert.getEncoded()));
            int n = 0;
            while (certs.containsKey(base + n)) n++;
            certs.put(base + n, cert);
        }
        mCerts = certs;
    }

    private Map<String, X509Certificate> certs() {
        if (mCerts == null) throw new IllegalStateException("AndroidCAStore is not loaded");
        return mCerts;
    }

    @Override public Key engineGetKey(String alias, char[] password) { return null; }
    @Override public Certificate[] engineGetCertificateChain(String alias) { return null; }
    @Override public Certificate engineGetCertificate(String alias) { return certs().get(alias); }

    @Override
    public Date engineGetCreationDate(String alias) {
        X509Certificate cert = certs().get(alias);
        return cert == null ? null : cert.getNotBefore();
    }

    @Override
    public void engineSetKeyEntry(String alias, Key key, char[] password, Certificate[] chain) throws KeyStoreException {
        throw new KeyStoreException("AndroidCAStore is read only");
    }

    @Override
    public void engineSetKeyEntry(String alias, byte[] key, Certificate[] chain) throws KeyStoreException {
        throw new KeyStoreException("AndroidCAStore is read only");
    }

    @Override
    public void engineSetCertificateEntry(String alias, Certificate cert) throws KeyStoreException {
        throw new KeyStoreException("AndroidCAStore is read only: user CA certificates are not supported");
    }

    @Override
    public void engineDeleteEntry(String alias) throws KeyStoreException {
        throw new KeyStoreException("AndroidCAStore is read only");
    }

    @Override public Enumeration<String> engineAliases() { return Collections.enumeration(certs().keySet()); }
    @Override public boolean engineContainsAlias(String alias) { return certs().containsKey(alias); }
    @Override public int engineSize() { return certs().size(); }
    @Override public boolean engineIsKeyEntry(String alias) { return false; }
    @Override public boolean engineIsCertificateEntry(String alias) { return certs().containsKey(alias); }

    @Override
    public String engineGetCertificateAlias(Certificate cert) {
        for (Map.Entry<String, X509Certificate> e : certs().entrySet()) {
            if (e.getValue().equals(cert)) return e.getKey();
        }
        return null;
    }

    @Override
    public void engineStore(OutputStream stream, char[] password) {
        throw new UnsupportedOperationException("AndroidCAStore cannot be stored");
    }
}
