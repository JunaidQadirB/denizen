package android.graphics;

/** A color composited over drawn pixels by a Porter-Duff mode (drawables treat SRC_IN/SRC_ATOP as a tint). */
public class PorterDuffColorFilter extends ColorFilter {
    private final int mColor;
    private final PorterDuff.Mode mMode;

    public PorterDuffColorFilter(int color, PorterDuff.Mode mode) {
        mColor = color;
        mMode = mode;
    }

    public int getColor() { return mColor; }
    public PorterDuff.Mode getMode() { return mMode; }

    @Override
    public boolean equals(Object o) {
        return o instanceof PorterDuffColorFilter && ((PorterDuffColorFilter) o).mColor == mColor
                && ((PorterDuffColorFilter) o).mMode == mMode;
    }

    @Override
    public int hashCode() { return 31 * mMode.hashCode() + mColor; }
}
