package android.graphics;

/** A color blended over drawn pixels (API 29; kept for code that checks for it). */
public class BlendModeColorFilter extends ColorFilter {
    private final int mColor;

    public BlendModeColorFilter(int color, Object mode) {
        mColor = color;
    }

    public int getColor() { return mColor; }
}
