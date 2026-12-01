package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;

/**
 * Stacks children vertically or horizontally with Android's measure rules:
 * margins, padding, layout_weight (with weightSum and the 0dp-plus-weight
 * idiom), layout_gravity across the stack, android:gravity for the stack
 * as a whole, and dividers (android:divider, showDividers, dividerPadding),
 * measured, placed and drawn as Android's. Baseline alignment and
 * right-to-left layout are not implemented.
 */
public class LinearLayout extends ViewGroup {
    public static final int HORIZONTAL = 0;
    public static final int VERTICAL = 1;

    public static final int SHOW_DIVIDER_NONE = 0;
    public static final int SHOW_DIVIDER_BEGINNING = 1;
    public static final int SHOW_DIVIDER_MIDDLE = 2;
    public static final int SHOW_DIVIDER_END = 4;

    private static final int[] ATTRS = sorted(Attrs.gravity, Attrs.orientation, Attrs.weightSum,
            Attrs.baselineAligned, Attrs.divider, Attrs.showDividers, Attrs.dividerPadding);
    private static final int[] LP_ATTRS = sorted(Attrs.layout_gravity, Attrs.layout_weight);

    /** LinearLayout's per-child parameters. */
    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        public float weight;
        public int gravity = -1;

        public LayoutParams(int width, int height) {
            super(width, height);
        }

        public LayoutParams(int width, int height, float weight) {
            super(width, height);
            this.weight = weight;
        }

        public LayoutParams(ViewGroup.LayoutParams source) {
            super(source);
            if (source instanceof LayoutParams) {
                weight = ((LayoutParams) source).weight;
                gravity = ((LayoutParams) source).gravity;
            }
        }

        public LayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            TypedArray a = c.obtainStyledAttributes(attrs, LP_ATTRS);
            weight = a.getFloatAttr(Attrs.layout_weight, 0);
            gravity = a.getIntAttr(Attrs.layout_gravity, -1);
            a.recycle();
        }

        public LayoutParams(ViewGroup.MarginLayoutParams source) {
            super(source);
        }

        /** A copy: size, margins, weight and gravity. */
        public LayoutParams(LayoutParams source) {
            super((ViewGroup.MarginLayoutParams) source);
            weight = source.weight;
            gravity = source.gravity;
        }
    }

    private int mOrientation = HORIZONTAL;
    private int mGravity = Gravity.START | Gravity.TOP;
    private float mWeightSum = -1;
    private int mTotalLength;
    private Drawable mDivider;
    private int mDividerWidth;
    private int mDividerHeight;
    private int mShowDividers = SHOW_DIVIDER_NONE;
    private int mDividerPadding;

    public LinearLayout(Context context) {
        super(context);
    }

    public LinearLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public LinearLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public LinearLayout(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mOrientation = a.getIntAttr(Attrs.orientation, HORIZONTAL) == VERTICAL ? VERTICAL : HORIZONTAL;
        int g = a.getIntAttr(Attrs.gravity, -1);
        if (g >= 0) setGravity(g);
        mWeightSum = a.getFloatAttr(Attrs.weightSum, -1);
        setDividerDrawable(a.getDrawableAttr(Attrs.divider));
        mShowDividers = a.getIntAttr(Attrs.showDividers, SHOW_DIVIDER_NONE);
        mDividerPadding = a.getDimensionPixelSizeAttr(Attrs.dividerPadding, 0);
        setWillNotDraw(!isShowingDividers());
        a.recycle();
    }

    // ---------------------------------------------------------------- dividers

    /** Where dividers go: SHOW_DIVIDER_BEGINNING, _MIDDLE and _END, or'd; NONE for none. */
    public void setShowDividers(int showDividers) {
        if (showDividers == mShowDividers) return;
        mShowDividers = showDividers;
        setWillNotDraw(!isShowingDividers());
        requestLayout();
    }

    public int getShowDividers() { return mShowDividers; }

    public Drawable getDividerDrawable() { return mDivider; }

    /** The divider, sized by its intrinsic width (horizontal layouts) or height (vertical ones). */
    public void setDividerDrawable(Drawable divider) {
        if (divider == mDivider) return;
        mDivider = divider;
        mDividerWidth = divider != null ? divider.getIntrinsicWidth() : 0;
        mDividerHeight = divider != null ? divider.getIntrinsicHeight() : 0;
        setWillNotDraw(!isShowingDividers());
        requestLayout();
    }

    /** Insets both ends of each divider: left and right in a vertical layout, top and bottom otherwise. */
    public void setDividerPadding(int padding) {
        if (padding == mDividerPadding) return;
        mDividerPadding = padding;
        if (isShowingDividers()) {
            requestLayout();
            invalidate();
        }
    }

    public int getDividerPadding() { return mDividerPadding; }

    /** @hide */
    public int getDividerWidth() { return mDividerWidth; }

    private boolean isShowingDividers() {
        return mShowDividers != SHOW_DIVIDER_NONE && mDivider != null;
    }

    /**
     * Whether a divider goes before the child at childIndex (childIndex == child count asks about
     * the end divider): the beginning divider before the first child that is not gone, middle
     * dividers before the others.
     */
    protected boolean hasDividerBeforeChildAt(int childIndex) {
        if (mShowDividers == SHOW_DIVIDER_NONE) return false;
        if (childIndex == getChildCount()) return (mShowDividers & SHOW_DIVIDER_END) != 0;
        for (int i = childIndex - 1; i >= 0; i--) {
            if (getChildAt(i).getVisibility() != GONE) return (mShowDividers & SHOW_DIVIDER_MIDDLE) != 0;
        }
        return (mShowDividers & SHOW_DIVIDER_BEGINNING) != 0;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mDivider == null) return;
        if (mOrientation == VERTICAL) {
            drawDividersVertical(canvas);
        } else {
            drawDividersHorizontal(canvas);
        }
    }

    private void drawDividersVertical(Canvas canvas) {
        int count = getChildCount();
        View last = null;
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            last = child;
            if (hasDividerBeforeChildAt(i)) {
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                drawHorizontalDivider(canvas, child.getTop() - lp.topMargin - mDividerHeight);
            }
        }
        if (hasDividerBeforeChildAt(count)) {
            int bottom = last == null ? getHeight() - mPaddingBottom - mDividerHeight
                    : last.getBottom() + ((LayoutParams) last.getLayoutParams()).bottomMargin;
            drawHorizontalDivider(canvas, bottom);
        }
    }

    private void drawDividersHorizontal(Canvas canvas) {
        int count = getChildCount();
        View last = null;
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            last = child;
            if (hasDividerBeforeChildAt(i)) {
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                drawVerticalDivider(canvas, child.getLeft() - lp.leftMargin - mDividerWidth);
            }
        }
        if (hasDividerBeforeChildAt(count)) {
            int position = last == null ? getWidth() - mPaddingRight - mDividerWidth
                    : last.getRight() + ((LayoutParams) last.getLayoutParams()).rightMargin;
            drawVerticalDivider(canvas, position);
        }
    }

    private void drawHorizontalDivider(Canvas canvas, int top) {
        mDivider.setBounds(mPaddingLeft + mDividerPadding, top,
                getWidth() - mPaddingRight - mDividerPadding, top + mDividerHeight);
        mDivider.draw(canvas);
    }

    private void drawVerticalDivider(Canvas canvas, int left) {
        mDivider.setBounds(left, mPaddingTop + mDividerPadding,
                left + mDividerWidth, getHeight() - mPaddingBottom - mDividerPadding);
        mDivider.draw(canvas);
    }

    public void setOrientation(int orientation) {
        if (orientation != HORIZONTAL && orientation != VERTICAL) {
            throw new IllegalArgumentException("Orientation must be HORIZONTAL or VERTICAL");
        }
        mOrientation = orientation;
        requestLayout();
    }

    public int getOrientation() { return mOrientation; }

    public void setGravity(int gravity) {
        if ((gravity & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK) == 0) {
            gravity |= Gravity.START;
        }
        if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == 0) {
            gravity |= Gravity.TOP;
        }
        if (mGravity != gravity) {
            mGravity = gravity;
            requestLayout();
        }
    }

    public int getGravity() { return mGravity; }

    public void setHorizontalGravity(int horizontalGravity) {
        setGravity((mGravity & ~Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK)
                | (horizontalGravity & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK));
    }

    public void setVerticalGravity(int verticalGravity) {
        setGravity((mGravity & ~Gravity.VERTICAL_GRAVITY_MASK)
                | (verticalGravity & Gravity.VERTICAL_GRAVITY_MASK));
    }

    public float getWeightSum() { return mWeightSum; }
    public void setWeightSum(float weightSum) { mWeightSum = Math.max(0f, weightSum); requestLayout(); }
    public void setBaselineAligned(boolean baselineAligned) {}

    @Override
    protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return mOrientation == VERTICAL
                ? new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                : new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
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
        if (mOrientation == VERTICAL) {
            measureVertical(widthMeasureSpec, heightMeasureSpec);
        } else {
            measureHorizontal(widthMeasureSpec, heightMeasureSpec);
        }
    }

    /**
     * Android's measureVertical, without baselines. Apps targeting
     * API 24+ get the consistent measurement: 0dp weighted children measured
     * at their natural height (a wrap_content parent) have that space shared
     * out again by weight. Dividers count in the first pass only, as on Android.
     */
    private void measureVertical(int widthMeasureSpec, int heightMeasureSpec) {
        mTotalLength = 0;
        int maxWidth = 0;
        int altWidth = 0;  // ignoring match_parent children, as Android's alternativeMaxWidth
        boolean allFill = true;
        float totalWeight = 0;
        boolean matchWidth = false;
        boolean skippedMeasure = false;
        int consumedExcess = 0;
        int nonSkippedChildCount = 0;
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            nonSkippedChildCount++;
            if (hasDividerBeforeChildAt(i)) mTotalLength += mDividerHeight;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            totalWeight += lp.weight;
            boolean useExcess = lp.height == 0 && lp.weight > 0;
            if (heightMode == MeasureSpec.EXACTLY && useExcess) {
                // Measured in the weight pass; only its margins take space now.
                mTotalLength = Math.max(mTotalLength, mTotalLength + lp.topMargin + lp.bottomMargin);
                skippedMeasure = true;
            } else {
                if (useExcess) lp.height = LayoutParams.WRAP_CONTENT;
                measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec,
                        totalWeight == 0 ? mTotalLength : 0);
                if (useExcess) {
                    lp.height = 0;
                    consumedExcess += child.getMeasuredHeight();
                }
                mTotalLength = Math.max(mTotalLength,
                        mTotalLength + child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
            }
            boolean matchLocally = widthMode != MeasureSpec.EXACTLY
                    && lp.width == LayoutParams.MATCH_PARENT;
            matchWidth |= matchLocally;
            allFill &= lp.width == LayoutParams.MATCH_PARENT;
            int margin = lp.leftMargin + lp.rightMargin;
            int measured = child.getMeasuredWidth() + margin;
            maxWidth = Math.max(maxWidth, measured);
            altWidth = Math.max(altWidth, matchLocally ? margin : measured);
        }
        if (nonSkippedChildCount > 0 && hasDividerBeforeChildAt(count)) mTotalLength += mDividerHeight;
        mTotalLength += mPaddingTop + mPaddingBottom;
        int heightSize = resolveSize(Math.max(mTotalLength, getSuggestedMinimumHeight()), heightMeasureSpec);
        boolean consistent = !allowInconsistentMeasurement();
        int remaining = heightSize - mTotalLength + (consistent ? consumedExcess : 0);
        if (totalWeight > 0 && (skippedMeasure || remaining != 0)) {
            float weightSum = mWeightSum > 0 ? mWeightSum : totalWeight;
            mTotalLength = 0;
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                if (lp.weight > 0) {
                    int share = (int) (lp.weight * remaining / weightSum);
                    remaining -= share;
                    weightSum -= lp.weight;
                    int childHeight = lp.height == 0 && (consistent || heightMode == MeasureSpec.EXACTLY)
                            ? share : child.getMeasuredHeight() + share;
                    int childWidthSpec = getChildMeasureSpec(widthMeasureSpec,
                            mPaddingLeft + mPaddingRight + lp.leftMargin + lp.rightMargin, lp.width);
                    child.measure(childWidthSpec,
                            MeasureSpec.makeMeasureSpec(Math.max(0, childHeight), MeasureSpec.EXACTLY));
                }
                mTotalLength += child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin;
                boolean matchLocally = widthMode != MeasureSpec.EXACTLY
                        && lp.width == LayoutParams.MATCH_PARENT;
                int margin = lp.leftMargin + lp.rightMargin;
                int measured = child.getMeasuredWidth() + margin;
                maxWidth = Math.max(maxWidth, measured);
                altWidth = Math.max(altWidth, matchLocally ? margin : measured);
            }
            mTotalLength += mPaddingTop + mPaddingBottom;
        }
        if (!allFill && widthMode != MeasureSpec.EXACTLY) {
            maxWidth = altWidth;
        }
        maxWidth += mPaddingLeft + mPaddingRight;
        maxWidth = Math.max(maxWidth, getSuggestedMinimumWidth());
        setMeasuredDimension(resolveSize(maxWidth, widthMeasureSpec), heightSize);
        if (matchWidth) {
            forceUniformWidth(count, heightMeasureSpec);
        }
    }

    /** Apps targeting API 23 or lower keep Android's older weighted measurement. */
    private boolean allowInconsistentMeasurement() {
        android.content.pm.ApplicationInfo info = getContext().getApplicationInfo();
        return info != null && info.targetSdkVersion > 0 && info.targetSdkVersion <= 23;
    }

    private void forceUniformWidth(int count, int heightMeasureSpec) {
        int uniform = MeasureSpec.makeMeasureSpec(getMeasuredWidth(), MeasureSpec.EXACTLY);
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.width == LayoutParams.MATCH_PARENT) {
                int oldHeight = lp.height;
                lp.height = child.getMeasuredHeight();
                measureChildWithMargins(child, uniform, 0, heightMeasureSpec, 0);
                lp.height = oldHeight;
            }
        }
    }

    /**
     * Android's measureHorizontal, without baselines (see measureVertical). Dividers count in
     * both passes, as on Android.
     */
    private void measureHorizontal(int widthMeasureSpec, int heightMeasureSpec) {
        mTotalLength = 0;
        int maxHeight = 0;
        int altHeight = 0;  // ignoring match_parent children, as Android's alternativeMaxHeight
        boolean allFill = true;
        float totalWeight = 0;
        boolean matchHeight = false;
        boolean skippedMeasure = false;
        int consumedExcess = 0;
        int nonSkippedChildCount = 0;
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            nonSkippedChildCount++;
            if (hasDividerBeforeChildAt(i)) mTotalLength += mDividerWidth;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            totalWeight += lp.weight;
            boolean useExcess = lp.width == 0 && lp.weight > 0;
            if (widthMode == MeasureSpec.EXACTLY && useExcess) {
                mTotalLength += lp.leftMargin + lp.rightMargin;
                skippedMeasure = true;
            } else {
                if (useExcess) lp.width = LayoutParams.WRAP_CONTENT;
                measureChildWithMargins(child, widthMeasureSpec, totalWeight == 0 ? mTotalLength : 0,
                        heightMeasureSpec, 0);
                if (useExcess) {
                    lp.width = 0;
                    consumedExcess += child.getMeasuredWidth();
                }
                mTotalLength += child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
            }
            boolean matchLocally = heightMode != MeasureSpec.EXACTLY && lp.height == LayoutParams.MATCH_PARENT;
            matchHeight |= matchLocally;
            allFill &= lp.height == LayoutParams.MATCH_PARENT;
            int margin = lp.topMargin + lp.bottomMargin;
            int measured = child.getMeasuredHeight() + margin;
            maxHeight = Math.max(maxHeight, measured);
            altHeight = Math.max(altHeight, matchLocally ? margin : measured);
        }
        if (nonSkippedChildCount > 0 && hasDividerBeforeChildAt(count)) mTotalLength += mDividerWidth;
        mTotalLength += mPaddingLeft + mPaddingRight;
        int widthSize = resolveSize(Math.max(mTotalLength, getSuggestedMinimumWidth()), widthMeasureSpec);
        boolean consistent = !allowInconsistentMeasurement();
        int remaining = widthSize - mTotalLength + (consistent ? consumedExcess : 0);
        if (totalWeight > 0 && (skippedMeasure || remaining != 0)) {
            float weightSum = mWeightSum > 0 ? mWeightSum : totalWeight;
            mTotalLength = 0;
            maxHeight = 0;
            altHeight = 0;
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                if (hasDividerBeforeChildAt(i)) mTotalLength += mDividerWidth;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                if (lp.weight > 0) {
                    int share = (int) (lp.weight * remaining / weightSum);
                    remaining -= share;
                    weightSum -= lp.weight;
                    int childWidth = lp.width == 0 && (consistent || widthMode == MeasureSpec.EXACTLY)
                            ? share : child.getMeasuredWidth() + share;
                    int childHeightSpec = getChildMeasureSpec(heightMeasureSpec,
                            mPaddingTop + mPaddingBottom + lp.topMargin + lp.bottomMargin, lp.height);
                    child.measure(MeasureSpec.makeMeasureSpec(Math.max(0, childWidth), MeasureSpec.EXACTLY),
                            childHeightSpec);
                }
                mTotalLength += child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
                boolean matchLocally = heightMode != MeasureSpec.EXACTLY && lp.height == LayoutParams.MATCH_PARENT;
                int margin = lp.topMargin + lp.bottomMargin;
                int measured = child.getMeasuredHeight() + margin;
                maxHeight = Math.max(maxHeight, measured);
                altHeight = Math.max(altHeight, matchLocally ? margin : measured);
            }
            if (nonSkippedChildCount > 0 && hasDividerBeforeChildAt(count)) mTotalLength += mDividerWidth;
            mTotalLength += mPaddingLeft + mPaddingRight;
        }
        if (!allFill && heightMode != MeasureSpec.EXACTLY) {
            maxHeight = altHeight;
        }
        maxHeight += mPaddingTop + mPaddingBottom;
        maxHeight = Math.max(maxHeight, getSuggestedMinimumHeight());
        setMeasuredDimension(widthSize, resolveSize(maxHeight, heightMeasureSpec));
        if (matchHeight) {
            int uniform = MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY);
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                if (lp.height == LayoutParams.MATCH_PARENT) {
                    int oldWidth = lp.width;
                    lp.width = child.getMeasuredWidth();
                    measureChildWithMargins(child, widthMeasureSpec, 0, uniform, 0);
                    lp.width = oldWidth;
                }
            }
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int width = r - l;
        int height = b - t;
        int count = getChildCount();
        if (mOrientation == VERTICAL) {
            int childTop = mPaddingTop + Gravity.offsetY(mGravity, height - mPaddingTop - mPaddingBottom,
                    mTotalLength - mPaddingTop - mPaddingBottom);
            int space = width - mPaddingLeft - mPaddingRight;
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                int cw = child.getMeasuredWidth();
                int ch = child.getMeasuredHeight();
                int gravity = lp.gravity < 0 ? mGravity : lp.gravity;
                int childLeft = mPaddingLeft + lp.leftMargin + Gravity.offsetX(gravity,
                        space - lp.leftMargin - lp.rightMargin, cw);
                if (hasDividerBeforeChildAt(i)) childTop += mDividerHeight;
                childTop += lp.topMargin;
                child.layout(childLeft, childTop, childLeft + cw, childTop + ch);
                childTop += ch + lp.bottomMargin;
            }
        } else {
            int childLeft = mPaddingLeft + Gravity.offsetX(mGravity, width - mPaddingLeft - mPaddingRight,
                    mTotalLength - mPaddingLeft - mPaddingRight);
            int space = height - mPaddingTop - mPaddingBottom;
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                int cw = child.getMeasuredWidth();
                int ch = child.getMeasuredHeight();
                int gravity = lp.gravity < 0 ? mGravity : lp.gravity;
                int childTop = mPaddingTop + lp.topMargin + Gravity.offsetY(gravity,
                        space - lp.topMargin - lp.bottomMargin, ch);
                if (hasDividerBeforeChildAt(i)) childLeft += mDividerWidth;
                childLeft += lp.leftMargin;
                child.layout(childLeft, childTop, childLeft + cw, childTop + ch);
                childLeft += cw + lp.rightMargin;
            }
        }
    }
}
