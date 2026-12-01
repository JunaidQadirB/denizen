package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A vertical list of adapter items separated by dividers. Header and footer
 * views are extra rows before and after the adapter's items.
 */
public class ListView extends AbsListView {
    private static final int[] ATTRS = sortedAttrs(Attrs.divider, Attrs.dividerHeight, Attrs.entries);
    private static final int SIMPLE_LIST_ITEM_1 = 0x01090003;  // android.R.layout.simple_list_item_1

    /** A header or footer row. */
    public class FixedViewInfo {
        public View view;
        public Object data;
        public boolean isSelectable;
    }

    private Drawable mDivider;
    private int mDividerHeight;
    private final List<FixedViewInfo> mHeaders = new ArrayList<>();
    private final List<FixedViewInfo> mFooters = new ArrayList<>();
    private ListAdapter mUserAdapter;
    private boolean mHeaderDividers = true;
    private boolean mFooterDividers = true;

    public ListView(Context context) {
        this(context, null);
    }

    public ListView(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.listViewStyle);
    }

    public ListView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public ListView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        CharSequence[] entries = a.getTextArray(at(Attrs.entries));
        if (entries != null) {
            setAdapter(new ArrayAdapter<>(context, SIMPLE_LIST_ITEM_1, entries));
        }
        Drawable d = a.getDrawable(at(Attrs.divider));
        if (d != null) setDivider(d);
        int h = a.getDimensionPixelSize(at(Attrs.dividerHeight), 0);
        if (h != 0) setDividerHeight(h);
        a.recycle();
    }

    private static int at(int attr) {
        return Arrays.binarySearch(ATTRS, attr);
    }

    // ---------------------------------------------------------------- adapter, headers and footers

    @Override
    public void setAdapter(ListAdapter adapter) {
        mUserAdapter = adapter;
        super.setAdapter(mHeaders.isEmpty() && mFooters.isEmpty() || adapter == null ? adapter
                : new HeaderViewListAdapter(mHeaders, mFooters, adapter));
    }

    @Override
    public ListAdapter getAdapter() {
        return mAdapter;
    }

    public void addHeaderView(View v) { addHeaderView(v, null, true); }

    public void addHeaderView(View v, Object data, boolean isSelectable) {
        FixedViewInfo info = new FixedViewInfo();
        info.view = v;
        info.data = data;
        info.isSelectable = isSelectable;
        mHeaders.add(info);
        if (mUserAdapter != null) setAdapter(mUserAdapter);
    }

    public void addFooterView(View v) { addFooterView(v, null, true); }

    public void addFooterView(View v, Object data, boolean isSelectable) {
        FixedViewInfo info = new FixedViewInfo();
        info.view = v;
        info.data = data;
        info.isSelectable = isSelectable;
        mFooters.add(info);
        if (mUserAdapter != null) setAdapter(mUserAdapter);
    }

    public boolean removeHeaderView(View v) { return removeFixed(mHeaders, v); }
    public boolean removeFooterView(View v) { return removeFixed(mFooters, v); }

    private boolean removeFixed(List<FixedViewInfo> list, View v) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).view == v) {
                list.remove(i);
                setAdapter(mUserAdapter);
                return true;
            }
        }
        return false;
    }

    public int getHeaderViewsCount() { return mHeaders.size(); }
    public int getFooterViewsCount() { return mFooters.size(); }
    public void setHeaderDividersEnabled(boolean enabled) { mHeaderDividers = enabled; invalidate(); }
    public void setFooterDividersEnabled(boolean enabled) { mFooterDividers = enabled; invalidate(); }
    public boolean areHeaderDividersEnabled() { return mHeaderDividers; }
    public boolean areFooterDividersEnabled() { return mFooterDividers; }

    // ---------------------------------------------------------------- dividers

    public Drawable getDivider() { return mDivider; }

    public void setDivider(Drawable divider) {
        mDivider = divider;
        mDividerHeight = divider == null ? 0 : Math.max(0, divider.getIntrinsicHeight());
        requestLayout();
        invalidate();
    }

    public int getDividerHeight() { return mDividerHeight; }

    private boolean mItemsCanFocus;

    /** Whether focusable views inside rows take focus: kept and reported, not yet applied to focus. */
    public void setItemsCanFocus(boolean itemsCanFocus) { mItemsCanFocus = itemsCanFocus; }
    public boolean getItemsCanFocus() { return mItemsCanFocus; }

    public void setDividerHeight(int height) {
        mDividerHeight = height;
        requestLayout();
        invalidate();
    }

    @Override
    int itemGap() {
        return mDivider == null ? 0 : mDividerHeight;
    }

    // ---------------------------------------------------------------- measure and layout

    private int childWidthSpec() {
        return MeasureSpec.makeMeasureSpec(Math.max(0, getMeasuredWidth() - mPaddingLeft - mPaddingRight),
                MeasureSpec.EXACTLY);
    }

    private void measureItem(View child, int widthSpec) {
        ViewGroup.LayoutParams lp = child.getLayoutParams();
        int hSpec = lp != null && lp.height > 0 ? MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY)
                : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        child.measure(widthSpec, hSpec);
    }

    @Override
    int itemHeight(int position) {
        View v = obtainView(position);
        measureItem(v, childWidthSpec());
        int h = v.getMeasuredHeight();
        recycle(v);
        return h;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int heightSize = MeasureSpec.getSize(heightMeasureSpec);
        int childWidth = 0;
        int childHeight = 0;
        if (mItemCount > 0 && (widthMode == MeasureSpec.UNSPECIFIED || heightMode == MeasureSpec.UNSPECIFIED)) {
            View first = obtainView(0);
            first.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            childWidth = first.getMeasuredWidth();
            childHeight = first.getMeasuredHeight();
            recycle(first);
        }
        if (widthMode == MeasureSpec.UNSPECIFIED) {
            widthSize = mPaddingLeft + mPaddingRight + childWidth;
        }
        if (heightMode == MeasureSpec.UNSPECIFIED) {
            heightSize = mPaddingTop + mPaddingBottom + childHeight;
        }
        setMeasuredDimension(widthSize, heightSize);
        if (heightMode == MeasureSpec.AT_MOST) {
            heightSize = measureHeightOfChildren(heightSize);
            setMeasuredDimension(widthSize, heightSize);
        }
    }

    /** Android's measureHeightOfChildren: items stacked until maxHeight. */
    private int measureHeightOfChildren(int maxHeight) {
        int total = mPaddingTop + mPaddingBottom;
        int widthSpec = childWidthSpec();
        for (int i = 0; i < mItemCount; i++) {
            if (i > 0) total += itemGap();
            View v = obtainView(i);
            measureItem(v, widthSpec);
            total += v.getMeasuredHeight();
            recycle(v);
            if (total >= maxHeight) return maxHeight;
        }
        return total;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        layoutChildren();
    }

    /** Lays out the items that fit, from the first position and its top offset. */
    protected void layoutChildren() {
        scrapAll();
        if (mAdapter == null || mItemCount == 0) return;
        if (mFirstPosition >= mItemCount) {
            mFirstPosition = mItemCount - 1;
            mFirstTop = 0;
        }
        clampToEnd();
        int widthSpec = childWidthSpec();
        int bottomEdge = getHeight() - mPaddingBottom;
        int top = mPaddingTop + mFirstTop;
        for (int p = mFirstPosition; p < mItemCount && top < bottomEdge; p++) {
            View child = obtainView(p);
            measureItem(child, widthSpec);
            addViewInLayout(child, -1, child.getLayoutParams(), true);
            int h = child.getMeasuredHeight();
            child.layout(mPaddingLeft, top, mPaddingLeft + child.getMeasuredWidth(), top + h);
            applyChecked(child, p);
            top += h + itemGap();
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (mDivider == null || mDividerHeight <= 0) return;
        int n = getChildCount();
        int headers = mHeaders.size();
        int footerStart = mItemCount - mFooters.size();
        for (int i = 0; i < n - 1 || (i == n - 1 && mFirstPosition + i < mItemCount - 1); i++) {
            int position = mFirstPosition + i;
            if ((!mHeaderDividers && position < headers) || (!mFooterDividers && position >= footerStart - 1)) continue;
            View c = getChildAt(i);
            int top = c.getBottom();
            mDivider.setBounds(mPaddingLeft, top, getWidth() - mPaddingRight, top + mDividerHeight);
            mDivider.draw(canvas);
        }
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return ListView.class.getName();
    }
}
