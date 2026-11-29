package com.android.internal.net;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSocketFactory;

/** @hide A socket factory whose sockets cannot be made: every TLS connection fails, saying why. */
public final class TlsUnavailableSocketFactory extends SSLSocketFactory {
    static final String REASON = "TLS is not available in this runtime yet";

    public TlsUnavailableSocketFactory() {}

    @Override public String[] getDefaultCipherSuites() { return new String[0]; }
    @Override public String[] getSupportedCipherSuites() { return new String[0]; }

    @Override
    public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException {
        if (autoClose) s.close();
        throw new SSLHandshakeException(REASON + " (" + host + ":" + port + ")");
    }

    @Override
    public Socket createSocket(String host, int port) throws IOException { throw new SSLHandshakeException(REASON); }

    @Override
    public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
        throw new SSLHandshakeException(REASON);
    }

    @Override
    public Socket createSocket(InetAddress host, int port) throws IOException { throw new SSLHandshakeException(REASON); }

    @Override
    public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
        throw new SSLHandshakeException(REASON);
    }
}
