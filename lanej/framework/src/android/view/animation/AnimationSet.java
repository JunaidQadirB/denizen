package android.view.animation;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * Animations run together; the set lasts as long as its longest child (offset plus duration).
 * A shared interpolator, and a duration set on the set, are pushed to the children as on
 * Android; transformations compose child by child.
 */
public class AnimationSet extends Animation {
    private static final int[] ATTRS = View.sorted(Attrs.duration, Attrs.fillBefore, Attrs.fillAfter,
            Attrs.repeatMode, Attrs.startOffset, Attrs.shareInterpolator);

    private List<Animation> mAnimations = new ArrayList<>();
    private Transformation mTempTransformation = new Transformation();
    private boolean mShareInterpolator;
    private boolean mDurationSet;
    private boolean mFillAfterSet;
    private boolean mFillBeforeSet;

    public AnimationSet(boolean shareInterpolator) {
        mShareInterpolator = shareInterpolator;
    }

    /** From a {@code <set>} element: android:shareInterpolator (default true) plus the common attributes. */
    public AnimationSet(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS);
        mShareInterpolator = a.getBooleanAttr(Attrs.shareInterpolator, true);
        mDurationSet = a.hasValue(a.indexOfAttr(Attrs.duration));
        mFillAfterSet = a.hasValue(a.indexOfAttr(Attrs.fillAfter));
        mFillBeforeSet = a.hasValue(a.indexOfAttr(Attrs.fillBefore));
        a.recycle();
    }

    @Override
    public void setDuration(long durationMillis) {
        mDurationSet = true;
        super.setDuration(durationMillis);
    }

    @Override
    public void setFillAfter(boolean fillAfter) {
        mFillAfterSet = true;
        super.setFillAfter(fillAfter);
    }

    @Override
    public void setFillBefore(boolean fillBefore) {
        mFillBeforeSet = true;
        super.setFillBefore(fillBefore);
    }

    public void addAnimation(Animation a) {
        mAnimations.add(a);
        if (mShareInterpolator && getInterpolator() != null) a.setInterpolator(getInterpolator());
        if (mDurationSet) a.setDuration(getDuration());
        if (mFillAfterSet) a.setFillAfter(getFillAfter());
        if (mFillBeforeSet) a.setFillBefore(getFillBefore());
        if (!mDurationSet) mDuration = Math.max(mDuration, a.getStartOffset() + a.getDuration());
    }

    public List<Animation> getAnimations() { return mAnimations; }

    @Override
    public long computeDurationHint() {
        long duration = 0;
        for (Animation a : mAnimations) duration = Math.max(duration, a.computeDurationHint());
        return getStartOffset() + duration;
    }

    @Override
    public void setStartTime(long startTimeMillis) {
        super.setStartTime(startTimeMillis);
        for (Animation a : mAnimations) a.setStartTime(startTimeMillis);
    }

    @Override
    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        super.initialize(width, height, parentWidth, parentHeight);
        for (Animation a : mAnimations) a.initialize(width, height, parentWidth, parentHeight);
    }

    @Override
    public void reset() {
        super.reset();
        for (Animation a : mAnimations) a.reset();
    }

    /** Each child's transformation at currentTime, composed in order; true while any child runs. */
    @Override
    public boolean getTransformation(long currentTime, Transformation t) {
        boolean more = false, started = false, ended = true;
        t.clear();
        for (int i = mAnimations.size() - 1; i >= 0; i--) {
            Animation a = mAnimations.get(i);
            mTempTransformation.clear();
            more = a.getTransformation(currentTime, mTempTransformation, getScaleFactor()) || more;
            t.compose(mTempTransformation);
            started = started || a.hasStarted();
            ended = a.hasEnded() && ended;
        }
        AnimationListener l = listener();
        if (started && !hasStarted()) {
            markStarted();
            if (l != null) l.onAnimationStart(this);
        }
        if (ended != hasEnded() && ended) {
            markEnded();
            if (l != null) l.onAnimationEnd(this);
        }
        return more;
    }

    @Override public boolean willChangeTransformationMatrix() { return true; }
    @Override public boolean willChangeBounds() { return true; }

    /** @hide */
    @Override
    public boolean hasAlpha() {
        for (Animation a : mAnimations) {
            if (a.hasAlpha()) return true;
        }
        return false;
    }

    @Override
    void applyEndState(View view) {
        for (Animation a : mAnimations) a.applyEndState(view);
    }

    @Override
    protected AnimationSet clone() throws CloneNotSupportedException {
        AnimationSet copy = (AnimationSet) super.clone();
        copy.mTempTransformation = new Transformation();
        copy.mAnimations = new ArrayList<>();
        for (Animation a : mAnimations) copy.mAnimations.add(a.clone());
        return copy;
    }
}
