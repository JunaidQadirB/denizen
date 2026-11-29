package com.android.internal.net;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import javax.net.ssl.SSLServerSocketFactory;

/** @hide A server socket factory for a runtime without TLS: no TLS server sockets can be made. */
public final class TlsUnavailableServerSocketFactory extends SSLServerSocketFactory {
    public TlsUnavailableServerSocketFactory() {}

    @Override public String[] getDefaultCipherSuites() { return new String[0]; }
    @Override public String[] getSupportedCipherSuites() { return new String[0]; }

    @Override
    public ServerSocket createServerSocket(int port) throws IOException { throw new IOException(TlsUnavailableSocketFactory.REASON); }

    @Override
    public ServerSocket createServerSocket(int port, int backlog) throws IOException {
        throw new IOException(TlsUnavailableSocketFactory.REASON);
    }

    @Override
    public ServerSocket createServerSocket(int port, int backlog, InetAddress ifAddress) throws IOException {
        throw new IOException(TlsUnavailableSocketFactory.REASON);
    }
}
