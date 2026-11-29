package android.util;

import java.util.Arrays;

/** Int keys to long values in sorted arrays (binary search), as Android's SparseLongArray. */
public class SparseLongArray implements Cloneable {
    private int[] mKeys;
    private long[] mValues;
    private int mSize;

    public SparseLongArray() { this(10); }

    public SparseLongArray(int initialCapacity) {
        mKeys = new int[Math.max(1, initialCapacity)];
        mValues = new long[Math.max(1, initialCapacity)];
    }

    @Override
    public SparseLongArray clone() {
        SparseLongArray c = new SparseLongArray(mKeys.length);
        c.mKeys = mKeys.clone();
        c.mValues = mValues.clone();
        c.mSize = mSize;
        return c;
    }

    public long get(int key) { return get(key, 0); }

    public long get(int key, long valueIfKeyNotFound) {
        int i = Arrays.binarySearch(mKeys, 0, mSize, key);
        return i < 0 ? valueIfKeyNotFound : mValues[i];
    }

    public void delete(int key) {
        int i = Arrays.binarySearch(mKeys, 0, mSize, key);
        if (i >= 0) removeAt(i);
    }

    public void removeAt(int index) {
        System.arraycopy(mKeys, index + 1, mKeys, index, mSize - index - 1);
        System.arraycopy(mValues, index + 1, mValues, index, mSize - index - 1);
        mSize--;
    }

    public void put(int key, long value) {
        int i = Arrays.binarySearch(mKeys, 0, mSize, key);
        if (i >= 0) {
            mValues[i] = value;
            return;
        }
        i = ~i;
        if (mSize == mKeys.length) {
            mKeys = Arrays.copyOf(mKeys, mSize * 2);
            mValues = Arrays.copyOf(mValues, mSize * 2);
        }
        System.arraycopy(mKeys, i, mKeys, i + 1, mSize - i);
        System.arraycopy(mValues, i, mValues, i + 1, mSize - i);
        mKeys[i] = key;
        mValues[i] = value;
        mSize++;
    }

    public void append(int key, long value) { put(key, value); }
    public int size() { return mSize; }
    public int keyAt(int index) { return mKeys[index]; }
    public long valueAt(int index) { return mValues[index]; }
    public void setValueAt(int index, long value) { mValues[index] = value; }

    public int indexOfKey(int key) {
        int i = Arrays.binarySearch(mKeys, 0, mSize, key);
        return i < 0 ? -1 : i;
    }

    public int indexOfValue(long value) {
        for (int i = 0; i < mSize; i++) if (mValues[i] == value) return i;
        return -1;
    }

    public void clear() { mSize = 0; }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < mSize; i++) {
            if (i > 0) sb.append(", ");
            sb.append(mKeys[i]).append('=').append(mValues[i]);
        }
        return sb.append('}').toString();
    }
}
