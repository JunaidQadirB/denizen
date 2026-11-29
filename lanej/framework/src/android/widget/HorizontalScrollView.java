package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

/**
 * Scrolls one child horizontally: a horizontal wheel or trackpad scroll (ACTION_SCROLL, with
 * Shift turning a vertical wheel horizontal as on the Mac) and dragging past the touch slop both
 * move it. android:fillViewport stretches a narrow child to the viewport. No fling or scroll
 * bars yet, as ScrollView.
 */
public class HorizontalScrollView extends FrameLayout {
    private static final int HORIZONTAL_SCROLL_VIEW_STYLE = 0x01010353;  // android.R.attr.horizontalScrollViewStyle
    private static final int[] ATTRS = sorted(Attrs.fillViewport);

    private boolean mFillViewport;
    private boolean mDragging;
    private float mLastX;
    private float mDownX;

    public HorizontalScrollView(Context context) { this(context, null); }

    public HorizontalScrollView(Context context, AttributeSet attrs) { this(context, attrs, HORIZONTAL_SCROLL_VIEW_STYLE); }

    public HorizontalScrollView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public HorizontalScrollView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mFillViewport = a.getBooleanAttr(Attrs.fillViewport, false);
        a.recycle();
    }

    public boolean isFillViewport() { return mFillViewport; }

    public void setFillViewport(boolean fillViewport) {
        mFillViewport = fillViewport;
        requestLayout();
    }

    public boolean isSmoothScrollingEnabled() { return true; }
    public void setSmoothScrollingEnabled(boolean smoothScrollingEnabled) {}

    @Override
    public void addView(View child) {
        checkOneChild();
        super.addView(child);
    }

    @Override
    public void addView(View child, int index, ViewGroup.LayoutParams params) {
        checkOneChild();
        super.addView(child, index, params);
    }

    private void checkOneChild() {
        if (getChildCount() > 0) throw new IllegalStateException("HorizontalScrollView can host only one direct child");
    }

    @Override
    protected void measureChildWithMargins(View child, int parentWidthMeasureSpec, int widthUsed,
            int parentHeightMeasureSpec, int heightUsed) {
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        int childHeightSpec = getChildMeasureSpec(parentHeightMeasureSpec,
                mPaddingTop + mPaddingBottom + lp.topMargin + lp.bottomMargin + heightUsed, lp.height);
        int usedTotal = mPaddingLeft + mPaddingRight + lp.leftMargin + lp.rightMargin + widthUsed;
        int childWidthSpec = MeasureSpec.makeMeasureSpec(
                Math.max(0, MeasureSpec.getSize(parentWidthMeasureSpec) - usedTotal), MeasureSpec.UNSPECIFIED);
        child.measure(childWidthSpec, childHeightSpec);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (!mFillViewport || MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED || getChildCount() == 0) {
            return;
        }
        View child = getChildAt(0);
        LayoutParams lp = (LayoutParams) child.getLayoutParams();
        int viewport = getMeasuredWidth() - mPaddingLeft - mPaddingRight - lp.leftMargin - lp.rightMargin;
        if (child.getMeasuredWidth() < viewport) {
            int childHeightSpec = getChildMeasureSpec(heightMeasureSpec,
                    mPaddingTop + mPaddingBottom + lp.topMargin + lp.bottomMargin, lp.height);
            child.measure(MeasureSpec.makeMeasureSpec(viewport, MeasureSpec.EXACTLY), childHeightSpec);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        scrollTo(mScrollX, mScrollY);  // clamp to the new extent
    }

    private int scrollRange() {
        if (getChildCount() == 0) return 0;
        View child = getChildAt(0);
        LayoutParams lp = (LayoutParams) child.getLayoutParams();
        int content = child.getWidth() + lp.leftMargin + lp.rightMargin;
        return Math.max(0, content - (getWidth() - mPaddingLeft - mPaddingRight));
    }

    @Override
    public void scrollTo(int x, int y) {
        super.scrollTo(Math.max(0, Math.min(x, scrollRange())), 0);
    }

    public final void smoothScrollTo(int x, int y) { scrollTo(x, y); }
    public final void smoothScrollBy(int dx, int dy) { scrollBy(dx, dy); }

    public boolean fullScroll(int direction) {
        scrollTo(direction == FOCUS_RIGHT ? scrollRange() : 0, 0);
        return true;
    }

    public boolean pageScroll(int direction) {
        int page = getWidth();
        scrollBy(direction == FOCUS_RIGHT ? page : -page, 0);
        return true;
    }

    public boolean arrowScroll(int direction) {
        scrollBy(direction == FOCUS_RIGHT ? getMaxScrollAmount() : -getMaxScrollAmount(), 0);
        return true;
    }

    public int getMaxScrollAmount() { return (int) (0.5f * getWidth()); }

    public void fling(int velocityX) {}

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_SCROLL) {
            float h = event.getAxisValue(MotionEvent.AXIS_HSCROLL);
            if (h == 0 && (event.getMetaState() & android.view.KeyEvent.META_SHIFT_ON) != 0) {
                h = -event.getAxisValue(MotionEvent.AXIS_VSCROLL);
            }
            if (h != 0 && scrollRange() > 0) {
                scrollBy(Math.round(h * getHorizontalScrollFactor()), 0);
                return true;
            }
        }
        return super.onGenericMotionEvent(event);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = ev.getX();
                mLastX = mDownX;
                mDragging = false;
                return false;
            case MotionEvent.ACTION_MOVE:
                if (!mDragging && Math.abs(ev.getX() - mDownX)
                        > android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop() && scrollRange() > 0) {
                    mDragging = true;
                    mLastX = ev.getX();
                }
                return mDragging;
            default:
                return false;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mLastX = ev.getX();
                return scrollRange() > 0;
            case MotionEvent.ACTION_MOVE:
                scrollBy(Math.round(mLastX - ev.getX()), 0);
                mLastX = ev.getX();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mDragging = false;
                return true;
            default:
                return true;
        }
    }
}
