package android.util;

/** A width and height in floats. */
public final class SizeF {
    private final float mWidth;
    private final float mHeight;

    public SizeF(float width, float height) {
        mWidth = width;
        mHeight = height;
    }

    public float getWidth() { return mWidth; }
    public float getHeight() { return mHeight; }
    @Override public boolean equals(Object o) { return o instanceof SizeF && ((SizeF) o).mWidth == mWidth && ((SizeF) o).mHeight == mHeight; }
    @Override public int hashCode() { return Float.floatToIntBits(mWidth) ^ Float.floatToIntBits(mHeight); }
    @Override public String toString() { return mWidth + "x" + mHeight; }
}
