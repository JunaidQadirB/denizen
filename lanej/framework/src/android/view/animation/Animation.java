package android.view.animation;

import android.view.View;

/**
 * A legacy view animation. Motion is not drawn yet: starting one jumps to its
 * end state for alpha and reports start and end to the listener on the next
 * frames, so code waiting for onAnimationEnd still proceeds.
 */
public abstract class Animation implements Cloneable {
    public static final int INFINITE = -1;
    public static final int RESTART = 1;
    public static final int REVERSE = 2;
    public static final int ABSOLUTE = 0;
    public static final int RELATIVE_TO_SELF = 1;
    public static final int RELATIVE_TO_PARENT = 2;

    /** Told when the animation starts, ends or repeats. */
    public interface AnimationListener {
        void onAnimationStart(Animation animation);
        void onAnimationEnd(Animation animation);
        void onAnimationRepeat(Animation animation);
    }

    private AnimationListener mListener;
    private long mDuration;
    private long mStartOffset;
    private Interpolator mInterpolator;
    private boolean mFillAfter;
    private boolean mFillBefore = true;
    private int mRepeatCount;
    private int mRepeatMode = RESTART;

    public void setAnimationListener(AnimationListener listener) { mListener = listener; }
    public void setDuration(long durationMillis) { mDuration = durationMillis; }
    public long getDuration() { return mDuration; }
    public void setStartOffset(long startOffset) { mStartOffset = startOffset; }
    public long getStartOffset() { return mStartOffset; }
    public void setInterpolator(Interpolator i) { mInterpolator = i; }
    public Interpolator getInterpolator() { return mInterpolator; }
    public void setFillAfter(boolean fillAfter) { mFillAfter = fillAfter; }
    public boolean getFillAfter() { return mFillAfter; }
    public void setFillBefore(boolean fillBefore) { mFillBefore = fillBefore; }
    public void setFillEnabled(boolean fillEnabled) {}
    public void setRepeatCount(int repeatCount) { mRepeatCount = repeatCount; }
    public int getRepeatCount() { return mRepeatCount; }
    public void setRepeatMode(int repeatMode) { mRepeatMode = repeatMode; }
    public void setZAdjustment(int zAdjustment) {}
    public void reset() {}
    public void cancel() {}
    public void start() {}
    public void startNow() {}
    public boolean hasStarted() { return false; }
    public boolean hasEnded() { return true; }
    public void initialize(int width, int height, int parentWidth, int parentHeight) {}

    /** @hide What the view looks like once this animation ends (alpha for AlphaAnimation). */
    void applyEndState(View view) {}

    /** @hide View.startAnimation: apply the end state and tell the listener. */
    public void start(View view) {
        if (mListener != null) mListener.onAnimationStart(this);
        if (mFillAfter) applyEndState(view);
        final AnimationListener l = mListener;
        view.postDelayed(() -> {
            if (l != null) l.onAnimationEnd(this);
        }, mStartOffset + mDuration);
    }

    @Override
    public Animation clone() {
        try {
            return (Animation) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }
}
