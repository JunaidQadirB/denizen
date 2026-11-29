package android.view;

import android.content.Context;

/** Android's standard UI timing and distance constants, scaled to this display's density. */
public class ViewConfiguration {
    private final float mDensity;

    private ViewConfiguration(float density) {
        mDensity = density;
    }

    public static ViewConfiguration get(Context context) {
        return new ViewConfiguration(context.getResources().getDisplayMetrics().density);
    }

    private int dp(float v) { return Math.round(v * mDensity); }

    public static int getTapTimeout() { return 100; }
    public static int getLongPressTimeout() { return 400; }
    public static int getDoubleTapTimeout() { return 300; }
    public static int getJumpTapTimeout() { return 500; }
    public static int getPressedStateDuration() { return 64; }
    public static int getKeyRepeatTimeout() { return 400; }
    public static int getKeyRepeatDelay() { return 50; }
    public static long getZoomControlsTimeout() { return 3000; }
    public static long getGlobalActionKeyTimeout() { return 500; }
    public static int getScrollBarFadeDuration() { return 250; }
    public static int getScrollDefaultDelay() { return 300; }
    public static float getScrollFriction() { return 0.015f; }
    public static int getWindowTouchSlop() { return 16; }
    public static int getTouchSlop() { return 8; }
    public int getScaledTouchSlop() { return dp(8); }
    /** The span (distance between two fingers) a pinch must reach to count as scaling, as AOSP's config_minScalingSpan. */
    public int getScaledMinimumScalingSpan() { return dp(27); }
    public int getScaledPagingTouchSlop() { return dp(16); }
    public int getScaledDoubleTapSlop() { return dp(100); }
    public int getScaledWindowTouchSlop() { return dp(16); }
    public int getScaledMinimumFlingVelocity() { return dp(50); }
    public int getScaledMaximumFlingVelocity() { return dp(8000); }
    public int getScaledScrollBarSize() { return dp(4); }
    public int getScaledEdgeSlop() { return dp(12); }
    public int getScaledFadingEdgeLength() { return dp(12); }
    public int getScaledOverscrollDistance() { return 0; }
    public int getScaledOverflingDistance() { return dp(6); }
    public int getScaledHoverSlop() { return dp(4); }
    public float getScaledHorizontalScrollFactor() { return dp(48); }
    public float getScaledVerticalScrollFactor() { return dp(48); }
    public boolean hasPermanentMenuKey() { return false; }
    public boolean shouldShowMenuShortcutsWhenKeyboardPresent() { return true; }
}
