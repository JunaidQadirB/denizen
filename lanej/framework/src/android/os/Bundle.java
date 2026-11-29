package android.os;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** A string-keyed bag of values (no Parcel support yet). */
public final class Bundle {
    private final Map<String, Object> map = new HashMap<>();

    public Bundle() {}

    public Bundle(Bundle other) {
        map.putAll(other.map);
    }

    public int size() { return map.size(); }
    public boolean isEmpty() { return map.isEmpty(); }
    public boolean containsKey(String key) { return map.containsKey(key); }
    public Set<String> keySet() { return map.keySet(); }
    public void remove(String key) { map.remove(key); }
    public void clear() { map.clear(); }
    public void putAll(Bundle other) { map.putAll(other.map); }
    public Object get(String key) { return map.get(key); }

    public void putString(String key, String value) { map.put(key, value); }
    public void putInt(String key, int value) { map.put(key, value); }
    public void putLong(String key, long value) { map.put(key, value); }
    public void putBoolean(String key, boolean value) { map.put(key, value); }
    public void putFloat(String key, float value) { map.put(key, value); }
    public void putBundle(String key, Bundle value) { map.put(key, value); }

    public String getString(String key) { return getString(key, null); }

    public String getString(String key, String defaultValue) {
        Object v = map.get(key);
        return v instanceof String ? (String) v : defaultValue;
    }

    public int getInt(String key) { return getInt(key, 0); }

    public int getInt(String key, int defaultValue) {
        Object v = map.get(key);
        return v instanceof Integer ? (Integer) v : defaultValue;
    }

    public long getLong(String key, long defaultValue) {
        Object v = map.get(key);
        return v instanceof Long ? (Long) v : defaultValue;
    }

    public boolean getBoolean(String key) { return getBoolean(key, false); }

    public boolean getBoolean(String key, boolean defaultValue) {
        Object v = map.get(key);
        return v instanceof Boolean ? (Boolean) v : defaultValue;
    }

    public float getFloat(String key, float defaultValue) {
        Object v = map.get(key);
        return v instanceof Float ? (Float) v : defaultValue;
    }

    public Bundle getBundle(String key) {
        Object v = map.get(key);
        return v instanceof Bundle ? (Bundle) v : null;
    }

    @Override
    public String toString() { return "Bundle" + map; }
}
