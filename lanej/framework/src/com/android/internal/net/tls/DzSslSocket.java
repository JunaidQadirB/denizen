package com.android.internal.net.tls;

import com.android.org.conscrypt.OpenSSLSocketImpl;
import java.io.FileDescriptor;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketException;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.ReentrantLock;
import javax.net.ssl.HandshakeCompletedEvent;
import javax.net.ssl.HandshakeCompletedListener;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SNIServerName;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;
import javax.net.ssl.X509ExtendedTrustManager;
import javax.net.ssl.X509KeyManager;
import javax.net.ssl.X509TrustManager;
import javax.security.auth.x500.X500Principal;

/**
 * @hide A client TLS socket over OpenSSL, layered on a plain socket (its own, or the caller's).
 *
 * <p>OpenSSL reads and writes memory buffers (see denizen_tls.cc); this class moves the bytes
 * between them and the plain socket's streams, so the plain socket's timeouts apply and no lock
 * is held while waiting on the network. Locks, always taken in this order: mReadLock (one reader,
 * and the handshake), mWriteLock (one writer, records reach the wire in the order made), then
 * mSslLock around each native call. A reader and a writer may work at once, as HTTP/2 does.
 *
 * <p>The peer's certificates are checked during the handshake by the context's
 * X509TrustManager (an X509ExtendedTrustManager is given this socket). The host name is not
 * checked here: callers check it with their HostnameVerifier, as on Android, unless
 * SSLParameters ask for endpoint identification.
 *
 * <p>It extends Conscrypt's class name, OpenSSLSocketImpl, whose methods (setHostname,
 * setUseSessionTickets, setAlpnProtocols, getAlpnSelectedProtocol) Android's okhttp and OkHttp
 * find by reflection; see that class for why.
 */
public final class DzSslSocket extends OpenSSLSocketImpl {
    private static final int NOT_STARTED = 0;
    private static final int HANDSHAKING = 1;
    private static final int READY = 2;
    private static final int CLOSED = 3;

    private final DzSslContext.State mContext;
    private final Socket mRaw;
    private final boolean mAutoClose;  // closing this socket closes mRaw
    private final ReentrantLock mReadLock = new ReentrantLock();
    private final ReentrantLock mWriteLock = new ReentrantLock();
    private final Object mSslLock = new Object();
    private final byte[] mNetIn = new byte[17 * 1024];   // under mReadLock
    private final byte[] mNetOut = new byte[17 * 1024];  // under mWriteLock
    private final List<HandshakeCompletedListener> mListeners = new CopyOnWriteArrayList<>();
    private final Input mInput = new Input();
    private final Output mOutput = new Output();

    // Guarded by mSslLock.
    private long mSsl;
    private int mState = NOT_STARTED;
    private IOException mHandshakeFailure;
    private Throwable mPeerRejection;  // why the trust manager rejected the peer, during the handshake
    private X509Certificate[] mVerifiedPeer;
    private DzSslSession mSession;
    private DzSslSession mHandshakeSession;
    private String mAlpnSelected;

    // Configuration, guarded by mSslLock; read when the handshake starts.
    private String mPeerHost;
    private int mPeerPort;
    private String[] mEnabledProtocols = TlsConfig.DEFAULT_PROTOCOLS.clone();
    private String[] mEnabledCipherSuites;  // null: the defaults, read when first needed
    private boolean mUseClientMode = true;
    private boolean mNeedClientAuth;
    private boolean mWantClientAuth;
    private boolean mEnableSessionCreation = true;
    private boolean mUseSessionTickets = true;
    private byte[] mAlpnProtocols;  // wire format, or null
    private String mEndpointIdentification;
    private List<SNIServerName> mServerNames;
    private InputStream mRawIn;
    private OutputStream mRawOut;

    /** Unconnected: connect() connects its own plain socket. */
    DzSslSocket(DzSslContext.State context) {
        mContext = context;
        mRaw = new Socket();
        mAutoClose = true;
    }

    /** Layered over raw, connected; host (may be null) is sent as the server name. */
    DzSslSocket(DzSslContext.State context, Socket raw, String host, int port, boolean autoClose) {
        mContext = context;
        mRaw = raw;
        mAutoClose = autoClose;
        mPeerHost = host;
        mPeerPort = port;
    }

    // ---- the handshake

    @Override
    public void startHandshake() throws IOException {
        synchronized (mSslLock) {
            if (mSession != null) return;  // done (a writer busy on the network must not hold up a reader)
        }
        mReadLock.lock();
        try {
            mWriteLock.lock();
            try {
                handshake();
            } finally {
                mWriteLock.unlock();
            }
        } finally {
            mReadLock.unlock();
        }
    }

    /** Under mReadLock and mWriteLock. */
    private void handshake() throws IOException {
        TlsConfig.Native config;
        synchronized (mSslLock) {
            if (mSession != null) return;  // finished, maybe closed since: the session stays readable
            if (mHandshakeFailure != null) throw copyOf(mHandshakeFailure);
            if (mState == CLOSED) throw new SocketException("Socket is closed");
            if (!mRaw.isConnected()) throw new SocketException("Socket is not connected");
            if (!mUseClientMode) throw new SSLHandshakeException("TLS server mode is not supported by this runtime yet");
            config = TlsConfig.toNative(mEnabledProtocols, enabledCipherSuites());
            String sni = sniName();
            String sessionKey = mPeerHost != null ? mPeerHost + ":" + mPeerPort : null;
            mRawIn = mRaw.getInputStream();
            mRawOut = mRaw.getOutputStream();
            mSsl = NativeTls.sslNew(mContext.ctx(), sni, sessionKey, config.minVersion, config.maxVersion,
                    config.ciphers12, config.ciphers13, mAlpnProtocols, mUseSessionTickets);
            mState = HANDSHAKING;
        }
        DzSslSession session;
        try {
            while (true) {
                int status;
                synchronized (mSslLock) {
                    checkOpen();
                    status = NativeTls.handshake(mSsl, this);
                }
                flushOutput();
                if (status == NativeTls.HANDSHAKE_DONE) break;
                if (!fill()) throw new SSLHandshakeException("Connection closed by peer during the TLS handshake");
            }
            synchronized (mSslLock) {
                checkOpen();
                session = finishedSession();
                if (!mEnableSessionCreation && !session.isResumed()) {
                    throw new SSLHandshakeException("session creation is disabled and no session was resumed");
                }
                mSession = session;
                mHandshakeSession = null;
                mState = READY;
            }
        } catch (IOException | RuntimeException e) {
            IOException failure = handshakeFailure(e);
            try {
                flushOutput();  // the alert OpenSSL wrote, if any
            } catch (IOException ignored) {
                // the connection is going away; the handshake's own failure is what to report
            }
            synchronized (mSslLock) {
                mHandshakeFailure = failure;
                mHandshakeSession = null;
            }
            closeQuietly();
            throw failure;
        }
        if (!mListeners.isEmpty()) {
            HandshakeCompletedEvent event = new HandshakeCompletedEvent(this, session);
            for (HandshakeCompletedListener listener : mListeners) listener.handshakeCompleted(event);
        }
    }

    /** Under mSslLock, after the handshake: what it negotiated. */
    private DzSslSession finishedSession() throws IOException {
        String[] info = NativeTls.sessionInfo(mSsl);
        X509Certificate[] peer = mVerifiedPeer;
        X509Certificate[] local;
        try {
            if (peer == null) peer = Certs.decode(NativeTls.peerCertificates(mSsl));  // a resumed session
            local = Certs.decode(NativeTls.localCertificates(mSsl));
        } catch (CertificateException e) {
            throw new SSLHandshakeException("the peer's certificates cannot be read: " + e.getMessage());
        }
        mAlpnSelected = info[5];
        return new DzSslSession(mContext.clientSessions, hex(info[2]), Long.parseLong(info[3]) * 1000, info[0], info[1],
                mPeerHost, mPeerPort, peer, local, true, "1".equals(info[4]));
    }

    /** The exception a failed handshake throws: a rejected certificate is its cause, for okhttp's retry rules. */
    private IOException handshakeFailure(Exception e) {
        Throwable rejection;
        synchronized (mSslLock) {
            rejection = mPeerRejection;
        }
        if (rejection != null) {
            SSLHandshakeException out = new SSLHandshakeException(
                    "the server's certificate is not trusted: " + rejection.getMessage());
            out.initCause(rejection);
            return out;
        }
        if (e instanceof IOException) return (IOException) e;
        SSLHandshakeException out = new SSLHandshakeException(String.valueOf(e.getMessage()));
        out.initCause(e);
        return out;
    }

    private static IOException copyOf(IOException failure) {
        SSLHandshakeException out = new SSLHandshakeException("an earlier handshake failed: " + failure.getMessage());
        out.initCause(failure);
        return out;
    }

    /**
     * From the handshake (native, under mSslLock): the peer's chain, DER, leaf first, for the
     * trust manager. Never throws: a rejection is kept for handshakeFailure.
     */
    boolean verifyPeer(byte[][] der, String authType) {
        try {
            X509Certificate[] chain = Certs.decode(der);
            mHandshakeSession = DzSslSession.handshaking(mPeerHost, mPeerPort, chain);
            X509TrustManager tm = mContext.trustManager;
            if (tm == null) throw new CertificateException("no X509TrustManager was given to SSLContext.init");
            if (tm instanceof X509ExtendedTrustManager) {
                ((X509ExtendedTrustManager) tm).checkServerTrusted(chain, authType, this);
            } else {
                tm.checkServerTrusted(chain, authType);
            }
            mVerifiedPeer = chain;
            return true;
        } catch (Throwable t) {
            mPeerRejection = t;
            return false;
        }
    }

    /**
     * From the handshake (native), when the server asks for a client certificate: {chain DER,
     * PKCS#8 key} from the context's key manager, or null for none.
     */
    Object[] chooseClientCredentials(String[] keyTypes, byte[][] issuersDer) {
        X509KeyManager km = mContext.keyManager;
        if (km == null) return null;
        try {
            Principal[] issuers = new Principal[issuersDer.length];
            for (int i = 0; i < issuers.length; i++) issuers[i] = new X500Principal(issuersDer[i]);
            String alias = km.chooseClientAlias(keyTypes, issuers, this);
            if (alias == null) return null;
            X509Certificate[] chain = km.getCertificateChain(alias);
            PrivateKey key = km.getPrivateKey(alias);
            byte[] pkcs8 = key == null ? null : key.getEncoded();
            if (chain == null || chain.length == 0 || pkcs8 == null) return null;  // e.g. a key that cannot leave its store
            return new Object[] {Certs.encode(chain), pkcs8};
        } catch (Throwable t) {
            return null;  // a key manager that fails offers no certificate; the server decides
        }
    }

    // ---- moving bytes

    /** Under mReadLock: reads network bytes into OpenSSL. False at the end of the stream. */
    private boolean fill() throws IOException {
        int n = mRawIn.read(mNetIn, 0, mNetIn.length);
        if (n < 0) return false;
        synchronized (mSslLock) {
            checkOpen();
            NativeTls.putInput(mSsl, mNetIn, 0, n);
        }
        return true;
    }

    /** Under mWriteLock: sends what OpenSSL wrote. */
    private void flushOutput() throws IOException {
        boolean wrote = false;
        while (true) {
            int n;
            synchronized (mSslLock) {
                if (mSsl == 0) break;
                n = NativeTls.takeOutput(mSsl, mNetOut, 0, mNetOut.length);
            }
            if (n <= 0) break;
            mRawOut.write(mNetOut, 0, n);
            wrote = true;
        }
        if (wrote) mRawOut.flush();
    }

    private boolean outputPending() {
        synchronized (mSslLock) {
            return mSsl != 0 && NativeTls.pendingOutput(mSsl) > 0;
        }
    }

    private int readPlaintext(byte[] b, int off, int len) throws IOException {
        if (off < 0 || len < 0 || len > b.length - off) throw new IndexOutOfBoundsException();
        if (len == 0) return 0;
        startHandshake();
        mReadLock.lock();
        try {
            while (true) {
                int n;
                synchronized (mSslLock) {
                    checkOpen();
                    n = NativeTls.read(mSsl, b, off, len, this);
                }
                if (n > 0) return n;
                if (n == NativeTls.READ_EOF) return -1;
                if (outputPending()) {  // something to answer (a TLS 1.3 key update)
                    mWriteLock.lock();
                    try {
                        flushOutput();
                    } finally {
                        mWriteLock.unlock();
                    }
                }
                // The peer closing without close_notify ends the stream too, as Conscrypt reads it.
                if (!fill()) return -1;
            }
        } finally {
            mReadLock.unlock();
        }
    }

    private void writePlaintext(byte[] b, int off, int len) throws IOException {
        if (off < 0 || len < 0 || len > b.length - off) throw new IndexOutOfBoundsException();
        startHandshake();
        mWriteLock.lock();
        try {
            while (len > 0) {
                int n;
                synchronized (mSslLock) {
                    checkOpen();
                    n = NativeTls.write(mSsl, b, off, len);
                }
                off += n;
                len -= n;
                flushOutput();
            }
        } finally {
            mWriteLock.unlock();
        }
    }

    /** Under mSslLock. */
    private void checkOpen() throws SocketException {
        if (mState == CLOSED || mSsl == 0) throw new SocketException("Socket is closed");
    }

    private final class Input extends InputStream {
        @Override
        public int read() throws IOException {
            byte[] one = new byte[1];
            int n = readPlaintext(one, 0, 1);
            return n <= 0 ? -1 : one[0] & 0xff;
        }

        @Override public int read(byte[] b, int off, int len) throws IOException { return readPlaintext(b, off, len); }

        @Override
        public int available() {
            synchronized (mSslLock) {
                return mSsl == 0 || mState != READY ? 0 : NativeTls.plaintextPending(mSsl);
            }
        }

        @Override public void close() throws IOException { DzSslSocket.this.close(); }
    }

    private final class Output extends OutputStream {
        @Override public void write(int b) throws IOException { writePlaintext(new byte[] {(byte) b}, 0, 1); }
        @Override public void write(byte[] b, int off, int len) throws IOException { writePlaintext(b, off, len); }
        @Override public void close() throws IOException { DzSslSocket.this.close(); }
    }

    @Override
    public InputStream getInputStream() throws IOException {
        if (isClosed()) throw new SocketException("Socket is closed");
        if (!mRaw.isConnected()) throw new SocketException("Socket is not connected");
        return mInput;
    }

    @Override
    public OutputStream getOutputStream() throws IOException {
        if (isClosed()) throw new SocketException("Socket is closed");
        if (!mRaw.isConnected()) throw new SocketException("Socket is not connected");
        return mOutput;
    }

    // ---- closing

    /**
     * Sends close_notify when no writer is busy (a blocked writer would hold close up), closes the
     * plain socket (when this socket owns it), which wakes a blocked reader or writer, and frees
     * the native connection.
     */
    @Override
    public void close() throws IOException {
        boolean ready;
        synchronized (mSslLock) {
            if (mState == CLOSED) return;
            ready = mState == READY;
            mState = CLOSED;
        }
        if (ready && mWriteLock.tryLock()) {
            try {
                synchronized (mSslLock) {
                    if (mSsl != 0) NativeTls.shutdown(mSsl);
                }
                drainCloseNotify();
            } catch (IOException e) {
                // the peer may already be gone; closing goes on
            } finally {
                mWriteLock.unlock();
            }
        }
        IOException failure = null;
        if (mAutoClose) {
            try {
                mRaw.close();
            } catch (IOException e) {
                failure = e;
            }
        }
        synchronized (mSslLock) {
            if (mSsl != 0) NativeTls.sslFree(mSsl);
            mSsl = 0;
        }
        if (failure != null) throw failure;
    }

    /** Under mWriteLock, after close() queued close_notify. */
    private void drainCloseNotify() throws IOException {
        while (true) {
            int n;
            synchronized (mSslLock) {
                if (mSsl == 0 || mRawOut == null) return;
                n = NativeTls.takeOutput(mSsl, mNetOut, 0, mNetOut.length);
            }
            if (n <= 0) return;
            mRawOut.write(mNetOut, 0, n);
        }
    }

    private void closeQuietly() {
        try {
            close();
        } catch (IOException ignored) {
            // closing after a failed handshake: the handshake's failure is reported instead
        }
    }

    @Override
    protected void finalize() throws Throwable {
        try {
            synchronized (mSslLock) {
                if (mSsl != 0) NativeTls.sslFree(mSsl);  // never closed: free without a close_notify
                mSsl = 0;
            }
        } finally {
            super.finalize();
        }
    }

    // ---- SSLSocket configuration

    /** Under mSslLock. */
    private String[] enabledCipherSuites() {
        if (mEnabledCipherSuites == null) mEnabledCipherSuites = TlsConfig.defaultCipherSuites();
        return mEnabledCipherSuites;
    }

    /** Under mSslLock: the server name to send, from SSLParameters or the host this socket was made for. */
    private String sniName() {
        if (mServerNames != null) {
            for (SNIServerName name : mServerNames) {
                if (name instanceof SNIHostName) return ((SNIHostName) name).getAsciiName();
            }
            return null;  // server names were set, without a host name: send none
        }
        return TlsConfig.sniHost(mPeerHost);
    }

    @Override public String[] getSupportedCipherSuites() { return TlsConfig.supportedCipherSuites(); }

    @Override
    public String[] getEnabledCipherSuites() {
        synchronized (mSslLock) {
            return enabledCipherSuites().clone();
        }
    }

    @Override
    public void setEnabledCipherSuites(String[] suites) {
        String[] filtered = TlsConfig.filterCipherSuites(suites);
        synchronized (mSslLock) {
            mEnabledCipherSuites = filtered;
        }
    }

    @Override public String[] getSupportedProtocols() { return TlsConfig.SUPPORTED_PROTOCOLS.clone(); }

    @Override
    public String[] getEnabledProtocols() {
        synchronized (mSslLock) {
            return mEnabledProtocols.clone();
        }
    }

    @Override
    public void setEnabledProtocols(String[] protocols) {
        String[] filtered = TlsConfig.filterProtocols(protocols);
        synchronized (mSslLock) {
            mEnabledProtocols = filtered;
        }
    }

    @Override
    public SSLSession getSession() {
        try {
            startHandshake();
        } catch (IOException e) {
            return DzSslSession.nullSession(mPeerHost, mPeerPort);  // as JSSE: a session that negotiated nothing
        }
        synchronized (mSslLock) {
            mSession.touch();
            return mSession;
        }
    }

    @Override
    public SSLSession getHandshakeSession() {
        synchronized (mSslLock) {
            return mHandshakeSession;
        }
    }

    @Override
    public void addHandshakeCompletedListener(HandshakeCompletedListener listener) {
        if (listener == null) throw new IllegalArgumentException("listener == null");
        mListeners.add(listener);
    }

    @Override
    public void removeHandshakeCompletedListener(HandshakeCompletedListener listener) {
        if (listener == null) throw new IllegalArgumentException("listener == null");
        if (!mListeners.remove(listener)) throw new IllegalArgumentException("listener was not registered");
    }

    @Override
    public void setUseClientMode(boolean mode) {
        synchronized (mSslLock) {
            if (mState != NOT_STARTED && mode != mUseClientMode) {
                throw new IllegalArgumentException("the mode cannot change after the handshake started");
            }
            mUseClientMode = mode;
        }
    }

    @Override public boolean getUseClientMode() { synchronized (mSslLock) { return mUseClientMode; } }

    @Override
    public void setNeedClientAuth(boolean need) {
        synchronized (mSslLock) {
            mNeedClientAuth = need;
            mWantClientAuth = false;
        }
    }

    @Override public boolean getNeedClientAuth() { synchronized (mSslLock) { return mNeedClientAuth; } }

    @Override
    public void setWantClientAuth(boolean want) {
        synchronized (mSslLock) {
            mWantClientAuth = want;
            mNeedClientAuth = false;
        }
    }

    @Override public boolean getWantClientAuth() { synchronized (mSslLock) { return mWantClientAuth; } }
    @Override public void setEnableSessionCreation(boolean flag) { synchronized (mSslLock) { mEnableSessionCreation = flag; } }
    @Override public boolean getEnableSessionCreation() { synchronized (mSslLock) { return mEnableSessionCreation; } }

    @Override
    public SSLParameters getSSLParameters() {
        SSLParameters params = super.getSSLParameters();
        synchronized (mSslLock) {
            params.setEndpointIdentificationAlgorithm(mEndpointIdentification);
            if (mServerNames != null) {
                params.setServerNames(mServerNames);
            } else {
                String sni = TlsConfig.sniHost(mPeerHost);
                if (sni != null) {
                    List<SNIServerName> names = new ArrayList<>();
                    names.add(new SNIHostName(sni));
                    params.setServerNames(names);
                }
            }
        }
        return params;
    }

    @Override
    public void setSSLParameters(SSLParameters params) {
        super.setSSLParameters(params);
        synchronized (mSslLock) {
            mEndpointIdentification = params.getEndpointIdentificationAlgorithm();
            List<SNIServerName> names = params.getServerNames();
            if (names != null) mServerNames = new ArrayList<>(names);
        }
    }

    // ---- Conscrypt's names, found by reflection

    @Override
    public void setHostname(String hostname) {
        synchronized (mSslLock) {
            mPeerHost = hostname;
        }
    }

    @Override
    public String getHostname() {
        synchronized (mSslLock) {
            return mPeerHost;
        }
    }

    @Override
    public void setUseSessionTickets(boolean useSessionTickets) {
        synchronized (mSslLock) {
            mUseSessionTickets = useSessionTickets;
        }
    }

    @Override
    public void setAlpnProtocols(byte[] protocols) {
        synchronized (mSslLock) {
            mAlpnProtocols = protocols == null || protocols.length == 0 ? null : protocols.clone();
        }
    }

    /** ALPN protocols by name. */
    public void setAlpnProtocols(String[] protocols) {
        if (protocols == null || protocols.length == 0) {
            setAlpnProtocols((byte[]) null);
            return;
        }
        java.io.ByteArrayOutputStream wire = new java.io.ByteArrayOutputStream();
        for (String p : protocols) {
            byte[] name = p.getBytes(StandardCharsets.US_ASCII);
            if (name.length == 0 || name.length > 255) throw new IllegalArgumentException("bad ALPN protocol: " + p);
            wire.write(name.length);
            wire.write(name, 0, name.length);
        }
        setAlpnProtocols(wire.toByteArray());
    }

    @Override
    public byte[] getAlpnSelectedProtocol() {
        synchronized (mSslLock) {
            return mAlpnSelected == null ? null : mAlpnSelected.getBytes(StandardCharsets.US_ASCII);
        }
    }

    // ---- java.net.Socket, delegated to the plain socket

    @Override
    public void connect(SocketAddress endpoint) throws IOException {
        connect(endpoint, 0);
    }

    @Override
    public void connect(SocketAddress endpoint, int timeout) throws IOException {
        mRaw.connect(endpoint, timeout);
        if (endpoint instanceof InetSocketAddress) {
            InetSocketAddress address = (InetSocketAddress) endpoint;
            synchronized (mSslLock) {
                if (mPeerHost == null) mPeerHost = address.getHostString();
                mPeerPort = address.getPort();
            }
        }
    }

    @Override public void bind(SocketAddress bindpoint) throws IOException { mRaw.bind(bindpoint); }
    @Override public InetAddress getInetAddress() { return mRaw.getInetAddress(); }
    @Override public InetAddress getLocalAddress() { return mRaw.getLocalAddress(); }
    @Override public int getPort() { return mRaw.getPort(); }
    @Override public int getLocalPort() { return mRaw.getLocalPort(); }
    @Override public SocketAddress getRemoteSocketAddress() { return mRaw.getRemoteSocketAddress(); }
    @Override public SocketAddress getLocalSocketAddress() { return mRaw.getLocalSocketAddress(); }
    @Override public SocketChannel getChannel() { return null; }
    @Override public void setTcpNoDelay(boolean on) throws SocketException { mRaw.setTcpNoDelay(on); }
    @Override public boolean getTcpNoDelay() throws SocketException { return mRaw.getTcpNoDelay(); }
    @Override public void setSoLinger(boolean on, int linger) throws SocketException { mRaw.setSoLinger(on, linger); }
    @Override public int getSoLinger() throws SocketException { return mRaw.getSoLinger(); }

    @Override
    public void sendUrgentData(int data) throws IOException {
        throw new SocketException("urgent data cannot be sent on a TLS socket");
    }

    @Override
    public void setOOBInline(boolean on) throws SocketException {
        throw new SocketException("OOBInline is not supported on a TLS socket");
    }

    @Override public boolean getOOBInline() throws SocketException { return false; }
    @Override public synchronized void setSoTimeout(int timeout) throws SocketException { mRaw.setSoTimeout(timeout); }
    @Override public synchronized int getSoTimeout() throws SocketException { return mRaw.getSoTimeout(); }
    @Override public synchronized void setSendBufferSize(int size) throws SocketException { mRaw.setSendBufferSize(size); }
    @Override public synchronized int getSendBufferSize() throws SocketException { return mRaw.getSendBufferSize(); }
    @Override public synchronized void setReceiveBufferSize(int size) throws SocketException { mRaw.setReceiveBufferSize(size); }
    @Override public synchronized int getReceiveBufferSize() throws SocketException { return mRaw.getReceiveBufferSize(); }
    @Override public void setKeepAlive(boolean on) throws SocketException { mRaw.setKeepAlive(on); }
    @Override public boolean getKeepAlive() throws SocketException { return mRaw.getKeepAlive(); }
    @Override public void setTrafficClass(int tc) throws SocketException { mRaw.setTrafficClass(tc); }
    @Override public int getTrafficClass() throws SocketException { return mRaw.getTrafficClass(); }
    @Override public void setReuseAddress(boolean on) throws SocketException { mRaw.setReuseAddress(on); }
    @Override public boolean getReuseAddress() throws SocketException { return mRaw.getReuseAddress(); }

    @Override
    public void shutdownInput() throws IOException {
        throw new UnsupportedOperationException("shutdownInput() is not supported on a TLS socket");
    }

    @Override
    public void shutdownOutput() throws IOException {
        throw new UnsupportedOperationException("shutdownOutput() is not supported on a TLS socket");
    }

    @Override public boolean isConnected() { return mRaw.isConnected(); }
    @Override public boolean isBound() { return mRaw.isBound(); }

    @Override
    public boolean isClosed() {
        synchronized (mSslLock) {
            if (mState == CLOSED) return true;
        }
        return mRaw.isClosed();
    }

    @Override public boolean isInputShutdown() { return mRaw.isInputShutdown(); }
    @Override public boolean isOutputShutdown() { return mRaw.isOutputShutdown(); }
    @Override public void setPerformancePreferences(int connectionTime, int latency, int bandwidth) {}
    @Override public FileDescriptor getFileDescriptor$() { return mRaw.getFileDescriptor$(); }

    @Override
    public String toString() {
        return "SSL socket over " + mRaw;
    }

    private static byte[] hex(String s) {
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        return out;
    }
}
