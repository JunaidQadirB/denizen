package android.widget;

import android.content.Context;
import android.database.DataSetObserver;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/**
 * An AdapterView that shows one item, the selected one. Selection changes are
 * reported to the OnItemSelectedListener after the next layout, as Android
 * does (so the first selection after setAdapter is reported too).
 */
public abstract class AbsSpinner extends AdapterView<SpinnerAdapter> {
    SpinnerAdapter mAdapter;
    int mSelectedPosition = INVALID_POSITION;
    private int mReportedPosition = INVALID_POSITION;
    private boolean mReportPending;
    private View mSelectedView;
    private final DataSetObserver mObserver = new DataSetObserver() {
        @Override
        public void onChanged() {
            int count = mAdapter == null ? 0 : mAdapter.getCount();
            if (mSelectedPosition >= count) mSelectedPosition = count - 1;
            if (mSelectedPosition < 0 && count > 0) mSelectedPosition = 0;
            mReportPending = true;
            requestLayout();
            invalidate();
        }

        @Override
        public void onInvalidated() {
            onChanged();
        }
    };

    public AbsSpinner(Context context) {
        this(context, null);
    }

    public AbsSpinner(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AbsSpinner(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public AbsSpinner(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    @Override
    public SpinnerAdapter getAdapter() {
        return mAdapter;
    }

    @Override
    public void setAdapter(SpinnerAdapter adapter) {
        if (mAdapter != null) mAdapter.unregisterDataSetObserver(mObserver);
        mAdapter = adapter;
        mReportedPosition = INVALID_POSITION;
        removeAllViewsInLayout();
        mSelectedView = null;
        if (adapter != null) {
            adapter.registerDataSetObserver(mObserver);
            mSelectedPosition = adapter.getCount() > 0 ? 0 : INVALID_POSITION;
        } else {
            mSelectedPosition = INVALID_POSITION;
        }
        mReportPending = true;
        requestLayout();
        invalidate();
    }

    @Override
    public void setSelection(int position) {
        setSelection(position, false);
    }

    public void setSelection(int position, boolean animate) {
        if (mAdapter == null || position < 0 || position >= mAdapter.getCount()) return;
        if (position == mSelectedPosition) return;
        mSelectedPosition = position;
        mReportPending = true;
        requestLayout();
        invalidate();
    }

    @Override public int getSelectedItemPosition() { return mSelectedPosition; }

    @Override
    public long getSelectedItemId() {
        return mAdapter == null || mSelectedPosition < 0 ? INVALID_ROW_ID : mAdapter.getItemId(mSelectedPosition);
    }

    @Override
    public View getSelectedView() {
        return mSelectedView;
    }

    public int pointToPosition(int x, int y) {
        return mSelectedView != null && x >= mSelectedView.getLeft() && x < mSelectedView.getRight()
                && y >= mSelectedView.getTop() && y < mSelectedView.getBottom() ? mSelectedPosition : INVALID_POSITION;
    }

    /** The selected item's view, made (or refreshed) from the adapter. */
    View selectedView() {
        if (mAdapter == null || mSelectedPosition < 0 || mSelectedPosition >= mAdapter.getCount()) return null;
        View convert = getChildCount() > 0 ? getChildAt(0) : null;
        View v = mAdapter.getView(mSelectedPosition, convert, this);
        if (v != convert) {
            removeAllViewsInLayout();
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp == null) lp = generateDefaultLayoutParams();
            addViewInLayout(v, 0, lp, true);
        }
        mSelectedView = v;
        return v;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        View v = selectedView();
        int pl = getPaddingLeft(), pr = getPaddingRight(), pt = getPaddingTop(), pb = getPaddingBottom();
        int w = 0, h = 0;
        if (v != null) {
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            v.measure(getChildMeasureSpec(widthMeasureSpec, pl + pr, lp.width),
                    getChildMeasureSpec(heightMeasureSpec, pt + pb, lp.height));
            w = v.getMeasuredWidth();
            h = v.getMeasuredHeight();
        }
        setMeasuredDimension(resolveSize(Math.max(w + pl + pr, getSuggestedMinimumWidth()), widthMeasureSpec),
                resolveSize(Math.max(h + pt + pb, getSuggestedMinimumHeight()), heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        View v = mSelectedView;
        if (v != null) {
            int pl = getPaddingLeft(), pt = getPaddingTop();
            int innerW = r - l - pl - getPaddingRight();
            int innerH = b - t - pt - getPaddingBottom();
            v.measure(MeasureSpec.makeMeasureSpec(Math.max(0, innerW), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.max(0, innerH), v.getLayoutParams().height == ViewGroup.LayoutParams.MATCH_PARENT
                            ? MeasureSpec.EXACTLY : MeasureSpec.AT_MOST));
            int top = pt + (innerH - v.getMeasuredHeight()) / 2;
            v.layout(pl, top, pl + v.getMeasuredWidth(), top + v.getMeasuredHeight());
        }
        if (mReportPending) {
            mReportPending = false;
            post(this::reportSelection);
        }
    }

    private void reportSelection() {
        if (mSelectedPosition == mReportedPosition) return;
        mReportedPosition = mSelectedPosition;
        fireItemSelected(mSelectedView, mSelectedPosition, getSelectedItemId());
    }

    @Override
    protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return AbsSpinner.class.getName();
    }
}
