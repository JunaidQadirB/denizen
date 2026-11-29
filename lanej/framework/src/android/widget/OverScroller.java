package android.widget;

import android.content.Context;
import android.view.animation.AnimationUtils;
import android.view.animation.Interpolator;

/**
 * Scrolling positions over time: startScroll (an interpolated move) and
 * fling (Android's spline deceleration curve), with edge clamping and
 * springBack. Callers poll computeScrollOffset() on each frame.
 */
public class OverScroller {
    private final Axis mX;
    private final Axis mY;
    private Interpolator mInterpolator;

    public OverScroller(Context context) {
        this(context, null);
    }

    public OverScroller(Context context, Interpolator interpolator) {
        float ppi = context.getResources().getDisplayMetrics().density * 160f;
        mInterpolator = interpolator;
        mX = new Axis(ppi);
        mY = new Axis(ppi);
    }

    @Deprecated
    public OverScroller(Context context, Interpolator interpolator, float bounceCoefficientX, float bounceCoefficientY) {
        this(context, interpolator);
    }

    void setInterpolator(Interpolator interpolator) { mInterpolator = interpolator; }
    public final void setFriction(float friction) { mX.mFriction = friction; mY.mFriction = friction; }
    public final boolean isFinished() { return mX.mFinished && mY.mFinished; }
    public final void forceFinished(boolean finished) { mX.mFinished = mY.mFinished = finished; }
    public final int getCurrX() { return mX.mCurr; }
    public final int getCurrY() { return mY.mCurr; }
    public float getCurrVelocity() { return (float) Math.hypot(mX.mCurrVelocity, mY.mCurrVelocity); }
    public final int getStartX() { return mX.mStart; }
    public final int getStartY() { return mY.mStart; }
    public final int getFinalX() { return mX.mFinal; }
    public final int getFinalY() { return mY.mFinal; }
    public final int getDuration() { return Math.max(mX.mDuration, mY.mDuration); }
    public void setFinalX(int newX) { mX.mFinal = newX; mX.mFinished = false; }
    public void setFinalY(int newY) { mY.mFinal = newY; mY.mFinished = false; }
    public boolean isOverScrolled() { return false; }
    public void notifyHorizontalEdgeReached(int startX, int finalX, int overX) {}
    public void notifyVerticalEdgeReached(int startY, int finalY, int overY) {}

    public int timePassed() {
        long time = AnimationUtils.currentAnimationTimeMillis();
        return (int) (time - Math.min(mX.mStartTime, mY.mStartTime));
    }

    public boolean computeScrollOffset() {
        if (isFinished()) return false;
        long now = AnimationUtils.currentAnimationTimeMillis();
        mX.update(now, mInterpolator);
        mY.update(now, mInterpolator);
        return true;
    }

    public void startScroll(int startX, int startY, int dx, int dy) {
        startScroll(startX, startY, dx, dy, 250);
    }

    public void startScroll(int startX, int startY, int dx, int dy, int duration) {
        mX.startScroll(startX, dx, duration);
        mY.startScroll(startY, dy, duration);
    }

    public boolean springBack(int startX, int startY, int minX, int maxX, int minY, int maxY) {
        boolean x = mX.springBack(startX, minX, maxX);
        boolean y = mY.springBack(startY, minY, maxY);
        return x || y;
    }

    public void fling(int startX, int startY, int velocityX, int velocityY, int minX, int maxX, int minY, int maxY) {
        fling(startX, startY, velocityX, velocityY, minX, maxX, minY, maxY, 0, 0);
    }

    public void fling(int startX, int startY, int velocityX, int velocityY, int minX, int maxX, int minY, int maxY,
            int overX, int overY) {
        mX.fling(startX, velocityX, minX, maxX);
        mY.fling(startY, velocityY, minY, maxY);
    }

    public void abortAnimation() {
        mX.finish();
        mY.finish();
    }

    /** One axis: either an interpolated scroll or a spline fling. */
    private static final class Axis {
        private static final float INFLEXION = 0.35f;
        private static final float DECELERATION_RATE = (float) (Math.log(0.78) / Math.log(0.9));
        private final float mPhysicalCoeff;
        float mFriction = android.view.ViewConfiguration.getScrollFriction();
        int mStart;
        int mCurr;
        int mFinal;
        int mDuration;
        long mStartTime;
        float mCurrVelocity;
        boolean mFinished = true;
        private boolean mFling;
        private int mSplineDistance;

        Axis(float ppi) {
            mPhysicalCoeff = 9.80665f * 39.37f * ppi * 0.84f;
        }

        void startScroll(int start, int distance, int duration) {
            mFinished = false;
            mFling = false;
            mStart = mCurr = start;
            mFinal = start + distance;
            mStartTime = AnimationUtils.currentAnimationTimeMillis();
            mDuration = duration;
            mCurrVelocity = 0;
        }

        boolean springBack(int start, int min, int max) {
            mStart = mCurr = start;
            if (start < min) startScroll(start, min - start, 250);
            else if (start > max) startScroll(start, max - start, 250);
            else {
                mFinished = true;
                mFinal = start;
            }
            return !mFinished;
        }

        private double splineDeceleration(int velocity) {
            return Math.log(INFLEXION * Math.abs(velocity) / (mFriction * mPhysicalCoeff));
        }

        void fling(int start, int velocity, int min, int max) {
            mFinished = false;
            mFling = true;
            mStart = mCurr = start;
            mStartTime = AnimationUtils.currentAnimationTimeMillis();
            mCurrVelocity = velocity;
            if (velocity == 0) {
                mDuration = 0;
                mFinal = start;
                mFinished = true;
                return;
            }
            double l = splineDeceleration(velocity);
            mDuration = (int) (1000.0 * Math.exp(l / (DECELERATION_RATE - 1.0)));
            double distance = mFriction * mPhysicalCoeff * Math.exp(DECELERATION_RATE / (DECELERATION_RATE - 1.0) * l);
            mSplineDistance = (int) (distance * Math.signum(velocity));
            mFinal = Math.max(min, Math.min(max, start + mSplineDistance));
        }

        void update(long now, Interpolator interpolator) {
            if (mFinished) return;
            long elapsed = now - mStartTime;
            if (elapsed >= mDuration) {
                finish();
                return;
            }
            float t = mDuration == 0 ? 1f : (float) elapsed / mDuration;
            float f;
            if (mFling) {
                f = 1f - (float) Math.pow(1f - t, 2.5f);  // close to Android's spline curve
                mCurrVelocity = mSplineDistance * 2.5f * (float) Math.pow(1f - t, 1.5f) / (mDuration / 1000f);
                mCurr = mStart + Math.round(f * mSplineDistance);
                int lo = Math.min(mStart, mFinal), hi = Math.max(mStart, mFinal);
                if (mCurr <= lo || mCurr >= hi) {
                    mCurr = mCurr <= lo ? lo : hi;
                    if (mCurr == mFinal) finish();
                }
            } else {
                f = interpolator != null ? interpolator.getInterpolation(t) : viscous(t);
                mCurr = mStart + Math.round(f * (mFinal - mStart));
            }
        }

        void finish() {
            mCurr = mFinal;
            mFinished = true;
            mCurrVelocity = 0;
        }

        private static float viscous(float x) {
            x *= 8f;
            if (x < 1f) {
                x -= (1f - (float) Math.exp(-x));
            } else {
                float start = 0.36787944117f;
                x = 1f - (float) Math.exp(1f - x);
                x = start + x * (1f - start);
            }
            return x / 1.0f;
        }
    }
}
