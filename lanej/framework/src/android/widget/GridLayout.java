package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import java.util.Arrays;

/**
 * Places children in a grid of rows and columns. A child names its cell with
 * layout_row and layout_column (and spans); a child that leaves them out goes
 * in the next free cell, filling rows (orientation horizontal, the default) or
 * columns, wrapping at columnCount or rowCount, by Android's placement rule.
 *
 * Sizes: a column is as wide as its widest child (margins included); a child
 * spanning columns that do not add up to its width widens the last of them.
 * Space beyond the content goes to the columns (or rows) whose children have
 * a layout_columnWeight (layout_rowWeight), in proportion; with no weights it
 * stays empty after the last column, where Android's solver leaves an
 * inflexible grid's surplus too. Within its cell a child sits by its
 * layout_gravity: start (top) by default, FILL for a weighted child, center,
 * end, or fill. useDefaultMargins gives children with no margin of their own
 * a 4 dp margin per side. Baseline alignment places at the top, and
 * alignmentMode and the order-preserved flags are recorded only.
 */
public class GridLayout extends ViewGroup {
    public static final int HORIZONTAL = LinearLayout.HORIZONTAL;
    public static final int VERTICAL = LinearLayout.VERTICAL;
    public static final int UNDEFINED = Integer.MIN_VALUE;
    public static final int ALIGN_BOUNDS = 0;
    public static final int ALIGN_MARGINS = 1;

    private static final int DEFAULT_MARGIN_DP = 4;
    private static final int[] ATTRS = sorted(Attrs.orientation, Attrs.rowCount, Attrs.columnCount,
            Attrs.useDefaultMargins, Attrs.alignmentMode, Attrs.rowOrderPreserved, Attrs.columnOrderPreserved);
    private static final int[] LP_ATTRS = sorted(Attrs.layout_row, Attrs.layout_rowSpan, Attrs.layout_rowWeight,
            Attrs.layout_column, Attrs.layout_columnSpan, Attrs.layout_columnWeight, Attrs.layout_gravity);

    // Alignment kinds.
    private static final int K_UNDEFINED = 0;
    private static final int K_START = 1;
    private static final int K_END = 2;
    private static final int K_CENTER = 3;
    private static final int K_BASELINE = 4;
    private static final int K_FILL = 5;

    /** Where a child sits in its cell along one axis. */
    public abstract static class Alignment {
        final int kind;

        Alignment(int kind) {
            this.kind = kind;
        }
    }

    static final Alignment UNDEFINED_ALIGNMENT = new Alignment(K_UNDEFINED) {};
    public static final Alignment TOP = new Alignment(K_START) {};
    public static final Alignment BOTTOM = new Alignment(K_END) {};
    public static final Alignment START = new Alignment(K_START) {};
    public static final Alignment END = new Alignment(K_END) {};
    public static final Alignment LEFT = START;
    public static final Alignment RIGHT = END;
    public static final Alignment CENTER = new Alignment(K_CENTER) {};
    public static final Alignment BASELINE = new Alignment(K_BASELINE) {};
    public static final Alignment FILL = new Alignment(K_FILL) {};

    /** A child's cells along one axis: a start (or UNDEFINED), a span, an alignment and a weight. */
    public static class Spec {
        static final Spec UNDEFINED_SPEC = spec(UNDEFINED);
        final boolean startDefined;
        final int start;
        final int size;
        final Alignment alignment;
        final float weight;

        Spec(boolean startDefined, int start, int size, Alignment alignment, float weight) {
            this.startDefined = startDefined;
            this.start = start;
            this.size = size;
            this.alignment = alignment;
            this.weight = weight;
        }

        Spec withAlignment(Alignment a) {
            return new Spec(startDefined, start, size, a, weight);
        }

        /** As on Android: an alignment given wins; otherwise a weighted spec fills and others start. */
        int kind() {
            if (alignment != UNDEFINED_ALIGNMENT) return alignment.kind;
            return weight == 0 ? K_START : K_FILL;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Spec)) return false;
            Spec s = (Spec) o;
            return start == s.start && size == s.size && alignment == s.alignment && weight == s.weight;
        }

        @Override
        public int hashCode() {
            return (31 * start + size) * 31 + alignment.kind;
        }
    }

    public static Spec spec(int start, int size, Alignment alignment, float weight) {
        if (size < 1) throw new IllegalArgumentException("span must be >= 1");
        return new Spec(start != UNDEFINED, start, size, alignment, weight);
    }

    public static Spec spec(int start, Alignment alignment, float weight) { return spec(start, 1, alignment, weight); }
    public static Spec spec(int start, int size, float weight) { return spec(start, size, UNDEFINED_ALIGNMENT, weight); }
    public static Spec spec(int start, float weight) { return spec(start, 1, weight); }
    public static Spec spec(int start, int size, Alignment alignment) { return spec(start, size, alignment, 0f); }
    public static Spec spec(int start, Alignment alignment) { return spec(start, 1, alignment); }
    public static Spec spec(int start, int size) { return spec(start, size, UNDEFINED_ALIGNMENT); }
    public static Spec spec(int start) { return spec(start, 1); }

    /** GridLayout's per-child parameters: the row and column specs, and margins. */
    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        public Spec rowSpec = Spec.UNDEFINED_SPEC;
        public Spec columnSpec = Spec.UNDEFINED_SPEC;
        // Set by placement: the cells the child occupies.
        int row;
        int column;
        int rowSpan = 1;
        int columnSpan = 1;

        public LayoutParams(Spec rowSpec, Spec columnSpec) {
            super(WRAP_CONTENT, WRAP_CONTENT);
            this.rowSpec = rowSpec;
            this.columnSpec = columnSpec;
        }

        public LayoutParams() {
            this(Spec.UNDEFINED_SPEC, Spec.UNDEFINED_SPEC);
        }

        public LayoutParams(ViewGroup.LayoutParams params) {
            super(params);
        }

        public LayoutParams(MarginLayoutParams params) {
            super(params);
        }

        public LayoutParams(LayoutParams source) {
            super(source);
            rowSpec = source.rowSpec;
            columnSpec = source.columnSpec;
        }

        public LayoutParams(Context context, AttributeSet attrs) {
            super(context, attrs);
            TypedArray a = context.obtainStyledAttributes(attrs, LP_ATTRS);
            int gravity = a.getIntAttr(Attrs.layout_gravity, Gravity.NO_GRAVITY);
            int column = a.getIntAttr(Attrs.layout_column, UNDEFINED);
            int columnSpan = a.getIntAttr(Attrs.layout_columnSpan, 1);
            float columnWeight = a.getFloatAttr(Attrs.layout_columnWeight, 0f);
            columnSpec = spec(column, columnSpan, alignmentFor(gravity, true), columnWeight);
            int row = a.getIntAttr(Attrs.layout_row, UNDEFINED);
            int rowSpan = a.getIntAttr(Attrs.layout_rowSpan, 1);
            float rowWeight = a.getFloatAttr(Attrs.layout_rowWeight, 0f);
            rowSpec = spec(row, rowSpan, alignmentFor(gravity, false), rowWeight);
            a.recycle();
        }

        /** Sets both specs' alignments from a Gravity value. */
        public void setGravity(int gravity) {
            rowSpec = rowSpec.withAlignment(alignmentFor(gravity, false));
            columnSpec = columnSpec.withAlignment(alignmentFor(gravity, true));
        }
    }

    static Alignment alignmentFor(int gravity, boolean horizontal) {
        int g = Gravity.getAbsoluteGravity(gravity, View.LAYOUT_DIRECTION_LTR);
        int mask = horizontal ? Gravity.HORIZONTAL_GRAVITY_MASK : Gravity.VERTICAL_GRAVITY_MASK;
        int shift = horizontal ? Gravity.AXIS_X_SHIFT : Gravity.AXIS_Y_SHIFT;
        switch ((g & mask) >> shift) {
            case Gravity.AXIS_SPECIFIED | Gravity.AXIS_PULL_BEFORE:
                return horizontal ? START : TOP;
            case Gravity.AXIS_SPECIFIED | Gravity.AXIS_PULL_AFTER:
                return horizontal ? END : BOTTOM;
            case Gravity.AXIS_SPECIFIED | Gravity.AXIS_PULL_BEFORE | Gravity.AXIS_PULL_AFTER:
                return FILL;
            case Gravity.AXIS_SPECIFIED:
                return CENTER;
            default:
                return UNDEFINED_ALIGNMENT;
        }
    }

    private int mOrientation = HORIZONTAL;
    private int mRowCount = UNDEFINED;
    private int mColumnCount = UNDEFINED;
    private boolean mUseDefaultMargins;
    private int mAlignmentMode = ALIGN_MARGINS;
    private boolean mRowOrderPreserved = true;
    private boolean mColumnOrderPreserved = true;
    // From the last measure: column lefts and row tops (relative to the padding), N + 1 entries each.
    private int[] mColumnEdges = new int[1];
    private int[] mRowEdges = new int[1];

    public GridLayout(Context context) {
        this(context, null);
    }

    public GridLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public GridLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public GridLayout(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mOrientation = a.getIntAttr(Attrs.orientation, HORIZONTAL) == VERTICAL ? VERTICAL : HORIZONTAL;
        mRowCount = a.getIntAttr(Attrs.rowCount, UNDEFINED);
        mColumnCount = a.getIntAttr(Attrs.columnCount, UNDEFINED);
        mUseDefaultMargins = a.getBooleanAttr(Attrs.useDefaultMargins, false);
        mAlignmentMode = a.getIntAttr(Attrs.alignmentMode, ALIGN_MARGINS);
        mRowOrderPreserved = a.getBooleanAttr(Attrs.rowOrderPreserved, true);
        mColumnOrderPreserved = a.getBooleanAttr(Attrs.columnOrderPreserved, true);
        a.recycle();
    }

    // ---------------------------------------------------------------- properties

    public int getOrientation() { return mOrientation; }

    public void setOrientation(int orientation) {
        if (mOrientation == orientation) return;
        mOrientation = orientation;
        requestLayout();
    }

    public int getRowCount() { return Math.max(mRowCount == UNDEFINED ? 0 : mRowCount, mRowEdges.length - 1); }

    public void setRowCount(int rowCount) {
        if (rowCount != UNDEFINED && rowCount < 0) throw new IllegalArgumentException("rowCount must be >= 0");
        mRowCount = rowCount;
        requestLayout();
    }

    public int getColumnCount() {
        return Math.max(mColumnCount == UNDEFINED ? 0 : mColumnCount, mColumnEdges.length - 1);
    }

    public void setColumnCount(int columnCount) {
        if (columnCount != UNDEFINED && columnCount < 0) throw new IllegalArgumentException("columnCount must be >= 0");
        mColumnCount = columnCount;
        requestLayout();
    }

    public boolean getUseDefaultMargins() { return mUseDefaultMargins; }

    public void setUseDefaultMargins(boolean useDefaultMargins) {
        mUseDefaultMargins = useDefaultMargins;
        requestLayout();
    }

    public int getAlignmentMode() { return mAlignmentMode; }
    public void setAlignmentMode(int alignmentMode) { mAlignmentMode = alignmentMode; requestLayout(); }
    public boolean isRowOrderPreserved() { return mRowOrderPreserved; }
    public void setRowOrderPreserved(boolean preserved) { mRowOrderPreserved = preserved; requestLayout(); }
    public boolean isColumnOrderPreserved() { return mColumnOrderPreserved; }
    public void setColumnOrderPreserved(boolean preserved) { mColumnOrderPreserved = preserved; requestLayout(); }

    // ---------------------------------------------------------------- layout params

    @Override
    protected LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams();
    }

    @Override
    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new LayoutParams(getContext(), attrs);
    }

    @Override
    protected LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) {
        if (p instanceof LayoutParams) return new LayoutParams((LayoutParams) p);
        if (p instanceof MarginLayoutParams) return new LayoutParams((MarginLayoutParams) p);
        return new LayoutParams(p);
    }

    @Override
    protected boolean checkLayoutParams(ViewGroup.LayoutParams p) {
        return p instanceof LayoutParams;
    }

    // ---------------------------------------------------------------- placement

    /** Android's placement: explicit cells where given, otherwise the next cell that fits, wrapping at the count. */
    private void placeChildren() {
        boolean horizontal = mOrientation == HORIZONTAL;
        int definedCount = horizontal ? mColumnCount : mRowCount;
        int count = definedCount != UNDEFINED ? definedCount : 0;
        int major = 0;
        int minor = 0;
        int[] maxSizes = new int[count];
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            Spec majorSpec = horizontal ? lp.rowSpec : lp.columnSpec;
            Spec minorSpec = horizontal ? lp.columnSpec : lp.rowSpec;
            if (majorSpec.startDefined) major = majorSpec.start;
            int majorSpan = majorSpec.size;
            int minorSpan = minorSpec.size;
            if (count != 0) {
                int min = minorSpec.startDefined ? Math.min(minorSpec.start, count) : 0;
                minorSpan = Math.min(minorSpan, count - min);
            }
            if (minorSpec.startDefined) minor = minorSpec.start;
            if (count != 0) {
                if (!majorSpec.startDefined || !minorSpec.startDefined) {
                    while (!fits(maxSizes, major, minor, minor + minorSpan)) {
                        if (minorSpec.startDefined) {
                            major++;
                        } else if (minor + minorSpan <= count) {
                            minor++;
                        } else {
                            minor = 0;
                            major++;
                        }
                    }
                }
                Arrays.fill(maxSizes, Math.min(minor, count), Math.min(minor + minorSpan, count), major + majorSpan);
            }
            if (horizontal) {
                lp.row = major;
                lp.rowSpan = majorSpan;
                lp.column = minor;
                lp.columnSpan = Math.max(1, minorSpan);
            } else {
                lp.column = major;
                lp.columnSpan = majorSpan;
                lp.row = minor;
                lp.rowSpan = Math.max(1, minorSpan);
            }
            minor += minorSpan;
        }
    }

    private static boolean fits(int[] a, int value, int start, int end) {
        if (end > a.length) return false;
        for (int i = start; i < end; i++) {
            if (a[i] > value) return false;
        }
        return true;
    }

    // ---------------------------------------------------------------- measure

    private int defaultMargin() {
        return Math.round(DEFAULT_MARGIN_DP * getResources().getDisplayMetrics().density);
    }

    private int margin(int value) {
        return value == 0 && mUseDefaultMargins ? defaultMargin() : value;
    }

    private int horizontalMargins(LayoutParams lp) { return margin(lp.leftMargin) + margin(lp.rightMargin); }
    private int verticalMargins(LayoutParams lp) { return margin(lp.topMargin) + margin(lp.bottomMargin); }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        placeChildren();
        int columns = mColumnCount == UNDEFINED ? 0 : mColumnCount;
        int rows = mRowCount == UNDEFINED ? 0 : mRowCount;
        for (int i = 0; i < getChildCount(); i++) {
            LayoutParams lp = (LayoutParams) getChildAt(i).getLayoutParams();
            columns = Math.max(columns, lp.column + lp.columnSpan);
            rows = Math.max(rows, lp.row + lp.rowSpan);
        }
        int hPad = mPaddingLeft + mPaddingRight;
        int vPad = mPaddingTop + mPaddingBottom;

        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            child.measure(getChildMeasureSpec(widthMeasureSpec, hPad + horizontalMargins(lp), lp.width),
                    getChildMeasureSpec(heightMeasureSpec, vPad + verticalMargins(lp), lp.height));
        }
        int[] widths = axisSizes(columns, true);
        int width = resolveAxis(widths, widthMeasureSpec, hPad, true, getSuggestedMinimumWidth());
        mColumnEdges = edges(widths);

        // Children that fill their columns take the columns' width; text may then wrap to new heights.
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.columnSpec.kind() != K_FILL) continue;
            int cellWidth = mColumnEdges[lp.column + lp.columnSpan] - mColumnEdges[lp.column] - horizontalMargins(lp);
            child.measure(MeasureSpec.makeMeasureSpec(Math.max(0, cellWidth), MeasureSpec.EXACTLY),
                    getChildMeasureSpec(heightMeasureSpec, vPad + verticalMargins(lp), lp.height));
        }
        int[] heights = axisSizes(rows, false);
        int height = resolveAxis(heights, heightMeasureSpec, vPad, false, getSuggestedMinimumHeight());
        mRowEdges = edges(heights);

        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.rowSpec.kind() != K_FILL) continue;
            int cellHeight = mRowEdges[lp.row + lp.rowSpan] - mRowEdges[lp.row] - verticalMargins(lp);
            int cellWidth = mColumnEdges[lp.column + lp.columnSpan] - mColumnEdges[lp.column] - horizontalMargins(lp);
            int ws = lp.columnSpec.kind() == K_FILL
                    ? MeasureSpec.makeMeasureSpec(Math.max(0, cellWidth), MeasureSpec.EXACTLY)
                    : MeasureSpec.makeMeasureSpec(child.getMeasuredWidth(), MeasureSpec.EXACTLY);
            child.measure(ws, MeasureSpec.makeMeasureSpec(Math.max(0, cellHeight), MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(width, height);
    }

    /** Each column's (row's) size from its children: single spans first, then spans widen their last cell. */
    private int[] axisSizes(int n, boolean horizontal) {
        int[] sizes = new int[n];
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                int start = horizontal ? lp.column : lp.row;
                int span = horizontal ? lp.columnSpan : lp.rowSpan;
                if ((span == 1) != (pass == 0)) continue;
                int need = horizontal ? child.getMeasuredWidth() + horizontalMargins(lp)
                        : child.getMeasuredHeight() + verticalMargins(lp);
                int have = 0;
                for (int k = start; k < start + span; k++) have += sizes[k];
                if (need > have) sizes[start + span - 1] += need - have;
            }
        }
        return sizes;
    }

    /** The axis's total size for its spec; surplus space goes to the weighted columns (rows) in proportion. */
    private int resolveAxis(int[] sizes, int spec, int padding, boolean horizontal, int minimum) {
        int natural = padding;
        for (int s : sizes) natural += s;
        natural = Math.max(natural, minimum);
        int mode = MeasureSpec.getMode(spec);
        int specSize = MeasureSpec.getSize(spec);
        int total = mode == MeasureSpec.EXACTLY ? specSize : mode == MeasureSpec.AT_MOST ? Math.min(natural, specSize)
                : natural;
        int surplus = total - natural;
        if (surplus > 0) {
            float[] weights = new float[sizes.length];
            float sum = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                Spec s = horizontal ? lp.columnSpec : lp.rowSpec;
                if (s.weight <= 0) continue;
                int start = horizontal ? lp.column : lp.row;
                int span = horizontal ? lp.columnSpan : lp.rowSpan;
                for (int k = start; k < start + span; k++) weights[k] = Math.max(weights[k], s.weight / span);
            }
            for (float w : weights) sum += w;
            if (sum > 0) {
                int given = 0;
                int last = -1;
                for (int k = 0; k < sizes.length; k++) {
                    if (weights[k] <= 0) continue;
                    int share = (int) (surplus * weights[k] / sum);
                    sizes[k] += share;
                    given += share;
                    last = k;
                }
                sizes[last] += surplus - given;
            }
        }
        return total;
    }

    private static int[] edges(int[] sizes) {
        int[] e = new int[sizes.length + 1];
        for (int i = 0; i < sizes.length; i++) e[i + 1] = e[i] + sizes[i];
        return e;
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.column + lp.columnSpan >= mColumnEdges.length || lp.row + lp.rowSpan >= mRowEdges.length) {
                child.layout(0, 0, 0, 0);
                continue;
            }
            int cellLeft = mPaddingLeft + mColumnEdges[lp.column] + margin(lp.leftMargin);
            int cellRight = mPaddingLeft + mColumnEdges[lp.column + lp.columnSpan] - margin(lp.rightMargin);
            int cellTop = mPaddingTop + mRowEdges[lp.row] + margin(lp.topMargin);
            int cellBottom = mPaddingTop + mRowEdges[lp.row + lp.rowSpan] - margin(lp.bottomMargin);
            int w = child.getMeasuredWidth();
            int h = child.getMeasuredHeight();
            int x = place(lp.columnSpec.kind(), cellLeft, cellRight, w);
            int y = place(lp.rowSpec.kind(), cellTop, cellBottom, h);
            if (lp.columnSpec.kind() == K_FILL) w = Math.max(0, cellRight - cellLeft);
            if (lp.rowSpec.kind() == K_FILL) h = Math.max(0, cellBottom - cellTop);
            child.layout(x, y, x + w, y + h);
        }
    }

    private static int place(int kind, int start, int end, int size) {
        switch (kind) {
            case K_END: return end - size;
            case K_CENTER: return start + (end - start - size) / 2;
            default: return start;
        }
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return GridLayout.class.getName();
    }
}
