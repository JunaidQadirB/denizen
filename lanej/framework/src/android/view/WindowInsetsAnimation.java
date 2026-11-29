package android.view;

import android.graphics.Insets;
import android.view.animation.Interpolator;
import java.util.List;

/** An animation of the window's insets (the keyboard sliding in). There is no soft keyboard here, so none run. */
public final class WindowInsetsAnimation {
    private final int mTypeMask;
    private final Interpolator mInterpolator;
    private final long mDurationMillis;
    private float mFraction;

    public WindowInsetsAnimation(int typeMask, Interpolator interpolator, long durationMillis) {
        mTypeMask = typeMask;
        mInterpolator = interpolator;
        mDurationMillis = durationMillis;
    }

    public int getTypeMask() { return mTypeMask; }
    public float getFraction() { return mFraction; }
    public void setFraction(float fraction) { mFraction = fraction; }
    public float getInterpolatedFraction() { return mInterpolator == null ? mFraction : mInterpolator.getInterpolation(mFraction); }
    public Interpolator getInterpolator() { return mInterpolator; }
    public long getDurationMillis() { return mDurationMillis; }

    public static final class Bounds {
        private final Insets mLowerBound;
        private final Insets mUpperBound;

        public Bounds(Insets lowerBound, Insets upperBound) {
            mLowerBound = lowerBound;
            mUpperBound = upperBound;
        }

        public Insets getLowerBound() { return mLowerBound; }
        public Insets getUpperBound() { return mUpperBound; }
    }

    public abstract static class Callback {
        public static final int DISPATCH_MODE_STOP = 0;
        public static final int DISPATCH_MODE_CONTINUE_ON_SUBTREE = 1;

        private final int mDispatchMode;

        public Callback(int dispatchMode) { mDispatchMode = dispatchMode; }

        public final int getDispatchMode() { return mDispatchMode; }

        public void onPrepare(WindowInsetsAnimation animation) {}

        public Bounds onStart(WindowInsetsAnimation animation, Bounds bounds) { return bounds; }

        public abstract WindowInsets onProgress(WindowInsets insets, List<WindowInsetsAnimation> runningAnimations);

        public void onEnd(WindowInsetsAnimation animation) {}
    }
}
