package android.view;

import android.graphics.Rect;

/** A window's bounds, insets and density (WindowManager.getCurrentWindowMetrics). */
public final class WindowMetrics {
    private final Rect mBounds;
    private final WindowInsets mWindowInsets;
    private final float mDensity;

    public WindowMetrics(Rect bounds, WindowInsets windowInsets) {
        this(bounds, windowInsets, 1.0f);
    }

    public WindowMetrics(Rect bounds, WindowInsets windowInsets, float density) {
        mBounds = new Rect(bounds);
        mWindowInsets = windowInsets;
        mDensity = density;
    }

    public Rect getBounds() { return new Rect(mBounds); }
    public WindowInsets getWindowInsets() { return mWindowInsets; }
    public float getDensity() { return mDensity; }

    @Override
    public String toString() {
        return "WindowMetrics:{bounds=" + mBounds + ", density=" + mDensity + "}";
    }
}
