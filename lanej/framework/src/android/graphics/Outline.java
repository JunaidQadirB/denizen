package android.graphics;

/** A view's outline (for shadows and clipping); recorded, not drawn here. */
public final class Outline {
    public float mRadius;
    public final Rect mRect = new Rect();
    private float mAlpha = 1f;

    public Outline() {}

    public void setRect(Rect rect) { mRect.set(rect); }
    public void setRect(int left, int top, int right, int bottom) { mRect.set(left, top, right, bottom); }
    public void setRoundRect(int left, int top, int right, int bottom, float radius) { mRect.set(left, top, right, bottom); mRadius = radius; }
    public void setRoundRect(Rect rect, float radius) { setRoundRect(rect.left, rect.top, rect.right, rect.bottom, radius); }
    public void setOval(int left, int top, int right, int bottom) { mRect.set(left, top, right, bottom); }
    public void setOval(Rect rect) { setOval(rect.left, rect.top, rect.right, rect.bottom); }
    public void setConvexPath(Path path) {}
    public void setEmpty() { mRect.set(0, 0, 0, 0); }
    public boolean isEmpty() { return mRect.isEmpty(); }
    public void setAlpha(float alpha) { mAlpha = alpha; }
    public float getAlpha() { return mAlpha; }
    public float getRadius() { return mRadius; }
    public boolean getRect(Rect outRect) { outRect.set(mRect); return true; }
    public boolean canClip() { return true; }
}
