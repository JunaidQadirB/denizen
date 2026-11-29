package android.view;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import java.util.ArrayList;
import java.util.List;

/**
 * A View that contains other Views, with Android's child-measure rules and
 * touch dispatch (onInterceptTouchEvent, one touch target per gesture).
 */
public abstract class ViewGroup extends View implements ViewParent {
    public static final int FOCUS_BEFORE_DESCENDANTS = 0x20000;
    public static final int FOCUS_AFTER_DESCENDANTS = 0x40000;
    public static final int FOCUS_BLOCK_DESCENDANTS = 0x60000;

    private static final int[] LAYOUT_ATTRS = sorted(Attrs.layout_width, Attrs.layout_height);
    private static final int[] MARGIN_ATTRS = sorted(Attrs.layout_width, Attrs.layout_height,
            Attrs.layout_margin, Attrs.layout_marginLeft, Attrs.layout_marginTop,
            Attrs.layout_marginRight, Attrs.layout_marginBottom, Attrs.layout_marginStart,
            Attrs.layout_marginEnd);

    /** How big a child wants to be inside its parent. */
    public static class LayoutParams {
        public static final int MATCH_PARENT = -1;
        @Deprecated public static final int FILL_PARENT = -1;
        public static final int WRAP_CONTENT = -2;

        public int width;
        public int height;

        public LayoutParams(int width, int height) {
            this.width = width;
            this.height = height;
        }

        public LayoutParams(LayoutParams source) {
            this.width = source.width;
            this.height = source.height;
        }

        public LayoutParams(Context c, AttributeSet attrs) {
            TypedArray a = c.obtainStyledAttributes(attrs, LAYOUT_ATTRS);
            width = a.getLayoutDimensionAttr(Attrs.layout_width, WRAP_CONTENT);
            height = a.getLayoutDimensionAttr(Attrs.layout_height, WRAP_CONTENT);
            a.recycle();
        }
    }

    /** LayoutParams with margins. */
    public static class MarginLayoutParams extends LayoutParams {
        public int leftMargin;
        public int topMargin;
        public int rightMargin;
        public int bottomMargin;

        public MarginLayoutParams(int width, int height) {
            super(width, height);
        }

        public MarginLayoutParams(LayoutParams source) {
            super(source);
            if (source instanceof MarginLayoutParams) {
                MarginLayoutParams m = (MarginLayoutParams) source;
                setMargins(m.leftMargin, m.topMargin, m.rightMargin, m.bottomMargin);
            }
        }

        public MarginLayoutParams(MarginLayoutParams source) {
            this((LayoutParams) source);
        }

        public MarginLayoutParams(Context c, AttributeSet attrs) {
            super(WRAP_CONTENT, WRAP_CONTENT);
            TypedArray a = c.obtainStyledAttributes(attrs, MARGIN_ATTRS);
            width = a.getLayoutDimensionAttr(Attrs.layout_width, WRAP_CONTENT);
            height = a.getLayoutDimensionAttr(Attrs.layout_height, WRAP_CONTENT);
            int all = a.getDimensionPixelSizeAttr(Attrs.layout_margin, 0);
            leftMargin = a.getDimensionPixelSizeAttr(Attrs.layout_marginStart,
                    a.getDimensionPixelSizeAttr(Attrs.layout_marginLeft, all));
            topMargin = a.getDimensionPixelSizeAttr(Attrs.layout_marginTop, all);
            rightMargin = a.getDimensionPixelSizeAttr(Attrs.layout_marginEnd,
                    a.getDimensionPixelSizeAttr(Attrs.layout_marginRight, all));
            bottomMargin = a.getDimensionPixelSizeAttr(Attrs.layout_marginBottom, all);
            a.recycle();
        }

        public void setMargins(int left, int top, int right, int bottom) {
            leftMargin = left;
            topMargin = top;
            rightMargin = right;
            bottomMargin = bottom;
        }

        public void setMarginStart(int start) { leftMargin = start; }
        public void setMarginEnd(int end) { rightMargin = end; }
        public int getMarginStart() { return leftMargin; }
        public int getMarginEnd() { return rightMargin; }
    }

    private final List<View> mChildren = new ArrayList<>();
    private View mTouchTarget;  // the child that took the current gesture's ACTION_DOWN
    private boolean mTouchIntercepted;
    private int mDescendantFocusability = FOCUS_BEFORE_DESCENDANTS;

    public ViewGroup(Context context) {
        super(context);
    }

    public ViewGroup(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ViewGroup(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public ViewGroup(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public int getChildCount() { return mChildren.size(); }

    public View getChildAt(int index) {
        return index >= 0 && index < mChildren.size() ? mChildren.get(index) : null;
    }

    public int indexOfChild(View child) { return mChildren.indexOf(child); }

    public void addView(View child) {
        addView(child, -1);
    }

    public void addView(View child, int index) {
        LayoutParams params = child.getLayoutParams();
        if (params == null) {
            params = generateDefaultLayoutParams();
        }
        addView(child, index, params);
    }

    public void addView(View child, LayoutParams params) {
        addView(child, -1, params);
    }

    public void addView(View child, int width, int height) {
        LayoutParams params = generateDefaultLayoutParams();
        params.width = width;
        params.height = height;
        addView(child, -1, params);
    }

    public void addView(View child, int index, LayoutParams params) {
        if (child.mParent != null) {
            throw new IllegalStateException("The specified child already has a parent. "
                    + "You must call removeView() on the child's parent first.");
        }
        if (!checkLayoutParams(params)) {
            params = generateLayoutParams(params);
        }
        child.setLayoutParams(params);
        if (index < 0) {
            mChildren.add(child);
        } else {
            mChildren.add(index, child);
        }
        child.mParent = this;
        if (isAttachedToWindow()) {
            child.dispatchAttachedToWindow(true);
        }
        requestLayout();
        invalidate();
    }

    public void removeView(View child) {
        int i = mChildren.indexOf(child);
        if (i >= 0) {
            removeViewAt(i);
        }
    }

    public void removeViewAt(int index) {
        View child = mChildren.remove(index);
        detach(child);
        requestLayout();
        invalidate();
    }

    public void removeViews(int start, int count) {
        for (int i = 0; i < count; i++) {
            detach(mChildren.remove(start));
        }
        requestLayout();
        invalidate();
    }

    public void removeAllViews() {
        for (View child : mChildren) {
            detach(child);
        }
        mChildren.clear();
        requestLayout();
        invalidate();
    }

    private void detach(View child) {
        if (child.hasFocus()) {
            ViewRootImpl root = getViewRootImpl();
            if (root != null) root.setFocusedView(null);
        }
        if (mTouchTarget == child) {
            mTouchTarget = null;
        }
        child.dispatchAttachedToWindow(false);
        child.mParent = null;
    }

    public void bringChildToFront(View child) {
        if (mChildren.remove(child)) {
            mChildren.add(child);
            requestLayout();
            invalidate();
        }
    }

    @Override
    void dispatchAttachedToWindow(boolean attached) {
        super.dispatchAttachedToWindow(attached);
        for (View child : mChildren) {
            child.dispatchAttachedToWindow(attached);
        }
    }

    protected LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new LayoutParams(getContext(), attrs);
    }

    protected LayoutParams generateLayoutParams(LayoutParams p) {
        return p;
    }

    protected boolean checkLayoutParams(LayoutParams p) {
        return p != null;
    }

    public void setClipChildren(boolean clipChildren) {}
    public void setClipToPadding(boolean clipToPadding) {}
    public void setMotionEventSplittingEnabled(boolean split) {}
    public void setDescendantFocusability(int focusability) { mDescendantFocusability = focusability; }
    public int getDescendantFocusability() { return mDescendantFocusability; }
    public void setAddStatesFromChildren(boolean addsStates) {}

    /** @hide */
    void childDrawableStateChanged(View child) {}

    public View getFocusedChild() {
        for (View child : mChildren) {
            if (child.hasFocus()) return child;
        }
        return null;
    }

    // ---------------------------------------------------------------- ViewParent

    @Override
    public void requestLayout() {
        super.requestLayout();
    }

    @Override
    public void invalidateChild(View child) {
        invalidate();
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {
        if (getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(disallowIntercept);
        }
    }

    // ---------------------------------------------------------------- measure

    /** Android's getChildMeasureSpec. */
    public static int getChildMeasureSpec(int spec, int padding, int childDimension) {
        int specMode = MeasureSpec.getMode(spec);
        int specSize = MeasureSpec.getSize(spec);
        int size = Math.max(0, specSize - padding);
        int resultSize = 0;
        int resultMode = 0;
        switch (specMode) {
            case MeasureSpec.EXACTLY:
                if (childDimension >= 0) {
                    resultSize = childDimension;
                    resultMode = MeasureSpec.EXACTLY;
                } else if (childDimension == LayoutParams.MATCH_PARENT) {
                    resultSize = size;
                    resultMode = MeasureSpec.EXACTLY;
                } else {
                    resultSize = size;
                    resultMode = MeasureSpec.AT_MOST;
                }
                break;
            case MeasureSpec.AT_MOST:
                if (childDimension >= 0) {
                    resultSize = childDimension;
                    resultMode = MeasureSpec.EXACTLY;
                } else {
                    resultSize = size;
                    resultMode = MeasureSpec.AT_MOST;
                }
                break;
            case MeasureSpec.UNSPECIFIED:
            default:
                if (childDimension >= 0) {
                    resultSize = childDimension;
                    resultMode = MeasureSpec.EXACTLY;
                } else {
                    resultSize = 0;
                    resultMode = MeasureSpec.UNSPECIFIED;
                }
                break;
        }
        return MeasureSpec.makeMeasureSpec(resultSize, resultMode);
    }

    protected void measureChildren(int widthMeasureSpec, int heightMeasureSpec) {
        for (View child : mChildren) {
            if (child.getVisibility() != GONE) {
                measureChild(child, widthMeasureSpec, heightMeasureSpec);
            }
        }
    }

    protected void measureChild(View child, int parentWidthMeasureSpec,
            int parentHeightMeasureSpec) {
        LayoutParams lp = child.getLayoutParams();
        child.measure(
                getChildMeasureSpec(parentWidthMeasureSpec, mPaddingLeft + mPaddingRight, lp.width),
                getChildMeasureSpec(parentHeightMeasureSpec, mPaddingTop + mPaddingBottom,
                        lp.height));
    }

    protected void measureChildWithMargins(View child, int parentWidthMeasureSpec, int widthUsed,
            int parentHeightMeasureSpec, int heightUsed) {
        LayoutParams lp = child.getLayoutParams();
        int hMargins = 0;
        int vMargins = 0;
        if (lp instanceof MarginLayoutParams) {
            MarginLayoutParams m = (MarginLayoutParams) lp;
            hMargins = m.leftMargin + m.rightMargin;
            vMargins = m.topMargin + m.bottomMargin;
        }
        child.measure(
                getChildMeasureSpec(parentWidthMeasureSpec,
                        mPaddingLeft + mPaddingRight + hMargins + widthUsed, lp.width),
                getChildMeasureSpec(parentHeightMeasureSpec,
                        mPaddingTop + mPaddingBottom + vMargins + heightUsed, lp.height));
    }

    @Override
    protected abstract void onLayout(boolean changed, int l, int t, int r, int b);

    // ---------------------------------------------------------------- draw

    @Override
    protected void dispatchDraw(Canvas canvas) {
        for (View child : mChildren) {
            if (child.getVisibility() != VISIBLE) {
                continue;
            }
            canvas.save();
            canvas.translate(child.getLeft() + child.getTranslationX(),
                    child.getTop() + child.getTranslationY());
            canvas.clipRect(0, 0, child.getWidth(), child.getHeight());
            child.draw(canvas);
            canvas.restore();
        }
    }

    // ---------------------------------------------------------------- touch

    /** Return true to take the rest of the gesture from the children (ScrollView does). */
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        return false;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            mTouchTarget = null;
            mTouchIntercepted = false;
        }
        if (!mTouchIntercepted && (action == MotionEvent.ACTION_DOWN || mTouchTarget != null)
                && onInterceptTouchEvent(ev)) {
            mTouchIntercepted = true;
            if (mTouchTarget != null) {
                MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                dispatchToChild(mTouchTarget, cancel);
                mTouchTarget = null;
            }
        }
        if (mTouchIntercepted) {
            boolean handled = super.dispatchTouchEvent(ev);
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                mTouchIntercepted = false;
            }
            return handled;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            for (int i = mChildren.size() - 1; i >= 0; i--) {
                View child = mChildren.get(i);
                if (child.getVisibility() != VISIBLE || !isTransformedPointInView(ev, child)) {
                    continue;
                }
                if (dispatchToChild(child, ev)) {
                    mTouchTarget = child;
                    return true;
                }
            }
            return super.dispatchTouchEvent(ev);
        }
        if (mTouchTarget != null) {
            View target = mTouchTarget;
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                mTouchTarget = null;
            }
            return dispatchToChild(target, ev);
        }
        return super.dispatchTouchEvent(ev);
    }

    private boolean isTransformedPointInView(MotionEvent ev, View child) {
        float x = ev.getX() + mScrollX - child.getLeft() - child.getTranslationX();
        float y = ev.getY() + mScrollY - child.getTop() - child.getTranslationY();
        return child.pointInView(x, y, 0);
    }

    private boolean dispatchToChild(View child, MotionEvent ev) {
        float dx = mScrollX - child.getLeft() - child.getTranslationX();
        float dy = mScrollY - child.getTop() - child.getTranslationY();
        ev.offsetLocation(dx, dy);
        boolean handled = child.dispatchTouchEvent(ev);
        ev.offsetLocation(-dx, -dy);
        return handled;
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent ev) {
        for (int i = mChildren.size() - 1; i >= 0; i--) {
            View child = mChildren.get(i);
            if (child.getVisibility() == VISIBLE && isTransformedPointInView(ev, child)) {
                float dx = mScrollX - child.getLeft() - child.getTranslationX();
                float dy = mScrollY - child.getTop() - child.getTranslationY();
                ev.offsetLocation(dx, dy);
                boolean handled = child.dispatchGenericMotionEvent(ev);
                ev.offsetLocation(-dx, -dy);
                if (handled) {
                    return true;
                }
                break;
            }
        }
        return super.dispatchGenericMotionEvent(ev);
    }

    @Override
    protected void dispatchSetPressed(boolean pressed) {}

    // ---------------------------------------------------------------- focus

    @Override
    public boolean requestFocus(int direction, Rect previouslyFocusedRect) {
        switch (mDescendantFocusability) {
            case FOCUS_BLOCK_DESCENDANTS:
                return super.requestFocus(direction, previouslyFocusedRect);
            case FOCUS_AFTER_DESCENDANTS:
                return requestChildFocus(direction)
                        || super.requestFocus(direction, previouslyFocusedRect);
            default:
                return super.requestFocus(direction, previouslyFocusedRect)
                        || requestChildFocus(direction);
        }
    }

    private boolean requestChildFocus(int direction) {
        for (View child : mChildren) {
            if (child.getVisibility() == VISIBLE && child.requestFocus(direction, null)) {
                return true;
            }
        }
        return false;
    }

    /** @hide Every focusable view under this one, in tree order (for Tab traversal). */
    void addFocusables(List<View> out) {
        if (isFocusable() && isEnabled() && getVisibility() == VISIBLE) {
            out.add(this);
        }
        if (mDescendantFocusability == FOCUS_BLOCK_DESCENDANTS) return;
        for (View child : mChildren) {
            if (child.getVisibility() != VISIBLE) continue;
            if (child instanceof ViewGroup) {
                ((ViewGroup) child).addFocusables(out);
            } else if (child.isFocusable() && child.isEnabled()) {
                out.add(child);
            }
        }
    }

    // ---------------------------------------------------------------- lookup

    @Override
    protected View findViewTraversal(int id) {
        if (id == getId()) {
            return this;
        }
        for (View child : mChildren) {
            View found = child.findViewTraversal(id);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    @Override
    protected View findViewWithTagTraversal(Object tag) {
        if (tag.equals(getTag())) {
            return this;
        }
        for (View child : mChildren) {
            View found = child.findViewWithTagTraversal(tag);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
