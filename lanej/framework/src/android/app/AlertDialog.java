package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.content.res.Attrs;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * A dialog with a title, a message or a list of items or a custom view, and
 * up to three buttons, laid out as Material's alert_dialog_material: 24dp
 * padding, the theme's window title style, and borderless buttons at the end.
 * Lists are plain rows in a ScrollView.
 */
public class AlertDialog extends Dialog implements DialogInterface {
    public static final int THEME_TRADITIONAL = 1;
    public static final int THEME_HOLO_DARK = 2;
    public static final int THEME_HOLO_LIGHT = 3;
    public static final int THEME_DEVICE_DEFAULT_DARK = 4;
    public static final int THEME_DEVICE_DEFAULT_LIGHT = 5;

    private CharSequence mTitle;
    private View mCustomTitle;
    private CharSequence mMessage;
    private Drawable mIcon;
    private View mView;
    private int mViewLayout;
    private final CharSequence[] mButtonText = new CharSequence[3];  // positive, negative, neutral
    private final OnClickListener[] mButtonListener = new OnClickListener[3];
    private final Button[] mButtons = new Button[3];
    private CharSequence[] mItems;
    private android.widget.ListAdapter mAdapter;  // setAdapter: rows from an adapter instead of mItems
    private OnClickListener mItemsListener;
    private int mChoiceMode;  // 0 none, 1 single, 2 multiple
    private int mCheckedItem = -1;
    private boolean[] mCheckedItems;
    private OnMultiChoiceClickListener mMultiListener;
    private TextView mMessageView;
    private TextView mTitleView;

    protected AlertDialog(Context context) {
        this(context, 0);
    }

    protected AlertDialog(Context context, boolean cancelable, OnCancelListener cancelListener) {
        this(context, 0);
        setCancelable(cancelable);
        setOnCancelListener(cancelListener);
    }

    protected AlertDialog(Context context, int themeResId) {
        super(context, resolveDialogTheme(context, themeResId));
    }

    /** The alert theme: an explicit style, else the theme's alertDialogTheme. */
    static int resolveDialogTheme(Context context, int themeResId) {
        if (themeResId >= 0x01000000) return themeResId;
        TypedValue v = new TypedValue();
        if (context.getTheme().resolveAttribute(Attrs.alertDialogTheme, v, true) && v.resourceId != 0) {
            return v.resourceId;
        }
        return 0;
    }

    private static int index(int whichButton) {
        switch (whichButton) {
            case BUTTON_POSITIVE: return 0;
            case BUTTON_NEGATIVE: return 1;
            case BUTTON_NEUTRAL: return 2;
            default: throw new IllegalArgumentException("Button does not exist: " + whichButton);
        }
    }

    public Button getButton(int whichButton) {
        return mButtons[index(whichButton)];
    }

    @Override
    public void setTitle(CharSequence title) {
        super.setTitle(title);
        mTitle = title;
        if (mTitleView != null) mTitleView.setText(title);
    }

    public void setCustomTitle(View customTitleView) { mCustomTitle = customTitleView; }

    public void setMessage(CharSequence message) {
        mMessage = message;
        if (mMessageView != null) mMessageView.setText(message);
    }

    public void setView(View view) { mView = view; mViewLayout = 0; }
    public void setView(View view, int left, int top, int right, int bottom) { setView(view); }
    public void setIcon(int resId) { mIcon = resId == 0 ? null : getContext().getDrawable(resId); }
    public void setIcon(Drawable icon) { mIcon = icon; }

    public void setButton(int whichButton, CharSequence text, OnClickListener listener) {
        int i = index(whichButton);
        mButtonText[i] = text;
        mButtonListener[i] = listener;
        if (mButtons[i] != null) {
            mButtons[i].setText(text);
            mButtons[i].setVisibility(TextUtils.isEmpty(text) ? View.GONE : View.VISIBLE);
        }
    }

    public void setButton(int whichButton, CharSequence text, android.os.Message msg) {
        setButton(whichButton, text, (OnClickListener) null);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildContent());
    }

    private int dp(int value) {
        return Math.round(value * getContext().getResources().getDisplayMetrics().density);
    }

    private int attrDimen(int attr, int defDp) {
        TypedValue v = new TypedValue();
        if (getContext().getTheme().resolveAttribute(attr, v, true) && v.type == TypedValue.TYPE_DIMENSION) {
            return TypedValue.complexToDimensionPixelSize(v.data, getContext().getResources().getDisplayMetrics());
        }
        return dp(defDp);
    }

    private int attrRes(int attr) {
        TypedValue v = new TypedValue();
        return getContext().getTheme().resolveAttribute(attr, v, true) ? v.resourceId : 0;
    }

    private View buildContent() {
        Context c = getContext();
        int pad = attrDimen(Attrs.dialogPreferredPadding, 24);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);

        if (mCustomTitle != null) {
            root.addView(mCustomTitle);
        } else if (!TextUtils.isEmpty(mTitle)) {
            LinearLayout titleRow = new LinearLayout(c);
            titleRow.setGravity(Gravity.CENTER_VERTICAL);
            titleRow.setPadding(pad, dp(18), pad, 0);
            if (mIcon != null) {
                ImageView icon = new ImageView(c);
                icon.setImageDrawable(mIcon);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(32));
                lp.rightMargin = dp(8);
                titleRow.addView(icon, lp);
            }
            mTitleView = new TextView(c, null, 0, attrRes(Attrs.windowTitleStyle));
            mTitleView.setText(mTitle);
            mTitleView.setSingleLine(true);
            mTitleView.setEllipsize(TextUtils.TruncateAt.END);
            titleRow.addView(mTitleView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            root.addView(titleRow);
        }

        if (mMessage != null) {
            ScrollView scroll = new ScrollView(c);
            mMessageView = new TextView(c);
            mMessageView.setId(0x0102000b);  // android.R.id.message: apps find it to linkify the text
            int subhead = c.getResources().getIdentifier("TextAppearance.Material.Subhead", "style", "android");
            mMessageView.setTextAppearance(subhead != 0 ? subhead : attrRes(Attrs.textAppearanceMedium));
            mMessageView.setText(mMessage);
            mMessageView.setPadding(pad, TextUtils.isEmpty(mTitle) && mCustomTitle == null ? dp(18) : dp(9), pad, dp(12));
            scroll.addView(mMessageView);
            root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        if (mItems != null) {
            root.addView(buildItems(pad), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else if (mAdapter != null) {
            android.widget.ListView list = new android.widget.ListView(c);
            list.setAdapter(mAdapter);
            list.setOnItemClickListener((parent, view, position, id) -> {
                if (mItemsListener != null) mItemsListener.onClick(AlertDialog.this, position);
                dismiss();
            });
            root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        if (mView != null || mViewLayout != 0) {
            FrameLayout custom = new FrameLayout(c);
            View v = mView != null ? mView : LayoutInflater.from(c).inflate(mViewLayout, custom, false);
            custom.addView(v);
            root.addView(custom, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        LinearLayout bar = new LinearLayout(c);
        bar.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(4), dp(12), dp(4));
        int buttonStyle = attrRes(Attrs.buttonBarButtonStyle);
        int[] order = {2, -1, 1, 0};  // neutral, spacer, negative, positive
        boolean anyButton = false;
        for (int i : order) {
            if (i < 0) {
                bar.addView(new View(c), new LinearLayout.LayoutParams(0, 0, 1f));
                continue;
            }
            Button b = new Button(c, null, 0, buttonStyle);
            b.setText(mButtonText[i]);
            b.setVisibility(TextUtils.isEmpty(mButtonText[i]) ? View.GONE : View.VISIBLE);
            anyButton |= !TextUtils.isEmpty(mButtonText[i]);
            final int which = i == 0 ? BUTTON_POSITIVE : i == 1 ? BUTTON_NEGATIVE : BUTTON_NEUTRAL;
            b.setOnClickListener(v -> {
                OnClickListener l = mButtonListener[index(which)];
                if (l != null) l.onClick(AlertDialog.this, which);
                dismiss();
            });
            mButtons[i] = b;
            bar.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (anyButton) {
            root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            root.setPadding(0, 0, 0, dp(18));
        }
        return root;
    }

    private View buildItems(int pad) {
        Context c = getContext();
        ScrollView scroll = new ScrollView(c);
        LinearLayout list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(8), 0, dp(8));
        int rowHeight = attrDimen(Attrs.listPreferredItemHeightSmall, 48);
        int textAppearance = attrRes(Attrs.textAppearanceListItemSmall);
        int background = attrRes(Attrs.selectableItemBackground);
        for (int i = 0; i < mItems.length; i++) {
            final int which = i;
            TextView row;
            if (mChoiceMode == 1) {
                RadioButton r = new RadioButton(c);
                r.setChecked(i == mCheckedItem);
                row = r;
            } else if (mChoiceMode == 2) {
                CheckBox cb = new CheckBox(c);
                cb.setChecked(mCheckedItems != null && i < mCheckedItems.length && mCheckedItems[i]);
                row = cb;
            } else {
                row = new TextView(c);
                row.setClickable(true);
            }
            if (textAppearance != 0) row.setTextAppearance(textAppearance);
            if (background != 0) row.setBackgroundResource(background);
            row.setText(mItems[i]);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinHeight(rowHeight);
            row.setPadding(pad, 0, pad, 0);
            row.setOnClickListener(v -> onItemClicked(which, v, list));
            list.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        scroll.addView(list);
        return scroll;
    }

    private void onItemClicked(int which, View row, LinearLayout list) {
        if (mChoiceMode == 2) {
            boolean checked = ((CompoundButton) row).isChecked();
            if (mCheckedItems != null && which < mCheckedItems.length) mCheckedItems[which] = checked;
            if (mMultiListener != null) mMultiListener.onClick(this, which, checked);
            return;
        }
        if (mChoiceMode == 1) {
            mCheckedItem = which;
            for (int i = 0; i < list.getChildCount(); i++) ((CompoundButton) list.getChildAt(i)).setChecked(i == which);
            if (mItemsListener != null) mItemsListener.onClick(this, which);
            return;
        }
        if (mItemsListener != null) mItemsListener.onClick(this, which);
        dismiss();
    }

    /** Builds an AlertDialog. */
    public static class Builder {
        private final Context mContext;
        private final int mTheme;
        private CharSequence mTitle;
        private View mCustomTitle;
        private CharSequence mMessage;
        private Drawable mIcon;
        private View mView;
        private int mViewLayout;
        private final CharSequence[] mButtonText = new CharSequence[3];
        private final OnClickListener[] mButtonListener = new OnClickListener[3];
        private CharSequence[] mItems;
        private android.widget.ListAdapter mAdapter;
        private OnClickListener mItemsListener;
        private int mChoiceMode;
        private int mCheckedItem = -1;
        private boolean[] mCheckedItems;
        private OnMultiChoiceClickListener mMultiListener;
        private boolean mCancelable = true;
        private OnCancelListener mOnCancel;
        private OnDismissListener mOnDismiss;
        private OnKeyListener mOnKey;

        public Builder(Context context) {
            this(context, 0);
        }

        public Builder(Context context, int themeResId) {
            mContext = context;
            mTheme = resolveDialogTheme(context, themeResId);
        }

        public Context getContext() {
            return mTheme == 0 ? mContext : new android.view.ContextThemeWrapper(mContext, mTheme);
        }

        private CharSequence text(int id) { return id == 0 ? null : mContext.getText(id); }

        public Builder setTitle(int titleId) { mTitle = text(titleId); return this; }
        public Builder setTitle(CharSequence title) { mTitle = title; return this; }
        public Builder setCustomTitle(View customTitleView) { mCustomTitle = customTitleView; return this; }
        public Builder setMessage(int messageId) { mMessage = text(messageId); return this; }
        public Builder setMessage(CharSequence message) { mMessage = message; return this; }
        public Builder setIcon(int iconId) { mIcon = iconId == 0 ? null : mContext.getDrawable(iconId); return this; }
        public Builder setIcon(Drawable icon) { mIcon = icon; return this; }

        public Builder setIconAttribute(int attrId) {
            TypedValue v = new TypedValue();
            mContext.getTheme().resolveAttribute(attrId, v, true);
            return setIcon(v.resourceId);
        }

        public Builder setPositiveButton(int textId, OnClickListener l) { return button(0, text(textId), l); }
        public Builder setPositiveButton(CharSequence text, OnClickListener l) { return button(0, text, l); }
        public Builder setNegativeButton(int textId, OnClickListener l) { return button(1, text(textId), l); }
        public Builder setNegativeButton(CharSequence text, OnClickListener l) { return button(1, text, l); }
        public Builder setNeutralButton(int textId, OnClickListener l) { return button(2, text(textId), l); }
        public Builder setNeutralButton(CharSequence text, OnClickListener l) { return button(2, text, l); }

        private Builder button(int i, CharSequence text, OnClickListener l) {
            mButtonText[i] = text;
            mButtonListener[i] = l;
            return this;
        }

        public Builder setCancelable(boolean cancelable) { mCancelable = cancelable; return this; }
        public Builder setOnCancelListener(OnCancelListener l) { mOnCancel = l; return this; }
        public Builder setOnDismissListener(OnDismissListener l) { mOnDismiss = l; return this; }
        public Builder setOnKeyListener(OnKeyListener l) { mOnKey = l; return this; }

        public Builder setItems(int itemsId, OnClickListener l) {
            return setItems(mContext.getResources().getTextArray(itemsId), l);
        }

        public Builder setItems(CharSequence[] items, OnClickListener l) {
            mItems = items;
            mAdapter = null;
            mItemsListener = l;
            mChoiceMode = 0;
            return this;
        }

        /** Rows from an adapter; a click calls l with the row's position and dismisses. */
        public Builder setAdapter(android.widget.ListAdapter adapter, OnClickListener l) {
            mAdapter = adapter;
            mItems = null;
            mItemsListener = l;
            mChoiceMode = 0;
            return this;
        }

        public Builder setSingleChoiceItems(int itemsId, int checkedItem, OnClickListener l) {
            return setSingleChoiceItems(mContext.getResources().getTextArray(itemsId), checkedItem, l);
        }

        public Builder setSingleChoiceItems(CharSequence[] items, int checkedItem, OnClickListener l) {
            mItems = items;
            mItemsListener = l;
            mCheckedItem = checkedItem;
            mChoiceMode = 1;
            return this;
        }

        public Builder setMultiChoiceItems(int itemsId, boolean[] checkedItems, OnMultiChoiceClickListener l) {
            return setMultiChoiceItems(mContext.getResources().getTextArray(itemsId), checkedItems, l);
        }

        public Builder setMultiChoiceItems(CharSequence[] items, boolean[] checkedItems, OnMultiChoiceClickListener l) {
            mItems = items;
            mCheckedItems = checkedItems;
            mMultiListener = l;
            mChoiceMode = 2;
            return this;
        }

        public Builder setView(int layoutResId) { mView = null; mViewLayout = layoutResId; return this; }
        public Builder setView(View view) { mView = view; mViewLayout = 0; return this; }

        public AlertDialog create() {
            AlertDialog d = new AlertDialog(mContext, mTheme);
            d.mTitle = mTitle;
            if (mTitle != null) d.setTitle(mTitle);
            d.mCustomTitle = mCustomTitle;
            d.mMessage = mMessage;
            d.mIcon = mIcon;
            d.mView = mView;
            d.mViewLayout = mViewLayout;
            System.arraycopy(mButtonText, 0, d.mButtonText, 0, 3);
            System.arraycopy(mButtonListener, 0, d.mButtonListener, 0, 3);
            d.mItems = mItems;
            d.mAdapter = mAdapter;
            d.mItemsListener = mItemsListener;
            d.mChoiceMode = mChoiceMode;
            d.mCheckedItem = mCheckedItem;
            d.mCheckedItems = mCheckedItems;
            d.mMultiListener = mMultiListener;
            d.setCancelable(mCancelable);
            if (mCancelable) d.setCanceledOnTouchOutside(true);
            d.setOnCancelListener(mOnCancel);
            d.setOnDismissListener(mOnDismiss);
            if (mOnKey != null) d.setOnKeyListener(mOnKey);
            return d;
        }

        public AlertDialog show() {
            AlertDialog d = create();
            d.show();
            return d;
        }
    }
}
