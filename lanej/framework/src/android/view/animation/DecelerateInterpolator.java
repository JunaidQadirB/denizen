package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

/** Ends slowly: 1 - (1-input)^(2 factor). */
public class DecelerateInterpolator extends BaseInterpolator {
    private final float mFactor;

    public DecelerateInterpolator() { mFactor = 1f; }
    public DecelerateInterpolator(float factor) { mFactor = factor; }
    public DecelerateInterpolator(Context context, AttributeSet attrs) { mFactor = 1f; }

    @Override
    public float getInterpolation(float input) {
        return mFactor == 1f ? 1f - (1f - input) * (1f - input) : (float) (1f - Math.pow(1f - input, 2 * mFactor));
    }
}
