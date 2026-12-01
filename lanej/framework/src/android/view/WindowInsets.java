package android.view;

import android.graphics.Rect;

/** Space taken by system bars and cutouts: none on a Mac window. */
public final class WindowInsets {
    public static final WindowInsets CONSUMED = new WindowInsets();

    public WindowInsets(WindowInsets src) {}

    private WindowInsets() {}

    /** The kinds of inset, as bit masks (API 30). */
    public static final class Type {
        private Type() {}

        public static int statusBars() { return 1; }
        public static int navigationBars() { return 1 << 1; }
        public static int captionBar() { return 1 << 2; }
        public static int ime() { return 1 << 3; }
        public static int systemGestures() { return 1 << 4; }
        public static int mandatorySystemGestures() { return 1 << 5; }
        public static int tappableElement() { return 1 << 6; }
        public static int displayCutout() { return 1 << 7; }
        public static int systemOverlays() { return 1 << 8; }
        public static int systemBars() { return statusBars() | navigationBars() | captionBar(); }
    }

    /**
     * Builds insets. A Mac window has no system bars, so every WindowInsets here is empty: the
     * values set are accepted and the built insets report none.
     */
    public static final class Builder {
        public Builder() {}
        public Builder(WindowInsets insets) {}

        public Builder setSystemWindowInsets(android.graphics.Insets systemWindowInsets) { return this; }
        public Builder setSystemGestureInsets(android.graphics.Insets insets) { return this; }
        public Builder setMandatorySystemGestureInsets(android.graphics.Insets insets) { return this; }
        public Builder setTappableElementInsets(android.graphics.Insets insets) { return this; }
        public Builder setStableInsets(android.graphics.Insets stableInsets) { return this; }
        public Builder setInsets(int typeMask, android.graphics.Insets insets) { return this; }
        public Builder setInsetsIgnoringVisibility(int typeMask, android.graphics.Insets insets) { return this; }
        public Builder setVisible(int typeMask, boolean visible) { return this; }
        public Builder setDisplayCutout(DisplayCutout displayCutout) { return this; }
        public WindowInsets build() { return CONSUMED; }
    }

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
