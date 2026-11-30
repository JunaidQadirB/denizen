package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;

/**
 * Adapter items in rows of equal-width columns, scrolled vertically. The
 * column count is fixed or, with auto_fit, as many columnWidth columns as fit;
 * the stretch mode hands the width left over to the columns or the spacing, as
 * on Android. Each row is as tall as its tallest item; an item narrower than
 * its column is placed by the grid's gravity.
 */
public class GridView extends AbsListView {
    public static final int NO_STRETCH = 0;
    public static final int STRETCH_SPACING = 1;
    public static final int STRETCH_COLUMN_WIDTH = 2;
    public static final int STRETCH_SPACING_UNIFORM = 3;
    public static final int AUTO_FIT = -1;

    private static final int[] ATTRS = sortedAttrs(Attrs.numColumns, Attrs.columnWidth, Attrs.horizontalSpacing,
            Attrs.verticalSpacing, Attrs.stretchMode, Attrs.gravity);

    private int mRequestedNumColumns = 1;
    private int mNumColumns = 1;
    private int mRequestedColumnWidth;
    private int mColumnWidth;
    private int mRequestedHorizontalSpacing;
    private int mHorizontalSpacing;
    private int mVerticalSpacing;
    private int mStretchMode = STRETCH_COLUMN_WIDTH;
    private int mGravity = Gravity.START;

    public GridView(Context context) {
        this(context, null);
    }

    public GridView(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.gridViewStyle);
    }

    public GridView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public GridView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        setHorizontalSpacing(a.getDimensionPixelOffset(at(Attrs.horizontalSpacing), 0));
        setVerticalSpacing(a.getDimensionPixelOffset(at(Attrs.verticalSpacing), 0));
        setStretchMode(a.getInt(at(Attrs.stretchMode), STRETCH_COLUMN_WIDTH));
        int columnWidth = a.getDimensionPixelOffset(at(Attrs.columnWidth), -1);
        if (columnWidth > 0) setColumnWidth(columnWidth);
        setNumColumns(a.getInt(at(Attrs.numColumns), 1));
        int gravity = a.getInt(at(Attrs.gravity), -1);
        if (gravity >= 0) setGravity(gravity);
        a.recycle();
    }

    private static int at(int attr) {
        return java.util.Arrays.binarySearch(ATTRS, attr);
    }

    // ---------------------------------------------------------------- properties

    public void setNumColumns(int numColumns) {
        if (numColumns == mRequestedNumColumns) return;
        mRequestedNumColumns = numColumns;
        requestLayout();
    }

    /** The columns of the last layout (the requested count until then; AUTO_FIT before the first measure). */
    public int getNumColumns() { return mNumColumns; }

    public void setColumnWidth(int columnWidth) {
        if (columnWidth == mRequestedColumnWidth) return;
        mRequestedColumnWidth = columnWidth;
        requestLayout();
    }

    public int getColumnWidth() { return mColumnWidth; }
    public int getRequestedColumnWidth() { return mRequestedColumnWidth; }

    public void setHorizontalSpacing(int horizontalSpacing) {
        if (horizontalSpacing == mRequestedHorizontalSpacing) return;
        mRequestedHorizontalSpacing = horizontalSpacing;
        requestLayout();
    }

    public int getHorizontalSpacing() { return mHorizontalSpacing; }
    public int getRequestedHorizontalSpacing() { return mRequestedHorizontalSpacing; }

    public void setVerticalSpacing(int verticalSpacing) {
        if (verticalSpacing == mVerticalSpacing) return;
        mVerticalSpacing = verticalSpacing;
        requestLayout();
    }

    public int getVerticalSpacing() { return mVerticalSpacing; }

    public void setStretchMode(int stretchMode) {
        if (stretchMode == mStretchMode) return;
        mStretchMode = stretchMode;
        requestLayout();
    }

    public int getStretchMode() { return mStretchMode; }

    public void setGravity(int gravity) {
        if (mGravity == gravity) return;
        mGravity = gravity;
        requestLayout();
    }

    public int getGravity() { return mGravity; }

    @Override
    public void setAdapter(ListAdapter adapter) {
        super.setAdapter(adapter);
    }

    @Override
    public ListAdapter getAdapter() {
        return mAdapter;
    }

    // ---------------------------------------------------------------- columns

    /** Android's determineColumns: the column count, width and spacing for availableSpace pixels. */
    private void determineColumns(int availableSpace) {
        int spacing = mRequestedHorizontalSpacing;
        int requestedWidth = mRequestedColumnWidth;
        if (mRequestedNumColumns == AUTO_FIT) {
            mNumColumns = requestedWidth > 0 ? (availableSpace + spacing) / (requestedWidth + spacing) : 2;
        } else {
            mNumColumns = mRequestedNumColumns;
        }
        if (mNumColumns <= 0) mNumColumns = 1;
        if (mStretchMode == NO_STRETCH) {
            mColumnWidth = requestedWidth;
            mHorizontalSpacing = spacing;
            return;
        }
        int leftOver = availableSpace - mNumColumns * requestedWidth - (mNumColumns - 1) * spacing;
        switch (mStretchMode) {
            case STRETCH_SPACING:
                mColumnWidth = requestedWidth;
                mHorizontalSpacing = spacing + (mNumColumns > 1 ? leftOver / (mNumColumns - 1) : leftOver);
                break;
            case STRETCH_SPACING_UNIFORM:
                mColumnWidth = requestedWidth;
                mHorizontalSpacing = spacing + (mNumColumns > 1 ? leftOver / (mNumColumns + 1) : leftOver);
                break;
            case STRETCH_COLUMN_WIDTH:
            default:
                mColumnWidth = requestedWidth + leftOver / mNumColumns;
                mHorizontalSpacing = spacing;
                break;
        }
    }

    @Override
    int rowSize() {
        return mNumColumns;
    }

    @Override
    int itemGap() {
        return mVerticalSpacing;
    }

    private void measureItem(View child) {
        ViewGroup.LayoutParams lp = child.getLayoutParams();
        int lpw = lp == null ? ViewGroup.LayoutParams.MATCH_PARENT : lp.width;
        int lph = lp == null ? ViewGroup.LayoutParams.WRAP_CONTENT : lp.height;
        int ws = getChildMeasureSpec(MeasureSpec.makeMeasureSpec(Math.max(0, mColumnWidth), MeasureSpec.EXACTLY), 0, lpw);
        int hs = getChildMeasureSpec(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), 0, lph);
        child.measure(ws, hs);
    }

    @Override
    int itemHeight(int position) {
        int h = 0;
        int end = Math.min(mItemCount, position + mNumColumns);
        for (int p = position; p < end; p++) {
            View v = obtainView(p);
            measureItem(v);
            h = Math.max(h, v.getMeasuredHeight());
            recycle(v);
        }
        return h;
    }

    // ---------------------------------------------------------------- measure and layout

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int heightSize = MeasureSpec.getSize(heightMeasureSpec);
        if (widthMode == MeasureSpec.UNSPECIFIED) {
            widthSize = mPaddingLeft + mPaddingRight + Math.max(0, mRequestedColumnWidth);
        }
        determineColumns(Math.max(0, widthSize - mPaddingLeft - mPaddingRight));
        int childHeight = 0;
        if (mItemCount > 0 && heightMode == MeasureSpec.UNSPECIFIED) {
            childHeight = itemHeight(0);
        }
        if (heightMode == MeasureSpec.UNSPECIFIED) {
            heightSize = mPaddingTop + mPaddingBottom + childHeight;
        } else if (heightMode == MeasureSpec.AT_MOST) {
            heightSize = measureRows(heightSize);
        }
        if (widthMode == MeasureSpec.AT_MOST && mRequestedNumColumns != AUTO_FIT) {
            int used = mNumColumns * mColumnWidth + (mNumColumns - 1) * mHorizontalSpacing
                    + mPaddingLeft + mPaddingRight;
            if (used > widthSize) widthSize |= MEASURED_STATE_TOO_SMALL;
        }
        setMeasuredDimension(widthSize, heightSize);
    }

    /** Rows stacked until maxHeight, as Android's GridView measures a wrap_content height. */
    private int measureRows(int maxHeight) {
        int total = mPaddingTop + mPaddingBottom;
        for (int p = 0; p < mItemCount; p += mNumColumns) {
            total += itemHeight(p);
            if (p + mNumColumns < mItemCount) total += mVerticalSpacing;
            if (total >= maxHeight) return maxHeight;
        }
        return total;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        layoutChildren();
    }

    /** The left edge of column 0, after the stretch mode's and the gravity's offsets. */
    private int firstColumnLeft() {
        int left = mPaddingLeft;
        if (mStretchMode == STRETCH_SPACING_UNIFORM) return left + mHorizontalSpacing;
        if (mStretchMode == NO_STRETCH) {
            int space = getWidth() - mPaddingLeft - mPaddingRight;
            int used = mNumColumns * mColumnWidth + (mNumColumns - 1) * mHorizontalSpacing;
            int h = Gravity.getAbsoluteGravity(mGravity, getLayoutDirection()) & Gravity.HORIZONTAL_GRAVITY_MASK;
            if (h == Gravity.CENTER_HORIZONTAL) left += (space - used) / 2;
            else if (h == Gravity.RIGHT) left += space - used;
        }
        return left;
    }

    /** Lays out the rows that fit, from the first visible row and its top offset. */
    protected void layoutChildren() {
        scrapAll();
        if (mAdapter == null || mItemCount == 0) return;
        if (mFirstPosition >= mItemCount) {
            mFirstPosition = mItemCount - 1;
            mFirstTop = 0;
        }
        clampToEnd();
        int bottomEdge = getHeight() - mPaddingBottom;
        int top = mPaddingTop + mFirstTop;
        int left0 = firstColumnLeft();
        int h = Gravity.getAbsoluteGravity(mGravity, getLayoutDirection()) & Gravity.HORIZONTAL_GRAVITY_MASK;
        for (int row = mFirstPosition; row < mItemCount && top < bottomEdge; row += mNumColumns) {
            int rowHeight = 0;
            int end = Math.min(mItemCount, row + mNumColumns);
            for (int p = row; p < end; p++) {
                View child = obtainView(p);
                measureItem(child);
                addViewInLayout(child, -1, child.getLayoutParams(), true);
                int w = child.getMeasuredWidth();
                int ch = child.getMeasuredHeight();
                int x = left0 + (p - row) * (mColumnWidth + mHorizontalSpacing);
                if (h == Gravity.CENTER_HORIZONTAL) x += (mColumnWidth - w) / 2;
                else if (h == Gravity.RIGHT) x += mColumnWidth - w;
                child.layout(x, top, x + w, top + ch);
                applyChecked(child, p);
                rowHeight = Math.max(rowHeight, ch);
            }
            top += rowHeight + mVerticalSpacing;
        }
    }

    @Override
    int positionAt(float x, float y) {
        return pointToPosition((int) x, (int) y);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return GridView.class.getName();
    }
}
