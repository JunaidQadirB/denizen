package android.graphics;

/** An area made of rectangles (kept as its bounding box here). */
public class Region {
    private final Rect mBounds = new Rect();

    public Region() {}
    public Region(Rect r) { mBounds.set(r); }
    public Region(int left, int top, int right, int bottom) { mBounds.set(left, top, right, bottom); }

    public boolean set(Rect r) { mBounds.set(r); return true; }
    public boolean isEmpty() { return mBounds.isEmpty(); }
    public Rect getBounds() { return new Rect(mBounds.left, mBounds.top, mBounds.right, mBounds.bottom); }
    public boolean contains(int x, int y) { return mBounds.contains(x, y); }
    public void setEmpty() { mBounds.set(0, 0, 0, 0); }

    /** Region operations. */
    public enum Op { DIFFERENCE, INTERSECT, UNION, XOR, REVERSE_DIFFERENCE, REPLACE }
}
