package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.util.SparseBooleanArray;
import android.view.View;
import android.view.ViewGroup;

/**
 * Rows of cells in shared columns: each column is as wide as its widest
 * single-span cell. Stretchable columns share leftover width, shrinkable ones
 * give up width when the table is too wide, and collapsed ones are hidden.
 * Children that are not TableRows span the whole width.
 */
public class TableLayout extends LinearLayout {
    private static final int[] ATTRS = View.sorted(Attrs.stretchColumns, Attrs.shrinkColumns, Attrs.collapseColumns);

    /** A row's parameters: always as wide as the table. */
    public static class LayoutParams extends LinearLayout.LayoutParams {
        public LayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            width = MATCH_PARENT;
        }

        public LayoutParams(int w, int h) { super(MATCH_PARENT, h); }
        public LayoutParams(int w, int h, float initWeight) { super(MATCH_PARENT, h, initWeight); }
        public LayoutParams() { super(MATCH_PARENT, WRAP_CONTENT); }

        public LayoutParams(ViewGroup.LayoutParams p) {
            super(p);
            width = MATCH_PARENT;
        }
    }

    private SparseBooleanArray mStretchable = new SparseBooleanArray();
    private SparseBooleanArray mShrinkable = new SparseBooleanArray();
    private SparseBooleanArray mCollapsed = new SparseBooleanArray();
    private boolean mStretchAll;
    private boolean mShrinkAll;

    public TableLayout(Context context) {
        this(context, null);
    }

    public TableLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS);
        String stretch = a.getString(java.util.Arrays.binarySearch(ATTRS, Attrs.stretchColumns));
        String shrink = a.getString(java.util.Arrays.binarySearch(ATTRS, Attrs.shrinkColumns));
        String collapse = a.getString(java.util.Arrays.binarySearch(ATTRS, Attrs.collapseColumns));
        a.recycle();
        if (stretch != null) {
            if (stretch.trim().equals("*")) mStretchAll = true;
            else mStretchable = parseColumns(stretch);
        }
        if (shrink != null) {
            if (shrink.trim().equals("*")) mShrinkAll = true;
            else mShrinkable = parseColumns(shrink);
        }
        if (collapse != null) mCollapsed = parseColumns(collapse);
    }

    /** "0,2" -> {0, 2}; entries that are not numbers are skipped, as Android does. */
    private static SparseBooleanArray parseColumns(String sequence) {
        SparseBooleanArray columns = new SparseBooleanArray();
        for (String s : sequence.split("\\s*,\\s*")) {
            try {
                int c = Integer.parseInt(s.trim());
                if (c >= 0) columns.put(c, true);
            } catch (NumberFormatException e) {
                // Android ignores malformed column numbers.
            }
        }
        return columns;
    }

    public void setStretchAllColumns(boolean stretchAllColumns) { mStretchAll = stretchAllColumns; requestLayout(); }
    public boolean isStretchAllColumns() { return mStretchAll; }
    public void setShrinkAllColumns(boolean shrinkAllColumns) { mShrinkAll = shrinkAllColumns; requestLayout(); }
    public boolean isShrinkAllColumns() { return mShrinkAll; }
    public void setColumnStretchable(int columnIndex, boolean isStretchable) { mStretchable.put(columnIndex, isStretchable); requestLayout(); }
    public boolean isColumnStretchable(int columnIndex) { return mStretchAll || mStretchable.get(columnIndex); }
    public void setColumnShrinkable(int columnIndex, boolean isShrinkable) { mShrinkable.put(columnIndex, isShrinkable); requestLayout(); }
    public boolean isColumnShrinkable(int columnIndex) { return mShrinkAll || mShrinkable.get(columnIndex); }
    public void setColumnCollapsed(int columnIndex, boolean isCollapsed) { mCollapsed.put(columnIndex, isCollapsed); requestLayout(); }
    public boolean isColumnCollapsed(int columnIndex) { return mCollapsed.get(columnIndex); }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int[] widths = new int[0];
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (!(child instanceof TableRow) || child.getVisibility() == GONE) continue;
            int[] row = ((TableRow) child).naturalColumnWidths(heightMeasureSpec);
            if (row.length > widths.length) widths = java.util.Arrays.copyOf(widths, row.length);
            for (int c = 0; c < row.length; c++) widths[c] = Math.max(widths[c], row[c]);
        }
        for (int c = 0; c < widths.length; c++) {
            if (mCollapsed.get(c)) widths[c] = 0;
        }
        int mode = MeasureSpec.getMode(widthMeasureSpec);
        if (mode != MeasureSpec.UNSPECIFIED) {
            int available = MeasureSpec.getSize(widthMeasureSpec) - mPaddingLeft - mPaddingRight;
            int total = 0;
            for (int w : widths) total += w;
            int extra = available - total;
            if (extra > 0) {
                distribute(widths, extra, true);
            } else if (extra < 0) {
                distribute(widths, extra, false);
            }
        }
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child instanceof TableRow) ((TableRow) child).setColumnsWidthConstraints(widths);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }


    /** Shares delta (positive: stretch, negative: shrink) among the eligible columns. */
    private void distribute(int[] widths, int delta, boolean stretch) {
        int count = 0;
        for (int c = 0; c < widths.length; c++) {
            if (!mCollapsed.get(c) && (stretch ? isColumnStretchable(c) : isColumnShrinkable(c))) count++;
        }
        if (count == 0) return;
        int share = delta / count;
        int rest = delta - share * count;
        for (int c = 0; c < widths.length; c++) {
            if (mCollapsed.get(c) || !(stretch ? isColumnStretchable(c) : isColumnShrinkable(c))) continue;
            int add = share;
            if (rest != 0) {
                add += Integer.signum(rest);
                rest -= Integer.signum(rest);
            }
            widths[c] = Math.max(0, widths[c] + add);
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
        return p instanceof TableLayout.LayoutParams;
    }

    @Override
    protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams();
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return TableLayout.class.getName();
    }
}
