package android.util;

import java.util.LinkedHashMap;
import java.util.Map;

/** A cache that evicts the least recently used entries past maxSize (in sizeOf units). */
public class LruCache<K, V> {
    private final LinkedHashMap<K, V> mMap = new LinkedHashMap<>(0, 0.75f, true);
    private int mSize;
    private int mMaxSize;
    private int mHits;
    private int mMisses;

    public LruCache(int maxSize) {
        if (maxSize <= 0) throw new IllegalArgumentException("maxSize <= 0");
        mMaxSize = maxSize;
    }

    public final V get(K key) {
        if (key == null) throw new NullPointerException("key == null");
        V v;
        synchronized (this) {
            v = mMap.get(key);
            if (v != null) {
                mHits++;
                return v;
            }
            mMisses++;
        }
        V created = create(key);
        if (created == null) return null;
        synchronized (this) {
            V previous = mMap.put(key, created);
            if (previous != null) {
                mMap.put(key, previous);
                return previous;
            }
            mSize += safeSizeOf(key, created);
        }
        trimToSize(mMaxSize);
        return created;
    }

    public final V put(K key, V value) {
        if (key == null || value == null) throw new NullPointerException("key == null || value == null");
        V previous;
        synchronized (this) {
            mSize += safeSizeOf(key, value);
            previous = mMap.put(key, value);
            if (previous != null) mSize -= safeSizeOf(key, previous);
        }
        if (previous != null) entryRemoved(false, key, previous, value);
        trimToSize(mMaxSize);
        return previous;
    }

    public void trimToSize(int maxSize) {
        while (true) {
            K key;
            V value;
            synchronized (this) {
                if (mSize <= maxSize || mMap.isEmpty()) break;
                Map.Entry<K, V> toEvict = mMap.entrySet().iterator().next();
                key = toEvict.getKey();
                value = toEvict.getValue();
                mMap.remove(key);
                mSize -= safeSizeOf(key, value);
            }
            entryRemoved(true, key, value, null);
        }
    }

    public final V remove(K key) {
        V previous;
        synchronized (this) {
            previous = mMap.remove(key);
            if (previous != null) mSize -= safeSizeOf(key, previous);
        }
        if (previous != null) entryRemoved(false, key, previous, null);
        return previous;
    }

    public void resize(int maxSize) {
        synchronized (this) {
            mMaxSize = maxSize;
        }
        trimToSize(maxSize);
    }

    protected void entryRemoved(boolean evicted, K key, V oldValue, V newValue) {}
    protected V create(K key) { return null; }
    protected int sizeOf(K key, V value) { return 1; }

    private int safeSizeOf(K key, V value) {
        int result = sizeOf(key, value);
        if (result < 0) throw new IllegalStateException("Negative size: " + key + "=" + value);
        return result;
    }

    public final void evictAll() { trimToSize(-1); }
    public synchronized final int size() { return mSize; }
    public synchronized final int maxSize() { return mMaxSize; }
    public synchronized final int hitCount() { return mHits; }
    public synchronized final int missCount() { return mMisses; }
    public synchronized final Map<K, V> snapshot() { return new LinkedHashMap<>(mMap); }
}
