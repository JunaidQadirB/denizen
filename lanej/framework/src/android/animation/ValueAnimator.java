package android.animation;

import android.os.Looper;
import android.view.Choreographer;
import android.view.animation.AccelerateDecelerateInterpolator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Runs values through time on the Choreographer's frames. Animators register
 * a frame callback only while running, so when the last one ends the frame
 * clock stops and an idle app uses no CPU.
 */
public class ValueAnimator extends Animator {
    public static final int RESTART = 1;
    public static final int REVERSE = 2;
    public static final int INFINITE = -1;

    private static final TimeInterpolator DEFAULT_INTERPOLATOR = new AccelerateDecelerateInterpolator();
    private static float sDurationScale = 1f;

    /** Told on every frame the animated value changes. */
    public interface AnimatorUpdateListener {
        void onAnimationUpdate(ValueAnimator animation);
    }

    PropertyValuesHolder[] mValues;
    private HashMap<String, PropertyValuesHolder> mValuesMap;
    private long mDuration = 300;
    private long mStartDelay;
    private TimeInterpolator mInterpolator = DEFAULT_INTERPOLATOR;
    private int mRepeatCount;
    private int mRepeatMode = RESTART;
    private ArrayList<AnimatorUpdateListener> mUpdateListeners;
    private boolean mRunning;
    private boolean mStarted;
    private boolean mReversing;
    private long mStartTime = -1;
    private long mSeekPlayTime = -1;
    private float mAnimatedFraction;
    private int mLastIteration;
    private final Choreographer.FrameCallback mFrame = this::doFrame;

    public ValueAnimator() {}

    public static ValueAnimator ofFloat(float... values) {
        ValueAnimator a = new ValueAnimator();
        a.setFloatValues(values);
        return a;
    }

    public static ValueAnimator ofInt(int... values) {
        ValueAnimator a = new ValueAnimator();
        a.setIntValues(values);
        return a;
    }

    public static ValueAnimator ofArgb(int... values) {
        ValueAnimator a = ofInt(values);
        a.setEvaluator(ArgbEvaluator.getInstance());
        return a;
    }

    public static ValueAnimator ofObject(TypeEvaluator evaluator, Object... values) {
        ValueAnimator a = new ValueAnimator();
        a.setObjectValues(values);
        a.setEvaluator(evaluator);
        return a;
    }

    public static ValueAnimator ofPropertyValuesHolder(PropertyValuesHolder... values) {
        ValueAnimator a = new ValueAnimator();
        a.setValues(values);
        return a;
    }

    public static void setDurationScale(float scale) { sDurationScale = scale; }
    public static float getDurationScale() { return sDurationScale; }
    public static boolean areAnimatorsEnabled() { return sDurationScale != 0; }
    public static long getFrameDelay() { return 16; }
    public static void setFrameDelay(long frameDelay) {}

    public void setFloatValues(float... values) {
        if (mValues == null || mValues.length == 0) setValues(PropertyValuesHolder.ofFloat("", values));
        else mValues[0].setFloatValues(values);
    }

    public void setIntValues(int... values) {
        if (mValues == null || mValues.length == 0) setValues(PropertyValuesHolder.ofInt("", values));
        else mValues[0].setIntValues(values);
    }

    public void setObjectValues(Object... values) {
        if (mValues == null || mValues.length == 0) setValues(PropertyValuesHolder.ofObject("", null, values));
        else mValues[0].setObjectValues(values);
    }

    public void setValues(PropertyValuesHolder... values) {
        mValues = values;
        mValuesMap = new HashMap<>();
        for (PropertyValuesHolder h : values) mValuesMap.put(h.getPropertyName(), h);
    }

    public PropertyValuesHolder[] getValues() { return mValues; }

    public void setEvaluator(TypeEvaluator value) {
        if (value != null && mValues != null && mValues.length > 0) mValues[0].setEvaluator(value);
    }

    @Override
    public ValueAnimator setDuration(long duration) {
        if (duration < 0) throw new IllegalArgumentException("Animators cannot have negative duration: " + duration);
        mDuration = duration;
        return this;
    }

    @Override public long getDuration() { return mDuration; }
    @Override public long getStartDelay() { return mStartDelay; }
    @Override public void setStartDelay(long startDelay) { mStartDelay = Math.max(0, startDelay); }
    @Override public void setInterpolator(TimeInterpolator value) { mInterpolator = value == null ? new android.view.animation.LinearInterpolator() : value; }
    @Override public TimeInterpolator getInterpolator() { return mInterpolator; }
    public void setRepeatCount(int value) { mRepeatCount = value; }
    public int getRepeatCount() { return mRepeatCount; }
    public void setRepeatMode(int value) { mRepeatMode = value; }
    public int getRepeatMode() { return mRepeatMode; }

    @Override
    public long getTotalDuration() {
        return mRepeatCount == INFINITE ? DURATION_INFINITE : mStartDelay + mDuration * (mRepeatCount + 1);
    }

    public void addUpdateListener(AnimatorUpdateListener listener) {
        if (mUpdateListeners == null) mUpdateListeners = new ArrayList<>();
        mUpdateListeners.add(listener);
    }

    public void removeUpdateListener(AnimatorUpdateListener listener) {
        if (mUpdateListeners != null) mUpdateListeners.remove(listener);
    }

    public void removeAllUpdateListeners() { mUpdateListeners = null; }

    public Object getAnimatedValue() {
        return mValues != null && mValues.length > 0 ? mValues[0].getAnimatedValue() : null;
    }

    public Object getAnimatedValue(String propertyName) {
        PropertyValuesHolder h = mValuesMap == null ? null : mValuesMap.get(propertyName);
        return h == null ? null : h.getAnimatedValue();
    }

    public float getAnimatedFraction() { return mAnimatedFraction; }

    public long getCurrentPlayTime() {
        if (!mStarted || mStartTime < 0) return mSeekPlayTime >= 0 ? mSeekPlayTime : 0;
        return now() - mStartTime;
    }

    public void setCurrentPlayTime(long playTime) {
        float fraction = mDuration > 0 ? (float) playTime / scaledDuration() : 1;
        setCurrentFraction(fraction);
    }

    public void setCurrentFraction(float fraction) {
        long playTime = (long) (fraction * scaledDuration());
        if (mRunning && mStartTime >= 0) mStartTime = now() - playTime;
        else mSeekPlayTime = playTime;
        animateValue(currentIterationFraction(fraction));
    }

    private long scaledDuration() { return (long) (mDuration * sDurationScale); }
    private static long now() { return System.nanoTime() / 1_000_000L; }

    @Override
    public void start() {
        start(false);
    }

    private void start(boolean reverse) {
        if (Looper.myLooper() == null) throw new android.util.AndroidRuntimeException("Animators may only be run on Looper threads");
        mReversing = reverse;
        mStarted = true;
        mRunning = false;
        mPaused = false;
        mLastIteration = 0;
        mStartTime = -1;
        initAnimation();
        notifyStart();
        if (mStartDelay == 0 || sDurationScale == 0) {
            mRunning = true;
            animateValue(mReversing ? 1f : 0f);
        }
        if (scaledDuration() == 0 && mStartDelay == 0) {
            endAnimation(false);
            return;
        }
        Choreographer.getInstance().postFrameCallbackDelayed(mFrame, (long) (mStartDelay * sDurationScale));
    }

    void initAnimation() {}

    public void reverse() {
        if (mRunning) {
            long played = getCurrentPlayTime();
            mReversing = !mReversing;
            mStartTime = now() - (scaledDuration() - played);
        } else {
            start(true);
        }
    }

    @Override
    public void cancel() {
        if (!mStarted) return;
        Choreographer.getInstance().removeFrameCallback(mFrame);
        notifyCancel();
        endAnimation(true);
    }

    @Override
    public void end() {
        if (!mStarted) {
            start();
        }
        Choreographer.getInstance().removeFrameCallback(mFrame);
        animateValue(mReversing ? 0f : 1f);
        endAnimation(false);
    }

    private void endAnimation(boolean cancelled) {
        boolean notify = mStarted;
        mRunning = false;
        mStarted = false;
        mStartTime = -1;
        if (notify) notifyEnd();
    }

    @Override public boolean isRunning() { return mRunning; }
    @Override public boolean isStarted() { return mStarted; }

    @Override
    public void resume() {
        if (mPaused) {
            mStartTime = -1;  // restart the clock from the current fraction
            mSeekPlayTime = (long) (mAnimatedFraction * scaledDuration());
            Choreographer.getInstance().postFrameCallback(mFrame);
        }
        super.resume();
    }

    @Override
    public void pause() {
        super.pause();
        Choreographer.getInstance().removeFrameCallback(mFrame);
    }

    private void doFrame(long frameTimeNanos) {
        if (!mStarted || mPaused) return;
        long time = frameTimeNanos / 1_000_000L;
        if (mStartTime < 0) {
            mStartTime = time - Math.max(0, mSeekPlayTime);
            mSeekPlayTime = -1;
            mRunning = true;
        }
        long duration = scaledDuration();
        float total = duration > 0 ? (float) (time - mStartTime) / duration : 1f;
        boolean done = mRepeatCount != INFINITE && total >= mRepeatCount + 1;
        if (!done && (int) total > mLastIteration) {
            mLastIteration = (int) total;
            notifyRepeat();
        }
        animateValue(currentIterationFraction(done ? mRepeatCount + 1 : total));
        if (done) {
            endAnimation(false);
        } else {
            Choreographer.getInstance().postFrameCallback(mFrame);
        }
    }

    /** The fraction within the current repetition, reversed for REVERSE repeats and reverse(). */
    private float currentIterationFraction(float total) {
        int iteration = (int) Math.floor(total);
        float f = total - iteration;
        if (total > 0 && f == 0) {
            iteration--;
            f = 1;
        }
        boolean backwards = mRepeatMode == REVERSE && (iteration % 2) == 1;
        if (mReversing) backwards = !backwards;
        return backwards ? 1 - f : f;
    }

    void animateValue(float fraction) {
        fraction = mInterpolator.getInterpolation(Math.max(0, Math.min(1, fraction)));
        mAnimatedFraction = fraction;
        if (mValues != null) for (PropertyValuesHolder h : mValues) h.calculateValue(fraction);
        if (mUpdateListeners != null) {
            List<AnimatorUpdateListener> copy = new ArrayList<>(mUpdateListeners);
            for (AnimatorUpdateListener l : copy) l.onAnimationUpdate(this);
        }
    }

    @Override
    public ValueAnimator clone() {
        ValueAnimator a = (ValueAnimator) super.clone();
        if (mUpdateListeners != null) a.mUpdateListeners = new ArrayList<>(mUpdateListeners);
        if (mValues != null) {
            PropertyValuesHolder[] v = new PropertyValuesHolder[mValues.length];
            for (int i = 0; i < v.length; i++) v[i] = mValues[i].clone();
            a.setValues(v);
        }
        a.mRunning = false;
        a.mStarted = false;
        a.mStartTime = -1;
        return a;
    }
}
