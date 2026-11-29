package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

/** Starts slowly: input^(2 factor). */
public class AccelerateInterpolator extends BaseInterpolator {
    private final float mFactor;

    public AccelerateInterpolator() { mFactor = 1f; }
    public AccelerateInterpolator(float factor) { mFactor = factor; }
    public AccelerateInterpolator(Context context, AttributeSet attrs) { mFactor = 1f; }

    @Override
    public float getInterpolation(float input) {
        return mFactor == 1f ? input * input : (float) Math.pow(input, 2 * mFactor);
    }
}
