package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;

/**
 * A horizontal row of cells. Inside a TableLayout its cells take the table's
 * column widths (a cell spanning n columns takes their sum); alone it lays out
 * as a horizontal LinearLayout.
 */
public class TableRow extends LinearLayout {
    private static final int[] LP_ATTRS = View.sorted(Attrs.layout_column, Attrs.layout_span);

    /** A cell's column and span. */
    public static class LayoutParams extends LinearLayout.LayoutParams {
        public int column = -1;
        public int span = 1;

        public LayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            TypedArray a = c.obtainStyledAttributes(attrs, LP_ATTRS);
            column = a.getIntAttr(Attrs.layout_column, -1);
            span = Math.max(1, a.getIntAttr(Attrs.layout_span, 1));
            a.recycle();
        }

        public LayoutParams(int w, int h) { super(w, h); }
        public LayoutParams(int w, int h, float initWeight) { super(w, h, initWeight); }
        public LayoutParams() { super(MATCH_PARENT, WRAP_CONTENT); }
        public LayoutParams(int column) { this(); this.column = column; }
        public LayoutParams(ViewGroup.LayoutParams p) { super(p); }
    }

    private int[] mConstrainedWidths;  // set by TableLayout: one width per column
    private int[] mCellWidths = new int[0];  // per child, from the last measure: its cell width
    private int[] mCellGaps = new int[0];  // per child: width of the columns skipped before it

    public TableRow(Context context) {
        this(context, null);
    }

    public TableRow(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
    }

    /** The number of columns this row's cells cover, counting spans and explicit columns. */
    public int getVirtualChildCount() {
        int columns = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.column > columns) columns = lp.column;
            columns += lp.span;
        }
        return columns;
    }

    /** Each cell's natural width per column (cells spanning several columns are not counted). */
    int[] naturalColumnWidths(int heightMeasureSpec) {
        int[] widths = new int[getVirtualChildCount()];
        int column = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.column > column) column = lp.column;
            int widthSpec = lp.width >= 0 ? MeasureSpec.makeMeasureSpec(lp.width, MeasureSpec.EXACTLY)
                    : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            child.measure(widthSpec, getChildMeasureSpec(heightMeasureSpec,
                    mPaddingTop + mPaddingBottom + lp.topMargin + lp.bottomMargin, lp.height));
            if (lp.span == 1) {
                widths[column] = Math.max(widths[column], child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin);
            }
            column += lp.span;
        }
        return widths;
    }

    void setColumnsWidthConstraints(int[] widths) {
        mConstrainedWidths = widths;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (mConstrainedWidths == null) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
        int count = getChildCount();
        if (mCellWidths.length < count) {
            mCellWidths = new int[count];
            mCellGaps = new int[count];
        }
        // Each cell takes its columns' widths; columns skipped by layout_column become gaps.
        int column = 0;
        int total = mPaddingLeft + mPaddingRight;
        float totalWeight = 0;
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            mCellWidths[i] = 0;
            mCellGaps[i] = 0;
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            while (column < lp.column && column < mConstrainedWidths.length) mCellGaps[i] += mConstrainedWidths[column++];
            if (lp.column > column) column = lp.column;
            for (int c = column; c < column + lp.span && c < mConstrainedWidths.length; c++) mCellWidths[i] += mConstrainedWidths[c];
            column += lp.span;
            total += mCellGaps[i] + mCellWidths[i];
            totalWeight += Math.max(0, lp.weight);
        }
        int width = resolveSize(Math.max(total, getSuggestedMinimumWidth()), widthMeasureSpec);
        // As in a horizontal LinearLayout, weighted cells share what the row has beyond (or
        // short of) its columns: cells with layout_weight in an exactly sized row fill it.
        int delta = width - total;
        if (delta != 0 && totalWeight > 0) {
            float weightLeft = getWeightSum() > 0 ? getWeightSum() : totalWeight;
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                float weight = ((LayoutParams) child.getLayoutParams()).weight;
                if (weight <= 0) continue;
                int share = (int) (weight * delta / weightLeft);
                weightLeft -= weight;
                delta -= share;
                mCellWidths[i] = Math.max(0, mCellWidths[i] + share);
            }
        }
        int maxHeight = 0;
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int childWidth = Math.max(0, mCellWidths[i] - lp.leftMargin - lp.rightMargin);
            child.measure(MeasureSpec.makeMeasureSpec(childWidth, MeasureSpec.EXACTLY),
                    getChildMeasureSpec(heightMeasureSpec, mPaddingTop + mPaddingBottom + lp.topMargin + lp.bottomMargin,
                            lp.height));
            maxHeight = Math.max(maxHeight, child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
        }
        int height = maxHeight + mPaddingTop + mPaddingBottom;
        setMeasuredDimension(width, resolveSize(Math.max(height, getSuggestedMinimumHeight()), heightMeasureSpec));
        // Cells as tall as the row, so their gravity and backgrounds fill it.
        int rowInner = getMeasuredHeight() - mPaddingTop - mPaddingBottom;
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.height == ViewGroup.LayoutParams.MATCH_PARENT) {
                child.measure(MeasureSpec.makeMeasureSpec(child.getMeasuredWidth(), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(Math.max(0, rowInner - lp.topMargin - lp.bottomMargin), MeasureSpec.EXACTLY));
            }
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (mConstrainedWidths == null) {
            super.onLayout(changed, l, t, r, b);
            return;
        }
        int x = mPaddingLeft;
        int inner = b - t - mPaddingTop - mPaddingBottom;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            x += mCellGaps[i];
            int cellWidth = mCellWidths[i];
            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();
            int gravity = lp.gravity < 0 ? Gravity.TOP | Gravity.START : lp.gravity;
            int left = x + lp.leftMargin + Gravity.offsetX(gravity, cellWidth - lp.leftMargin - lp.rightMargin, cw);
            int top = mPaddingTop + lp.topMargin + Gravity.offsetY(gravity, inner - lp.topMargin - lp.bottomMargin, ch);
            child.layout(left, top, left + cw, top + ch);
            x += cellWidth;
        }
    }

    @Override
    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new LayoutParams(getContext(), attrs);
    }

    @Override
    protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) {
        return new LayoutParams(p);
    }

    @Override
    protected boolean checkLayoutParams(ViewGroup.LayoutParams p) {
        return p instanceof TableRow.LayoutParams;
    }

    @Override
    protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams();
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return TableRow.class.getName();
    }
}
