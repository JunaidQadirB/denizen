package android.widget;

import android.content.Context;
import android.database.DataSetObserver;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.View.MeasureSpec;

/**
 * A list in a PopupWindow anchored to a view, as Spinner's and AutoCompleteTextView's drop-downs
 * and PopupMenu use. The list is a ListView over the adapter; the popup shows below the anchor
 * (above when it does not fit), sized to the anchor's width or setWidth/setContentWidth and to
 * the list's height up to the space available.
 */
public class ListPopupWindow {
    public static final int POSITION_PROMPT_ABOVE = 0;
    public static final int POSITION_PROMPT_BELOW = 1;
    public static final int MATCH_PARENT = ViewGroup.LayoutParams.MATCH_PARENT;
    public static final int WRAP_CONTENT = ViewGroup.LayoutParams.WRAP_CONTENT;
    public static final int INPUT_METHOD_FROM_FOCUSABLE = PopupWindow.INPUT_METHOD_FROM_FOCUSABLE;
    public static final int INPUT_METHOD_NEEDED = PopupWindow.INPUT_METHOD_NEEDED;
    public static final int INPUT_METHOD_NOT_NEEDED = PopupWindow.INPUT_METHOD_NOT_NEEDED;

    private static final int LIST_POPUP_WINDOW_STYLE = 0x010102ff;  // android.R.attr.listPopupWindowStyle

    private final Context mContext;
    private final PopupWindow mPopup;
    private ListAdapter mAdapter;
    private ListView mList;
    private View mPromptView;
    private int mPromptPosition = POSITION_PROMPT_ABOVE;
    private View mAnchor;
    private int mWidth = WRAP_CONTENT;
    private int mHeight = WRAP_CONTENT;
    private int mHorizontalOffset;
    private int mVerticalOffset;
    private int mGravity;
    private boolean mModal;
    private boolean mDropDownAlwaysVisible;
    private Drawable mListSelector;
    private AdapterView.OnItemClickListener mItemClickListener;
    private AdapterView.OnItemSelectedListener mItemSelectedListener;
    private DataSetObserver mObserver;

    public ListPopupWindow(Context context) {
        this(context, null, LIST_POPUP_WINDOW_STYLE, 0);
    }

    public ListPopupWindow(Context context, AttributeSet attrs) {
        this(context, attrs, LIST_POPUP_WINDOW_STYLE, 0);
    }

    public ListPopupWindow(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public ListPopupWindow(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        mContext = context;
        android.content.res.TypedArray a = context.obtainStyledAttributes(attrs, OFFSET_ATTRS, defStyleAttr, defStyleRes);
        mHorizontalOffset = a.getDimensionPixelOffset(0, 0);
        mVerticalOffset = a.getDimensionPixelOffset(1, 0);
        a.recycle();
        mPopup = new PopupWindow(context, attrs, defStyleAttr, defStyleRes);
        mPopup.setInputMethodMode(PopupWindow.INPUT_METHOD_NEEDED);
    }

    /** dropDownHorizontalOffset, dropDownVerticalOffset (sorted, as obtainStyledAttributes needs). */
    private static final int[] OFFSET_ATTRS = {
        android.content.res.Attrs.dropDownHorizontalOffset, android.content.res.Attrs.dropDownVerticalOffset,
    };

    public void setAdapter(ListAdapter adapter) {
        if (mObserver == null) {
            mObserver = new DataSetObserver() {
                @Override public void onChanged() { if (isShowing()) show(); }
                @Override public void onInvalidated() { dismiss(); }
            };
        } else if (mAdapter != null) {
            mAdapter.unregisterDataSetObserver(mObserver);
        }
        mAdapter = adapter;
        if (adapter != null) adapter.registerDataSetObserver(mObserver);
        if (mList != null) mList.setAdapter(adapter);
    }

    public void setPromptPosition(int position) { mPromptPosition = position; }
    public int getPromptPosition() { return mPromptPosition; }

    public void setPromptView(View prompt) {
        boolean showing = isShowing();
        if (showing) dismiss();
        mPromptView = prompt;
        if (showing) show();
    }

    public void setModal(boolean modal) {
        mModal = modal;
        mPopup.setFocusable(modal);
    }

    public boolean isModal() { return mModal; }
    public void setForceIgnoreOutsideTouch(boolean forceIgnoreOutsideTouch) {}
    public void setDropDownAlwaysVisible(boolean dropDownAlwaysVisible) { mDropDownAlwaysVisible = dropDownAlwaysVisible; }
    public boolean isDropDownAlwaysVisible() { return mDropDownAlwaysVisible; }
    public void setSoftInputMode(int mode) { mPopup.setSoftInputMode(mode); }
    public int getSoftInputMode() { return mPopup.getSoftInputMode(); }
    public void setListSelector(Drawable selector) { mListSelector = selector; }
    public Drawable getBackground() { return mPopup.getBackground(); }
    public void setBackgroundDrawable(Drawable d) { mPopup.setBackgroundDrawable(d); }
    public void setAnimationStyle(int animationStyle) { mPopup.setAnimationStyle(animationStyle); }
    public int getAnimationStyle() { return mPopup.getAnimationStyle(); }
    public View getAnchorView() { return mAnchor; }
    public void setAnchorView(View anchor) { mAnchor = anchor; }
    public int getHorizontalOffset() { return mHorizontalOffset; }
    public void setHorizontalOffset(int offset) { mHorizontalOffset = offset; }
    public int getVerticalOffset() { return mVerticalOffset; }
    public void setVerticalOffset(int offset) { mVerticalOffset = offset; }
    public void setEpicenterBounds(Rect bounds) { mPopup.setEpicenterBounds(bounds); }
    public Rect getEpicenterBounds() { return mPopup.getEpicenterBounds(); }
    public void setDropDownGravity(int gravity) { mGravity = gravity; }
    public int getWidth() { return mWidth; }
    public void setWidth(int width) { mWidth = width; }
    public int getHeight() { return mHeight; }

    public void setHeight(int height) {
        if (height < 0 && height != WRAP_CONTENT && height != MATCH_PARENT) {
            throw new IllegalArgumentException("Invalid height. Must be a positive value, MATCH_PARENT, or WRAP_CONTENT.");
        }
        mHeight = height;
    }

    /** Width that fits the widest item, plus the background's padding. */
    public void setContentWidth(int width) {
        Drawable popupBackground = mPopup.getBackground();
        if (popupBackground != null) {
            Rect pad = new Rect();
            popupBackground.getPadding(pad);
            mWidth = pad.left + pad.right + width;
        } else {
            mWidth = width;
        }
    }

    public void setWindowLayoutType(int layoutType) { mPopup.setWindowLayoutType(layoutType); }
    public void setOnItemClickListener(AdapterView.OnItemClickListener clickListener) { mItemClickListener = clickListener; }
    public void setOnItemSelectedListener(AdapterView.OnItemSelectedListener selectedListener) { mItemSelectedListener = selectedListener; }
    public void setOnDismissListener(PopupWindow.OnDismissListener listener) { mPopup.setOnDismissListener(listener); }
    public void setInputMethodMode(int mode) { mPopup.setInputMethodMode(mode); }
    public int getInputMethodMode() { return mPopup.getInputMethodMode(); }
    public boolean isInputMethodNotNeeded() { return mPopup.getInputMethodMode() == INPUT_METHOD_NOT_NEEDED; }
    public boolean isShowing() { return mPopup.isShowing(); }
    public ListView getListView() { return mList; }

    public void setSelection(int position) {
        if (isShowing() && mList != null) {
            mList.setSelection(position);
            if (mList.getChoiceMode() != ListView.CHOICE_MODE_NONE) mList.setItemChecked(position, true);
        }
    }

    public void clearListSelection() {}

    public boolean performItemClick(int position) {
        if (!isShowing() || mList == null || mAdapter == null) return false;
        if (mItemClickListener != null) {
            View child = mList.getChildAt(position - mList.getFirstVisiblePosition());
            mItemClickListener.onItemClick(mList, child, position, mAdapter.getItemId(position));
        }
        return true;
    }

    public Object getSelectedItem() { return isShowing() && mList != null ? mList.getSelectedItem() : null; }
    public int getSelectedItemPosition() { return isShowing() && mList != null ? mList.getSelectedItemPosition() : ListView.INVALID_POSITION; }
    public long getSelectedItemId() { return isShowing() && mList != null ? mList.getSelectedItemId() : ListView.INVALID_ROW_ID; }
    public View getSelectedView() { return isShowing() && mList != null ? mList.getSelectedView() : null; }

    public View.OnTouchListener createDragToOpenListener(View src) { return (v, event) -> false; }

    public boolean onKeyDown(int keyCode, KeyEvent event) { return false; }
    public boolean onKeyUp(int keyCode, KeyEvent event) { return false; }
    public boolean onKeyPreIme(int keyCode, KeyEvent event) { return false; }

    public void dismiss() {
        mPopup.dismiss();
        mPopup.setContentView(null);
        mList = null;
    }

    /** Shows the popup at the anchor, or updates its size and place when already showing. */
    public void show() {
        if (mAnchor == null) throw new IllegalStateException("ListPopupWindow needs an anchor view: call setAnchorView first");
        if (mList == null) buildList();
        View content = mList;
        if (mPromptView != null) {
            LinearLayout box = new LinearLayout(mContext);
            box.setOrientation(LinearLayout.VERTICAL);
            if (mPromptPosition == POSITION_PROMPT_BELOW) {
                box.addView(mList, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f));
                box.addView(mPromptView);
            } else {
                box.addView(mPromptView);
                box.addView(mList, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f));
            }
            content = box;
        }

        int width = mWidth == MATCH_PARENT || mWidth == WRAP_CONTENT ? mAnchor.getWidth() : mWidth;
        Rect pad = new Rect();
        if (mPopup.getBackground() != null) mPopup.getBackground().getPadding(pad);
        int max = mPopup.getMaxAvailableHeight(mAnchor, mVerticalOffset);
        int height;
        if (mHeight == MATCH_PARENT || mDropDownAlwaysVisible) {
            height = max;
        } else {
            content.measure(MeasureSpec.makeMeasureSpec(Math.max(0, width - pad.left - pad.right), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
            height = mHeight == WRAP_CONTENT ? Math.min(max, content.getMeasuredHeight()) : mHeight;
        }

        if (mPopup.isShowing()) {
            mPopup.update(mAnchor, mHorizontalOffset, mVerticalOffset, width, height + pad.top + pad.bottom);
            return;
        }
        mPopup.setContentView(content);
        mPopup.setWidth(width);
        mPopup.setHeight(height + pad.top + pad.bottom);
        mPopup.setOutsideTouchable(true);
        mPopup.showAsDropDown(mAnchor, mHorizontalOffset, mVerticalOffset, mGravity);
    }

    private void buildList() {
        mList = new ListView(mContext, null, DROP_DOWN_LIST_VIEW_STYLE);
        if (mListSelector != null) mList.setSelector(mListSelector);
        mList.setAdapter(mAdapter);
        mList.setFocusable(true);
        mList.setFocusableInTouchMode(true);
        mList.setOnItemClickListener((parent, view, position, id) -> {
            if (mItemClickListener != null) mItemClickListener.onItemClick(parent, view, position, id);
        });
        if (mItemSelectedListener != null) mList.setOnItemSelectedListener(mItemSelectedListener);
    }

    private static final int DROP_DOWN_LIST_VIEW_STYLE = 0x0101006d;  // android.R.attr.dropDownListViewStyle
}
