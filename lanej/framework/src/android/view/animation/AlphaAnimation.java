package android.view.animation;

import android.view.View;

/** Fades a view between two alphas. */
public class AlphaAnimation extends Animation {
    private final float mFrom;
    private final float mTo;

    public AlphaAnimation(float fromAlpha, float toAlpha) {
        mFrom = fromAlpha;
        mTo = toAlpha;
    }

    @Override
    void applyEndState(View view) {
        view.setAlpha(mTo);
    }
}
