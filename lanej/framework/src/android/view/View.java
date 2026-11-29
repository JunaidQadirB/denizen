package android.view;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;

/**
 * The base of the view tree: measure, layout and draw follow Android's
 * contract (MeasureSpec, onMeasure/onLayout/onDraw). Backgrounds are solid
 * colors for now; there is no input yet (lane J3).
 */
public class View {
    public static final int NO_ID = -1;
    public static final int VISIBLE = 0x00000000;
    public static final int INVISIBLE = 0x00000004;
    public static final int GONE = 0x00000008;

    /** Packs a size and a mode into an int, exactly as Android does. */
    public static class MeasureSpec {
        private static final int MODE_SHIFT = 30;
        private static final int MODE_MASK = 0x3 << MODE_SHIFT;
        public static final int UNSPECIFIED = 0 << MODE_SHIFT;
        public static final int EXACTLY = 1 << MODE_SHIFT;
        public static final int AT_MOST = 2 << MODE_SHIFT;

        public static int makeMeasureSpec(int size, int mode) {
            return (size & ~MODE_MASK) | (mode & MODE_MASK);
        }

        public static int getMode(int measureSpec) { return measureSpec & MODE_MASK; }
        public static int getSize(int measureSpec) { return measureSpec & ~MODE_MASK; }
    }

    protected Context mContext;
    ViewParent mParent;
    private int mId = NO_ID;
    private ViewGroup.LayoutParams mLayoutParams;
    private int mVisibility = VISIBLE;
    private int mBackgroundColor;  // 0: no background
    private final Paint mBackgroundPaint = new Paint();

    protected int mLeft;
    protected int mTop;
    protected int mRight;
    protected int mBottom;
    protected int mPaddingLeft;
    protected int mPaddingTop;
    protected int mPaddingRight;
    protected int mPaddingBottom;
    private int mMeasuredWidth;
    private int mMeasuredHeight;
    private int mMinWidth;
    private int mMinHeight;

    public View(Context context) {
        mContext = context;
    }

    public View(Context context, AttributeSet attrs) {
        this(context);
        if (attrs instanceof XmlResourceParser) {
            readViewAttributes(context.getResources(), (XmlResourceParser) attrs);
        }
    }

    public View(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs);
    }

    private void readViewAttributes(Resources res, XmlResourceParser attrs) {
        TypedValue v = new TypedValue();
        if (res.resolveAttribute(attrs, Attrs.ID, v) && v.resourceId != 0) {
            mId = v.resourceId;
        } else if (attrs.getIdAttributeResourceValue(NO_ID) != NO_ID) {
            mId = attrs.getIdAttributeResourceValue(NO_ID);
        }
        int padding = dimensionAttr(res, attrs, Attrs.PADDING, -1);
        if (padding >= 0) {
            mPaddingLeft = mPaddingTop = mPaddingRight = mPaddingBottom = padding;
        }
        mPaddingLeft = dimensionAttr(res, attrs, Attrs.PADDING_LEFT, mPaddingLeft);
        mPaddingTop = dimensionAttr(res, attrs, Attrs.PADDING_TOP, mPaddingTop);
        mPaddingRight = dimensionAttr(res, attrs, Attrs.PADDING_RIGHT, mPaddingRight);
        mPaddingBottom = dimensionAttr(res, attrs, Attrs.PADDING_BOTTOM, mPaddingBottom);
        if (res.resolveAttribute(attrs, Attrs.BACKGROUND, v) && isColor(v.type)) {
            mBackgroundColor = v.data;
        }
    }

    /** @hide A dimension attribute in pixels, or defaultValue when absent. */
    protected static int dimensionAttr(Resources res, XmlResourceParser attrs, int attr,
            int defaultValue) {
        TypedValue v = new TypedValue();
        if (res.resolveAttribute(attrs, attr, v) && v.type == TypedValue.TYPE_DIMENSION) {
            return TypedValue.complexToDimensionPixelSize(v.data, res.getDisplayMetrics());
        }
        return defaultValue;
    }

    /** @hide */
    protected static boolean isColor(int type) {
        return type >= TypedValue.TYPE_FIRST_COLOR_INT && type <= TypedValue.TYPE_LAST_COLOR_INT;
    }

    public final Context getContext() { return mContext; }
    public Resources getResources() { return mContext.getResources(); }

    public int getId() { return mId; }
    public void setId(int id) { mId = id; }

    public final ViewParent getParent() { return mParent; }

    public ViewGroup.LayoutParams getLayoutParams() { return mLayoutParams; }

    public void setLayoutParams(ViewGroup.LayoutParams params) {
        if (params == null) {
            throw new NullPointerException("Layout parameters cannot be null");
        }
        mLayoutParams = params;
        requestLayout();
    }

    public int getVisibility() { return mVisibility; }

    public void setVisibility(int visibility) {
        if (mVisibility != visibility) {
            boolean layoutChange = (mVisibility == GONE) != (visibility == GONE);
            mVisibility = visibility;
            if (layoutChange) {
                requestLayout();
            }
            invalidate();
        }
    }

    public void setBackgroundColor(int color) {
        mBackgroundColor = color;
        invalidate();
    }

    public void setPadding(int left, int top, int right, int bottom) {
        mPaddingLeft = left;
        mPaddingTop = top;
        mPaddingRight = right;
        mPaddingBottom = bottom;
        requestLayout();
    }

    public int getPaddingLeft() { return mPaddingLeft; }
    public int getPaddingTop() { return mPaddingTop; }
    public int getPaddingRight() { return mPaddingRight; }
    public int getPaddingBottom() { return mPaddingBottom; }

    public void setMinimumWidth(int minWidth) { mMinWidth = minWidth; requestLayout(); }
    public void setMinimumHeight(int minHeight) { mMinHeight = minHeight; requestLayout(); }
    protected int getSuggestedMinimumWidth() { return mMinWidth; }
    protected int getSuggestedMinimumHeight() { return mMinHeight; }

    public final int getLeft() { return mLeft; }
    public final int getTop() { return mTop; }
    public final int getRight() { return mRight; }
    public final int getBottom() { return mBottom; }
    public final int getWidth() { return mRight - mLeft; }
    public final int getHeight() { return mBottom - mTop; }
    public final int getMeasuredWidth() { return mMeasuredWidth; }
    public final int getMeasuredHeight() { return mMeasuredHeight; }

    // ---------------------------------------------------------------- measure

    public final void measure(int widthMeasureSpec, int heightMeasureSpec) {
        onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                getDefaultSize(getSuggestedMinimumHeight(), heightMeasureSpec));
    }

    protected final void setMeasuredDimension(int measuredWidth, int measuredHeight) {
        mMeasuredWidth = measuredWidth;
        mMeasuredHeight = measuredHeight;
    }

    public static int getDefaultSize(int size, int measureSpec) {
        int specMode = MeasureSpec.getMode(measureSpec);
        int specSize = MeasureSpec.getSize(measureSpec);
        switch (specMode) {
            case MeasureSpec.AT_MOST:
            case MeasureSpec.EXACTLY:
                return specSize;
            case MeasureSpec.UNSPECIFIED:
            default:
                return size;
        }
    }

    /** Android's resolveSize: the desired size, constrained by the spec. */
    public static int resolveSize(int size, int measureSpec) {
        int specMode = MeasureSpec.getMode(measureSpec);
        int specSize = MeasureSpec.getSize(measureSpec);
        switch (specMode) {
            case MeasureSpec.AT_MOST:
                return Math.min(size, specSize);
            case MeasureSpec.EXACTLY:
                return specSize;
            case MeasureSpec.UNSPECIFIED:
            default:
                return size;
        }
    }

    // ---------------------------------------------------------------- layout

    public void layout(int l, int t, int r, int b) {
        boolean changed = mLeft != l || mTop != t || mRight != r || mBottom != b;
        mLeft = l;
        mTop = t;
        mRight = r;
        mBottom = b;
        onLayout(changed, l, t, r, b);
    }

    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {}

    public void requestLayout() {
        if (mParent != null) {
            mParent.requestLayout();
        }
    }

    public void invalidate() {
        if (mParent != null) {
            mParent.invalidateChild(this);
        }
    }

    // ---------------------------------------------------------------- draw

    public void draw(Canvas canvas) {
        if (mBackgroundColor != 0) {
            mBackgroundPaint.setColor(mBackgroundColor);
            canvas.drawRect(0, 0, getWidth(), getHeight(), mBackgroundPaint);
        }
        onDraw(canvas);
        dispatchDraw(canvas);
    }

    protected void onDraw(Canvas canvas) {}

    protected void dispatchDraw(Canvas canvas) {}

    // ---------------------------------------------------------------- lookup

    @SuppressWarnings("unchecked")
    public final <T extends View> T findViewById(int id) {
        if (id == NO_ID) {
            return null;
        }
        return (T) findViewTraversal(id);
    }

    protected View findViewTraversal(int id) {
        return id == mId ? this : null;
    }

    @Override
    public String toString() {
        return getClass().getName() + "{id=0x" + Integer.toHexString(mId) + " " + mLeft + ","
                + mTop + "-" + mRight + "," + mBottom + "}";
    }
}
