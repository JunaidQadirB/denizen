package android.view.animation;

/** Goes past the end, then settles back. */
public class OvershootInterpolator extends BaseInterpolator {
    private final float mTension;

    public OvershootInterpolator() { mTension = 2f; }
    public OvershootInterpolator(float tension) { mTension = tension; }

    @Override
    public float getInterpolation(float t) {
        t -= 1f;
        return t * t * ((mTension + 1) * t + mTension) + 1f;
    }
}
