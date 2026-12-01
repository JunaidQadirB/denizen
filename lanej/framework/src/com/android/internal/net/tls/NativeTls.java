package com.android.internal.net.tls;

/**
 * @hide The natives of TLS (lanej/launcher/denizen_tls.cc, in libdenizen-tls.dylib). The library
 * is opened when this class is first used, so an app that never makes a TLS connection or reads
 * the system's certificates never loads it: provider registration, SSLContext.init and
 * TrustManagerFactory.init do not touch this class.
 *
 * <p>Handles are native pointers; every call on one connection handle must be serialised by the
 * caller (DzSslSocket holds its lock around each).
 */
final class NativeTls {
    static final int HANDSHAKE_DONE = 1;
    static final int HANDSHAKE_WANT_READ = 0;
    static final int READ_EOF = -1;
    static final int READ_WANT_INPUT = -2;

    static {
        nativeLoad();  // throws UnsatisfiedLinkError, with the reason, when the library is missing
    }

    private NativeTls() {}

    /** Opens libdenizen-tls.dylib and registers the natives below (denizen-art's TlsLoader_load). */
    private static native void nativeLoad();

    static native long ctxNew();

    static native void ctxFree(long ctx);

    /** {IANA name, OpenSSL name, "1.3" or "1.2"} for each cipher suite enabled by default, flattened. */
    static native String[] cipherSuites(long ctx);

    static native long sslNew(long ctx, String sni, String sessionKey, int minVersion, int maxVersion,
            String ciphers12, String ciphers13, byte[] alpn, boolean sessionTickets);

    static native void sslFree(long ssl);

    /** HANDSHAKE_DONE or HANDSHAKE_WANT_READ; throws SSLHandshakeException. */
    static native int handshake(long ssl, Object callbacks);

    static native void putInput(long ssl, byte[] buf, int off, int len);

    static native int pendingOutput(long ssl);

    static native int takeOutput(long ssl, byte[] buf, int off, int len);

    /** Bytes read (> 0), READ_EOF or READ_WANT_INPUT; throws SSLException. */
    static native int read(long ssl, byte[] buf, int off, int len, Object callbacks);

    /** Bytes consumed (at most one record); throws SSLException. */
    static native int write(long ssl, byte[] buf, int off, int len);

    static native int plaintextPending(long ssl);

    static native void shutdown(long ssl);

    /** {protocol, cipher suite, session id (hex), creation time (s), reused "1"/"0", ALPN or null}. */
    static native String[] sessionInfo(long ssl);

    static native byte[][] peerCertificates(long ssl);

    static native byte[][] localCertificates(long ssl);

    /**
     * macOS's evaluation of chain (DER, leaf first) for a TLS server (or client): the chain it
     * built, leaf to anchor. host: also checks the leaf names it, or null. anchors: trusts only
     * these, or null for the Mac's roots and trust settings. Throws CertificateException.
     */
    static native byte[][] verifyChain(byte[][] chain, String host, byte[][] anchors, boolean server)
            throws java.security.cert.CertificateException;

    static native byte[][] systemAnchors() throws java.security.KeyStoreException;

    static native int subjectHash(byte[] der);
}
