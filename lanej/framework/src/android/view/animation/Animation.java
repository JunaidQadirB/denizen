package android.view.animation;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import java.util.WeakHashMap;

/**
 * A legacy view animation. Its timing, interpolation and transformation math are Android's
 * (getTransformation, applyTransformation, resolveSize), so subclasses and code that drives an
 * animation by hand work. Motion is not drawn on a view yet: View.startAnimation reports start
 * and end to the listener on the next frames, so code waiting for onAnimationEnd proceeds, and
 * a fillAfter animation leaves its end alpha on the view until the view's next animation.
 */
public abstract class Animation implements Cloneable {
    public static final int INFINITE = -1;
    public static final int RESTART = 1;
    public static final int REVERSE = 2;
    public static final int START_ON_FIRST_FRAME = -1;
    public static final int ABSOLUTE = 0;
    public static final int RELATIVE_TO_SELF = 1;
    public static final int RELATIVE_TO_PARENT = 2;
    public static final int ZORDER_NORMAL = 0;
    public static final int ZORDER_TOP = 1;
    public static final int ZORDER_BOTTOM = -1;

    private static final int[] ATTRS = View.sorted(Attrs.interpolator, Attrs.duration, Attrs.fillBefore,
            Attrs.fillAfter, Attrs.repeatCount, Attrs.startOffset, Attrs.repeatMode, Attrs.zAdjustment,
            Attrs.fillEnabled);

    /** Told when the animation starts, ends or repeats. */
    public interface AnimationListener {
        void onAnimationStart(Animation animation);
        void onAnimationEnd(Animation animation);
        void onAnimationRepeat(Animation animation);
    }

    private AnimationListener mListener;
    long mDuration;
    long mStartOffset;
    long mStartTime = -1;
    Interpolator mInterpolator;
    boolean mFillAfter;
    boolean mFillBefore = true;
    boolean mFillEnabled;
    int mRepeatCount;
    int mRepeatMode = RESTART;
    private int mZAdjustment;
    private int mRepeated;
    private boolean mCycleFlip;
    private boolean mStarted;
    private boolean mEnded;
    private boolean mInitialized;
    private float mScaleFactor = 1f;
    private boolean mOneMoreTime = true;

    public Animation() {
        ensureInterpolator();
    }

    /** The attributes every animation element shares: duration, offsets, fill, repeat, interpolator. */
    public Animation(Context context, AttributeSet attrs) {
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS);
        setDuration(a.getIntAttr(Attrs.duration, 0));
        setStartOffset(a.getIntAttr(Attrs.startOffset, 0));
        setFillEnabled(a.getBooleanAttr(Attrs.fillEnabled, mFillEnabled));
        setFillBefore(a.getBooleanAttr(Attrs.fillBefore, mFillBefore));
        setFillAfter(a.getBooleanAttr(Attrs.fillAfter, mFillAfter));
        setRepeatCount(a.getIntAttr(Attrs.repeatCount, mRepeatCount));
        setRepeatMode(a.getIntAttr(Attrs.repeatMode, RESTART));
        setZAdjustment(a.getIntAttr(Attrs.zAdjustment, ZORDER_NORMAL));
        int interpolator = a.getResourceIdAttr(Attrs.interpolator, 0);
        a.recycle();
        if (interpolator != 0) setInterpolator(context, interpolator);
        ensureInterpolator();
    }

    public void setAnimationListener(AnimationListener listener) { mListener = listener; }
    /** @hide */
    AnimationListener listener() { return mListener; }

    public void setDuration(long durationMillis) {
        if (durationMillis < 0) throw new IllegalArgumentException("Animation duration cannot be negative");
        mDuration = durationMillis;
    }

    public long getDuration() { return mDuration; }
    public void setStartOffset(long startOffset) { mStartOffset = startOffset; }
    public long getStartOffset() { return mStartOffset; }
    public void setInterpolator(Interpolator i) { mInterpolator = i; }
    public void setInterpolator(Context context, int resID) { setInterpolator(AnimationUtils.loadInterpolator(context, resID)); }
    public Interpolator getInterpolator() { return mInterpolator; }
    public void setFillAfter(boolean fillAfter) { mFillAfter = fillAfter; }
    public boolean getFillAfter() { return mFillAfter; }
    public void setFillBefore(boolean fillBefore) { mFillBefore = fillBefore; }
    public boolean getFillBefore() { return mFillBefore; }
    public void setFillEnabled(boolean fillEnabled) { mFillEnabled = fillEnabled; }
    public boolean isFillEnabled() { return mFillEnabled; }
    public void setRepeatCount(int repeatCount) { mRepeatCount = repeatCount < 0 ? INFINITE : repeatCount; }
    public int getRepeatCount() { return mRepeatCount; }
    public void setRepeatMode(int repeatMode) { mRepeatMode = repeatMode; }
    public int getRepeatMode() { return mRepeatMode; }
    public void setZAdjustment(int zAdjustment) { mZAdjustment = zAdjustment; }
    public int getZAdjustment() { return mZAdjustment; }
    public void setStartTime(long startTimeMillis) {
        mStartTime = startTimeMillis;
        mStarted = mEnded = false;
        mCycleFlip = false;
        mRepeated = 0;
    }

    public long getStartTime() { return mStartTime; }
    public long computeDurationHint() { return (getStartOffset() + getDuration()) * (getRepeatCount() + 1); }
    public void setBackgroundColor(int bg) {}
    public int getBackgroundColor() { return 0; }
    public void setDetachWallpaper(boolean detachWallpaper) {}
    public boolean getDetachWallpaper() { return false; }
    public boolean willChangeTransformationMatrix() { return true; }
    public boolean willChangeBounds() { return true; }
    /** @hide */
    public boolean hasAlpha() { return false; }

    public void reset() {
        mInitialized = false;
        mOneMoreTime = true;
        mCycleFlip = false;
        mRepeated = 0;
        mStarted = mEnded = false;
        mStartTime = -1;
    }

    public void cancel() {
        if (mStarted && !mEnded && mListener != null) mListener.onAnimationEnd(this);
        mEnded = true;
        mStartTime = Long.MIN_VALUE;
    }

    public void start() { setStartTime(-1); }
    public void startNow() { setStartTime(AnimationUtils.currentAnimationTimeMillis()); }
    /** @hide For AnimationSet, which tracks its children. */
    void markStarted() { mStarted = true; }
    /** @hide */
    void markEnded() { mEnded = true; }
    public boolean hasStarted() { return mStarted; }
    public boolean hasEnded() { return mEnded; }
    public boolean isInitialized() { return mInitialized; }

    /** Resolves relative sizes against the animated object's and its parent's size. */
    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        reset();
        mInitialized = true;
    }

    protected void ensureInterpolator() {
        if (mInterpolator == null) mInterpolator = new AccelerateDecelerateInterpolator();
    }

    protected float getScaleFactor() { return mScaleFactor; }

    /** @hide Scales absolute sizes (the window's scale for compatibility mode on Android). */
    public void scaleCurrentDuration(float scale) {
        mDuration = (long) (mDuration * scale);
        mStartOffset = (long) (mStartOffset * scale);
    }

    /** Android's: ABSOLUTE as given, relative ones times the object's or parent's size. */
    protected float resolveSize(int type, float value, int size, int parentSize) {
        switch (type) {
            case RELATIVE_TO_SELF: return size * value;
            case RELATIVE_TO_PARENT: return parentSize * value;
            default: return value;
        }
    }

    /**
     * Fills outTransformation for the time currentTime (uptime millis), as Android's: offset,
     * duration, repeats (RESTART or REVERSE) and fills. Returns whether more frames follow.
     */
    public boolean getTransformation(long currentTime, Transformation outTransformation) {
        if (mStartTime == -1) mStartTime = currentTime;
        long startOffset = getStartOffset();
        long duration = mDuration;
        float normalizedTime;
        if (duration != 0) {
            normalizedTime = ((float) (currentTime - (mStartTime + startOffset))) / (float) duration;
        } else {
            normalizedTime = currentTime < mStartTime ? 0.0f : 1.0f;
        }
        boolean expired = normalizedTime >= 1.0f || isCanceled();
        boolean more = !expired;
        if (!mFillEnabled) normalizedTime = Math.max(Math.min(normalizedTime, 1.0f), 0.0f);
        if ((normalizedTime >= 0.0f || mFillBefore) && (normalizedTime <= 1.0f || mFillAfter)) {
            if (!mStarted) {
                if (mListener != null) mListener.onAnimationStart(this);
                mStarted = true;
            }
            if (mFillEnabled) normalizedTime = Math.max(Math.min(normalizedTime, 1.0f), 0.0f);
            if (mCycleFlip) normalizedTime = 1.0f - normalizedTime;
            applyTransformation(mInterpolator.getInterpolation(normalizedTime), outTransformation);
        }
        if (expired) {
            if (mRepeatCount == mRepeated || isCanceled()) {
                if (!mEnded) {
                    mEnded = true;
                    if (mListener != null) mListener.onAnimationEnd(this);
                }
            } else {
                if (mRepeatCount > 0) mRepeated++;
                if (mRepeatMode == REVERSE) mCycleFlip = !mCycleFlip;
                mStartTime = -1;
                more = true;
                if (mListener != null) mListener.onAnimationRepeat(this);
            }
        }
        if (!more && mOneMoreTime) {
            mOneMoreTime = false;  // one more frame after the end, as Android draws the final state
            return true;
        }
        return more;
    }

    public boolean getTransformation(long currentTime, Transformation outTransformation, float scale) {
        mScaleFactor = scale;
        return getTransformation(currentTime, outTransformation);
    }

    private boolean isCanceled() { return mStartTime == Long.MIN_VALUE; }

    /** The transformation at interpolatedTime (0 to 1); subclasses override. */
    protected void applyTransformation(float interpolatedTime, Transformation t) {}

    // ---------------------------------------------------------------- on a view (not drawn)

    /** Alpha a fillAfter animation took off a view, given back when the view's next animation starts. */
    private static final WeakHashMap<View, Float> sFilledAlpha = new WeakHashMap<>();

    /** @hide What the view looks like once this animation ends (alpha for AlphaAnimation). */
    void applyEndState(View view) {}

    /** @hide View.startAnimation: tell the listener now and after the duration; keep a fill. */
    public void start(View view) {
        Float before = sFilledAlpha.remove(view);
        if (before != null) view.setAlpha(before);
        if (mListener != null) mListener.onAnimationStart(this);
        if (mFillAfter) {
            float alpha = view.getAlpha();
            applyEndState(view);
            if (view.getAlpha() != alpha) sFilledAlpha.put(view, alpha);
        }
        final AnimationListener l = mListener;
        long total = mRepeatCount == INFINITE ? -1 : computeDurationHint();
        if (total >= 0) {
            view.postDelayed(() -> {
                if (l != null) l.onAnimationEnd(this);
            }, total);
        }
    }

    @Override
    protected Animation clone() throws CloneNotSupportedException {
        return (Animation) super.clone();
    }

    /** A size given as a number, "50%" (of the object) or "50%p" (of the parent) in XML. */
    protected static class Description {
        /** ABSOLUTE, RELATIVE_TO_SELF or RELATIVE_TO_PARENT. */
        public int type;
        public float value;

        protected Description() {}

        static Description parseValue(TypedValue value, Context context) {
            Description d = new Description();
            d.type = ABSOLUTE;
            if (value == null) return d;
            if (value.type == TypedValue.TYPE_FRACTION) {
                d.type = (value.data & TypedValue.COMPLEX_UNIT_MASK) == TypedValue.COMPLEX_UNIT_FRACTION_PARENT
                        ? RELATIVE_TO_PARENT : RELATIVE_TO_SELF;
                d.value = TypedValue.complexToFloat(value.data);
            } else if (value.type == TypedValue.TYPE_FLOAT) {
                d.value = Float.intBitsToFloat(value.data);
            } else if (value.type >= TypedValue.TYPE_FIRST_INT && value.type <= TypedValue.TYPE_LAST_INT) {
                d.value = value.data;
            } else if (value.type == TypedValue.TYPE_DIMENSION) {
                d.value = TypedValue.complexToDimension(value.data, context.getResources().getDisplayMetrics());
            }
            return d;
        }
    }
}
