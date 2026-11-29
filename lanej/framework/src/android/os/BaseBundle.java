package android.os;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * The common half of Bundle and PersistableBundle: a string-keyed map of
 * values. Kept in memory as Java objects (nothing is parceled within one
 * process).
 */
public class BaseBundle {
    final Map<String, Object> mMap;

    BaseBundle() {
        mMap = new HashMap<>();
    }

    BaseBundle(BaseBundle other) {
        mMap = new HashMap<>(other.mMap);
    }

    public int size() { return mMap.size(); }
    public boolean isEmpty() { return mMap.isEmpty(); }
    public void clear() { mMap.clear(); }
    public boolean containsKey(String key) { return mMap.containsKey(key); }
    public Object get(String key) { return mMap.get(key); }
    public void remove(String key) { mMap.remove(key); }
    public Set<String> keySet() { return mMap.keySet(); }

    @SuppressWarnings("unchecked")
    <T> T typed(String key, Class<T> type) {
        Object v = mMap.get(key);
        return type.isInstance(v) ? (T) v : null;
    }

    public void putBoolean(String key, boolean value) { mMap.put(key, value); }
    public void putInt(String key, int value) { mMap.put(key, value); }
    public void putLong(String key, long value) { mMap.put(key, value); }
    public void putDouble(String key, double value) { mMap.put(key, value); }
    public void putString(String key, String value) { mMap.put(key, value); }
    public void putBooleanArray(String key, boolean[] value) { mMap.put(key, value); }
    public void putIntArray(String key, int[] value) { mMap.put(key, value); }
    public void putLongArray(String key, long[] value) { mMap.put(key, value); }
    public void putDoubleArray(String key, double[] value) { mMap.put(key, value); }
    public void putStringArray(String key, String[] value) { mMap.put(key, value); }

    public boolean getBoolean(String key) { return getBoolean(key, false); }

    public boolean getBoolean(String key, boolean defaultValue) {
        Boolean v = typed(key, Boolean.class);
        return v != null ? v : defaultValue;
    }

    public int getInt(String key) { return getInt(key, 0); }

    public int getInt(String key, int defaultValue) {
        Integer v = typed(key, Integer.class);
        return v != null ? v : defaultValue;
    }

    public long getLong(String key) { return getLong(key, 0L); }

    public long getLong(String key, long defaultValue) {
        Long v = typed(key, Long.class);
        return v != null ? v : defaultValue;
    }

    public double getDouble(String key) { return getDouble(key, 0.0); }

    public double getDouble(String key, double defaultValue) {
        Double v = typed(key, Double.class);
        return v != null ? v : defaultValue;
    }

    public String getString(String key) { return typed(key, String.class); }

    public String getString(String key, String defaultValue) {
        String v = getString(key);
        return v != null ? v : defaultValue;
    }

    public boolean[] getBooleanArray(String key) { return typed(key, boolean[].class); }
    public int[] getIntArray(String key) { return typed(key, int[].class); }
    public long[] getLongArray(String key) { return typed(key, long[].class); }
    public double[] getDoubleArray(String key) { return typed(key, double[].class); }
    public String[] getStringArray(String key) { return typed(key, String[].class); }
}
