package android.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;

/**
 * The overscroll effect at a scrolling view's edge. Desktop scrolling has no
 * pull-to-glow, so the effect keeps its pull distance for the API and draws
 * nothing; it is finished as soon as it is released.
 */
public class EdgeEffect {
    private float mDistance;
    private int mColor = 0x33000000;
    private int mWidth;
    private int mHeight;

    public EdgeEffect(Context context) {}

    public EdgeEffect(Context context, AttributeSet attrs) {}

    public void setSize(int width, int height) {
        mWidth = width;
        mHeight = height;
    }

    public boolean isFinished() { return mDistance == 0; }
    public void finish() { mDistance = 0; }
    public void onPull(float deltaDistance) { onPull(deltaDistance, 0.5f); }

    public void onPull(float deltaDistance, float displacement) {
        mDistance = Math.max(0f, Math.min(1f, mDistance + deltaDistance));
    }

    /** Pulls by delta and returns how much of it was consumed. */
    public float onPullDistance(float deltaDistance, float displacement) {
        float before = mDistance;
        onPull(deltaDistance, displacement);
        return mDistance - before;
    }

    public float getDistance() { return mDistance; }
    public void onRelease() { mDistance = 0; }
    public void onAbsorb(int velocity) { mDistance = 0; }
    public void setColor(int color) { mColor = color; }
    public int getColor() { return mColor; }
    public int getMaxHeight() { return mHeight; }

    /** Draws the effect; returns true while it still animates (never, here). */
    public boolean draw(Canvas canvas) {
        return false;
    }
}
