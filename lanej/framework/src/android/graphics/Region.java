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
    public Region(Region region) { mBounds.set(region.mBounds); }
    public boolean union(Rect r) { mBounds.union(r); return true; }

    /** Ops on the bounding box: exact for unions and intersections of rectangles. */
    public boolean op(Rect r, Op op) {
        switch (op) {
            case UNION: mBounds.union(r); break;
            case INTERSECT: if (!mBounds.intersect(r)) setEmpty(); break;
            case REPLACE: mBounds.set(r); break;
            default: break;
        }
        return !mBounds.isEmpty();
    }

    public boolean op(Region region, Op op) { return op(region.mBounds, op); }

    public boolean setPath(Path path, Region clip) {
        RectF b = new RectF();
        path.computeBounds(b, true);
        mBounds.set((int) Math.floor(b.left), (int) Math.floor(b.top), (int) Math.ceil(b.right), (int) Math.ceil(b.bottom));
        if (clip != null && !mBounds.intersect(clip.mBounds)) setEmpty();
        return !mBounds.isEmpty();
    }

    /** Region operations. */
    public enum Op { DIFFERENCE, INTERSECT, UNION, XOR, REVERSE_DIFFERENCE, REPLACE }
}
