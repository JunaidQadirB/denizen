package com.android.internal.keystore;

import android.app.Application;
import android.app.ActivityThread;
import android.os.FileUtils;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @hide The Android Keystore's storage: secret keys by alias, in one file in the app's data
 * directory, readable by the user only (0600). Android keeps these keys in secure hardware and
 * never hands out their bytes; here they are ordinary key material in the app's own files.
 */
final class KeyStoreFile {
    private static final int MAGIC = 0x445a4e4b;  // "DZNK"
    /** Files written before the rename from apk-on-mac: same layout, read and then rewritten. */
    private static final int LEGACY_MAGIC = 0x414f4d4b;
    private static final String LEGACY_NAME = "aom_keystore";
    private static final int VERSION = 1;

    /** One stored key. */
    static final class Entry {
        final String algorithm;
        final long created;
        final byte[] key;

        Entry(String algorithm, long created, byte[] key) {
            this.algorithm = algorithm;
            this.created = created;
            this.key = key;
        }
    }

    private static final Map<String, Entry> sEntries = new LinkedHashMap<>();
    private static boolean sLoaded;

    private KeyStoreFile() {}

    /** The file, or null before the app exists (keys then live only in memory). */
    private static File file() {
        Application app = ActivityThread.currentApplication();
        return app == null ? null : new File(app.getDataDir(), "denizen_keystore");
    }

    static synchronized void load() throws IOException {
        if (sLoaded) return;
        File f = file();
        if (f != null && !f.exists()) {
            File legacy = new File(f.getParentFile(), LEGACY_NAME);
            if (legacy.exists() && !legacy.renameTo(f)) throw new IOException("could not move " + legacy + " to " + f);
        }
        if (f != null && f.exists()) {
            try (DataInputStream in = new DataInputStream(new FileInputStream(f))) {
                int magic = in.readInt();
                if ((magic != MAGIC && magic != LEGACY_MAGIC) || in.readInt() != VERSION) {
                    throw new IOException("unknown keystore format: " + f);
                }
                int count = in.readInt();
                for (int i = 0; i < count; i++) {
                    String alias = in.readUTF();
                    String algorithm = in.readUTF();
                    long created = in.readLong();
                    byte[] key = new byte[in.readInt()];
                    in.readFully(key);
                    sEntries.put(alias, new Entry(algorithm, created, key));
                }
            }
        }
        sLoaded = true;
    }

    /** Writes every entry: a temporary file, then a rename, so a crash never leaves half a keystore. */
    private static void save() throws IOException {
        File f = file();
        if (f == null) return;
        File tmp = new File(f.getPath() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(tmp))) {
            FileUtils.setPermissions(tmp, FileUtils.S_IRUSR | FileUtils.S_IWUSR, -1, -1);
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeInt(sEntries.size());
            for (Map.Entry<String, Entry> e : sEntries.entrySet()) {
                out.writeUTF(e.getKey());
                out.writeUTF(e.getValue().algorithm);
                out.writeLong(e.getValue().created);
                out.writeInt(e.getValue().key.length);
                out.write(e.getValue().key);
            }
        }
        if (!tmp.renameTo(f)) throw new IOException("could not replace " + f);
    }

    static synchronized Entry get(String alias) throws IOException {
        load();
        return sEntries.get(alias);
    }

    static synchronized void put(String alias, String algorithm, byte[] key) throws IOException {
        load();
        sEntries.put(alias, new Entry(algorithm, System.currentTimeMillis(), key.clone()));
        save();
    }

    static synchronized boolean remove(String alias) throws IOException {
        load();
        boolean had = sEntries.remove(alias) != null;
        if (had) save();
        return had;
    }

    static synchronized List<String> aliases() throws IOException {
        load();
        return new ArrayList<>(sEntries.keySet());
    }
}
