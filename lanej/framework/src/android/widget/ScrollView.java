package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

/**
 * Scrolls one child vertically: the mouse wheel or trackpad (ACTION_SCROLL)
 * and dragging past the touch slop both move it. android:fillViewport
 * stretches a short child to the viewport. No fling or scroll bars yet.
 */
public class ScrollView extends FrameLayout {
    public static final int FOCUS_UP = 0x21;
    public static final int FOCUS_DOWN = 0x82;

    private static final int[] ATTRS = sorted(Attrs.fillViewport);

    private boolean mFillViewport;
    private boolean mDragging;
    private float mLastY;
    private float mDownY;

    public ScrollView(Context context) {
        this(context, null);
    }

    public ScrollView(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.scrollViewStyle);
    }

    public ScrollView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public ScrollView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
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

    @Override
    public void addView(View child, int index, ViewGroup.LayoutParams params) {
        if (getChildCount() > 0) {
            throw new IllegalStateException("ScrollView can host only one direct child");
        }
        super.addView(child, index, params);
    }

    @Override
    protected void measureChildWithMargins(View child, int parentWidthMeasureSpec, int widthUsed,
            int parentHeightMeasureSpec, int heightUsed) {
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        int childWidthSpec = getChildMeasureSpec(parentWidthMeasureSpec,
                mPaddingLeft + mPaddingRight + lp.leftMargin + lp.rightMargin + widthUsed, lp.width);
        int usedTotal = mPaddingTop + mPaddingBottom + lp.topMargin + lp.bottomMargin + heightUsed;
        int childHeightSpec = MeasureSpec.makeMeasureSpec(
                Math.max(0, MeasureSpec.getSize(parentHeightMeasureSpec) - usedTotal),
                MeasureSpec.UNSPECIFIED);
        child.measure(childWidthSpec, childHeightSpec);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (!mFillViewport || MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED
                || getChildCount() == 0) {
            return;
        }
        View child = getChildAt(0);
        LayoutParams lp = (LayoutParams) child.getLayoutParams();
        int viewport = getMeasuredHeight() - mPaddingTop - mPaddingBottom - lp.topMargin - lp.bottomMargin;
        if (child.getMeasuredHeight() < viewport) {
            int childWidthSpec = getChildMeasureSpec(widthMeasureSpec,
                    mPaddingLeft + mPaddingRight + lp.leftMargin + lp.rightMargin, lp.width);
            child.measure(childWidthSpec, MeasureSpec.makeMeasureSpec(viewport, MeasureSpec.EXACTLY));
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
        int content = child.getHeight() + lp.topMargin + lp.bottomMargin;
        return Math.max(0, content - (getHeight() - mPaddingTop - mPaddingBottom));
    }

    @Override
    public void scrollTo(int x, int y) {
        super.scrollTo(0, Math.max(0, Math.min(y, scrollRange())));
    }

    public final void smoothScrollTo(int x, int y) { scrollTo(x, y); }
    public final void smoothScrollBy(int dx, int dy) { scrollBy(dx, dy); }

    public boolean fullScroll(int direction) {
        scrollTo(0, direction == FOCUS_DOWN ? scrollRange() : 0);
        return true;
    }

    public boolean pageScroll(int direction) {
        int page = getHeight();
        scrollBy(0, direction == FOCUS_DOWN ? page : -page);
        return true;
    }

    public int getMaxScrollAmount() {
        return (int) (0.5f * getHeight());
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_SCROLL) {
            float v = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
            if (v != 0 && scrollRange() > 0) {
                scrollBy(0, -Math.round(v * getVerticalScrollFactor()));
                return true;
            }
        }
        return super.onGenericMotionEvent(event);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownY = ev.getY();
                mLastY = mDownY;
                mDragging = false;
                return false;
            case MotionEvent.ACTION_MOVE:
                if (!mDragging && Math.abs(ev.getY() - mDownY) > android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop() && scrollRange() > 0) {
                    mDragging = true;
                    mLastY = ev.getY();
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
                mLastY = ev.getY();
                return scrollRange() > 0;
            case MotionEvent.ACTION_MOVE:
                scrollBy(0, Math.round(mLastY - ev.getY()));
                mLastY = ev.getY();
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
