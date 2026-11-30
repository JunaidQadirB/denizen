package android.view;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import java.util.HashMap;
import java.util.Map;

/**
 * view.animate(): animates alpha, translation, position, scale and rotation
 * together on one ValueAnimator. The animation starts on the next frame (or
 * at start()); a new property call while running starts a new animation from
 * the current values.
 */
public class ViewPropertyAnimator {
    private static final int ALPHA = 0, TX = 1, TY = 2, TZ = 3, SX = 4, SY = 5, ROT = 6;

    private final View mView;
    private final Map<Integer, float[]> mPending = new HashMap<>();  // property -> {start, end}
    private long mDuration = -1;
    private long mStartDelay;
    private TimeInterpolator mInterpolator;
    private Animator.AnimatorListener mListener;
    private ValueAnimator.AnimatorUpdateListener mUpdateListener;
    private Runnable mStartAction;
    private Runnable mEndAction;
    private ValueAnimator mRunning;
    private final Runnable mStarter = this::startAnimation;

    ViewPropertyAnimator(View view) {
        mView = view;
    }

    private float get(int p) {
        switch (p) {
            case ALPHA: return mView.getAlpha();
            case TX: return mView.getTranslationX();
            case TY: return mView.getTranslationY();
            case TZ: return mView.getTranslationZ();
            case SX: return mView.getScaleX();
            case SY: return mView.getScaleY();
            default: return mView.getRotation();
        }
    }

    private void set(int p, float v) {
        switch (p) {
            case ALPHA: mView.setAlpha(v); break;
            case TX: mView.setTranslationX(v); break;
            case TY: mView.setTranslationY(v); break;
            case TZ: mView.setTranslationZ(v); break;
            case SX: mView.setScaleX(v); break;
            case SY: mView.setScaleY(v); break;
            default: mView.setRotation(v); break;
        }
    }

    private ViewPropertyAnimator to(int p, float value) {
        mPending.put(p, new float[] {Float.NaN, value});
        mView.removeCallbacks(mStarter);
        mView.post(mStarter);
        return this;
    }

    private ViewPropertyAnimator by(int p, float delta) {
        return to(p, get(p) + delta);
    }

    public ViewPropertyAnimator alpha(float value) { return to(ALPHA, value); }
    public ViewPropertyAnimator alphaBy(float value) { return by(ALPHA, value); }
    public ViewPropertyAnimator translationX(float value) { return to(TX, value); }
    public ViewPropertyAnimator translationXBy(float value) { return by(TX, value); }
    public ViewPropertyAnimator translationY(float value) { return to(TY, value); }
    public ViewPropertyAnimator translationYBy(float value) { return by(TY, value); }
    public ViewPropertyAnimator translationZ(float value) { return to(TZ, value); }
    public ViewPropertyAnimator x(float value) { return to(TX, value - mView.getLeft()); }
    public ViewPropertyAnimator y(float value) { return to(TY, value - mView.getTop()); }
    public ViewPropertyAnimator z(float value) { return to(TZ, value - mView.getElevation()); }
    public ViewPropertyAnimator scaleX(float value) { return to(SX, value); }
    public ViewPropertyAnimator scaleXBy(float value) { return by(SX, value); }
    public ViewPropertyAnimator scaleY(float value) { return to(SY, value); }
    public ViewPropertyAnimator scaleYBy(float value) { return by(SY, value); }
    public ViewPropertyAnimator rotation(float value) { return to(ROT, value); }
    public ViewPropertyAnimator rotationBy(float value) { return by(ROT, value); }
    public ViewPropertyAnimator rotationX(float value) { return this; }
    public ViewPropertyAnimator rotationY(float value) { return this; }
    public ViewPropertyAnimator rotationXBy(float value) { return this; }
    public ViewPropertyAnimator rotationYBy(float value) { return this; }
    public ViewPropertyAnimator translationZBy(float value) { return by(TZ, value); }
    public ViewPropertyAnimator xBy(float value) { return by(TX, value); }
    public ViewPropertyAnimator yBy(float value) { return by(TY, value); }
    public ViewPropertyAnimator zBy(float value) { return by(TZ, value); }

    public ViewPropertyAnimator setDuration(long duration) {
        if (duration < 0) throw new IllegalArgumentException("Animators cannot have negative duration: " + duration);
        mDuration = duration;
        return this;
    }

    public long getDuration() { return mDuration >= 0 ? mDuration : 300; }
    public ViewPropertyAnimator setStartDelay(long startDelay) { mStartDelay = startDelay; return this; }
    public long getStartDelay() { return mStartDelay; }
    public ViewPropertyAnimator setInterpolator(TimeInterpolator interpolator) { mInterpolator = interpolator; return this; }
    public TimeInterpolator getInterpolator() { return mInterpolator; }
    public ViewPropertyAnimator setListener(Animator.AnimatorListener listener) { mListener = listener; return this; }
    public ViewPropertyAnimator setUpdateListener(ValueAnimator.AnimatorUpdateListener listener) { mUpdateListener = listener; return this; }
    public ViewPropertyAnimator withStartAction(Runnable runnable) { mStartAction = runnable; return this; }
    public ViewPropertyAnimator withEndAction(Runnable runnable) { mEndAction = runnable; return this; }
    public ViewPropertyAnimator withLayer() { return this; }

    public void start() {
        mView.removeCallbacks(mStarter);
        startAnimation();
    }

    public void cancel() {
        mView.removeCallbacks(mStarter);
        mPending.clear();
        if (mRunning != null) mRunning.cancel();
    }

    private void startAnimation() {
        if (mPending.isEmpty()) return;
        if (mRunning != null) mRunning.cancel();
        final Map<Integer, float[]> props = new HashMap<>(mPending);
        mPending.clear();
        for (Map.Entry<Integer, float[]> e : props.entrySet()) e.getValue()[0] = get(e.getKey());
        final Runnable startAction = mStartAction;
        final Runnable endAction = mEndAction;
        final Animator.AnimatorListener listener = mListener;
        final ValueAnimator.AnimatorUpdateListener update = mUpdateListener;
        mStartAction = null;
        mEndAction = null;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(getDuration());
        a.setStartDelay(mStartDelay);
        if (mInterpolator != null) a.setInterpolator(mInterpolator);
        a.addUpdateListener(anim -> {
            float f = anim.getAnimatedFraction();
            for (Map.Entry<Integer, float[]> e : props.entrySet()) {
                float[] v = e.getValue();
                set(e.getKey(), v[0] + (v[1] - v[0]) * f);
            }
            if (update != null) update.onAnimationUpdate(anim);
        });
        a.addListener(new AnimatorListenerAdapter() {
            private boolean mCancelled;

            @Override
            public void onAnimationStart(Animator animation) {
                if (startAction != null) startAction.run();
                if (listener != null) listener.onAnimationStart(animation);
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                mCancelled = true;
                if (listener != null) listener.onAnimationCancel(animation);
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (mRunning == animation) mRunning = null;
                if (listener != null) listener.onAnimationEnd(animation);
                if (!mCancelled && endAction != null) endAction.run();
            }
        });
        mRunning = a;
        a.start();
    }
}
