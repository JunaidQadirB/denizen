package com.android.internal.net.tls;

import java.net.Socket;
import java.security.InvalidAlgorithmParameterException;
import java.security.Key;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.UnrecoverableKeyException;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.net.ssl.KeyManager;
import javax.net.ssl.KeyManagerFactorySpi;
import javax.net.ssl.ManagerFactoryParameters;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.X509ExtendedKeyManager;

/**
 * @hide The platform's X509KeyManager over a KeyStore's private key entries (KeyManagerFactory
 * "PKIX", the default algorithm), for TLS client certificates. A key is matched by its algorithm
 * ("RSA", "EC") and, when the server names acceptable issuers, by an issuer in its chain.
 */
public final class DzKeyManager extends X509ExtendedKeyManager {
    private static final class Entry {
        final PrivateKey key;
        final X509Certificate[] chain;

        Entry(PrivateKey key, X509Certificate[] chain) {
            this.key = key;
            this.chain = chain;
        }
    }

    private final Map<String, Entry> mEntries;

    DzKeyManager(Map<String, Entry> entries) {
        mEntries = entries;
    }

    /** KeyManagerFactory "PKIX". */
    public static final class Factory extends KeyManagerFactorySpi {
        private KeyManager[] mManagers;

        public Factory() {}

        @Override
        protected void engineInit(KeyStore ks, char[] password)
                throws KeyStoreException, NoSuchAlgorithmException, UnrecoverableKeyException {
            Map<String, Entry> entries = new LinkedHashMap<>();
            if (ks != null) {
                for (Enumeration<String> aliases = ks.aliases(); aliases.hasMoreElements(); ) {
                    String alias = aliases.nextElement();
                    if (!ks.isKeyEntry(alias)) continue;
                    Key key = ks.getKey(alias, password);
                    Certificate[] chain = ks.getCertificateChain(alias);
                    if (!(key instanceof PrivateKey) || chain == null || chain.length == 0) continue;
                    List<X509Certificate> x509 = new ArrayList<>();
                    for (Certificate c : chain) {
                        if (c instanceof X509Certificate) x509.add((X509Certificate) c);
                    }
                    if (x509.size() == chain.length) entries.put(alias, new Entry((PrivateKey) key, x509.toArray(new X509Certificate[0])));
                }
            }
            mManagers = new KeyManager[] {new DzKeyManager(entries)};
        }

        @Override
        protected void engineInit(ManagerFactoryParameters spec) throws InvalidAlgorithmParameterException {
            throw new InvalidAlgorithmParameterException("ManagerFactoryParameters are not supported; use init(KeyStore, char[])");
        }

        @Override
        protected KeyManager[] engineGetKeyManagers() {
            if (mManagers == null) throw new IllegalStateException("KeyManagerFactory is not initialized");
            return mManagers.clone();
        }
    }

    private String[] aliases(String keyType, Principal[] issuers) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Entry> e : mEntries.entrySet()) {
            if (matches(e.getValue(), keyType, issuers)) out.add(e.getKey());
        }
        return out.isEmpty() ? null : out.toArray(new String[0]);
    }

    private static boolean matches(Entry entry, String keyType, Principal[] issuers) {
        if (keyType == null || !keyType.equalsIgnoreCase(entry.key.getAlgorithm())) return false;
        if (issuers == null || issuers.length == 0) return true;
        List<Principal> wanted = Arrays.asList(issuers);
        for (X509Certificate cert : entry.chain) {
            if (wanted.contains(cert.getIssuerX500Principal())) return true;
        }
        return false;
    }

    private String choose(String[] keyTypes, Principal[] issuers) {
        if (keyTypes == null) return null;
        for (String type : keyTypes) {
            String[] found = aliases(type, issuers);
            if (found != null) return found[0];
        }
        return null;
    }

    @Override public String[] getClientAliases(String keyType, Principal[] issuers) { return aliases(keyType, issuers); }
    @Override public String chooseClientAlias(String[] keyTypes, Principal[] issuers, Socket socket) { return choose(keyTypes, issuers); }
    @Override public String[] getServerAliases(String keyType, Principal[] issuers) { return aliases(keyType, issuers); }

    @Override
    public String chooseServerAlias(String keyType, Principal[] issuers, Socket socket) {
        return choose(new String[] {keyType}, issuers);
    }

    @Override
    public String chooseEngineClientAlias(String[] keyTypes, Principal[] issuers, SSLEngine engine) {
        return choose(keyTypes, issuers);
    }

    @Override
    public String chooseEngineServerAlias(String keyType, Principal[] issuers, SSLEngine engine) {
        return choose(new String[] {keyType}, issuers);
    }

    @Override
    public X509Certificate[] getCertificateChain(String alias) {
        Entry e = alias == null ? null : mEntries.get(alias);
        return e == null ? null : e.chain.clone();
    }

    @Override
    public PrivateKey getPrivateKey(String alias) {
        Entry e = alias == null ? null : mEntries.get(alias);
        return e == null ? null : e.key;
    }
}
