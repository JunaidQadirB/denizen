package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;

/**
 * Stacks children vertically or horizontally, honouring layout_width/height,
 * margins and padding. layout_weight and gravity are not applied yet (lane J3).
 */
public class LinearLayout extends ViewGroup {
    public static final int HORIZONTAL = 0;
    public static final int VERTICAL = 1;

    /** LinearLayout's per-child parameters. */
    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        public float weight;

        public LayoutParams(int width, int height) {
            super(width, height);
        }

        public LayoutParams(int width, int height, float weight) {
            super(width, height);
            this.weight = weight;
        }

        public LayoutParams(ViewGroup.LayoutParams source) {
            super(source);
        }

        public LayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
        }
    }

    private int mOrientation = HORIZONTAL;

    public LinearLayout(Context context) {
        super(context);
    }

    public LinearLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        if (attrs instanceof XmlResourceParser) {
            Resources res = context.getResources();
            TypedValue v = new TypedValue();
            if (res.resolveAttribute((XmlResourceParser) attrs, Attrs.ORIENTATION, v)
                    && v.type >= TypedValue.TYPE_FIRST_INT && v.type <= TypedValue.TYPE_LAST_INT) {
                mOrientation = v.data == VERTICAL ? VERTICAL : HORIZONTAL;
            }
        }
    }

    public void setOrientation(int orientation) {
        if (orientation != HORIZONTAL && orientation != VERTICAL) {
            throw new IllegalArgumentException("Orientation must be HORIZONTAL or VERTICAL");
        }
        mOrientation = orientation;
        requestLayout();
    }

    public int getOrientation() { return mOrientation; }

    @Override
    protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return mOrientation == VERTICAL
                ? new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                : new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    @Override
    public ViewGroup.LayoutParams generateLayoutParams(AttributeSet attrs) {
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
        boolean vertical = mOrientation == VERTICAL;
        int used = 0;   // along the orientation
        int across = 0; // largest child across it
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (vertical) {
                measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, used);
                used += child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin;
                across = Math.max(across, child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin);
            } else {
                measureChildWithMargins(child, widthMeasureSpec, used, heightMeasureSpec, 0);
                used += child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
                across = Math.max(across, child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
            }
        }
        int hPad = mPaddingLeft + mPaddingRight;
        int vPad = mPaddingTop + mPaddingBottom;
        int width = vertical ? across + hPad : used + hPad;
        int height = vertical ? used + vPad : across + vPad;
        setMeasuredDimension(resolveSize(Math.max(width, getSuggestedMinimumWidth()), widthMeasureSpec),
                resolveSize(Math.max(height, getSuggestedMinimumHeight()), heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        boolean vertical = mOrientation == VERTICAL;
        int x = mPaddingLeft;
        int y = mPaddingTop;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();
            int cl = x + lp.leftMargin;
            int ct = y + lp.topMargin;
            child.layout(cl, ct, cl + cw, ct + ch);
            if (vertical) {
                y = ct + ch + lp.bottomMargin;
            } else {
                x = cl + cw + lp.rightMargin;
            }
        }
    }
}
