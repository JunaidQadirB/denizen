package android.graphics;

/** A color blended over drawn pixels by a blend mode (API 29). */
public class BlendModeColorFilter extends ColorFilter {
    private final int mColor;
    private final BlendMode mMode;

    public BlendModeColorFilter(int color, BlendMode mode) {
        mColor = color;
        mMode = mode;
    }

    public int getColor() { return mColor; }
    public BlendMode getMode() { return mMode; }

    /** @hide The equivalent Porter-Duff filter, which drawables and Canvas understand. */
    PorterDuffColorFilter toPorterDuff() { return new PorterDuffColorFilter(mColor, mMode.toPorterDuffMode()); }
}
