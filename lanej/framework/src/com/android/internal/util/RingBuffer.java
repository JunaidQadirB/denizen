package com.android.internal.util;

import java.util.function.IntFunction;
import java.util.function.Supplier;

/** @hide A fixed-capacity buffer that overwrites its oldest entries, reusing their objects. */
public class RingBuffer<T> {
    private final T[] mBuffer;
    private final Supplier<T> mNewItem;
    private final IntFunction<T[]> mNewArray;
    private long mCursor;

    public RingBuffer(Supplier<T> newItem, IntFunction<T[]> newBacking, int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("A RingBuffer cannot have 0 capacity");
        mNewItem = newItem;
        mNewArray = newBacking;
        mBuffer = newBacking.apply(capacity);
    }

    public int size() { return (int) Math.min(mBuffer.length, mCursor); }
    public boolean isEmpty() { return size() == 0; }

    public void clear() {
        for (int i = 0; i < size(); i++) mBuffer[i] = null;
        mCursor = 0;
    }

    public void append(T t) {
        mBuffer[indexOf(mCursor++)] = t;
    }

    /** The slot the next append would fill, holding a (possibly reused) object to overwrite. */
    public T getNextSlot() {
        final int nextSlotIdx = indexOf(mCursor++);
        if (mBuffer[nextSlotIdx] == null) mBuffer[nextSlotIdx] = mNewItem.get();
        return mBuffer[nextSlotIdx];
    }

    /** Oldest first. */
    public T[] toArray() {
        T[] out = mNewArray.apply(size());
        long inCursor = mCursor - 1;
        int outIdx = out.length - 1;
        while (outIdx >= 0) out[outIdx--] = mBuffer[indexOf(inCursor--)];
        return out;
    }

    private int indexOf(long cursor) { return (int) Math.abs(cursor % mBuffer.length); }
}
