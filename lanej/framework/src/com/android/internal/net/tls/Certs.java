package com.android.internal.net.tls;

import java.io.ByteArrayInputStream;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

/** @hide X.509 certificates to and from DER, for the natives. */
final class Certs {
    private static CertificateFactory sFactory;  // guarded by Certs.class

    private Certs() {}

    private static synchronized CertificateFactory factory() throws CertificateException {
        if (sFactory == null) sFactory = CertificateFactory.getInstance("X.509");
        return sFactory;
    }

    static X509Certificate decode(byte[] der) throws CertificateException {
        CertificateFactory factory = factory();
        synchronized (factory) {  // a CertificateFactory is not documented as thread-safe
            return (X509Certificate) factory.generateCertificate(new ByteArrayInputStream(der));
        }
    }

    /** null for null. */
    static X509Certificate[] decode(byte[][] der) throws CertificateException {
        if (der == null) return null;
        X509Certificate[] out = new X509Certificate[der.length];
        for (int i = 0; i < der.length; i++) out[i] = decode(der[i]);
        return out;
    }

    static byte[][] encode(X509Certificate[] certs) throws CertificateEncodingException {
        byte[][] out = new byte[certs.length][];
        for (int i = 0; i < certs.length; i++) {
            if (certs[i] == null) throw new IllegalArgumentException("certificate " + i + " is null");
            out[i] = certs[i].getEncoded();
        }
        return out;
    }
}
