package com.android.internal.net.tls;

import java.security.Principal;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.security.cert.X509Certificate;
import java.util.HashMap;
import java.util.Map;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSessionBindingEvent;
import javax.net.ssl.SSLSessionBindingListener;
import javax.net.ssl.SSLSessionContext;

/**
 * @hide What one TLS connection negotiated, as SSLSocket.getSession returns it: a snapshot taken
 * when the handshake finished. A session for a failed or unstarted handshake has the cipher
 * suite SSL_NULL_WITH_NULL_NULL and no peer certificates, as JSSE's.
 */
final class DzSslSession implements SSLSession {
    static final String NULL_CIPHER_SUITE = "SSL_NULL_WITH_NULL_NULL";

    private final SSLSessionContext mContext;
    private final byte[] mId;
    private final long mCreationTime;
    private final String mProtocol;
    private final String mCipherSuite;
    private final String mPeerHost;
    private final int mPeerPort;
    private final X509Certificate[] mPeerCertificates;  // null: not authenticated
    private final X509Certificate[] mLocalCertificates;  // null: none sent
    private final Map<String, Object> mValues = new HashMap<>();  // guarded by mValues
    private volatile long mLastAccessedTime;
    private volatile boolean mValid;
    private final boolean mResumed;  // an earlier session resumed (shown by toString)

    DzSslSession(SSLSessionContext context, byte[] id, long creationTime, String protocol, String cipherSuite,
            String peerHost, int peerPort, X509Certificate[] peerCertificates, X509Certificate[] localCertificates,
            boolean valid, boolean resumed) {
        mContext = context;
        mId = id;
        mCreationTime = creationTime;
        mLastAccessedTime = creationTime;
        mProtocol = protocol;
        mCipherSuite = cipherSuite;
        mPeerHost = peerHost;
        mPeerPort = peerPort;
        mPeerCertificates = peerCertificates;
        mLocalCertificates = localCertificates;
        mValid = valid;
        mResumed = resumed;
    }

    /** The session of a socket without a finished handshake. */
    static DzSslSession nullSession(String peerHost, int peerPort) {
        return new DzSslSession(null, new byte[0], System.currentTimeMillis(), "NONE", NULL_CIPHER_SUITE, peerHost,
                peerPort, null, null, false, false);
    }

    /** The session a trust manager sees while the handshake checks the peer's certificates. */
    static DzSslSession handshaking(String peerHost, int peerPort, X509Certificate[] peerCertificates) {
        return new DzSslSession(null, new byte[0], System.currentTimeMillis(), "NONE", NULL_CIPHER_SUITE, peerHost,
                peerPort, peerCertificates, null, false, false);
    }

    boolean isResumed() {
        return mResumed;
    }

    void touch() {
        mLastAccessedTime = System.currentTimeMillis();
    }

    @Override public byte[] getId() { return mId.clone(); }
    @Override public SSLSessionContext getSessionContext() { return mContext; }
    @Override public long getCreationTime() { return mCreationTime; }
    @Override public long getLastAccessedTime() { return mLastAccessedTime; }
    @Override public void invalidate() { mValid = false; }
    @Override public boolean isValid() { return mValid; }

    @Override
    public void putValue(String name, Object value) {
        if (name == null || value == null) throw new IllegalArgumentException("name == null || value == null");
        Object old;
        synchronized (mValues) {
            old = mValues.put(name, value);
        }
        if (value instanceof SSLSessionBindingListener) {
            ((SSLSessionBindingListener) value).valueBound(new SSLSessionBindingEvent(this, name));
        }
        if (old instanceof SSLSessionBindingListener) {
            ((SSLSessionBindingListener) old).valueUnbound(new SSLSessionBindingEvent(this, name));
        }
    }

    @Override
    public Object getValue(String name) {
        if (name == null) throw new IllegalArgumentException("name == null");
        synchronized (mValues) {
            return mValues.get(name);
        }
    }

    @Override
    public void removeValue(String name) {
        if (name == null) throw new IllegalArgumentException("name == null");
        Object old;
        synchronized (mValues) {
            old = mValues.remove(name);
        }
        if (old instanceof SSLSessionBindingListener) {
            ((SSLSessionBindingListener) old).valueUnbound(new SSLSessionBindingEvent(this, name));
        }
    }

    @Override
    public String[] getValueNames() {
        synchronized (mValues) {
            return mValues.keySet().toArray(new String[0]);
        }
    }

    @Override
    public Certificate[] getPeerCertificates() throws SSLPeerUnverifiedException {
        if (mPeerCertificates == null) throw new SSLPeerUnverifiedException("peer not authenticated");
        return mPeerCertificates.clone();
    }

    @Override
    public Certificate[] getLocalCertificates() {
        return mLocalCertificates == null ? null : mLocalCertificates.clone();
    }

    @Override
    public javax.security.cert.X509Certificate[] getPeerCertificateChain() throws SSLPeerUnverifiedException {
        if (mPeerCertificates == null) throw new SSLPeerUnverifiedException("peer not authenticated");
        javax.security.cert.X509Certificate[] out = new javax.security.cert.X509Certificate[mPeerCertificates.length];
        try {
            for (int i = 0; i < out.length; i++) {
                out[i] = javax.security.cert.X509Certificate.getInstance(mPeerCertificates[i].getEncoded());
            }
        } catch (CertificateEncodingException | javax.security.cert.CertificateException e) {
            SSLPeerUnverifiedException failure = new SSLPeerUnverifiedException("peer certificates cannot be converted");
            failure.initCause(e);
            throw failure;
        }
        return out;
    }

    @Override
    public Principal getPeerPrincipal() throws SSLPeerUnverifiedException {
        if (mPeerCertificates == null || mPeerCertificates.length == 0) throw new SSLPeerUnverifiedException("peer not authenticated");
        return mPeerCertificates[0].getSubjectX500Principal();
    }

    @Override
    public Principal getLocalPrincipal() {
        return mLocalCertificates == null || mLocalCertificates.length == 0 ? null : mLocalCertificates[0].getSubjectX500Principal();
    }

    @Override public String getCipherSuite() { return mCipherSuite; }
    @Override public String getProtocol() { return mProtocol; }
    @Override public String getPeerHost() { return mPeerHost; }
    @Override public int getPeerPort() { return mPeerPort; }
    @Override public int getPacketBufferSize() { return 16709; }  // a TLS record with its largest overhead
    @Override public int getApplicationBufferSize() { return 16384; }

    @Override
    public String toString() {
        return "DzSslSession[" + mProtocol + ", " + mCipherSuite + ", " + mPeerHost + ":" + mPeerPort
                + (mResumed ? ", resumed" : ", new") + "]";
    }
}
