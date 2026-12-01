package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;

/**
 * Stacks children on top of each other inside the padding, each placed by its
 * layout_gravity (top-left by default). Like Android, a wrap_content frame
 * re-measures match_parent children to the size it settled on.
 */
public class FrameLayout extends ViewGroup {
    private static final int DEFAULT_CHILD_GRAVITY = Gravity.TOP | Gravity.START;
    private static final int[] LP_ATTRS = sorted(Attrs.layout_gravity);

    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        public static final int UNSPECIFIED_GRAVITY = -1;
        public int gravity = UNSPECIFIED_GRAVITY;

        public LayoutParams(int width, int height) {
            super(width, height);
        }

        public LayoutParams(int width, int height, int gravity) {
            super(width, height);
            this.gravity = gravity;
        }

        public LayoutParams(ViewGroup.LayoutParams source) {
            super(source);
            if (source instanceof LayoutParams) {
                gravity = ((LayoutParams) source).gravity;
            }
        }

        public LayoutParams(ViewGroup.MarginLayoutParams source) {
            super(source);
        }

        /** A copy: size, margins and gravity. */
        public LayoutParams(LayoutParams source) {
            super((ViewGroup.MarginLayoutParams) source);
            gravity = source.gravity;
        }

        public LayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            TypedArray a = c.obtainStyledAttributes(attrs, LP_ATTRS);
            gravity = a.getIntAttr(Attrs.layout_gravity, UNSPECIFIED_GRAVITY);
            a.recycle();
        }
    }

    public FrameLayout(Context context) {
        super(context);
    }

    public FrameLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public FrameLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public FrameLayout(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
            mMeasureAllChildren = a.getBooleanAttr(Attrs.measureAllChildren, false);
            a.recycle();
        }
    }

    private static final int[] ATTRS = sorted(Attrs.measureAllChildren);
    private boolean mMeasureAllChildren;

    /** When true, GONE children count toward the frame's size too (ViewAnimator sets this). */
    public void setMeasureAllChildren(boolean measureAll) {
        mMeasureAllChildren = measureAll;
        requestLayout();
    }

    public boolean getMeasureAllChildren() { return mMeasureAllChildren; }

    /** @deprecated Android's misspelled original of getMeasureAllChildren. */
    @Deprecated
    public boolean getConsiderGoneChildrenWhenMeasuring() { return mMeasureAllChildren; }

    @Override
    protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    @Override
    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new LayoutParams(getContext(), attrs);
    }

    @Override
    protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) {
        return p instanceof LayoutParams ? p : new LayoutParams(p);
    }

    @Override
    protected boolean checkLayoutParams(ViewGroup.LayoutParams p) {
        return p instanceof LayoutParams;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        boolean remeasureMatch = MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.EXACTLY
                || MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.EXACTLY;
        int maxW = 0;
        int maxH = 0;
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE && !mMeasureAllChildren) {
                continue;
            }
            measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            maxW = Math.max(maxW, child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin);
            maxH = Math.max(maxH, child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
        }
        maxW = Math.max(maxW + mPaddingLeft + mPaddingRight, getSuggestedMinimumWidth());
        maxH = Math.max(maxH + mPaddingTop + mPaddingBottom, getSuggestedMinimumHeight());
        setMeasuredDimension(resolveSize(maxW, widthMeasureSpec), resolveSize(maxH, heightMeasureSpec));
        if (!remeasureMatch) {
            return;
        }
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.width != LayoutParams.MATCH_PARENT && lp.height != LayoutParams.MATCH_PARENT) {
                continue;
            }
            int ws = lp.width == LayoutParams.MATCH_PARENT
                    ? MeasureSpec.makeMeasureSpec(Math.max(0, getMeasuredWidth() - mPaddingLeft
                            - mPaddingRight - lp.leftMargin - lp.rightMargin), MeasureSpec.EXACTLY)
                    : getChildMeasureSpec(widthMeasureSpec, mPaddingLeft + mPaddingRight
                            + lp.leftMargin + lp.rightMargin, lp.width);
            int hs = lp.height == LayoutParams.MATCH_PARENT
                    ? MeasureSpec.makeMeasureSpec(Math.max(0, getMeasuredHeight() - mPaddingTop
                            - mPaddingBottom - lp.topMargin - lp.bottomMargin), MeasureSpec.EXACTLY)
                    : getChildMeasureSpec(heightMeasureSpec, mPaddingTop + mPaddingBottom
                            + lp.topMargin + lp.bottomMargin, lp.height);
            child.measure(ws, hs);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int spaceW = r - l - mPaddingLeft - mPaddingRight;
        int spaceH = b - t - mPaddingTop - mPaddingBottom;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int gravity = lp.gravity == LayoutParams.UNSPECIFIED_GRAVITY ? DEFAULT_CHILD_GRAVITY : lp.gravity;
            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();
            int cl = mPaddingLeft + lp.leftMargin
                    + Gravity.offsetX(gravity, spaceW - lp.leftMargin - lp.rightMargin, cw);
            int ct = mPaddingTop + lp.topMargin
                    + Gravity.offsetY(gravity, spaceH - lp.topMargin - lp.bottomMargin, ch);
            child.layout(cl, ct, cl + cw, ct + ch);
        }
    }
}
