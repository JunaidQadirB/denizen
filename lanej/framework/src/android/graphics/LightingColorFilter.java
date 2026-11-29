package android.graphics;

/** Multiplies and adds RGB (approximated as no filter when drawn). */
public class LightingColorFilter extends ColorFilter {
    private final int mMul;
    private final int mAdd;

    public LightingColorFilter(int mul, int add) {
        mMul = mul;
        mAdd = add;
    }

    public int getColorMultiply() { return mMul; }
    public int getColorAdd() { return mAdd; }
}
