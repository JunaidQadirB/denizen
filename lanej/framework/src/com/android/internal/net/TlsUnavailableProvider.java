package com.android.internal.net;

import java.security.Provider;

/**
 * @hide The TLS provider of a runtime without TLS yet. SSLContext "TLS" and "Default" exist, so
 * code that builds a socket factory up front (okhttp does, for plain http: too) works; a TLS
 * handshake fails with an SSLHandshakeException that says why.
 */
public final class TlsUnavailableProvider extends Provider {
    public TlsUnavailableProvider() {
        super("AomTlsUnavailable", 1.0, "SSLContext for a runtime without TLS yet");
        for (String protocol : new String[] {"TLS", "Default", "TLSv1", "TLSv1.1", "TLSv1.2", "TLSv1.3", "SSL"}) {
            put("SSLContext." + protocol, TlsUnavailableContext.class.getName());
        }
    }
}
