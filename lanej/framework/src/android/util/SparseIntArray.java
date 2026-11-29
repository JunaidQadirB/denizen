package android.util;

import java.util.Arrays;

/** Int keys to int values in sorted arrays (binary search), as Android's SparseIntArray. */
public class SparseIntArray implements Cloneable {
    private int[] mKeys;
    private int[] mValues;
    private int mSize;

    public SparseIntArray() { this(10); }

    public SparseIntArray(int initialCapacity) {
        mKeys = new int[Math.max(1, initialCapacity)];
        mValues = new int[Math.max(1, initialCapacity)];
    }

    @Override
    public SparseIntArray clone() {
        SparseIntArray c = new SparseIntArray(mKeys.length);
        c.mKeys = mKeys.clone();
        c.mValues = mValues.clone();
        c.mSize = mSize;
        return c;
    }

    public int get(int key) { return get(key, 0); }

    public int get(int key, int valueIfKeyNotFound) {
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

    public void put(int key, int value) {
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

    public void append(int key, int value) { put(key, value); }
    public int size() { return mSize; }
    public int keyAt(int index) { return mKeys[index]; }
    public int valueAt(int index) { return mValues[index]; }
    public void setValueAt(int index, int value) { mValues[index] = value; }

    public int indexOfKey(int key) {
        int i = Arrays.binarySearch(mKeys, 0, mSize, key);
        return i < 0 ? -1 : i;
    }

    public int indexOfValue(int value) {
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
