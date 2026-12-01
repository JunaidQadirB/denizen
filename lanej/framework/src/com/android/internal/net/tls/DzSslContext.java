package com.android.internal.net.tls;

import com.android.org.conscrypt.OpenSSLSocketFactoryImpl;
import com.android.org.conscrypt.SSLParametersImpl;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.security.KeyManagementException;
import java.security.SecureRandom;
import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContextSpi;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSessionContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509KeyManager;
import javax.net.ssl.X509TrustManager;

/**
 * @hide SSLContext "TLS" (and "TLSv1.2", "TLSv1.3", "SSL", ...): client TLS sockets over OpenSSL
 * (DzSslSocket). The native context is made when the first socket handshakes, so building and
 * initialising an SSLContext, which okhttp does for plain http: too, loads nothing.
 *
 * <p>Not supported yet: SSLEngine and TLS server sockets (both throw, saying so).
 */
public class DzSslContext extends SSLContextSpi {
    /** What an initialised context's sockets share. */
    static final class State {
        final X509KeyManager keyManager;  // null: no client certificates
        final X509TrustManager trustManager;  // null: a trust manager array without an X509 one
        final DzSessionContext clientSessions = new DzSessionContext();
        final DzSessionContext serverSessions = new DzSessionContext();
        private long mCtx;  // native, guarded by this

        State(X509KeyManager keyManager, X509TrustManager trustManager) {
            this.keyManager = keyManager;
            this.trustManager = trustManager;
        }

        synchronized long ctx() {
            if (mCtx == 0) mCtx = NativeTls.ctxNew();
            return mCtx;
        }

        @Override
        protected void finalize() throws Throwable {
            try {
                synchronized (this) {
                    if (mCtx != 0) NativeTls.ctxFree(mCtx);  // live sockets keep their own reference
                    mCtx = 0;
                }
            } finally {
                super.finalize();
            }
        }
    }

    static final String UNSUPPORTED_ENGINE = "SSLEngine is not supported by this runtime yet; use SSLSocket";
    static final String UNSUPPORTED_SERVER = "TLS server sockets are not supported by this runtime yet";

    private State mState;

    public DzSslContext() {}

    @Override
    protected void engineInit(KeyManager[] km, TrustManager[] tm, SecureRandom sr) throws KeyManagementException {
        mState = newState(km, tm);
    }

    static State newState(KeyManager[] km, TrustManager[] tm) {
        X509KeyManager keyManager = null;
        if (km != null) {
            for (KeyManager k : km) {
                if (k instanceof X509KeyManager) {
                    keyManager = (X509KeyManager) k;
                    break;
                }
            }
        }
        X509TrustManager trustManager = null;
        if (tm == null) {
            trustManager = new DzTrustManager();
        } else {
            for (TrustManager t : tm) {
                if (t instanceof X509TrustManager) {
                    trustManager = (X509TrustManager) t;
                    break;
                }
            }
        }
        return new State(keyManager, trustManager);
    }

    private State state() {
        if (mState == null) throw new IllegalStateException("SSLContext is not initialized");
        return mState;
    }

    @Override
    protected SSLSocketFactory engineGetSocketFactory() {
        return new SocketFactory(state());
    }

    @Override
    protected SSLServerSocketFactory engineGetServerSocketFactory() {
        state();
        return new ServerSocketFactory();
    }

    @Override
    protected SSLEngine engineCreateSSLEngine() {
        throw new UnsupportedOperationException(UNSUPPORTED_ENGINE);
    }

    @Override
    protected SSLEngine engineCreateSSLEngine(String host, int port) {
        throw new UnsupportedOperationException(UNSUPPORTED_ENGINE);
    }

    @Override
    protected SSLSessionContext engineGetServerSessionContext() {
        return state().serverSessions;
    }

    @Override
    protected SSLSessionContext engineGetClientSessionContext() {
        return state().clientSessions;
    }

    @Override
    protected SSLParameters engineGetDefaultSSLParameters() {
        state();
        return new SSLParameters(TlsConfig.defaultCipherSuites(), TlsConfig.DEFAULT_PROTOCOLS.clone());
    }

    @Override
    protected SSLParameters engineGetSupportedSSLParameters() {
        state();
        return new SSLParameters(TlsConfig.supportedCipherSuites(), TlsConfig.SUPPORTED_PROTOCOLS.clone());
    }

    /** SSLContext "Default": initialised with the system's trust and no client keys, once. */
    public static final class Default extends DzSslContext {
        public Default() throws KeyManagementException {
            super.engineInit(null, null, null);
        }

        @Override
        protected void engineInit(KeyManager[] km, TrustManager[] tm, SecureRandom sr) throws KeyManagementException {
            throw new KeyManagementException("the default SSLContext is initialized automatically");
        }
    }

    /** The SSLSocketFactory of a context (Conscrypt's class name: see OpenSSLSocketImpl). */
    static final class SocketFactory extends OpenSSLSocketFactoryImpl {
        private final State mState;

        SocketFactory(State state) {
            super(new SSLParametersImpl(state.keyManager, state.trustManager));
            mState = state;
        }

        @Override public String[] getDefaultCipherSuites() { return TlsConfig.defaultCipherSuites(); }
        @Override public String[] getSupportedCipherSuites() { return TlsConfig.supportedCipherSuites(); }

        @Override
        public Socket createSocket() {
            return new DzSslSocket(mState);
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException {
            if (s == null) throw new NullPointerException("s == null");
            if (!s.isConnected()) throw new SocketException("the underlying socket is not connected");
            return new DzSslSocket(mState, s, host, port, autoClose);
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException {
            return new DzSslSocket(mState, new Socket(host, port), host, port, true);
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
            return new DzSslSocket(mState, new Socket(host, port, localHost, localPort), host, port, true);
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws IOException {
            return new DzSslSocket(mState, new Socket(host, port), null, port, true);
        }

        @Override
        public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
            return new DzSslSocket(mState, new Socket(address, port, localAddress, localPort), null, port, true);
        }
    }

    /** No TLS server sockets yet: each attempt fails, saying so. */
    static final class ServerSocketFactory extends SSLServerSocketFactory {
        @Override public String[] getDefaultCipherSuites() { return TlsConfig.defaultCipherSuites(); }
        @Override public String[] getSupportedCipherSuites() { return TlsConfig.supportedCipherSuites(); }
        @Override public ServerSocket createServerSocket() throws IOException { throw new SocketException(UNSUPPORTED_SERVER); }
        @Override public ServerSocket createServerSocket(int port) throws IOException { throw new SocketException(UNSUPPORTED_SERVER); }

        @Override
        public ServerSocket createServerSocket(int port, int backlog) throws IOException {
            throw new SocketException(UNSUPPORTED_SERVER);
        }

        @Override
        public ServerSocket createServerSocket(int port, int backlog, InetAddress ifAddress) throws IOException {
            throw new SocketException(UNSUPPORTED_SERVER);
        }
    }
}
