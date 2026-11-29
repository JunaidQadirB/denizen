package android.graphics.drawable;

import android.graphics.Canvas;

/** Two layers that cross-fade; startTransition jumps straight to the second layer here. */
public class TransitionDrawable extends LayerDrawable {
    private boolean mShowSecond;
    private boolean mCrossFade;

    TransitionDrawable() {}

    public TransitionDrawable(Drawable[] layers) {
        super(layers);
    }

    public void startTransition(int durationMillis) { mShowSecond = true; invalidateSelf(); }
    public void reverseTransition(int duration) { mShowSecond = !mShowSecond; invalidateSelf(); }
    public void resetTransition() { mShowSecond = false; invalidateSelf(); }
    public void setCrossFadeEnabled(boolean enabled) { mCrossFade = enabled; }
    public boolean isCrossFadeEnabled() { return mCrossFade; }

    @Override
    public void draw(Canvas canvas) {
        if (getNumberOfLayers() < 2) {
            super.draw(canvas);
            return;
        }
        Drawable first = getDrawable(0);
        Drawable second = getDrawable(1);
        if (!mShowSecond || !mCrossFade) {
            if (first != null) first.draw(canvas);
        }
        if (mShowSecond && second != null) second.draw(canvas);
    }
}
