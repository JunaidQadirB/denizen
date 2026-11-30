package android.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/** A ViewGroup whose children come from an Adapter. Children are added by the subclass, not by apps. */
public abstract class AdapterView<T extends Adapter> extends ViewGroup {
    public static final int ITEM_VIEW_TYPE_IGNORE = -1;
    public static final int ITEM_VIEW_TYPE_HEADER_OR_FOOTER = -2;
    public static final int INVALID_POSITION = -1;
    public static final long INVALID_ROW_ID = Long.MIN_VALUE;

    /** Told when an item is clicked. */
    public interface OnItemClickListener {
        void onItemClick(AdapterView<?> parent, View view, int position, long id);
    }

    /** Told when an item is long-clicked; return true to consume it. */
    public interface OnItemLongClickListener {
        boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id);
    }

    /** Told when the selected item changes. */
    public interface OnItemSelectedListener {
        void onItemSelected(AdapterView<?> parent, View view, int position, long id);
        void onNothingSelected(AdapterView<?> parent);
    }

    int mFirstPosition;
    private OnItemClickListener mOnItemClickListener;
    private OnItemLongClickListener mOnItemLongClickListener;
    private OnItemSelectedListener mOnItemSelectedListener;
    private View mEmptyView;

    public AdapterView(Context context) {
        this(context, null);
    }

    public AdapterView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AdapterView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public AdapterView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public abstract T getAdapter();
    public abstract void setAdapter(T adapter);
    public abstract View getSelectedView();
    public abstract void setSelection(int position);

    public void setOnItemClickListener(OnItemClickListener listener) { mOnItemClickListener = listener; }
    public final OnItemClickListener getOnItemClickListener() { return mOnItemClickListener; }
    public void setOnItemLongClickListener(OnItemLongClickListener listener) { mOnItemLongClickListener = listener; }
    public final OnItemLongClickListener getOnItemLongClickListener() { return mOnItemLongClickListener; }
    public void setOnItemSelectedListener(OnItemSelectedListener listener) { mOnItemSelectedListener = listener; }
    public final OnItemSelectedListener getOnItemSelectedListener() { return mOnItemSelectedListener; }

    public boolean performItemClick(View view, int position, long id) {
        if (mOnItemClickListener == null) return false;
        playSoundEffect(0);
        mOnItemClickListener.onItemClick(this, view, position, id);
        return true;
    }

    /** The item long-click listener, else the context menu with the item's AdapterContextMenuInfo. */
    boolean performItemLongClick(View view, int position, long id) {
        if (mOnItemLongClickListener != null && mOnItemLongClickListener.onItemLongClick(this, view, position, id)) {
            return true;
        }
        mContextMenuInfo = new AdapterContextMenuInfo(view, position, id);
        try {
            return view.showContextMenu();
        } finally {
            mContextMenuInfo = null;
        }
    }

    private android.view.ContextMenu.ContextMenuInfo mContextMenuInfo;

    @Override
    protected android.view.ContextMenu.ContextMenuInfo getContextMenuInfo() { return mContextMenuInfo; }

    /** The item a context menu was opened for. */
    public static class AdapterContextMenuInfo implements android.view.ContextMenu.ContextMenuInfo {
        public View targetView;
        public int position;
        public long id;

        public AdapterContextMenuInfo(View targetView, int position, long id) {
            this.targetView = targetView;
            this.position = position;
            this.id = id;
        }
    }

    void fireItemSelected(View view, int position, long id) {
        if (mOnItemSelectedListener == null) return;
        if (position >= 0) mOnItemSelectedListener.onItemSelected(this, view, position, id);
        else mOnItemSelectedListener.onNothingSelected(this);
    }

    public int getCount() {
        T adapter = getAdapter();
        return adapter == null ? 0 : adapter.getCount();
    }

    public int getFirstVisiblePosition() { return mFirstPosition; }
    public int getLastVisiblePosition() { return mFirstPosition + getChildCount() - 1; }

    public int getPositionForView(View view) {
        View child = view;
        while (child != null && child.getParent() != this) {
            Object parent = child.getParent();
            child = parent instanceof View ? (View) parent : null;
        }
        if (child == null) return INVALID_POSITION;
        int index = indexOfChild(child);
        return index < 0 ? INVALID_POSITION : mFirstPosition + index;
    }

    public Object getItemAtPosition(int position) {
        T adapter = getAdapter();
        return adapter == null || position < 0 ? null : adapter.getItem(position);
    }

    public long getItemIdAtPosition(int position) {
        T adapter = getAdapter();
        return adapter == null || position < 0 ? INVALID_ROW_ID : adapter.getItemId(position);
    }

    public int getSelectedItemPosition() { return INVALID_POSITION; }
    public long getSelectedItemId() { return INVALID_ROW_ID; }
    public Object getSelectedItem() { return getItemAtPosition(getSelectedItemPosition()); }

    public void setEmptyView(View emptyView) {
        mEmptyView = emptyView;
        updateEmptyStatus();
    }

    public View getEmptyView() { return mEmptyView; }

    /** Shows the empty view (and hides the list) while the adapter is empty. */
    void updateEmptyStatus() {
        if (mEmptyView == null) return;
        boolean empty = getAdapter() == null || getAdapter().isEmpty();
        mEmptyView.setVisibility(empty ? VISIBLE : GONE);
        super.setVisibility(empty ? GONE : VISIBLE);
    }

    @Override
    public void addView(View child) {
        throw new UnsupportedOperationException("addView(View) is not supported in AdapterView");
    }

    @Override
    public void addView(View child, int index) {
        throw new UnsupportedOperationException("addView(View, int) is not supported in AdapterView");
    }

    @Override
    public void addView(View child, LayoutParams params) {
        throw new UnsupportedOperationException("addView(View, LayoutParams) is not supported in AdapterView");
    }

    @Override
    public void addView(View child, int index, LayoutParams params) {
        throw new UnsupportedOperationException("addView(View, int, LayoutParams) is not supported in AdapterView");
    }

    @Override
    public void removeView(View child) {
        throw new UnsupportedOperationException("removeView(View) is not supported in AdapterView");
    }

    @Override
    public void removeViewAt(int index) {
        throw new UnsupportedOperationException("removeViewAt(int) is not supported in AdapterView");
    }

    @Override
    public void removeAllViews() {
        throw new UnsupportedOperationException("removeAllViews() is not supported in AdapterView");
    }

    @Override
    public void setOnClickListener(OnClickListener l) {
        throw new RuntimeException("Don't call setOnClickListener for an AdapterView. "
                + "You probably want setOnItemClickListener instead");
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return AdapterView.class.getName();
    }
}
