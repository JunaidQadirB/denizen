package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/**
 * The row of tab indicators a TabHost shows. Each indicator added through
 * addView(View) shares the width equally (weight 1) and is clickable; a click
 * tells the TabHost, which selects the tab. The selected indicator is
 * setSelected(true). Dividers and the bottom strip are recorded but not drawn:
 * the indicators TabHost makes draw their own selection bar.
 */
public class TabWidget extends LinearLayout {
    private static final int[] ATTRS = sorted(Attrs.divider, Attrs.tabStripEnabled, Attrs.tabStripLeft,
            Attrs.tabStripRight);

    /** Told when the user picks a tab (TabHost listens). */
    interface OnTabSelectionChanged {
        void onTabSelectionChanged(int tabIndex, boolean clicked);
    }

    private OnTabSelectionChanged mSelectionChangedListener;
    private int mSelectedTab = -1;
    private Drawable mDivider;
    private Drawable mLeftStrip;
    private Drawable mRightStrip;
    private boolean mStripEnabled = true;

    public TabWidget(Context context) {
        this(context, null);
    }

    public TabWidget(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.tabWidgetStyle);
    }

    public TabWidget(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public TabWidget(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        setOrientation(HORIZONTAL);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mStripEnabled = a.getBooleanAttr(Attrs.tabStripEnabled, true);
        mDivider = a.getDrawableAttr(Attrs.divider);
        mLeftStrip = a.getDrawableAttr(Attrs.tabStripLeft);
        mRightStrip = a.getDrawableAttr(Attrs.tabStripRight);
        a.recycle();
    }

    void setTabSelectionListener(OnTabSelectionChanged listener) {
        mSelectionChangedListener = listener;
    }

    public View getChildTabViewAt(int index) { return getChildAt(index); }
    public int getTabCount() { return getChildCount(); }

    public void setDividerDrawable(Drawable drawable) { mDivider = drawable; }
    public void setDividerDrawable(int resId) { setDividerDrawable(getContext().getDrawable(resId)); }
    public void setLeftStripDrawable(Drawable drawable) { mLeftStrip = drawable; }
    public void setLeftStripDrawable(int resId) { setLeftStripDrawable(getContext().getDrawable(resId)); }
    public Drawable getLeftStripDrawable() { return mLeftStrip; }
    public void setRightStripDrawable(Drawable drawable) { mRightStrip = drawable; }
    public void setRightStripDrawable(int resId) { setRightStripDrawable(getContext().getDrawable(resId)); }
    public Drawable getRightStripDrawable() { return mRightStrip; }
    public void setStripEnabled(boolean stripEnabled) { mStripEnabled = stripEnabled; }
    public boolean isStripEnabled() { return mStripEnabled; }

    /** Marks the tab at index selected and the others not. */
    public void setCurrentTab(int index) {
        if (index < 0 || index >= getTabCount() || index == mSelectedTab) return;
        if (mSelectedTab >= 0 && mSelectedTab < getTabCount()) getChildTabViewAt(mSelectedTab).setSelected(false);
        mSelectedTab = index;
        getChildTabViewAt(mSelectedTab).setSelected(true);
    }

    /** Selects the tab at index and, if the widget has focus, moves focus to it. */
    public void focusCurrentTab(int index) {
        int old = mSelectedTab;
        setCurrentTab(index);
        if (old != index && index >= 0 && index < getTabCount() && hasFocus()) getChildTabViewAt(index).requestFocus();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        for (int i = 0; i < getTabCount(); i++) getChildTabViewAt(i).setEnabled(enabled);
    }

    @Override
    public void addView(View child) {
        if (child.getLayoutParams() == null) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f);
            lp.setMargins(0, 0, 0, 0);
            child.setLayoutParams(lp);
        }
        child.setFocusable(true);
        child.setClickable(true);
        super.addView(child);
        child.setOnClickListener(new TabClickListener(getTabCount() - 1));
    }

    @Override
    public void removeAllViews() {
        super.removeAllViews();
        mSelectedTab = -1;
    }

    private final class TabClickListener implements View.OnClickListener {
        private final int mTabIndex;

        TabClickListener(int tabIndex) {
            mTabIndex = tabIndex;
        }

        @Override
        public void onClick(View v) {
            if (mSelectionChangedListener != null) mSelectionChangedListener.onTabSelectionChanged(mTabIndex, true);
        }
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return TabWidget.class.getName();
    }
}
