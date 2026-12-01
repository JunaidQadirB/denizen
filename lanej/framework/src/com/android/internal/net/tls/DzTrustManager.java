package com.android.internal.net.tls;

import java.net.Socket;
import java.security.KeyStoreException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.X509ExtendedTrustManager;

/**
 * @hide The platform's X509TrustManager: TrustManagerFactory "PKIX" (the default algorithm). A
 * chain is checked by macOS (SecTrust, with the TLS policy), so it is trusted when Safari would
 * trust it: the Mac's system roots and whatever its keychains and trust settings add or
 * distrust. Built from a KeyStore, it trusts only that store's certificates instead.
 *
 * <p>As on Android, the host name is not checked here: HttpsURLConnection and OkHttp check it
 * with their HostnameVerifier. It is checked when a socket's SSLParameters ask for endpoint
 * identification ("HTTPS").
 *
 * <p>Nothing native is loaded until a chain is checked or the accepted issuers are asked for.
 */
public final class DzTrustManager extends X509ExtendedTrustManager {
    private static X509Certificate[] sSystemAnchors;  // guarded by DzTrustManager.class

    /** DER of the only certificates trusted, or null for the system's trust. */
    private final byte[][] mAnchors;
    private X509Certificate[] mAcceptedIssuers;  // guarded by this, for a KeyStore's anchors

    /** The system's trust. */
    public DzTrustManager() {
        mAnchors = null;
    }

    /** Trusts only anchors (none: trusts nothing). */
    DzTrustManager(X509Certificate[] anchors) throws CertificateException {
        mAnchors = Certs.encode(anchors);
        mAcceptedIssuers = anchors.clone();
    }

    @Override
    public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
        check(chain, authType, null, false);
    }

    @Override
    public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
        check(chain, authType, null, true);
    }

    @Override
    public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
        check(chain, authType, null, false);
    }

    @Override
    public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
        String host = null;
        if (socket instanceof SSLSocket) {
            SSLSocket ssl = (SSLSocket) socket;
            host = endpointHost(ssl.getSSLParameters(), ssl.getHandshakeSession());
        }
        check(chain, authType, host, true);
    }

    @Override
    public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
        check(chain, authType, null, false);
    }

    @Override
    public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
        String host = engine == null ? null : endpointHost(engine.getSSLParameters(), engine.getHandshakeSession());
        check(chain, authType, host, true);
    }

    /**
     * As Android's TrustManagerImpl (X509TrustManagerExtensions calls it): checks chain and
     * returns the chain it was verified with, leaf to trust anchor. host is not name-checked.
     */
    public List<X509Certificate> checkServerTrusted(X509Certificate[] chain, String authType, String host)
            throws CertificateException {
        byte[][] built = check(chain, authType, null, true);
        return Collections.unmodifiableList(new ArrayList<>(Arrays.asList(Certs.decode(built))));
    }

    /** No certificate is user-added: this runtime has no user CA store of its own. */
    public boolean isUserAddedCertificate(X509Certificate cert) {
        return false;
    }

    @Override
    public X509Certificate[] getAcceptedIssuers() {
        if (mAnchors != null) {
            synchronized (this) {
                return mAcceptedIssuers.clone();
            }
        }
        try {
            return systemAnchors().clone();
        } catch (KeyStoreException | CertificateException e) {
            return new X509Certificate[0];  // a store that cannot be read accepts no issuers
        }
    }

    /** The Mac's system roots, read once. */
    static synchronized X509Certificate[] systemAnchors() throws KeyStoreException, CertificateException {
        if (sSystemAnchors == null) {
            byte[][] der = NativeTls.systemAnchors();
            List<X509Certificate> certs = new ArrayList<>(der.length);
            for (byte[] d : der) {
                try {
                    certs.add(Certs.decode(d));
                } catch (CertificateException e) {
                    // A root BouncyCastle cannot parse is left out of this list; SecTrust still uses it.
                }
            }
            sSystemAnchors = certs.toArray(new X509Certificate[0]);
        }
        return sSystemAnchors;
    }

    /** The host to name-check: the peer's, when the parameters ask for "HTTPS" identification. */
    private static String endpointHost(SSLParameters params, SSLSession handshake) throws CertificateException {
        if (params == null || handshake == null) return null;
        String algorithm = params.getEndpointIdentificationAlgorithm();
        if (algorithm == null || !algorithm.equalsIgnoreCase("HTTPS")) return null;
        String host = handshake.getPeerHost();
        if (host == null) throw new CertificateException("endpoint identification needs the peer's host name");
        return host;
    }

    private byte[][] check(X509Certificate[] chain, String authType, String host, boolean server)
            throws CertificateException {
        if (chain == null || chain.length == 0) throw new IllegalArgumentException("null or zero-length certificate chain");
        if (authType == null || authType.isEmpty()) throw new IllegalArgumentException("null or zero-length authentication type");
        return NativeTls.verifyChain(Certs.encode(chain), host, mAnchors, server);
    }
}
