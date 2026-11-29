package android.app;

import android.content.SharedPreferences;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import org.kxml2.io.KXmlParser;
import org.kxml2.io.KXmlSerializer;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * SharedPreferences in Android's on-disk format: shared_prefs/&lt;name&gt;.xml
 * holding a &lt;map&gt; of string, int, long, float, boolean and set entries.
 * Loaded once; every commit or apply rewrites the file (atomically, via a
 * temporary file) on the calling thread, so a crash never loses an apply.
 */
final class SharedPreferencesImpl implements SharedPreferences {
    private static final String TAG = "SharedPreferences";

    private final File mFile;
    private final Map<String, Object> mMap;
    private final WeakHashMap<OnSharedPreferenceChangeListener, Object> mListeners = new WeakHashMap<>();

    SharedPreferencesImpl(File file) {
        mFile = file;
        mMap = load(file);
    }

    private static Map<String, Object> load(File file) {
        Map<String, Object> map = new HashMap<>();
        if (!file.exists()) return map;
        try (FileInputStream in = new FileInputStream(file)) {
            KXmlParser p = new KXmlParser();
            p.setInput(in, "UTF-8");
            String setName = null;
            Set<String> set = null;
            int type;
            while ((type = p.next()) != XmlPullParser.END_DOCUMENT) {
                if (type == XmlPullParser.START_TAG) {
                    String tag = p.getName();
                    String name = p.getAttributeValue(null, "name");
                    String value = p.getAttributeValue(null, "value");
                    switch (tag) {
                        case "string":
                            if (set != null) set.add(p.nextText());
                            else map.put(name, p.nextText());
                            break;
                        case "int": map.put(name, Integer.parseInt(value)); break;
                        case "long": map.put(name, Long.parseLong(value)); break;
                        case "float": map.put(name, Float.parseFloat(value)); break;
                        case "boolean": map.put(name, Boolean.parseBoolean(value)); break;
                        case "set":
                            setName = name;
                            set = new LinkedHashSet<>();
                            break;
                        default:
                            break;
                    }
                } else if (type == XmlPullParser.END_TAG && "set".equals(p.getName()) && set != null) {
                    map.put(setName, set);
                    set = null;
                }
            }
        } catch (IOException | XmlPullParserException | RuntimeException e) {
            Log.w(TAG, "Cannot read " + file + ", starting empty", e);
        }
        return map;
    }

    private synchronized void write() throws IOException {
        File dir = mFile.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create " + dir);
        File tmp = new File(mFile.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            KXmlSerializer s = new KXmlSerializer();
            s.setOutput(out, "UTF-8");
            s.startDocument("UTF-8", true);
            s.startTag(null, "map");
            for (Map.Entry<String, Object> e : mMap.entrySet()) {
                Object v = e.getValue();
                if (v instanceof String) {
                    s.startTag(null, "string").attribute(null, "name", e.getKey()).text((String) v).endTag(null, "string");
                } else if (v instanceof Set) {
                    s.startTag(null, "set").attribute(null, "name", e.getKey());
                    for (Object item : (Set<?>) v) s.startTag(null, "string").text(String.valueOf(item)).endTag(null, "string");
                    s.endTag(null, "set");
                } else {
                    String tag = v instanceof Integer ? "int" : v instanceof Long ? "long"
                            : v instanceof Float ? "float" : "boolean";
                    s.startTag(null, tag).attribute(null, "name", e.getKey()).attribute(null, "value", String.valueOf(v)).endTag(null, tag);
                }
            }
            s.endTag(null, "map");
            s.endDocument();
            out.getFD().sync();
        }
        if (!tmp.renameTo(mFile)) throw new IOException("Cannot replace " + mFile);
    }

    @Override public synchronized Map<String, ?> getAll() { return new HashMap<>(mMap); }

    private synchronized Object get(String key) { return mMap.get(key); }

    @Override public String getString(String key, String defValue) { Object v = get(key); return v instanceof String ? (String) v : defValue; }

    @Override
    @SuppressWarnings("unchecked")
    public Set<String> getStringSet(String key, Set<String> defValues) {
        Object v = get(key);
        return v instanceof Set ? new HashSet<>((Set<String>) v) : defValues;
    }

    @Override public int getInt(String key, int defValue) { Object v = get(key); return v instanceof Integer ? (Integer) v : defValue; }
    @Override public long getLong(String key, long defValue) { Object v = get(key); return v instanceof Long ? (Long) v : defValue; }
    @Override public float getFloat(String key, float defValue) { Object v = get(key); return v instanceof Float ? (Float) v : defValue; }
    @Override public boolean getBoolean(String key, boolean defValue) { Object v = get(key); return v instanceof Boolean ? (Boolean) v : defValue; }
    @Override public synchronized boolean contains(String key) { return mMap.containsKey(key); }
    @Override public Editor edit() { return new EditorImpl(); }

    @Override
    public synchronized void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        mListeners.put(l, Boolean.TRUE);
    }

    @Override
    public synchronized void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        mListeners.remove(l);
    }

    private final class EditorImpl implements Editor {
        private final Map<String, Object> mChanges = new HashMap<>();
        private final Object mRemove = new Object();
        private boolean mClear;

        @Override public Editor putString(String key, String value) { mChanges.put(key, value == null ? mRemove : value); return this; }
        @Override public Editor putStringSet(String key, Set<String> values) { mChanges.put(key, values == null ? mRemove : new HashSet<>(values)); return this; }
        @Override public Editor putInt(String key, int value) { mChanges.put(key, value); return this; }
        @Override public Editor putLong(String key, long value) { mChanges.put(key, value); return this; }
        @Override public Editor putFloat(String key, float value) { mChanges.put(key, value); return this; }
        @Override public Editor putBoolean(String key, boolean value) { mChanges.put(key, value); return this; }
        @Override public Editor remove(String key) { mChanges.put(key, mRemove); return this; }
        @Override public Editor clear() { mClear = true; return this; }

        @Override
        public boolean commit() {
            List<String> changed = new ArrayList<>();
            List<OnSharedPreferenceChangeListener> listeners;
            synchronized (SharedPreferencesImpl.this) {
                if (mClear) mMap.clear();
                for (Map.Entry<String, Object> e : mChanges.entrySet()) {
                    if (e.getValue() == mRemove) mMap.remove(e.getKey());
                    else mMap.put(e.getKey(), e.getValue());
                    changed.add(e.getKey());
                }
                listeners = new ArrayList<>(mListeners.keySet());
                try {
                    write();
                } catch (IOException e) {
                    Log.e(TAG, "Cannot write " + mFile, e);
                    return false;
                }
            }
            for (String key : changed) {
                for (OnSharedPreferenceChangeListener l : listeners) {
                    l.onSharedPreferenceChanged(SharedPreferencesImpl.this, key);
                }
            }
            return true;
        }

        @Override
        public void apply() {
            commit();
        }
    }
}
