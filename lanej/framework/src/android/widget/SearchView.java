package android.widget;

import android.app.SearchManager;
import android.app.SearchableInfo;
import android.content.Context;
import android.content.Intent;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.CollapsibleActionView;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

/**
 * A search field: iconified, a search button; expanded, a query field with a clear (X)
 * button and an optional submit button, as Material's SearchView. Typing tells the
 * OnQueryTextListener; Enter or submit sends the query to onQueryTextSubmit, else as
 * ACTION_SEARCH to the searchable activity. As a menu item's action view it expands and
 * collapses with the item (CollapsibleActionView). Suggestions adapters are accepted and
 * not shown; voice search is never offered.
 */
public class SearchView extends LinearLayout implements CollapsibleActionView {
    private static final int[] ATTRS = View.sorted(Attrs.iconifiedByDefault, Attrs.queryHint, Attrs.maxWidth,
            Attrs.imeOptions, Attrs.inputType);

    /** Told when the query text changes or is submitted; return true when handled. */
    public interface OnQueryTextListener {
        boolean onQueryTextSubmit(String query);
        boolean onQueryTextChange(String newText);
    }

    /** Told when the user closes the field; return true to keep it from collapsing. */
    public interface OnCloseListener {
        boolean onClose();
    }

    /** Told about suggestion picks (suggestions are not shown here). */
    public interface OnSuggestionListener {
        boolean onSuggestionSelect(int position);
        boolean onSuggestionClick(int position);
    }

    private final ImageView mSearchButton;
    private final EditText mQueryText;
    private final ImageView mCloseButton;
    private final ImageView mSubmitButton;
    private final float mDp;
    private boolean mIconifiedByDefault;
    private boolean mIconified;
    private boolean mSubmitButtonEnabled;
    private boolean mQueryRefinement;
    private boolean mExpandedInActionView;
    private boolean mClearingFocus;
    private int mMaxWidth;
    private CharSequence mQueryHint;
    private CharSequence mOldQueryText = "";
    private SearchableInfo mSearchable;
    private CursorAdapter mSuggestionsAdapter;
    private OnQueryTextListener mOnQueryChangeListener;
    private OnCloseListener mOnCloseListener;
    private OnSuggestionListener mOnSuggestionListener;
    private OnClickListener mOnSearchClickListener;
    private OnFocusChangeListener mOnQueryTextFocusChangeListener;

    public SearchView(Context context) {
        this(context, null);
    }

    public SearchView(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.searchViewStyle);
    }

    public SearchView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public SearchView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mDp = getResources().getDisplayMetrics().density;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        int buttonSize = Math.round(48 * mDp);

        mSearchButton = iconButton(context, "ic_search_api_material", "Search");
        mSearchButton.setOnClickListener(v -> onSearchClicked());
        addView(mSearchButton, new LayoutParams(buttonSize, buttonSize));

        mQueryText = new EditText(context);
        mQueryText.setSingleLine(true);
        mQueryText.setBackground(null);
        mQueryText.setPadding(Math.round(4 * mDp), 0, Math.round(4 * mDp), 0);
        mQueryText.setGravity(Gravity.CENTER_VERTICAL);
        mQueryText.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        mQueryText.setInputType(InputType.TYPE_CLASS_TEXT);
        int textColor = themeColor(context, Attrs.textColorPrimary, 0xDE000000);
        mQueryText.setTextColor(textColor);
        mQueryText.setHintTextColor((textColor & 0x00FFFFFF) | 0x80000000);
        mQueryText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { onQueryTextChanged(s); }
            @Override public void afterTextChanged(Editable s) {}
        });
        mQueryText.setOnEditorActionListener((v, actionId, event) -> {
            onSubmitQuery();
            return true;
        });
        mQueryText.setOnFocusChangeListener((v, hasFocus) -> {
            if (mOnQueryTextFocusChangeListener != null) mOnQueryTextFocusChangeListener.onFocusChange(this, hasFocus);
        });
        addView(mQueryText, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        mCloseButton = iconButton(context, "ic_clear_material", "Clear query");
        mCloseButton.setOnClickListener(v -> onCloseClicked());
        addView(mCloseButton, new LayoutParams(buttonSize, buttonSize));

        mSubmitButton = iconButton(context, "ic_go_search_api_material", "Submit query");
        mSubmitButton.setOnClickListener(v -> onSubmitQuery());
        addView(mSubmitButton, new LayoutParams(buttonSize, buttonSize));

        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mIconifiedByDefault = a.getBooleanAttr(Attrs.iconifiedByDefault, true);
        mMaxWidth = a.getDimensionPixelSizeAttr(Attrs.maxWidth, -1);
        CharSequence hint = a.getTextAttr(Attrs.queryHint);
        int imeOptions = a.getIntAttr(Attrs.imeOptions, -1);
        int inputType = a.getIntAttr(Attrs.inputType, -1);
        a.recycle();
        if (!TextUtils.isEmpty(hint)) setQueryHint(hint);
        if (imeOptions != -1) setImeOptions(imeOptions);
        if (inputType != -1) setInputType(inputType);
        setFocusable(true);
        updateViewsVisibility(mIconifiedByDefault);
        updateQueryHint();
    }

    private static int themeColor(Context context, int attr, int fallback) {
        TypedValue v = new TypedValue();
        if (!context.getTheme().resolveAttribute(attr, v, true)) return fallback;
        if (v.type >= TypedValue.TYPE_FIRST_COLOR_INT && v.type <= TypedValue.TYPE_LAST_COLOR_INT) return v.data;
        if (v.resourceId != 0) {
            try {
                return context.getColorStateList(v.resourceId).getDefaultColor();
            } catch (RuntimeException e) {
                return fallback;
            }
        }
        return fallback;
    }

    /** A 48dp button showing a framework Material icon (tinted by the theme's colorControlNormal). */
    private ImageView iconButton(Context context, String drawableName, CharSequence description) {
        ImageView b = new ImageView(context);
        b.setScaleType(ImageView.ScaleType.CENTER);
        b.setClickable(true);
        b.setFocusable(true);
        b.setContentDescription(description);
        int id = context.getResources().getIdentifier(drawableName, "drawable", "android");
        if (id != 0) {
            try {
                Drawable d = context.getDrawable(id);
                if (d != null) b.setImageDrawable(d);
            } catch (RuntimeException e) {
                android.util.Log.w("SearchView", drawableName + ": " + e);
            }
        }
        TypedValue v = new TypedValue();
        if (context.getTheme().resolveAttribute(Attrs.selectableItemBackground, v, true) && v.resourceId != 0) {
            b.setBackgroundResource(v.resourceId);
        }
        return b;
    }

    // ---------------------------------------------------------------- state

    private void updateViewsVisibility(boolean collapsed) {
        mIconified = collapsed;
        boolean hasText = !TextUtils.isEmpty(mQueryText.getText());
        mSearchButton.setVisibility(collapsed ? VISIBLE : (mIconifiedByDefault ? GONE : VISIBLE));
        mSearchButton.setClickable(collapsed);
        mQueryText.setVisibility(collapsed ? GONE : VISIBLE);
        mCloseButton.setVisibility(!collapsed && (hasText || (mIconifiedByDefault && !mExpandedInActionView))
                ? VISIBLE : GONE);
        mSubmitButton.setVisibility(!collapsed && mSubmitButtonEnabled && hasText ? VISIBLE : GONE);
        requestLayout();
    }

    private void onQueryTextChanged(CharSequence newText) {
        updateViewsVisibility(isIconified());
        if (mOnQueryChangeListener != null && !TextUtils.equals(newText, mOldQueryText)) {
            mOnQueryChangeListener.onQueryTextChange(newText.toString());
        }
        mOldQueryText = newText.toString();
    }

    private void onSearchClicked() {
        updateViewsVisibility(false);
        mQueryText.requestFocus();
        if (mOnSearchClickListener != null) mOnSearchClickListener.onClick(this);
    }

    private void onCloseClicked() {
        if (TextUtils.isEmpty(mQueryText.getText())) {
            if (mIconifiedByDefault && (mOnCloseListener == null || !mOnCloseListener.onClose())) {
                clearFocus();
                updateViewsVisibility(true);
            }
        } else {
            mQueryText.setText("");
            mQueryText.requestFocus();
        }
    }

    private void onSubmitQuery() {
        CharSequence query = mQueryText.getText();
        if (query == null || TextUtils.getTrimmedLength(query) == 0) return;
        if (mOnQueryChangeListener != null && mOnQueryChangeListener.onQueryTextSubmit(query.toString())) return;
        if (mSearchable != null && mSearchable.getSearchActivity() != null) {
            Intent intent = new Intent("android.intent.action.SEARCH");  // Intent.ACTION_SEARCH
            intent.putExtra(SearchManager.QUERY, query.toString());
            intent.setComponent(mSearchable.getSearchActivity());
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
        }
    }

    // ---------------------------------------------------------------- API

    public void setSearchableInfo(SearchableInfo searchable) {
        mSearchable = searchable;
        updateQueryHint();
    }

    public void setImeOptions(int imeOptions) { mQueryText.setImeOptions(imeOptions); }
    public int getImeOptions() { return mQueryText.getImeOptions(); }
    public void setInputType(int inputType) { mQueryText.setInputType(inputType); }
    public int getInputType() { return mQueryText.getInputType(); }

    @Override
    public boolean requestFocus(int direction, android.graphics.Rect previouslyFocusedRect) {
        if (mClearingFocus || !isFocusable()) return false;
        if (!isIconified()) return mQueryText.requestFocus(direction, previouslyFocusedRect);
        return super.requestFocus(direction, previouslyFocusedRect);
    }

    @Override
    public void clearFocus() {
        mClearingFocus = true;
        super.clearFocus();
        mQueryText.clearFocus();
        mClearingFocus = false;
    }

    public void setOnQueryTextListener(OnQueryTextListener listener) { mOnQueryChangeListener = listener; }
    public void setOnCloseListener(OnCloseListener listener) { mOnCloseListener = listener; }
    public void setOnQueryTextFocusChangeListener(OnFocusChangeListener listener) { mOnQueryTextFocusChangeListener = listener; }
    public void setOnSuggestionListener(OnSuggestionListener listener) { mOnSuggestionListener = listener; }
    public void setOnSearchClickListener(OnClickListener listener) { mOnSearchClickListener = listener; }

    public CharSequence getQuery() { return mQueryText.getText(); }

    /** Sets the query text, submitting it when submit is true. */
    public void setQuery(CharSequence query, boolean submit) {
        mQueryText.setText(query);
        if (query != null) mQueryText.setSelection(mQueryText.getText().length());
        if (submit && !TextUtils.isEmpty(query)) onSubmitQuery();
    }

    public void setQueryHint(CharSequence hint) {
        mQueryHint = hint;
        updateQueryHint();
    }

    public CharSequence getQueryHint() {
        if (mQueryHint != null) return mQueryHint;
        if (mSearchable != null && mSearchable.getHintId() != 0) return getContext().getText(mSearchable.getHintId());
        return null;
    }

    private void updateQueryHint() {
        CharSequence hint = getQueryHint();
        mQueryText.setHint(hint == null ? "" : hint);
    }

    public void setIconifiedByDefault(boolean iconified) {
        if (mIconifiedByDefault == iconified) return;
        mIconifiedByDefault = iconified;
        updateViewsVisibility(iconified);
        updateQueryHint();
    }

    @Deprecated
    public boolean isIconfiedByDefault() { return mIconifiedByDefault; }

    public boolean isIconifiedByDefault() { return mIconifiedByDefault; }

    /** Collapses to the search button (clearing the query, as the close button does) or expands. */
    public void setIconified(boolean iconify) {
        if (iconify) {
            mQueryText.setText("");
            onCloseClicked();
        } else {
            onSearchClicked();
        }
    }

    public boolean isIconified() { return mIconified; }

    public void setSubmitButtonEnabled(boolean enabled) {
        mSubmitButtonEnabled = enabled;
        updateViewsVisibility(isIconified());
    }

    public boolean isSubmitButtonEnabled() { return mSubmitButtonEnabled; }
    public void setQueryRefinementEnabled(boolean enable) { mQueryRefinement = enable; }
    public boolean isQueryRefinementEnabled() { return mQueryRefinement; }
    public void setSuggestionsAdapter(CursorAdapter adapter) { mSuggestionsAdapter = adapter; }
    public CursorAdapter getSuggestionsAdapter() { return mSuggestionsAdapter; }

    public void setMaxWidth(int maxpixels) {
        mMaxWidth = maxpixels;
        requestLayout();
    }

    public int getMaxWidth() { return mMaxWidth; }

    /** Expanded, the field takes the width it is offered (up to maxWidth); iconified, just the button. */
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (isIconified()) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
        int mode = MeasureSpec.getMode(widthMeasureSpec);
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int preferred = Math.round(320 * mDp);
        int max = mMaxWidth > 0 ? mMaxWidth : Integer.MAX_VALUE;
        switch (mode) {
            case MeasureSpec.AT_MOST:
                width = Math.min(Math.min(width, max), mMaxWidth > 0 ? mMaxWidth : width);
                break;
            case MeasureSpec.EXACTLY:
                width = Math.min(width, max);
                break;
            default:
                width = mMaxWidth > 0 ? mMaxWidth : preferred;
        }
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightMeasureSpec);
    }

    @Override
    public void onActionViewExpanded() {
        if (mExpandedInActionView) return;
        mExpandedInActionView = true;
        mQueryText.setImeOptions(mQueryText.getImeOptions() | 0x02000000);  // EditorInfo.IME_FLAG_NO_FULLSCREEN
        mQueryText.setText("");
        setIconified(false);
    }

    @Override
    public void onActionViewCollapsed() {
        setQuery("", false);
        clearFocus();
        updateViewsVisibility(true);
        mExpandedInActionView = false;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_ESCAPE && event.getAction() == KeyEvent.ACTION_UP && !isIconified()
                && mIconifiedByDefault) {
            onCloseClicked();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return SearchView.class.getName();
    }
}
