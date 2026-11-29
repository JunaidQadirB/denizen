package android.view.animation;

/** Pulls back first, then moves forward. */
public class AnticipateInterpolator extends BaseInterpolator {
    private final float mTension;

    public AnticipateInterpolator() { mTension = 2f; }
    public AnticipateInterpolator(float tension) { mTension = tension; }

    @Override
    public float getInterpolation(float t) {
        return t * t * ((mTension + 1) * t - mTension);
    }
}
