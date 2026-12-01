package android.graphics;

/**
 * Multiplies RGB by one color and adds another, clamped (alpha is kept). Drawn as the color
 * matrix it is, so it applies where ColorMatrixColorFilter does: bitmaps, shape and text colors.
 */
public class LightingColorFilter extends ColorFilter {
    private final int mMul;
    private final int mAdd;

    public LightingColorFilter(int mul, int add) {
        mMul = mul;
        mAdd = add;
    }

    public int getColorMultiply() { return mMul; }
    public int getColorAdd() { return mAdd; }

    @Override
    float[] colorMatrixArray() {
        return new float[] {
            Color.red(mMul) / 255f, 0, 0, 0, Color.red(mAdd),
            0, Color.green(mMul) / 255f, 0, 0, Color.green(mAdd),
            0, 0, Color.blue(mMul) / 255f, 0, Color.blue(mAdd),
            0, 0, 0, 1, 0,
        };
    }
}
