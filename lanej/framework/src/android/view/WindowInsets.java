package android.view;

import android.graphics.Rect;

/** Space taken by system bars and cutouts: none on a Mac window. */
public final class WindowInsets {
    public static final WindowInsets CONSUMED = new WindowInsets();

    public WindowInsets(WindowInsets src) {}

    private WindowInsets() {}

    public int getSystemWindowInsetLeft() { return 0; }
    public int getSystemWindowInsetTop() { return 0; }
    public int getSystemWindowInsetRight() { return 0; }
    public int getSystemWindowInsetBottom() { return 0; }
    public boolean hasSystemWindowInsets() { return false; }
    public boolean hasInsets() { return false; }
    public boolean isConsumed() { return true; }
    public boolean isRound() { return false; }
    public int getStableInsetLeft() { return 0; }
    public int getStableInsetTop() { return 0; }
    public int getStableInsetRight() { return 0; }
    public int getStableInsetBottom() { return 0; }
    public boolean hasStableInsets() { return false; }
    public WindowInsets consumeSystemWindowInsets() { return this; }
    public WindowInsets consumeStableInsets() { return this; }
    public WindowInsets consumeDisplayCutout() { return this; }
    public WindowInsets replaceSystemWindowInsets(int left, int top, int right, int bottom) { return this; }
    public WindowInsets replaceSystemWindowInsets(Rect systemWindowInsets) { return this; }
    public DisplayCutout getDisplayCutout() { return null; }
    // API 29-30 forms: still nothing on a Mac window.
    public android.graphics.Insets getInsets(int typeMask) { return android.graphics.Insets.NONE; }
    public android.graphics.Insets getInsetsIgnoringVisibility(int typeMask) { return android.graphics.Insets.NONE; }
    public android.graphics.Insets getSystemGestureInsets() { return android.graphics.Insets.NONE; }
    public android.graphics.Insets getMandatorySystemGestureInsets() { return android.graphics.Insets.NONE; }
    public android.graphics.Insets getTappableElementInsets() { return android.graphics.Insets.NONE; }
    public android.graphics.Insets getSystemWindowInsets() { return android.graphics.Insets.NONE; }
    public boolean isVisible(int typeMask) { return false; }
    public WindowInsets inset(int left, int top, int right, int bottom) { return this; }
    public WindowInsets inset(android.graphics.Insets insets) { return this; }
}
