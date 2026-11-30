package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;

/**
 * A FrameLayout that shows one child at a time; the others are GONE. Changing
 * the displayed child starts the in animation on the new child and the out
 * animation on the old one. Legacy view animations are not drawn here (see
 * Animation), so the switch is immediate and listeners still hear the end.
 * All children are measured, so the animator keeps one size as it switches.
 */
public class ViewAnimator extends FrameLayout {
    private static final int[] ATTRS = sorted(Attrs.inAnimation, Attrs.outAnimation, Attrs.animateFirstView,
            Attrs.measureAllChildren);

    int mWhichChild = 0;
    boolean mFirstTime = true;
    boolean mAnimateFirstTime = true;
    Animation mInAnimation;
    Animation mOutAnimation;

    public ViewAnimator(Context context) {
        super(context);
        setMeasureAllChildren(true);
    }

    public ViewAnimator(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS);
        int in = a.getResourceIdAttr(Attrs.inAnimation, 0);
        if (in != 0) setInAnimation(context, in);
        int out = a.getResourceIdAttr(Attrs.outAnimation, 0);
        if (out != 0) setOutAnimation(context, out);
        setAnimateFirstView(a.getBooleanAttr(Attrs.animateFirstView, true));
        setMeasureAllChildren(a.getBooleanAttr(Attrs.measureAllChildren, true));
        a.recycle();
    }

    /** Shows the child at whichChild, wrapping past either end as Android does. */
    public void setDisplayedChild(int whichChild) {
        mWhichChild = whichChild;
        if (whichChild >= getChildCount()) {
            mWhichChild = 0;
        } else if (whichChild < 0) {
            mWhichChild = getChildCount() - 1;
        }
        boolean hasFocus = getFocusedChild() != null;
        showOnly(mWhichChild);
        if (hasFocus) requestFocus(FOCUS_FORWARD);
    }

    public int getDisplayedChild() { return mWhichChild; }

    public void showNext() { setDisplayedChild(mWhichChild + 1); }

    public void showPrevious() { setDisplayedChild(mWhichChild - 1); }

    void showOnly(int childIndex, boolean animate) {
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (i == childIndex) {
                if (animate && mInAnimation != null) child.startAnimation(mInAnimation);
                child.setVisibility(View.VISIBLE);
                mFirstTime = false;
            } else {
                if (animate && mOutAnimation != null && child.getVisibility() == View.VISIBLE) {
                    child.startAnimation(mOutAnimation);
                } else if (child.getAnimation() == mInAnimation) {
                    child.clearAnimation();
                }
                child.setVisibility(View.GONE);
            }
        }
    }

    void showOnly(int childIndex) {
        showOnly(childIndex, !mFirstTime || mAnimateFirstTime);
    }

    @Override
    public void addView(View child, int index, ViewGroup.LayoutParams params) {
        super.addView(child, index, params);
        if (getChildCount() == 1) {
            child.setVisibility(View.VISIBLE);
        } else {
            child.setVisibility(View.GONE);
        }
        if (index >= 0 && mWhichChild >= index) {
            setDisplayedChild(mWhichChild + 1);
        }
    }

    @Override
    public void removeAllViews() {
        super.removeAllViews();
        mWhichChild = 0;
        mFirstTime = true;
    }

    @Override
    public void removeViewAt(int index) {
        super.removeViewAt(index);
        afterRemoval(index, 1);
    }

    @Override
    public void removeViewInLayout(View view) {
        int index = indexOfChild(view);
        super.removeViewInLayout(view);
        if (index >= 0) afterRemoval(index, 1);
    }

    @Override
    public void removeViews(int start, int count) {
        super.removeViews(start, count);
        afterRemoval(start, count);
    }

    @Override
    public void removeViewsInLayout(int start, int count) {
        super.removeViewsInLayout(start, count);
        afterRemoval(start, count);
    }

    /** Android's rule: removing the shown child shows the one that took its place (or the first). */
    private void afterRemoval(int start, int count) {
        int childCount = getChildCount();
        if (childCount == 0) {
            mWhichChild = 0;
            mFirstTime = true;
        } else if (mWhichChild >= start && mWhichChild < start + count) {
            setDisplayedChild(mWhichChild);
        } else if (mWhichChild >= start + count) {
            mWhichChild -= count;
        }
    }

    public View getCurrentView() { return getChildAt(mWhichChild); }

    public Animation getInAnimation() { return mInAnimation; }
    public void setInAnimation(Animation inAnimation) { mInAnimation = inAnimation; }
    public Animation getOutAnimation() { return mOutAnimation; }
    public void setOutAnimation(Animation outAnimation) { mOutAnimation = outAnimation; }

    public void setInAnimation(Context context, int resourceID) {
        setInAnimation(AnimationUtils.loadAnimation(context, resourceID));
    }

    public void setOutAnimation(Context context, int resourceID) {
        setOutAnimation(AnimationUtils.loadAnimation(context, resourceID));
    }

    public boolean getAnimateFirstView() { return mAnimateFirstTime; }
    public void setAnimateFirstView(boolean animate) { mAnimateFirstTime = animate; }

    @Override
    public int getBaseline() {
        View current = getCurrentView();
        return current != null ? current.getBaseline() : super.getBaseline();
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return ViewAnimator.class.getName();
    }
}
