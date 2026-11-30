package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;

/**
 * An EditText that offers completions from a filterable adapter. Once the
 * text is threshold characters long, each edit filters the adapter and a
 * drop-down list under the field (a PopupWindow that does not take focus, so
 * typing continues) shows the matches. Clicking one, or choosing it with the
 * arrow keys and Enter, replaces the text and tells the item click listener.
 * Back or Escape, losing focus, or a touch outside close the list.
 */
public class AutoCompleteTextView extends EditText implements Filter.FilterListener {
    private static final int[] ATTRS = sorted(Attrs.completionHint, Attrs.completionThreshold, Attrs.dropDownAnchor,
            Attrs.dropDownWidth, Attrs.dropDownHeight, Attrs.popupBackground, Attrs.dropDownHorizontalOffset,
            Attrs.dropDownVerticalOffset);

    /** Checks and corrects the text when the field loses focus (performValidation). */
    public interface Validator {
        boolean isValid(CharSequence text);
        CharSequence fixText(CharSequence invalidText);
    }

    /** Told when the drop-down list closes. */
    public interface OnDismissListener {
        void onDismiss();
    }

    private ListAdapter mAdapter;
    private Filter mFilter;
    private int mThreshold;
    private CharSequence mHintText;
    private int mDropDownAnchorId;
    private int mDropDownWidth;
    private int mDropDownHeight;
    private int mDropDownHorizontalOffset;
    private int mDropDownVerticalOffset;
    private Drawable mPopupBackground;
    private AdapterView.OnItemClickListener mItemClickListener;
    private AdapterView.OnItemSelectedListener mItemSelectedListener;
    private OnDismissListener mDismissListener;
    private Validator mValidator;
    private boolean mBlockCompletion;
    private boolean mPopupCanBeUpdated = true;
    private boolean mDropDownDismissedOnCompletion = true;
    private boolean mDropDownAlwaysVisible;
    private PopupWindow mPopup;
    private ListView mList;
    private int mListSelection = ListView.INVALID_POSITION;

    public AutoCompleteTextView(Context context) {
        this(context, null);
    }

    public AutoCompleteTextView(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.autoCompleteTextViewStyle);
    }

    public AutoCompleteTextView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public AutoCompleteTextView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mThreshold = a.getIntAttr(Attrs.completionThreshold, 2);
        if (mThreshold <= 0) mThreshold = 1;
        mHintText = a.getTextAttr(Attrs.completionHint);
        mDropDownAnchorId = a.getResourceIdAttr(Attrs.dropDownAnchor, View.NO_ID);
        mDropDownWidth = a.getLayoutDimensionAttr(Attrs.dropDownWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
        mDropDownHeight = a.getLayoutDimensionAttr(Attrs.dropDownHeight, ViewGroup.LayoutParams.WRAP_CONTENT);
        mDropDownHorizontalOffset = a.getDimensionPixelOffset(java.util.Arrays.binarySearch(ATTRS,
                Attrs.dropDownHorizontalOffset), 0);
        mDropDownVerticalOffset = a.getDimensionPixelOffset(java.util.Arrays.binarySearch(ATTRS,
                Attrs.dropDownVerticalOffset), 0);
        mPopupBackground = a.getDrawableAttr(Attrs.popupBackground);
        a.recycle();
        addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                doAfterTextChanged();
            }
        });
    }

    // ---------------------------------------------------------------- adapter and filtering

    public ListAdapter getAdapter() { return mAdapter; }

    public <T extends ListAdapter & Filterable> void setAdapter(T adapter) {
        mAdapter = adapter;
        mFilter = adapter != null ? ((Filterable) adapter).getFilter() : null;
        if (mList != null) mList.setAdapter(adapter);
    }

    public void setThreshold(int threshold) { mThreshold = threshold <= 0 ? 1 : threshold; }
    public int getThreshold() { return mThreshold; }

    public boolean enoughToFilter() {
        return getText().length() >= mThreshold;
    }

    private void doAfterTextChanged() {
        if (!mBlockCompletion) refreshAutoCompleteResults();
    }

    /** Starts filtering the adapter by text; the list updates in onFilterComplete. */
    protected void performFiltering(CharSequence text, int keyCode) {
        mFilter.filter(text, this);
    }

    /** Filters again with the current text, as if it had just been typed. */
    public void refreshAutoCompleteResults() {
        if (enoughToFilter()) {
            if (mFilter != null) {
                mPopupCanBeUpdated = true;
                performFiltering(getText(), 0);
            }
        } else {
            if (!mDropDownAlwaysVisible) dismissDropDown();
            if (mFilter != null) mFilter.filter(null);
        }
    }

    @Override
    public void onFilterComplete(int count) {
        if (!isAttachedToWindow()) return;
        boolean enough = enoughToFilter();
        if ((count > 0 || mDropDownAlwaysVisible) && enough) {
            if (hasFocus() && mPopupCanBeUpdated) showDropDown();
        } else if (!mDropDownAlwaysVisible && isPopupShowing()) {
            dismissDropDown();
            mPopupCanBeUpdated = true;
        }
    }

    /** The text an item puts in the field: the filter's conversion of it. */
    protected CharSequence convertSelectionToString(Object selectedItem) {
        return mFilter != null ? mFilter.convertResultToString(selectedItem) : String.valueOf(selectedItem);
    }

    /** Replaces the whole text with a completion and puts the caret at its end. */
    protected void replaceText(CharSequence text) {
        setText(text);
        setSelection(length());
    }

    /** Sets the text; with filter false the change does not start a completion. */
    public void setText(CharSequence text, boolean filter) {
        if (filter) {
            setText(text);
        } else {
            mBlockCompletion = true;
            try {
                setText(text);
            } finally {
                mBlockCompletion = false;
            }
        }
    }

    public boolean isPerformingCompletion() { return mBlockCompletion; }

    /** Completes with the list item chosen with the arrow keys; nothing happens when none is. */
    public void performCompletion() {
        performCompletion(null, mListSelection, ListView.INVALID_ROW_ID);
    }

    private void performCompletion(View selectedView, int position, long id) {
        if (!isPopupShowing() || mAdapter == null || position < 0 || position >= mAdapter.getCount()) return;
        Object selectedItem = mAdapter.getItem(position);
        if (selectedItem == null) return;
        mBlockCompletion = true;
        try {
            replaceText(convertSelectionToString(selectedItem));
        } finally {
            mBlockCompletion = false;
        }
        if (mItemClickListener != null) {
            if (selectedView == null) {
                int i = position - mList.getFirstVisiblePosition();
                selectedView = i >= 0 && i < mList.getChildCount() ? mList.getChildAt(i) : null;
            }
            if (id == ListView.INVALID_ROW_ID) id = mAdapter.getItemId(position);
            mItemClickListener.onItemClick(mList, selectedView, position, id);
        }
        if (mDropDownDismissedOnCompletion && !mDropDownAlwaysVisible) dismissDropDown();
    }

    // ---------------------------------------------------------------- validation

    public void setValidator(Validator validator) { mValidator = validator; }
    public Validator getValidator() { return mValidator; }

    public void performValidation() {
        if (mValidator == null) return;
        CharSequence text = getText();
        if (text.length() > 0 && !mValidator.isValid(text)) setText(mValidator.fixText(text));
    }

    // ---------------------------------------------------------------- the drop-down

    public boolean isPopupShowing() { return mPopup != null && mPopup.isShowing(); }

    private View anchor() {
        if (mDropDownAnchorId != View.NO_ID) {
            View v = getRootView().findViewById(mDropDownAnchorId);
            if (v != null) return v;
        }
        return this;
    }

    private void ensurePopup() {
        if (mPopup != null) return;
        mList = new ListView(getContext());
        mList.setAdapter(mAdapter);
        mList.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        mList.setDivider(null);
        mList.setOnItemClickListener((parent, view, position, id) -> performCompletion(view, position, id));
        mPopup = new PopupWindow(getContext());
        mPopup.setContentView(mList);
        mPopup.setFocusable(false);
        mPopup.setOutsideTouchable(true);
        mPopup.setInputMethodMode(PopupWindow.INPUT_METHOD_NEEDED);
        mPopup.setOnDismissListener(() -> {
            mListSelection = ListView.INVALID_POSITION;
            if (mDismissListener != null) mDismissListener.onDismiss();
        });
    }

    /** Shows (or resizes) the list of completions under the anchor. */
    public void showDropDown() {
        if (mAdapter == null || !isAttachedToWindow()) return;
        ensurePopup();
        View anchor = anchor();
        if (mPopupBackground != null) mPopup.setBackgroundDrawable(mPopupBackground);
        int width;
        if (mDropDownWidth == ViewGroup.LayoutParams.MATCH_PARENT) {
            width = getRootView().getWidth();
        } else if (mDropDownWidth == ViewGroup.LayoutParams.WRAP_CONTENT) {
            width = anchor.getWidth();
        } else {
            width = mDropDownWidth;
        }
        Rect pad = new Rect();
        if (mPopupBackground != null) mPopupBackground.getPadding(pad);
        int height;
        if (mDropDownHeight > 0) {
            height = mDropDownHeight;
        } else {
            int max = mPopup.getMaxAvailableHeight(anchor, mDropDownVerticalOffset);
            mList.measure(MeasureSpec.makeMeasureSpec(Math.max(0, width - pad.left - pad.right), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
            height = mDropDownHeight == ViewGroup.LayoutParams.MATCH_PARENT ? max + pad.top + pad.bottom
                    : Math.min(max, mList.getMeasuredHeight()) + pad.top + pad.bottom;
        }
        if (mPopup.isShowing()) {
            mPopup.update(anchor, mDropDownHorizontalOffset, mDropDownVerticalOffset, width, height);
        } else {
            mPopup.setWidth(width);
            mPopup.setHeight(height);
            mPopup.showAsDropDown(anchor, mDropDownHorizontalOffset, mDropDownVerticalOffset);
        }
    }

    public void dismissDropDown() {
        if (mPopup != null) mPopup.dismiss();
        mPopupCanBeUpdated = false;
    }

    public int getListSelection() { return isPopupShowing() ? mListSelection : ListView.INVALID_POSITION; }

    public void setListSelection(int position) {
        if (!isPopupShowing() || mAdapter == null || position < 0 || position >= mAdapter.getCount()) return;
        mListSelection = position;
        mList.setItemChecked(position, true);
        int last = mList.getLastVisiblePosition();
        if (position < mList.getFirstVisiblePosition() || position >= last) mList.setSelection(position);
        if (mItemSelectedListener != null) {
            int i = position - mList.getFirstVisiblePosition();
            View v = i >= 0 && i < mList.getChildCount() ? mList.getChildAt(i) : null;
            mItemSelectedListener.onItemSelected(mList, v, position, mAdapter.getItemId(position));
        }
    }

    public void clearListSelection() {
        mListSelection = ListView.INVALID_POSITION;
        if (mList != null) mList.clearChoices();
    }

    public int getDropDownWidth() { return mDropDownWidth; }
    public void setDropDownWidth(int width) { mDropDownWidth = width; }
    public int getDropDownHeight() { return mDropDownHeight; }
    public void setDropDownHeight(int height) { mDropDownHeight = height; }
    public int getDropDownAnchor() { return mDropDownAnchorId; }
    public void setDropDownAnchor(int id) { mDropDownAnchorId = id; }
    public Drawable getDropDownBackground() { return mPopupBackground; }
    public void setDropDownBackgroundDrawable(Drawable d) { mPopupBackground = d; }

    public void setDropDownBackgroundResource(int id) {
        setDropDownBackgroundDrawable(getContext().getDrawable(id));
    }

    public void setDropDownVerticalOffset(int offset) { mDropDownVerticalOffset = offset; }
    public int getDropDownVerticalOffset() { return mDropDownVerticalOffset; }
    public void setDropDownHorizontalOffset(int offset) { mDropDownHorizontalOffset = offset; }
    public int getDropDownHorizontalOffset() { return mDropDownHorizontalOffset; }
    public void setDropDownAlwaysVisible(boolean dropDownAlwaysVisible) { mDropDownAlwaysVisible = dropDownAlwaysVisible; }
    public boolean isDropDownAlwaysVisible() { return mDropDownAlwaysVisible; }
    public void setDropDownDismissedOnCompletion(boolean dismiss) { mDropDownDismissedOnCompletion = dismiss; }
    public boolean isDropDownDismissedOnCompletion() { return mDropDownDismissedOnCompletion; }

    /** The hint is recorded; the list does not show it as a footer here. */
    public void setCompletionHint(CharSequence hint) { mHintText = hint; }
    public CharSequence getCompletionHint() { return mHintText; }

    public void setOnItemClickListener(AdapterView.OnItemClickListener l) { mItemClickListener = l; }
    public void setOnItemSelectedListener(AdapterView.OnItemSelectedListener l) { mItemSelectedListener = l; }
    public AdapterView.OnItemClickListener getOnItemClickListener() { return mItemClickListener; }
    public AdapterView.OnItemSelectedListener getOnItemSelectedListener() { return mItemSelectedListener; }

    /** @deprecated use getOnItemClickListener. */
    @Deprecated
    public AdapterView.OnItemClickListener getItemClickListener() { return mItemClickListener; }

    /** @deprecated use getOnItemSelectedListener. */
    @Deprecated
    public AdapterView.OnItemSelectedListener getItemSelectedListener() { return mItemSelectedListener; }

    public void setOnDismissListener(OnDismissListener dismissListener) { mDismissListener = dismissListener; }

    // ---------------------------------------------------------------- focus and keys

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect);
        if (!focused) {
            performValidation();
            if (!mDropDownAlwaysVisible) dismissDropDown();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (!hasWindowFocus && !mDropDownAlwaysVisible) dismissDropDown();
    }

    @Override
    protected void onDetachedFromWindow() {
        dismissDropDown();
        super.onDetachedFromWindow();
    }

    private static boolean isBackKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (isPopupShowing()) {
            if (isBackKey(keyCode)) return true;
            int count = mAdapter == null ? 0 : mAdapter.getCount();
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (count > 0) setListSelection(mListSelection < 0 ? 0 : Math.min(count - 1, mListSelection + 1));
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                    if (count > 0 && mListSelection > 0) setListSelection(mListSelection - 1);
                    return true;
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                    if (mListSelection >= 0) {
                        performCompletion();
                        return true;
                    }
                    break;
                default:
                    break;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (isPopupShowing() && isBackKey(keyCode)) {
            if (!event.isCanceled()) dismissDropDown();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return AutoCompleteTextView.class.getName();
    }
}
