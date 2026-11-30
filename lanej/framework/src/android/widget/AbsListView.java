package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.database.DataSetObserver;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.SparseBooleanArray;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A scrolling list of adapter views. The visible items are laid out from
 * (first position, first item's top); views that scroll out are kept per view
 * type and handed back to the adapter as convertView. Taps click items, drags
 * and the mouse wheel scroll, and choice modes keep checked positions.
 */
public abstract class AbsListView extends AdapterView<ListAdapter> {
    public static final int CHOICE_MODE_NONE = 0;
    public static final int CHOICE_MODE_SINGLE = 1;
    public static final int CHOICE_MODE_MULTIPLE = 2;
    public static final int CHOICE_MODE_MULTIPLE_MODAL = 3;
    public static final int TRANSCRIPT_MODE_DISABLED = 0;
    public static final int TRANSCRIPT_MODE_NORMAL = 1;
    public static final int TRANSCRIPT_MODE_ALWAYS_SCROLL = 2;

    private static final int[] ATTRS = sortedAttrs(Attrs.listSelector, Attrs.choiceMode, Attrs.drawSelectorOnTop);

    /** Told when the list scrolls. */
    public interface OnScrollListener {
        int SCROLL_STATE_IDLE = 0;
        int SCROLL_STATE_TOUCH_SCROLL = 1;
        int SCROLL_STATE_FLING = 2;

        void onScrollStateChanged(AbsListView view, int scrollState);
        void onScroll(AbsListView view, int firstVisibleItem, int visibleItemCount, int totalItemCount);
    }

    /** Lets a list item shrink the area its selector is drawn in. */
    public interface SelectionBoundsAdjuster {
        void adjustListItemSelectionBounds(android.graphics.Rect bounds);
    }

    /** Told when a view goes into the recycler. */
    public interface RecyclerListener {
        void onMovedToScrapHeap(View view);
    }

    /** The list's own LayoutParams: the item's view type rides along. */
    public static class LayoutParams extends ViewGroup.LayoutParams {
        int viewType;

        public LayoutParams(Context c, AttributeSet attrs) { super(c, attrs); }
        public LayoutParams(int w, int h) { super(w, h); }
        public LayoutParams(int w, int h, int viewType) { super(w, h); this.viewType = viewType; }
        public LayoutParams(ViewGroup.LayoutParams source) { super(source); }
    }

    ListAdapter mAdapter;
    int mItemCount;
    int mFirstTop;  // top of the first visible item, relative to the content top (<= 0 when scrolled)
    private final DataSetObserver mObserver = new DataSetObserver() {
        @Override
        public void onChanged() {
            mItemCount = mAdapter == null ? 0 : mAdapter.getCount();
            if (mFirstPosition >= mItemCount) {
                mFirstPosition = rowStart(Math.max(0, mItemCount - 1));
                mFirstTop = 0;
            }
            updateEmptyStatus();
            requestLayout();
            invalidate();
        }

        @Override
        public void onInvalidated() {
            onChanged();
        }
    };
    private final List<List<View>> mScrap = new ArrayList<>();
    private RecyclerListener mRecyclerListener;
    private OnScrollListener mOnScrollListener;
    private int mChoiceMode = CHOICE_MODE_NONE;
    private SparseBooleanArray mCheckStates;
    private int mCheckedItemCount;
    private Drawable mSelector;
    private boolean mDrawSelectorOnTop;
    private int mTranscriptMode;
    private boolean mStackFromBottom;
    private int mCacheColorHint;
    private float mDownY;
    private float mLastY;
    private boolean mDragging;
    private int mMotionPosition = INVALID_POSITION;

    public AbsListView(Context context) {
        this(context, null);
    }

    public AbsListView(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.listViewStyle);
    }

    public AbsListView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public AbsListView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mSelector = a.getDrawable(at(Attrs.listSelector));
        mDrawSelectorOnTop = a.getBoolean(at(Attrs.drawSelectorOnTop), false);
        setChoiceMode(a.getInt(at(Attrs.choiceMode), CHOICE_MODE_NONE));
        a.recycle();
        setFocusable(true);
    }

    static int[] sortedAttrs(int... ids) {
        int[] s = ids.clone();
        Arrays.sort(s);
        return s;
    }

    private static int at(int attr) {
        return Arrays.binarySearch(ATTRS, attr);
    }

    @Override
    public ListAdapter getAdapter() {
        return mAdapter;
    }

    @Override
    public void setAdapter(ListAdapter adapter) {
        if (mAdapter != null) mAdapter.unregisterDataSetObserver(mObserver);
        mAdapter = adapter;
        mScrap.clear();
        removeAllViewsInLayout();
        mFirstPosition = 0;
        mFirstTop = 0;
        mItemCount = adapter == null ? 0 : adapter.getCount();
        if (adapter != null) adapter.registerDataSetObserver(mObserver);
        if (mCheckStates != null) mCheckStates.clear();
        mCheckedItemCount = 0;
        updateEmptyStatus();
        requestLayout();
        invalidate();
    }

    // ---------------------------------------------------------------- recycling

    /** A view for position: the adapter's, given a scrap view of the same type to reuse. */
    View obtainView(int position) {
        int type = mAdapter.getItemViewType(position);
        View scrap = null;
        if (type >= 0) {
            List<View> pool = pool(type);
            if (!pool.isEmpty()) scrap = pool.remove(pool.size() - 1);
        }
        View child = mAdapter.getView(position, scrap, this);
        if (scrap != null && child != scrap && type >= 0) pool(type).add(scrap);
        ViewGroup.LayoutParams vlp = child.getLayoutParams();
        LayoutParams lp;
        if (vlp == null) {
            lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, type);
        } else if (!(vlp instanceof LayoutParams)) {
            lp = new LayoutParams(vlp);
        } else {
            lp = (LayoutParams) vlp;
        }
        lp.viewType = type;
        child.setLayoutParams(lp);
        return child;
    }

    void recycle(View child) {
        LayoutParams lp = (LayoutParams) child.getLayoutParams();
        if (lp != null && lp.viewType >= 0 && mAdapter != null && lp.viewType < mAdapter.getViewTypeCount()) {
            pool(lp.viewType).add(child);
            if (mRecyclerListener != null) mRecyclerListener.onMovedToScrapHeap(child);
        }
    }

    private List<View> pool(int type) {
        while (mScrap.size() <= type) mScrap.add(new ArrayList<>());
        return mScrap.get(type);
    }

    /** Removes the visible children into the recycler. */
    void scrapAll() {
        int n = getChildCount();
        View[] children = new View[n];
        for (int i = 0; i < n; i++) children[i] = getChildAt(i);
        removeAllViewsInLayout();
        for (View c : children) recycle(c);
    }

    public void setRecyclerListener(RecyclerListener listener) { mRecyclerListener = listener; }
    public void reclaimViews(List<View> views) {
        for (List<View> pool : mScrap) views.addAll(pool);
        mScrap.clear();
    }

    // ---------------------------------------------------------------- scrolling

    /** The height of the row that starts at position (in a list, one item measured with the list's width). */
    abstract int itemHeight(int position);

    /** Space between rows. */
    abstract int itemGap();

    /** Items per row: 1 in a list, the column count in a grid. */
    int rowSize() {
        return 1;
    }

    /** The first position of the row holding position. */
    final int rowStart(int position) {
        int n = Math.max(1, rowSize());
        return position - position % n;
    }

    /** Scrolls the content by dy pixels (positive moves it up), clamped to the ends. */
    public void scrollListBy(int y) {
        if (mItemCount == 0 || y == 0) return;
        int gap = itemGap();
        int step = Math.max(1, rowSize());
        mFirstPosition = rowStart(mFirstPosition);
        mFirstTop -= y;
        while (mFirstPosition + step < mItemCount) {
            int h = itemHeight(mFirstPosition) + gap;
            if (mFirstTop + h > 0) break;
            mFirstTop += h;
            mFirstPosition += step;
        }
        while (mFirstTop > 0 && mFirstPosition > 0) {
            mFirstPosition = Math.max(0, mFirstPosition - step);
            mFirstTop -= itemHeight(mFirstPosition) + gap;
        }
        if (mFirstPosition == 0 && mFirstTop > 0) mFirstTop = 0;
        clampToEnd();
        requestLayout();
        invalidate();
        if (mOnScrollListener != null) {
            mOnScrollListener.onScroll(this, mFirstPosition, getChildCount(), mItemCount);
        }
    }

    /** Pulls the content down when the last item's bottom would leave a gap at the end. */
    void clampToEnd() {
        int contentHeight = getHeight() - mPaddingTop - mPaddingBottom;
        if (contentHeight <= 0) return;
        int gap = itemGap();
        int step = Math.max(1, rowSize());
        mFirstPosition = rowStart(mFirstPosition);
        int bottom = mFirstTop;
        for (int p = mFirstPosition; p < mItemCount && bottom < contentHeight; p += step) {
            bottom += itemHeight(p) + (p + step < mItemCount ? gap : 0);
        }
        int shortfall = contentHeight - bottom;
        if (shortfall <= 0) return;
        mFirstTop += shortfall;
        while (mFirstTop > 0 && mFirstPosition > 0) {
            mFirstPosition = Math.max(0, mFirstPosition - step);
            mFirstTop -= itemHeight(mFirstPosition) + gap;
        }
        if (mFirstPosition == 0 && mFirstTop > 0) mFirstTop = 0;
    }

    public boolean canScrollList(int direction) {
        int n = getChildCount();
        if (n == 0) return false;
        if (direction > 0) {
            View last = getChildAt(n - 1);
            return mFirstPosition + n < mItemCount || last.getBottom() > getHeight() - mPaddingBottom;
        }
        return mFirstPosition > 0 || getChildAt(0).getTop() < mPaddingTop;
    }

    public void smoothScrollToPosition(int position) { setSelection(position); }
    public void smoothScrollBy(int distance, int duration) { scrollListBy(distance); }
    public void smoothScrollToPositionFromTop(int position, int offset) { setSelectionFromTop(position, offset); }

    /** Puts position at the top, offset by y pixels from the content top. */
    public void setSelectionFromTop(int position, int y) {
        mSelectedPosition = position;
        if (mAdapter == null || position < 0 || position >= mItemCount) return;
        mFirstPosition = rowStart(position);
        mFirstTop = y;
        clampToEnd();
        requestLayout();
        invalidate();
    }

    @Override
    public void setSelection(int position) {
        setSelectionFromTop(position, 0);
    }

    /** The scroll position: the first visible item and its top. Public here, as on Android. */
    @Override
    public android.os.Parcelable onSaveInstanceState() {
        SavedState ss = new SavedState(super.onSaveInstanceState());
        ss.firstPosition = mFirstPosition;
        ss.firstTop = mFirstTop;
        return ss;
    }

    @Override
    public void onRestoreInstanceState(android.os.Parcelable state) {
        if (!(state instanceof SavedState)) {
            super.onRestoreInstanceState(state);
            return;
        }
        SavedState ss = (SavedState) state;
        super.onRestoreInstanceState(ss.getSuperState());
        setSelectionFromTop(ss.firstPosition, ss.firstTop);
    }

    static class SavedState extends BaseSavedState {
        int firstPosition;
        int firstTop;

        SavedState(android.os.Parcelable superState) { super(superState); }

        SavedState(android.os.Parcel in) {
            super(in);
            firstPosition = in.readInt();
            firstTop = in.readInt();
        }

        @Override
        public void writeToParcel(android.os.Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeInt(firstPosition);
            out.writeInt(firstTop);
        }

        public static final android.os.Parcelable.Creator<SavedState> CREATOR =
                new android.os.Parcelable.Creator<SavedState>() {
                    @Override public SavedState createFromParcel(android.os.Parcel in) { return new SavedState(in); }
                    @Override public SavedState[] newArray(int size) { return new SavedState[size]; }
                };
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_SCROLL) {
            float v = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
            if (v != 0 && (canScrollList(1) || canScrollList(-1))) {
                scrollListBy(-Math.round(v * getVerticalScrollFactor()));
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
                if (!mDragging && Math.abs(ev.getY() - mDownY) > android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop() && (canScrollList(1) || canScrollList(-1))) {
                    mDragging = true;
                    mLastY = ev.getY();
                }
                return mDragging;
            default:
                return false;
        }
    }

    /** The position under a touch: in a list, the item whose row spans y (GridView also tests x). */
    int positionAt(float x, float y) {
        for (int i = 0; i < getChildCount(); i++) {
            View c = getChildAt(i);
            if (y >= c.getTop() && y < c.getBottom()) return mFirstPosition + i;
        }
        return INVALID_POSITION;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!isEnabled()) return isClickable();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                mDownY = ev.getY();
                mLastY = mDownY;
                mDragging = false;
                mMotionPosition = positionAt(ev.getX(), ev.getY());
                View child = childAt(mMotionPosition);
                setHasPerformedLongPress(false);
                if (child != null && mAdapter.isEnabled(mMotionPosition)) {
                    child.setPressed(true);
                    final int position = mMotionPosition;
                    if (isLongClickable() || getOnItemLongClickListener() != null) {
                        postLongPress(() -> {
                            View c = childAt(position);
                            if (c == null || mDragging || mMotionPosition != position) return;
                            if (performItemLongClick(c, position, mAdapter.getItemId(position))) {
                                setHasPerformedLongPress(true);
                                c.setPressed(false);
                            }
                        });
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (!mDragging && Math.abs(ev.getY() - mDownY) > android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop()) {
                    mDragging = true;
                    cancelLongPress();
                    View child = childAt(mMotionPosition);
                    if (child != null) child.setPressed(false);
                }
                if (mDragging) {
                    scrollListBy(Math.round(mLastY - ev.getY()));
                    mLastY = ev.getY();
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                cancelLongPress();
                View child = childAt(mMotionPosition);
                if (child != null) child.setPressed(false);
                if (!mDragging && !hasPerformedLongPress() && child != null && mAdapter != null && mAdapter.isEnabled(mMotionPosition)) {
                    performItemClick(child, mMotionPosition, mAdapter.getItemId(mMotionPosition));
                }
                mDragging = false;
                mMotionPosition = INVALID_POSITION;
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                cancelLongPress();
                View child = childAt(mMotionPosition);
                if (child != null) child.setPressed(false);
                mDragging = false;
                mMotionPosition = INVALID_POSITION;
                return true;
            }
            default:
                return true;
        }
    }

    private View childAt(int position) {
        int i = position - mFirstPosition;
        return position >= 0 && i >= 0 && i < getChildCount() ? getChildAt(i) : null;
    }

    public void setOnScrollListener(OnScrollListener l) {
        mOnScrollListener = l;
        if (l != null) l.onScroll(this, mFirstPosition, getChildCount(), mItemCount);
    }

    // ---------------------------------------------------------------- list padding and selection, for AndroidX's DropDownListView

    private boolean mIsChildViewEnabled;  // read by AndroidX through reflection
    private int mSelectedPosition = INVALID_POSITION;

    public int getListPaddingTop() { return mPaddingTop; }
    public int getListPaddingBottom() { return mPaddingBottom; }
    public int getListPaddingLeft() { return mPaddingLeft; }
    public int getListPaddingRight() { return mPaddingRight; }

    @Override
    public int getSelectedItemPosition() { return mSelectedPosition; }

    @Override
    public long getSelectedItemId() {
        return mAdapter == null || mSelectedPosition < 0 ? INVALID_ROW_ID : mAdapter.getItemId(mSelectedPosition);
    }

    @Override
    public View getSelectedView() {
        int i = mSelectedPosition - mFirstPosition;
        return mSelectedPosition >= 0 && i >= 0 && i < getChildCount() ? getChildAt(i) : null;
    }

    /** The position under (x, y), or INVALID_POSITION. */
    public int pointToPosition(int x, int y) {
        for (int i = getChildCount() - 1; i >= 0; i--) {
            View c = getChildAt(i);
            if (c.getVisibility() == VISIBLE && x >= c.getLeft() && x < c.getRight() && y >= c.getTop() && y < c.getBottom()) {
                return mFirstPosition + i;
            }
        }
        return INVALID_POSITION;
    }

    public long pointToRowId(int x, int y) {
        int p = pointToPosition(x, y);
        return p >= 0 && mAdapter != null ? mAdapter.getItemId(p) : INVALID_ROW_ID;
    }

    public void setSelectionAfterHeaderView() { setSelection(0); }

    /** Where the list selector would be drawn for a child; the selector is not drawn here. */
    void positionSelector(int position, View sel) {}

    // ---------------------------------------------------------------- choice

    @Override
    public boolean performItemClick(View view, int position, long id) {
        if (mChoiceMode == CHOICE_MODE_SINGLE) {
            if (!mCheckStates.get(position, false)) {
                mCheckStates.clear();
                mCheckStates.put(position, true);
                mCheckedItemCount = 1;
            }
            updateCheckedViews();
        } else if (mChoiceMode == CHOICE_MODE_MULTIPLE || mChoiceMode == CHOICE_MODE_MULTIPLE_MODAL) {
            boolean checked = !mCheckStates.get(position, false);
            mCheckStates.put(position, checked);
            mCheckedItemCount += checked ? 1 : -1;
            updateCheckedViews();
        }
        return super.performItemClick(view, position, id);
    }

    void updateCheckedViews() {
        if (mChoiceMode == CHOICE_MODE_NONE) return;
        for (int i = 0; i < getChildCount(); i++) {
            applyChecked(getChildAt(i), mFirstPosition + i);
        }
    }

    void applyChecked(View child, int position) {
        if (mChoiceMode == CHOICE_MODE_NONE || mCheckStates == null) return;
        boolean checked = mCheckStates.get(position, false);
        if (child instanceof Checkable) ((Checkable) child).setChecked(checked);
        else child.setActivated(checked);
    }

    public void setChoiceMode(int choiceMode) {
        mChoiceMode = choiceMode;
        if (choiceMode != CHOICE_MODE_NONE && mCheckStates == null) mCheckStates = new SparseBooleanArray(0);
    }

    public int getChoiceMode() { return mChoiceMode; }

    public void setItemChecked(int position, boolean value) {
        if (mChoiceMode == CHOICE_MODE_NONE) return;
        if (mChoiceMode == CHOICE_MODE_SINGLE) {
            if (value) {
                mCheckStates.clear();
                mCheckStates.put(position, true);
                mCheckedItemCount = 1;
            } else if (mCheckStates.get(position, false)) {
                mCheckStates.clear();
                mCheckedItemCount = 0;
            }
        } else {
            boolean old = mCheckStates.get(position, false);
            mCheckStates.put(position, value);
            if (old != value) mCheckedItemCount += value ? 1 : -1;
        }
        updateCheckedViews();
    }

    public boolean isItemChecked(int position) {
        return mChoiceMode != CHOICE_MODE_NONE && mCheckStates != null && mCheckStates.get(position, false);
    }

    public int getCheckedItemPosition() {
        if (mChoiceMode == CHOICE_MODE_SINGLE && mCheckStates != null && mCheckStates.size() == 1 && mCheckStates.valueAt(0)) {
            return mCheckStates.keyAt(0);
        }
        return INVALID_POSITION;
    }

    public SparseBooleanArray getCheckedItemPositions() {
        return mChoiceMode != CHOICE_MODE_NONE ? mCheckStates : null;
    }

    public long[] getCheckedItemIds() {
        if (mChoiceMode == CHOICE_MODE_NONE || mCheckStates == null || mAdapter == null) return new long[0];
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < mCheckStates.size(); i++) {
            if (mCheckStates.valueAt(i)) ids.add(mAdapter.getItemId(mCheckStates.keyAt(i)));
        }
        long[] out = new long[ids.size()];
        for (int i = 0; i < out.length; i++) out[i] = ids.get(i);
        return out;
    }

    public int getCheckedItemCount() { return mCheckedItemCount; }

    public void clearChoices() {
        if (mCheckStates != null) mCheckStates.clear();
        mCheckedItemCount = 0;
        updateCheckedViews();
    }

    // ---------------------------------------------------------------- appearance and misc

    public void setSelector(int resID) { setSelector(getContext().getDrawable(resID)); }
    public void setSelector(Drawable sel) { mSelector = sel; }
    public Drawable getSelector() { return mSelector; }
    public void setDrawSelectorOnTop(boolean onTop) { mDrawSelectorOnTop = onTop; }
    public boolean isDrawSelectorOnTop() { return mDrawSelectorOnTop; }
    public void setCacheColorHint(int color) { mCacheColorHint = color; }
    public int getCacheColorHint() { return mCacheColorHint; }
    public void setScrollingCacheEnabled(boolean enabled) {}
    public void setFastScrollEnabled(boolean enabled) {}
    public void setFastScrollAlwaysVisible(boolean alwaysShow) {}
    public void setSmoothScrollbarEnabled(boolean enabled) {}
    public void setTextFilterEnabled(boolean textFilterEnabled) {}
    public void setTranscriptMode(int mode) { mTranscriptMode = mode; }
    public int getTranscriptMode() { return mTranscriptMode; }
    public void setStackFromBottom(boolean stackFromBottom) { mStackFromBottom = stackFromBottom; }
    public boolean isStackFromBottom() { return mStackFromBottom; }
    public void invalidateViews() { scrapAll(); requestLayout(); invalidate(); }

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
        return p instanceof LayoutParams;
    }

    @Override
    protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return AbsListView.class.getName();
    }
}
