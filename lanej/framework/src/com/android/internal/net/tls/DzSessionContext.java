package com.android.internal.net.tls;

import java.util.Collections;
import java.util.Enumeration;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSessionContext;

/**
 * @hide An SSLContext's session context. Client sessions are cached natively per context, keyed by
 * host and port (at most 128, the newest kept), and resumed on the next connection to the same
 * server; they are not listed here by id, so getIds is empty and getSession(id) is null. The
 * timeout and size are recorded for getters only.
 */
final class DzSessionContext implements SSLSessionContext {
    private volatile int mTimeout = 8 * 60 * 60;  // Conscrypt's default, in seconds
    private volatile int mCacheSize = 128;

    @Override public SSLSession getSession(byte[] sessionId) {
        if (sessionId == null) throw new NullPointerException("sessionId == null");
        return null;
    }

    @Override public Enumeration<byte[]> getIds() { return Collections.emptyEnumeration(); }

    @Override
    public void setSessionTimeout(int seconds) {
        if (seconds < 0) throw new IllegalArgumentException("seconds < 0");
        mTimeout = seconds;
    }

    @Override public int getSessionTimeout() { return mTimeout; }

    @Override
    public void setSessionCacheSize(int size) {
        if (size < 0) throw new IllegalArgumentException("size < 0");
        mCacheSize = size;
    }

    @Override public int getSessionCacheSize() { return mCacheSize; }
}
