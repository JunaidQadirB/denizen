package android.widget;

import android.content.Context;
import android.content.DialogInterface;
import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;

/**
 * Shows the selected item and, on click, a list of all items: a drop-down
 * under the spinner (the default) or a dialog. AppCompat's spinner brings its
 * own popup and only uses this class's layout and selection.
 */
public class Spinner extends AbsSpinner implements DialogInterface.OnClickListener {
    public static final int MODE_DIALOG = 0;
    public static final int MODE_DROPDOWN = 1;
    private static final int MODE_THEME = -1;
    private static final int SIMPLE_SPINNER_ITEM = 0x01090008;           // android.R.layout.simple_spinner_item
    private static final int SIMPLE_SPINNER_DROPDOWN_ITEM = 0x01090009;  // android.R.layout.simple_spinner_dropdown_item
    private static final int[] ATTRS = View.sorted(Attrs.spinnerMode, Attrs.dropDownWidth, Attrs.popupBackground,
            Attrs.prompt, Attrs.gravity, Attrs.entries, Attrs.dropDownHorizontalOffset, Attrs.dropDownVerticalOffset);

    private final Context mPopupContext;
    private int mMode;
    private int mDropDownWidth;
    private int mDropDownHorizontalOffset;
    private int mDropDownVerticalOffset;
    private Drawable mPopupBackground;
    private CharSequence mPrompt;
    private int mGravity = Gravity.CENTER;
    private PopupWindow mDropDown;
    private android.app.AlertDialog mDialog;

    public Spinner(Context context) {
        this(context, (AttributeSet) null);
    }

    public Spinner(Context context, int mode) {
        this(context, null, Attrs.spinnerStyle, mode);
    }

    public Spinner(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.spinnerStyle);
    }

    public Spinner(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0, MODE_THEME);
    }

    public Spinner(Context context, AttributeSet attrs, int defStyleAttr, int mode) {
        this(context, attrs, defStyleAttr, 0, mode);
    }

    public Spinner(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes, int mode) {
        this(context, attrs, defStyleAttr, defStyleRes, mode, null);
    }

    public Spinner(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes, int mode,
            Resources.Theme popupTheme) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mPopupContext = popupTheme != null ? new android.view.ContextThemeWrapper(context, popupTheme) : context;
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mMode = mode == MODE_THEME ? a.getInt(at(Attrs.spinnerMode), MODE_DROPDOWN) : mode;
        mDropDownWidth = a.getLayoutDimension(at(Attrs.dropDownWidth), ViewGroup.LayoutParams.WRAP_CONTENT);
        mDropDownHorizontalOffset = a.getDimensionPixelOffset(at(Attrs.dropDownHorizontalOffset), 0);
        mDropDownVerticalOffset = a.getDimensionPixelOffset(at(Attrs.dropDownVerticalOffset), 0);
        mPopupBackground = a.getDrawable(at(Attrs.popupBackground));
        mPrompt = a.getText(at(Attrs.prompt));
        mGravity = a.getInt(at(Attrs.gravity), Gravity.CENTER);
        CharSequence[] entries = a.getTextArray(at(Attrs.entries));
        a.recycle();
        if (entries != null) {
            ArrayAdapter<CharSequence> adapter = new ArrayAdapter<>(context, SIMPLE_SPINNER_ITEM, entries);
            adapter.setDropDownViewResource(SIMPLE_SPINNER_DROPDOWN_ITEM);
            setAdapter(adapter);
        }
        setClickable(true);
    }

    private static int at(int attr) {
        return java.util.Arrays.binarySearch(ATTRS, attr);
    }

    public Context getPopupContext() { return mPopupContext; }
    public int getMode() { return mMode; }
    public void setPrompt(CharSequence prompt) { mPrompt = prompt; }
    public void setPromptId(int promptId) { mPrompt = getContext().getText(promptId); }
    public CharSequence getPrompt() { return mPrompt; }
    public void setGravity(int gravity) { mGravity = gravity; requestLayout(); }
    public int getGravity() { return mGravity; }
    public void setDropDownWidth(int pixels) { mDropDownWidth = pixels; }
    public int getDropDownWidth() { return mDropDownWidth; }
    public void setDropDownHorizontalOffset(int pixels) { mDropDownHorizontalOffset = pixels; }
    public int getDropDownHorizontalOffset() { return mDropDownHorizontalOffset; }
    public void setDropDownVerticalOffset(int pixels) { mDropDownVerticalOffset = pixels; }
    public int getDropDownVerticalOffset() { return mDropDownVerticalOffset; }
    public void setPopupBackgroundDrawable(Drawable background) { mPopupBackground = background; }
    public void setPopupBackgroundResource(int resId) { mPopupBackground = getContext().getDrawable(resId); }
    public Drawable getPopupBackground() { return mPopupBackground; }

    @Override
    public void setOnItemClickListener(OnItemClickListener l) {
        throw new RuntimeException("setOnItemClickListener cannot be used with a spinner.");
    }

    /** Opens the list of items. */
    @Override
    public boolean performClick() {
        boolean handled = super.performClick();
        if (!handled && mAdapter != null && mAdapter.getCount() > 0) {
            handled = true;
            if (mMode == MODE_DIALOG) showDialog();
            else showDropDown();
        }
        return handled;
    }

    private ListAdapter dropDownAdapter() {
        final SpinnerAdapter adapter = mAdapter;
        return new BaseAdapter() {
            @Override public int getCount() { return adapter.getCount(); }
            @Override public Object getItem(int position) { return adapter.getItem(position); }
            @Override public long getItemId(int position) { return adapter.getItemId(position); }
            @Override public boolean hasStableIds() { return adapter.hasStableIds(); }
            @Override public int getItemViewType(int position) { return 0; }
            @Override public int getViewTypeCount() { return 1; }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                return adapter.getDropDownView(position, convertView, parent);
            }
        };
    }

    private void showDropDown() {
        ListView list = new ListView(mPopupContext);
        list.setAdapter(dropDownAdapter());
        list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        list.setItemChecked(getSelectedItemPosition(), true);
        list.setSelection(Math.max(0, getSelectedItemPosition()));
        list.setOnItemClickListener((parent, view, position, id) -> {
            setSelection(position);
            if (mDropDown != null) mDropDown.dismiss();
        });
        mDropDown = new PopupWindow(mPopupContext);
        mDropDown.setContentView(list);
        if (mPopupBackground != null) mDropDown.setBackgroundDrawable(mPopupBackground);
        mDropDown.setFocusable(true);
        mDropDown.setOutsideTouchable(true);
        int width = mDropDownWidth == ViewGroup.LayoutParams.WRAP_CONTENT ? getWidth() : mDropDownWidth;
        mDropDown.setWidth(width == ViewGroup.LayoutParams.MATCH_PARENT ? getWidth() : width);
        int max = mDropDown.getMaxAvailableHeight(this, mDropDownVerticalOffset);
        list.measure(MeasureSpec.makeMeasureSpec(Math.max(0, getWidth()), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
        mDropDown.setHeight(Math.min(max, list.getMeasuredHeight()));
        mDropDown.setOnDismissListener(() -> mDropDown = null);
        mDropDown.showAsDropDown(this, mDropDownHorizontalOffset, mDropDownVerticalOffset);
    }

    private void showDialog() {
        android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(mPopupContext);
        if (mPrompt != null) b.setTitle(mPrompt);
        int count = mAdapter.getCount();
        CharSequence[] items = new CharSequence[count];
        for (int i = 0; i < count; i++) items[i] = String.valueOf(mAdapter.getItem(i));
        mDialog = b.setSingleChoiceItems(items, getSelectedItemPosition(), this).create();
        mDialog.show();
    }

    @Override
    public void onClick(DialogInterface dialog, int which) {
        setSelection(which);
        dialog.dismiss();
        mDialog = null;
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return Spinner.class.getName();
    }
}
