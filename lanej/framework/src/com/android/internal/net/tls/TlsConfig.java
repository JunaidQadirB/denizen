package com.android.internal.net.tls;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * @hide Protocol versions and cipher suites: Java's names, and what OpenSSL is told. The cipher
 * suites are OpenSSL's defaults, read from the library the first time they are asked for.
 */
final class TlsConfig {
    static final String[] SUPPORTED_PROTOCOLS = {"TLSv1", "TLSv1.1", "TLSv1.2", "TLSv1.3"};
    /** TLS 1.0 and 1.1 can be enabled but are off by default, as on Android 10 and later. */
    static final String[] DEFAULT_PROTOCOLS = {"TLSv1.2", "TLSv1.3"};

    private static final int TLS1_VERSION = 0x0301;
    private static final int TLS1_3_VERSION = 0x0304;

    private static String[] sNames;            // IANA names, OpenSSL's default order
    private static Map<String, String> sOpenSslNames;  // IANA name -> OpenSSL name (TLS 1.2 and below)
    private static Map<String, Boolean> sIsTls13;

    private TlsConfig() {}

    private static synchronized void load() {
        if (sNames != null) return;
        long ctx = NativeTls.ctxNew();
        String[] fields;
        try {
            fields = NativeTls.cipherSuites(ctx);
        } finally {
            NativeTls.ctxFree(ctx);
        }
        String[] names = new String[fields.length / 3];
        Map<String, String> openSsl = new LinkedHashMap<>();
        Map<String, Boolean> tls13 = new LinkedHashMap<>();
        for (int i = 0; i < names.length; i++) {
            names[i] = fields[3 * i];
            openSsl.put(names[i], fields[3 * i + 1]);
            tls13.put(names[i], "1.3".equals(fields[3 * i + 2]));
        }
        sNames = names;
        sOpenSslNames = openSsl;
        sIsTls13 = tls13;
    }

    static String[] supportedCipherSuites() {
        load();
        return sNames.clone();
    }

    static String[] defaultCipherSuites() {
        return supportedCipherSuites();
    }

    /**
     * The suites of names this runtime knows, in the order given. Unknown names (and the
     * signalling values TLS_FALLBACK_SCSV and TLS_EMPTY_RENEGOTIATION_INFO_SCSV) are left out
     * rather than rejected: apps written for older Android versions name suites OpenSSL no longer
     * offers, and Android would only have rejected some of them. "SSL_" names are taken as "TLS_".
     */
    static String[] filterCipherSuites(String[] names) {
        if (names == null) throw new IllegalArgumentException("cipherSuites == null");
        load();
        List<String> out = new ArrayList<>();
        for (String name : names) {
            if (name == null) throw new IllegalArgumentException("cipherSuites contains null");
            String key = name.startsWith("SSL_") ? "TLS_" + name.substring(4) : name;
            if (sOpenSslNames.containsKey(key) && !out.contains(key)) out.add(key);
        }
        return out.toArray(new String[0]);
    }

    /**
     * Known protocol names, in the order given. "SSLv3" is ignored, as Conscrypt ignores it since
     * SSLv3 was removed; other unknown names are rejected, as JSSE does.
     */
    static String[] filterProtocols(String[] names) {
        if (names == null) throw new IllegalArgumentException("protocols == null");
        List<String> out = new ArrayList<>();
        for (String name : names) {
            if (name == null) throw new IllegalArgumentException("protocols contains null");
            if (name.equals("SSLv3")) continue;
            if (version(name) == 0) throw new IllegalArgumentException("protocol " + name + " is not supported");
            if (!out.contains(name)) out.add(name);
        }
        return out.toArray(new String[0]);
    }

    /** OpenSSL's version number for a Java protocol name, or 0. */
    static int version(String protocol) {
        switch (protocol) {
            case "TLSv1": return TLS1_VERSION;
            case "TLSv1.1": return 0x0302;
            case "TLSv1.2": return 0x0303;
            case "TLSv1.3": return TLS1_3_VERSION;
            default: return 0;
        }
    }

    /** What sslNew is given for a socket's enabled protocols and suites. */
    static final class Native {
        final int minVersion;
        final int maxVersion;
        final String ciphers12;
        final String ciphers13;

        private Native(int minVersion, int maxVersion, String ciphers12, String ciphers13) {
            this.minVersion = minVersion;
            this.maxVersion = maxVersion;
            this.ciphers12 = ciphers12;
            this.ciphers13 = ciphers13;
        }
    }

    /**
     * The version range and OpenSSL's two suite lists for enabled protocols and suites. A version
     * none of whose suites is enabled is dropped from the range; throws when nothing is left.
     */
    static Native toNative(String[] protocols, String[] suites) throws javax.net.ssl.SSLHandshakeException {
        load();
        int min = Integer.MAX_VALUE;
        int max = 0;
        for (String p : protocols) {
            int v = version(p);
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        StringBuilder list12 = new StringBuilder();
        StringBuilder list13 = new StringBuilder();
        for (String suite : suites) {
            boolean is13 = Boolean.TRUE.equals(sIsTls13.get(suite));
            StringBuilder list = is13 ? list13 : list12;
            if (list.length() > 0) list.append(':');
            list.append(is13 ? suite : sOpenSslNames.get(suite));
        }
        if (list12.length() == 0) min = Math.max(min, TLS1_3_VERSION);
        if (list13.length() == 0) max = Math.min(max, TLS1_3_VERSION - 1);
        if (protocols.length == 0 || min > max) {
            throw new javax.net.ssl.SSLHandshakeException("no enabled protocol version has an enabled cipher suite (protocols "
                    + String.join(",", protocols) + "; cipher suites " + String.join(",", suites) + ")");
        }
        return new Native(min, max, list12.toString(), list13.toString());
    }

    /**
     * Whether host can be sent as a server name (SNI): a DNS name, not an IP literal, as
     * Conscrypt decides. A trailing dot is not part of the name sent.
     */
    static String sniHost(String host) {
        if (host == null || host.isEmpty() || host.indexOf(':') >= 0) return null;  // none, or IPv6
        String name = host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
        if (name.isEmpty() || name.matches("[0-9.]+")) return null;  // an IPv4 literal
        return name.toLowerCase(Locale.ROOT);
    }
}
