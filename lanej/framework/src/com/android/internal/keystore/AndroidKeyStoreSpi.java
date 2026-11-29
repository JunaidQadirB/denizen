package com.android.internal.keystore;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.Key;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.KeyStoreSpi;
import java.security.cert.Certificate;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

/** @hide KeyStore "AndroidKeyStore": the app's secret keys (see KeyStoreFile). Key pairs are not held yet. */
public final class AndroidKeyStoreSpi extends KeyStoreSpi {
    public AndroidKeyStoreSpi() {}

    @Override
    public void engineLoad(InputStream stream, char[] password) throws IOException {
        if (stream != null) throw new IllegalArgumentException("InputStream not supported");
        KeyStoreFile.load();
    }

    @Override
    public void engineLoad(KeyStore.LoadStoreParameter param) throws IOException {
        KeyStoreFile.load();
    }

    @Override
    public void engineStore(OutputStream stream, char[] password) {
        throw new UnsupportedOperationException("Can not serialize AndroidKeyStore to OutputStream");
    }

    @Override
    public Key engineGetKey(String alias, char[] password) {
        KeyStoreFile.Entry e = entry(alias);
        return e == null ? null : new SecretKeySpec(e.key, e.algorithm);
    }

    @Override
    public KeyStore.Entry engineGetEntry(String alias, KeyStore.ProtectionParameter protParam) {
        KeyStoreFile.Entry e = entry(alias);
        return e == null ? null : new KeyStore.SecretKeyEntry(new SecretKeySpec(e.key, e.algorithm));
    }

    /** Accepts KeyProtection (and no protection) for imported secret keys, as Android does. */
    @Override
    public void engineSetEntry(String alias, KeyStore.Entry entry, KeyStore.ProtectionParameter protParam)
            throws KeyStoreException {
        if (!(entry instanceof KeyStore.SecretKeyEntry)) {
            throw new KeyStoreException("Only secret keys can be stored in this keystore for now");
        }
        engineSetKeyEntry(alias, ((KeyStore.SecretKeyEntry) entry).getSecretKey(), null, null);
    }

    @Override
    public void engineSetKeyEntry(String alias, Key key, char[] password, Certificate[] chain) throws KeyStoreException {
        if (!(key instanceof SecretKey) || key.getEncoded() == null) {
            throw new KeyStoreException("Only secret keys can be stored in this keystore for now");
        }
        try {
            KeyStoreFile.put(alias, key.getAlgorithm(), key.getEncoded());
        } catch (IOException e) {
            throw new KeyStoreException("Could not store " + alias, e);
        }
    }

    @Override
    public void engineSetKeyEntry(String alias, byte[] key, Certificate[] chain) throws KeyStoreException {
        throw new KeyStoreException("Operation not supported because key encoding is unknown");
    }

    @Override
    public void engineSetCertificateEntry(String alias, Certificate cert) throws KeyStoreException {
        throw new KeyStoreException("Certificates cannot be stored in this keystore for now");
    }

    @Override
    public void engineDeleteEntry(String alias) throws KeyStoreException {
        try {
            KeyStoreFile.remove(alias);
        } catch (IOException e) {
            throw new KeyStoreException("Could not delete " + alias, e);
        }
    }

    @Override
    public Enumeration<String> engineAliases() {
        try {
            return Collections.enumeration(KeyStoreFile.aliases());
        } catch (IOException e) {
            return Collections.emptyEnumeration();
        }
    }

    @Override
    public boolean engineContainsAlias(String alias) { return entry(alias) != null; }

    @Override
    public int engineSize() {
        try {
            return KeyStoreFile.aliases().size();
        } catch (IOException e) {
            return 0;
        }
    }

    @Override public boolean engineIsKeyEntry(String alias) { return entry(alias) != null; }
    @Override public boolean engineIsCertificateEntry(String alias) { return false; }
    @Override public Certificate engineGetCertificate(String alias) { return null; }
    @Override public Certificate[] engineGetCertificateChain(String alias) { return null; }
    @Override public String engineGetCertificateAlias(Certificate cert) { return null; }

    @Override
    public Date engineGetCreationDate(String alias) {
        KeyStoreFile.Entry e = entry(alias);
        return e == null ? null : new Date(e.created);
    }

    private static KeyStoreFile.Entry entry(String alias) {
        try {
            return KeyStoreFile.get(alias);
        } catch (IOException e) {
            return null;
        }
    }
}
