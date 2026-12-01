package com.android.org.conscrypt;

import javax.net.ssl.SSLSocket;

/**
 * @hide The name of Android's platform TLS socket class (Conscrypt's), with the methods apps and
 * libraries find on it by reflection. This runtime's TLS socket
 * (com.android.internal.net.tls.DzSslSocket) extends it; there is no Conscrypt here.
 *
 * <p>Why the name: OkHttp 3.12.13 and later and OkHttp 4 find their Android platform through it
 * (and OpenSSLSocketFactoryImpl and SSLParametersImpl) on Android before 10. Without these
 * classes, OkHttp 3 throws "No platform found on Android" and OkHttp 4's Platform fails to
 * initialise, so no OkHttpClient can be built. Through it OkHttp also sets SNI, session tickets
 * and ALPN. Each method is declared here, as OkHttp looks up setUseSessionTickets with
 * getDeclaredMethod.
 */
public abstract class OpenSSLSocketImpl extends SSLSocket {
    protected OpenSSLSocketImpl() {}

    /** Whether to offer TLS session tickets (on by default). */
    public abstract void setUseSessionTickets(boolean useSessionTickets);

    /** The server name to send (SNI) and to resume sessions under. */
    public abstract void setHostname(String hostname);

    public abstract String getHostname();

    /** ALPN protocols in wire format (each a length byte then the name), or null for none. */
    public abstract void setAlpnProtocols(byte[] protocols);

    /** The protocol the server chose by ALPN, or null. */
    public abstract byte[] getAlpnSelectedProtocol();
}
