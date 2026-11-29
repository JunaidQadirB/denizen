package android.graphics;

/** A view's outline: a rectangle, a rounded rectangle or an oval. Elevated views cast their shadow from it. */
public final class Outline {
    public float mRadius;
    public final Rect mRect = new Rect();
    private float mAlpha = 1f;
    private boolean mOval;

    public Outline() {}

    public Outline(Outline src) {
        set(src);
    }

    public void set(Outline src) {
        mRect.set(src.mRect);
        mRadius = src.mRadius;
        mAlpha = src.mAlpha;
        mOval = src.mOval;
    }

    public void setRect(Rect rect) { setRect(rect.left, rect.top, rect.right, rect.bottom); }
    public void setRect(int left, int top, int right, int bottom) { setRoundRect(left, top, right, bottom, 0); }

    public void setRoundRect(int left, int top, int right, int bottom, float radius) {
        mRect.set(left, top, right, bottom);
        mRadius = radius;
        mOval = false;
    }

    public void setRoundRect(Rect rect, float radius) { setRoundRect(rect.left, rect.top, rect.right, rect.bottom, radius); }

    public void setOval(int left, int top, int right, int bottom) {
        mRect.set(left, top, right, bottom);
        mRadius = Math.min(right - left, bottom - top) / 2f;
        mOval = true;
    }

    public void setOval(Rect rect) { setOval(rect.left, rect.top, rect.right, rect.bottom); }

    /** Convex paths are approximated by their bounds. */
    public void setConvexPath(Path path) {
        RectF b = new RectF();
        path.computeBounds(b, true);
        setRect((int) b.left, (int) b.top, (int) Math.ceil(b.right), (int) Math.ceil(b.bottom));
    }

    public void setPath(Path path) { setConvexPath(path); }
    public void setEmpty() { mRect.set(0, 0, 0, 0); mRadius = 0; mOval = false; }
    public boolean isEmpty() { return mRect.isEmpty(); }
    public void setAlpha(float alpha) { mAlpha = alpha; }
    public float getAlpha() { return mAlpha; }
    public float getRadius() { return mRadius; }
    public boolean getRect(Rect outRect) { outRect.set(mRect); return !mOval; }
    public boolean canClip() { return true; }
    public void offset(int dx, int dy) { mRect.offset(dx, dy); }

    /** @hide */
    public boolean isOval() { return mOval; }
}
