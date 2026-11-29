package android.view;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.util.TypedValue;
import java.util.ArrayList;
import java.util.List;

/** A View that contains other Views, with Android's child-measure rules. */
public abstract class ViewGroup extends View implements ViewParent {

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
            this(WRAP_CONTENT, WRAP_CONTENT);
            if (attrs instanceof XmlResourceParser) {
                Resources res = c.getResources();
                width = sizeAttr(res, (XmlResourceParser) attrs, Attrs.LAYOUT_WIDTH, WRAP_CONTENT);
                height = sizeAttr(res, (XmlResourceParser) attrs, Attrs.LAYOUT_HEIGHT, WRAP_CONTENT);
            }
        }

        /** layout_width/height: match_parent/wrap_content (ints) or a dimension. */
        static int sizeAttr(Resources res, XmlResourceParser attrs, int attr, int defaultValue) {
            TypedValue v = new TypedValue();
            if (!res.resolveAttribute(attrs, attr, v)) {
                return defaultValue;
            }
            if (v.type == TypedValue.TYPE_DIMENSION) {
                return TypedValue.complexToDimensionPixelSize(v.data, res.getDisplayMetrics());
            }
            if (v.type >= TypedValue.TYPE_FIRST_INT && v.type <= TypedValue.TYPE_LAST_INT) {
                return v.data;
            }
            return defaultValue;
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

        public MarginLayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            if (attrs instanceof XmlResourceParser) {
                int m = View.dimensionAttr(c.getResources(), (XmlResourceParser) attrs,
                        Attrs.LAYOUT_MARGIN, 0);
                setMargins(m, m, m, m);
            }
        }

        public void setMargins(int left, int top, int right, int bottom) {
            leftMargin = left;
            topMargin = top;
            rightMargin = right;
            bottomMargin = bottom;
        }
    }

    private final List<View> mChildren = new ArrayList<>();

    public ViewGroup(Context context) {
        super(context);
    }

    public ViewGroup(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public int getChildCount() { return mChildren.size(); }

    public View getChildAt(int index) {
        return index >= 0 && index < mChildren.size() ? mChildren.get(index) : null;
    }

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
            throw new IllegalStateException("The specified child already has a parent.");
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
        requestLayout();
        invalidate();
    }

    public void removeView(View child) {
        if (mChildren.remove(child)) {
            child.mParent = null;
            requestLayout();
            invalidate();
        }
    }

    public void removeAllViews() {
        for (View child : mChildren) {
            child.mParent = null;
        }
        mChildren.clear();
        requestLayout();
        invalidate();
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

    // ---------------------------------------------------------------- ViewParent

    @Override
    public void requestLayout() {
        super.requestLayout();
    }

    @Override
    public void invalidateChild(View child) {
        invalidate();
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
            canvas.translate(child.getLeft(), child.getTop());
            canvas.clipRect(0, 0, child.getWidth(), child.getHeight());
            child.draw(canvas);
            canvas.restore();
        }
    }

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
}
