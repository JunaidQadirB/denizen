package com.android.internal.net;

import java.security.KeyManagementException;
import java.security.SecureRandom;
import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContextSpi;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSessionContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;

/** @hide See TlsUnavailableProvider. */
public final class TlsUnavailableContext extends SSLContextSpi {
    public TlsUnavailableContext() {}

    @Override
    protected void engineInit(KeyManager[] km, TrustManager[] tm, SecureRandom sr) throws KeyManagementException {}

    @Override
    protected SSLSocketFactory engineGetSocketFactory() { return new TlsUnavailableSocketFactory(); }

    @Override
    protected SSLServerSocketFactory engineGetServerSocketFactory() { return new TlsUnavailableServerSocketFactory(); }

    @Override
    protected SSLEngine engineCreateSSLEngine() { throw new UnsupportedOperationException(TlsUnavailableSocketFactory.REASON); }

    @Override
    protected SSLEngine engineCreateSSLEngine(String host, int port) { return engineCreateSSLEngine(); }

    @Override
    protected SSLSessionContext engineGetServerSessionContext() { return null; }

    @Override
    protected SSLSessionContext engineGetClientSessionContext() { return null; }
}
