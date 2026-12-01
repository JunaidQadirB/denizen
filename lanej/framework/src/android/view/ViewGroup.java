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

        /** Resolves start/end values for a layout direction; View calls it when the params are set. */
        public void resolveLayoutDirection(int layoutDirection) {}

        protected void setBaseAttributes(TypedArray a, int widthAttr, int heightAttr) {
            width = a.getLayoutDimension(widthAttr, "layout_width");
            height = a.getLayoutDimension(heightAttr, "layout_height");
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
        public boolean isMarginRelative() { return false; }
        public void setLayoutDirection(int layoutDirection) {}
        public int getLayoutDirection() { return View.LAYOUT_DIRECTION_LTR; }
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
        if (attrs != null && animateLayoutChanges(context, attrs)) {
            setLayoutTransition(new android.animation.LayoutTransition());
        }
    }

    /** android:animateLayoutChanges set on the element (a literal or a bool resource). */
    private static boolean animateLayoutChanges(Context context, AttributeSet attrs) {
        final int animateLayoutChanges = 0x010102f2;  // android.R.attr.animateLayoutChanges
        for (int i = 0, n = attrs.getAttributeCount(); i < n; i++) {
            if (attrs.getAttributeNameResource(i) != animateLayoutChanges) continue;
            int res = attrs.getAttributeResourceValue(i, 0);
            return res != 0 ? context.getResources().getBoolean(res) : attrs.getAttributeBooleanValue(i, false);
        }
        return false;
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
        dispatchViewAdded(child);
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
        dispatchViewRemoved(child);
    }

    /** Told when children are added to or removed from a ViewGroup. */
    public interface OnHierarchyChangeListener {
        void onChildViewAdded(View parent, View child);
        void onChildViewRemoved(View parent, View child);
    }

    private OnHierarchyChangeListener mOnHierarchyChangeListener;

    public void setOnHierarchyChangeListener(OnHierarchyChangeListener listener) {
        mOnHierarchyChangeListener = listener;
    }

    /** Called after a child is added (ConstraintLayout and CoordinatorLayout track children here). */
    public void onViewAdded(View child) {}

    /** Called after a child is removed. */
    public void onViewRemoved(View child) {}

    void dispatchViewAdded(View child) {
        onViewAdded(child);
        if (mOnHierarchyChangeListener != null) mOnHierarchyChangeListener.onChildViewAdded(this, child);
    }

    void dispatchViewRemoved(View child) {
        onViewRemoved(child);
        if (mOnHierarchyChangeListener != null) mOnHierarchyChangeListener.onChildViewRemoved(this, child);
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
        // Parents attach before their children and detach after them, as on Android.
        if (attached) super.dispatchAttachedToWindow(true);
        for (View child : new java.util.ArrayList<>(mChildren)) {
            child.dispatchAttachedToWindow(attached);
        }
        if (!attached) super.dispatchAttachedToWindow(false);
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
    private boolean mClipToPadding = true;
    public void setClipToPadding(boolean clipToPadding) { mClipToPadding = clipToPadding; }
    public boolean getClipToPadding() { return mClipToPadding; }
    private boolean mTouchscreenBlocksFocus;
    public void setTouchscreenBlocksFocus(boolean blocks) { mTouchscreenBlocksFocus = blocks; }
    public boolean getTouchscreenBlocksFocus() { return mTouchscreenBlocksFocus; }
    /** RecyclerView pauses layout during item animations; layout here is cheap, so it runs on. */
    public void suppressLayout(boolean suppress) {}
    public boolean isLayoutSuppressed() { return false; }
    public void setMotionEventSplittingEnabled(boolean split) {}
    public void setDescendantFocusability(int focusability) { mDescendantFocusability = focusability; }
    public int getDescendantFocusability() { return mDescendantFocusability; }
    public void setAddStatesFromChildren(boolean addsStates) {}

    /** @hide */
    public void childDrawableStateChanged(View child) {}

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
        child.invalidate();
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
        long now = android.os.SystemClock.uptimeMillis();
        int n = mChildren.size();
        View[] children = mChildren.toArray(new View[n]);
        for (int i = 0; i < n; i++) {
            View child = children[mChildrenDrawingOrder ? getChildDrawingOrder(n, i) : i];
            if (child.getVisibility() == VISIBLE) {
                drawChild(canvas, child, now);
            }
        }
    }

    /** Draws one child at its position with its transform, clip and alpha (subclasses override). */
    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        float alpha = child.getAlpha();
        if (alpha <= 0f) return false;
        // Outside the clip (the part of the window being redrawn): skip it, shadow included.
        if (!child.hasTransform()) {
            float x = child.getLeft() + child.getTranslationX();
            float y = child.getTop() + child.getTranslationY();
            float reach = child.getZ() > 0 ? (float) Math.ceil(4 * child.getZ()) + 1 : 0;
            if (canvas.quickReject(x - reach, y - reach, x + child.getWidth() + reach, y + child.getHeight() + reach)) {
                return false;
            }
        }
        canvas.save();
        canvas.translate(child.getLeft() + child.getTranslationX(), child.getTop() + child.getTranslationY());
        child.applyTransform(canvas);
        float z = child.getZ();
        if (z > 0) child.drawElevationShadow(canvas, z);
        canvas.clipRect(0, 0, child.getWidth(), child.getHeight());
        if (alpha < 1f) canvas.beginAlphaLayer(alpha);
        child.draw(canvas);
        if (alpha < 1f) canvas.endAlphaLayer();
        canvas.restore();
        return false;
    }

    private boolean mChildrenDrawingOrder;
    private boolean mTransitionGroup;
    private int mLayoutMode;
    private android.animation.LayoutTransition mLayoutTransition;

    protected void setChildrenDrawingOrderEnabled(boolean enabled) { mChildrenDrawingOrder = enabled; }
    protected boolean isChildrenDrawingOrderEnabled() { return mChildrenDrawingOrder; }
    protected int getChildDrawingOrder(int childCount, int drawingPosition) { return drawingPosition; }
    public final int getChildDrawingOrder(int drawingPosition) { return getChildDrawingOrder(mChildren.size(), drawingPosition); }
    public int getLayoutMode() { return mLayoutMode; }
    public void setLayoutMode(int layoutMode) { mLayoutMode = layoutMode; }
    public boolean isTransitionGroup() { return mTransitionGroup; }
    public void setTransitionGroup(boolean isTransitionGroup) { mTransitionGroup = isTransitionGroup; }
    public android.animation.LayoutTransition getLayoutTransition() { return mLayoutTransition; }
    public void setLayoutTransition(android.animation.LayoutTransition transition) { mLayoutTransition = transition; }
    public void startViewTransition(View view) {}
    public void endViewTransition(View view) {}
    public int getNestedScrollAxes() { return mNestedScrollAxes; }
    private int mNestedScrollAxes;
    public ViewGroupOverlay getOverlay() { return new ViewGroupOverlay(this); }
    protected boolean fitSystemWindows(Rect insets) { return false; }
    protected void onConfigurationChanged(android.content.res.Configuration newConfig) {}
    public boolean onHoverEvent(MotionEvent event) { return false; }
    public void onRtlPropertiesChanged(int layoutDirection) {}
    public boolean onRequestSendAccessibilityEvent(View child, android.view.accessibility.AccessibilityEvent event) { return false; }

    protected boolean onRequestFocusInDescendants(int direction, Rect previouslyFocusedRect) {
        return requestChildFocus(direction);
    }

    /** Adds without requestLayout (for use inside onLayout/onMeasure). */
    protected boolean addViewInLayout(View child, int index, LayoutParams params) { return addViewInLayout(child, index, params, false); }

    protected boolean addViewInLayout(View child, int index, LayoutParams params, boolean preventRequestLayout) {
        if (child.mParent != null) throw new IllegalStateException("The specified child already has a parent.");
        if (!checkLayoutParams(params)) params = generateLayoutParams(params);
        child.setLayoutParams(params);
        attachViewToParent(child, index, params);
        if (isAttachedToWindow()) child.dispatchAttachedToWindow(true);
        dispatchViewAdded(child);
        return true;
    }

    public void removeViewInLayout(View view) {
        int i = mChildren.indexOf(view);
        if (i >= 0) detach(mChildren.remove(i));
    }

    public void removeViewsInLayout(int start, int count) {
        for (int i = 0; i < count; i++) detach(mChildren.remove(start));
    }

    public void removeAllViewsInLayout() {
        for (View child : mChildren) detach(child);
        mChildren.clear();
    }

    /** Links a child without attach callbacks (RecyclerView recycles views this way). */
    protected void attachViewToParent(View child, int index, LayoutParams params) {
        child.setLayoutParams(params);
        if (index < 0 || index > mChildren.size()) mChildren.add(child);
        else mChildren.add(index, child);
        child.mParent = this;
    }

    protected void detachViewFromParent(View child) {
        if (mChildren.remove(child)) child.mParent = null;
    }

    protected void detachViewFromParent(int index) {
        mChildren.remove(index).mParent = null;
    }

    protected void detachViewsFromParent(int start, int count) {
        for (int i = 0; i < count; i++) mChildren.remove(start).mParent = null;
    }

    protected void detachAllViewsFromParent() {
        for (View c : mChildren) c.mParent = null;
        mChildren.clear();
    }

    protected void removeDetachedView(View child, boolean animate) {
        if (mTouchTarget == child) mTouchTarget = null;
        child.dispatchAttachedToWindow(false);
        dispatchViewRemoved(child);
    }

    protected void cleanupLayoutState(View child) {}

    // ---------------------------------------------------------------- nested scrolling (ViewParent)

    @Override public boolean onStartNestedScroll(View child, View target, int nestedScrollAxes) { return false; }
    @Override public void onNestedScrollAccepted(View child, View target, int axes) { mNestedScrollAxes = axes; }
    @Override public void onStopNestedScroll(View child) { mNestedScrollAxes = 0; }
    @Override public void onNestedScroll(View target, int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed) {}
    @Override public void onNestedPreScroll(View target, int dx, int dy, int[] consumed) {}
    @Override public boolean onNestedFling(View target, float velocityX, float velocityY, boolean consumed) { return false; }
    @Override public boolean onNestedPreFling(View target, float velocityX, float velocityY) { return false; }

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

    /**
     * As Android: pressing a group presses its children that take no clicks of their own
     * (a list row's text and icon), and unpressing it unpresses them all.
     */
    @Override
    protected void dispatchSetPressed(boolean pressed) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (!pressed || (!child.isClickable() && !child.isLongClickable())) child.setPressed(pressed);
        }
    }

    /** Children that duplicate this group's state follow it. */
    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.isDuplicateParentStateEnabled()) child.refreshDrawableState();
        }
    }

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


    @Override
    public void addFocusables(ArrayList<View> views, int direction, int focusableMode) {
        if (views == null || getVisibility() != VISIBLE) return;
        int before = views.size();
        if (mDescendantFocusability != FOCUS_BLOCK_DESCENDANTS) {
            for (View child : new ArrayList<>(mChildren)) {
                if (child.getVisibility() == VISIBLE) child.addFocusables(views, direction, focusableMode);
            }
        }
        // As on Android: the group itself first when it comes before its descendants, last when
        // after (and then only if none of them took it), alone when they are blocked.
        if (mDescendantFocusability == FOCUS_AFTER_DESCENDANTS && views.size() > before) return;
        int at = mDescendantFocusability == FOCUS_AFTER_DESCENDANTS ? views.size() : before;
        ArrayList<View> self = new ArrayList<>(1);
        super.addFocusables(self, direction, focusableMode);
        views.addAll(at, self);
    }

    @Override
    public View focusSearch(View focused, int direction) {
        if (!(mParent instanceof ViewGroup)) {
            return FocusFinder.getInstance().findNextFocus(this, focused, direction);
        }
        return mParent.focusSearch(focused, direction);
    }

    /** Moves {@code rect} from a descendant's (scrolled) coordinates into this group's, as Android does. */
    public final void offsetDescendantRectToMyCoords(View descendant, Rect rect) {
        offsetRect(descendant, rect, 1);
    }

    /** Moves {@code rect} from this group's coordinates into a descendant's. */
    public final void offsetRectIntoDescendantCoords(View descendant, Rect rect) {
        offsetRect(descendant, rect, -1);
    }

    private void offsetRect(View descendant, Rect rect, int sign) {
        if (descendant == this) return;
        View v = descendant;
        while (v != null && v != this) {
            rect.offset(sign * (v.mLeft - v.mScrollX), sign * (v.mTop - v.mScrollY));
            ViewParent p = v.mParent;
            v = p instanceof View ? (View) p : null;
        }
        if (v == null) throw new IllegalArgumentException("parameter must be a descendant of this view");
    }

    /** View state saving is not kept across process death here, so freezing records nothing. */
    protected void dispatchFreezeSelfOnly(android.util.SparseArray<android.os.Parcelable> container) {}

    protected void dispatchThawSelfOnly(android.util.SparseArray<android.os.Parcelable> container) {}


    /** The child under the pointer chooses, else this group. */
    @Override
    public PointerIcon onResolvePointerIcon(MotionEvent event, int pointerIndex) {
        float x = event.getX(pointerIndex) + mScrollX;
        float y = event.getY(pointerIndex) + mScrollY;
        for (int i = mChildren.size() - 1; i >= 0; i--) {
            View child = mChildren.get(i);
            if (child.getVisibility() != VISIBLE || x < child.mLeft || x >= child.mRight || y < child.mTop
                    || y >= child.mBottom) {
                continue;
            }
            MotionEvent local = MotionEvent.obtain(event);
            local.offsetLocation(mScrollX - child.mLeft, mScrollY - child.mTop);
            PointerIcon icon = child.onResolvePointerIcon(local, pointerIndex);
            if (icon != null) return icon;
        }
        return super.onResolvePointerIcon(event, pointerIndex);
    }

    /** Whether pressing a child waits a moment in case the touch turns into a scroll. */
    public boolean shouldDelayChildPressedState() { return true; }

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
