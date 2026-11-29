package android.content;

import android.util.ArrayMap;
import java.util.Map;
import java.util.Set;

/** Column values for a row, as insert and update take them. */
public final class ContentValues {
    private final ArrayMap<String, Object> mValues;  // as Android since API 29

    public ContentValues() { mValues = new ArrayMap<>(); }
    public ContentValues(int size) { mValues = new ArrayMap<>(size); }
    public ContentValues(ContentValues from) { mValues = new ArrayMap<>(from.mValues); }

    /** @hide The backing map, as AOSP's SQLiteQueryBuilder reads it. */
    public ArrayMap<String, Object> getValues() { return mValues; }

    public void put(String key, String value) { mValues.put(key, value); }
    public void put(String key, Byte value) { mValues.put(key, value); }
    public void put(String key, Short value) { mValues.put(key, value); }
    public void put(String key, Integer value) { mValues.put(key, value); }
    public void put(String key, Long value) { mValues.put(key, value); }
    public void put(String key, Float value) { mValues.put(key, value); }
    public void put(String key, Double value) { mValues.put(key, value); }
    public void put(String key, Boolean value) { mValues.put(key, value); }
    public void put(String key, byte[] value) { mValues.put(key, value); }
    public void putAll(ContentValues other) { mValues.putAll(other.mValues); }
    public void putNull(String key) { mValues.put(key, null); }
    public int size() { return mValues.size(); }
    public boolean isEmpty() { return mValues.isEmpty(); }
    public void remove(String key) { mValues.remove(key); }
    public void clear() { mValues.clear(); }
    public boolean containsKey(String key) { return mValues.containsKey(key); }
    public Object get(String key) { return mValues.get(key); }
    public Set<String> keySet() { return mValues.keySet(); }
    public Set<Map.Entry<String, Object>> valueSet() { return mValues.entrySet(); }

    public String getAsString(String key) {
        Object v = mValues.get(key);
        return v == null ? null : v.toString();
    }

    public Long getAsLong(String key) {
        Object v = mValues.get(key);
        if (v instanceof Number) return ((Number) v).longValue();
        if (v instanceof CharSequence) {
            try {
                return Long.valueOf(v.toString());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    public Integer getAsInteger(String key) {
        Long v = getAsLong(key);
        return v == null ? null : v.intValue();
    }

    public Short getAsShort(String key) {
        Long v = getAsLong(key);
        return v == null ? null : v.shortValue();
    }

    public Byte getAsByte(String key) {
        Long v = getAsLong(key);
        return v == null ? null : v.byteValue();
    }

    public Double getAsDouble(String key) {
        Object v = mValues.get(key);
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v instanceof CharSequence) {
            try {
                return Double.valueOf(v.toString());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    public Float getAsFloat(String key) {
        Double v = getAsDouble(key);
        return v == null ? null : v.floatValue();
    }

    public Boolean getAsBoolean(String key) {
        Object v = mValues.get(key);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof CharSequence) return Boolean.valueOf(v.toString()) || "1".equals(v.toString());
        if (v instanceof Number) return ((Number) v).intValue() != 0;
        return null;
    }

    public byte[] getAsByteArray(String key) {
        Object v = mValues.get(key);
        return v instanceof byte[] ? (byte[]) v : null;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ContentValues && mValues.equals(((ContentValues) o).mValues);
    }

    @Override
    public int hashCode() { return mValues.hashCode(); }

    @Override
    public String toString() { return mValues.toString(); }
}
