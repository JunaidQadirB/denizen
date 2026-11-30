package android.app;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SpinnerAdapter;

/**
 * The Activity's action bar: title, Up arrow, the options menu's action items and overflow,
 * visibility, background and a custom view. Navigation tabs and list navigation are
 * accepted and not drawn.
 */
public class ActionBar {
    public static final int NAVIGATION_MODE_STANDARD = 0;
    public static final int NAVIGATION_MODE_LIST = 1;
    public static final int NAVIGATION_MODE_TABS = 2;
    public static final int DISPLAY_USE_LOGO = 0x1;
    public static final int DISPLAY_SHOW_HOME = 0x2;
    public static final int DISPLAY_HOME_AS_UP = 0x4;
    public static final int DISPLAY_SHOW_TITLE = 0x8;
    public static final int DISPLAY_SHOW_CUSTOM = 0x10;

    /** Told when the bar's menu opens or closes (the overflow). */
    public interface OnMenuVisibilityListener {
        void onMenuVisibilityChanged(boolean isVisible);
    }

    /** List navigation (accepted, not drawn). */
    public interface OnNavigationListener {
        boolean onNavigationItemSelected(int itemPosition, long itemId);
    }

    /** A custom view's layout in the bar. */
    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        public int gravity;

        public LayoutParams(int width, int height) { super(width, height); }
        public LayoutParams(int width, int height, int gravity) { super(width, height); this.gravity = gravity; }
        public LayoutParams(int gravity) { this(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT, gravity); }
        public LayoutParams(Context c, android.util.AttributeSet attrs) { super(c, attrs); }
        public LayoutParams(ViewGroup.LayoutParams source) { super(source); }
    }

    /** A navigation tab (accepted, not drawn). */
    public abstract static class Tab {
        public static final int INVALID_POSITION = -1;
        public abstract int getPosition();
        public abstract Drawable getIcon();
        public abstract CharSequence getText();
        public abstract Tab setIcon(Drawable icon);
        public abstract Tab setIcon(int resId);
        public abstract Tab setText(CharSequence text);
        public abstract Tab setText(int resId);
        public abstract Tab setCustomView(View view);
        public abstract Tab setCustomView(int layoutResId);
        public abstract View getCustomView();
        public abstract Tab setTag(Object obj);
        public abstract Object getTag();
        public abstract Tab setTabListener(TabListener listener);
        public abstract void select();
        public abstract Tab setContentDescription(int resId);
        public abstract Tab setContentDescription(CharSequence contentDesc);
        public abstract CharSequence getContentDescription();
    }

    public interface TabListener {
        void onTabSelected(Tab tab, FragmentTransaction ft);
        void onTabUnselected(Tab tab, FragmentTransaction ft);
        void onTabReselected(Tab tab, FragmentTransaction ft);
    }

    private final DecorView.ActionBarView mView;
    private final Activity mActivity;
    private CharSequence mSubtitle;
    private int mOptions = DISPLAY_SHOW_HOME | DISPLAY_SHOW_TITLE;
    private int mNavigationMode = NAVIGATION_MODE_STANDARD;
    private final java.util.List<OnMenuVisibilityListener> mMenuListeners = new java.util.ArrayList<>();

    ActionBar(DecorView.ActionBarView view, Activity activity) {
        mView = view;
        mActivity = activity;
    }

    public void setTitle(CharSequence title) { mView.setTitle(title); }
    public void setTitle(int resId) { mView.setTitle(mView.getContext().getText(resId)); }
    public CharSequence getTitle() { return mView.getTitle(); }
    public void setSubtitle(CharSequence subtitle) { mSubtitle = subtitle; }
    public void setSubtitle(int resId) { mSubtitle = mView.getContext().getText(resId); }
    public CharSequence getSubtitle() { return mSubtitle; }
    public void show() { mView.setVisibility(View.VISIBLE); }
    public void hide() { mView.setVisibility(View.GONE); }
    public boolean isShowing() { return mView.getVisibility() == View.VISIBLE; }
    public int getHeight() { return mView.getHeight(); }
    public void setBackgroundDrawable(Drawable d) { mView.setBackground(d); }
    public void setStackedBackgroundDrawable(Drawable d) {}
    public void setSplitBackgroundDrawable(Drawable d) {}
    public void setElevation(float elevation) {}
    public float getElevation() { return 0; }
    public Context getThemedContext() { return mView.getContext(); }

    public void setDisplayOptions(int options) {
        mOptions = options;
        apply();
    }

    public void setDisplayOptions(int options, int mask) {
        mOptions = (mOptions & ~mask) | (options & mask);
        apply();
    }

    public int getDisplayOptions() { return mOptions; }

    private void flag(int bit, boolean on) { setDisplayOptions(on ? bit : 0, bit); }

    public void setDisplayHomeAsUpEnabled(boolean showHomeAsUp) { flag(DISPLAY_HOME_AS_UP, showHomeAsUp); }
    public void setDisplayShowHomeEnabled(boolean showHome) { flag(DISPLAY_SHOW_HOME, showHome); }
    public void setDisplayShowTitleEnabled(boolean showTitle) { flag(DISPLAY_SHOW_TITLE, showTitle); }
    public void setDisplayShowCustomEnabled(boolean showCustom) { flag(DISPLAY_SHOW_CUSTOM, showCustom); }
    public void setDisplayUseLogoEnabled(boolean useLogo) { flag(DISPLAY_USE_LOGO, useLogo); }
    public void setHomeButtonEnabled(boolean enabled) {}
    public void setHomeAsUpIndicator(Drawable indicator) {}
    public void setHomeAsUpIndicator(int resId) {}
    public void setHomeActionContentDescription(CharSequence description) {}
    public void setHomeActionContentDescription(int resId) {}
    public void setIcon(int resId) {}
    public void setIcon(Drawable icon) {}
    public void setLogo(int resId) {}
    public void setLogo(Drawable logo) {}

    private void apply() {
        mView.setHomeAsUp((mOptions & DISPLAY_HOME_AS_UP) != 0, mActivity::navigateHome);
        mView.setTitleVisible((mOptions & DISPLAY_SHOW_TITLE) != 0);
        View custom = mView.getCustomView();
        if (custom != null) custom.setVisibility((mOptions & DISPLAY_SHOW_CUSTOM) != 0 ? View.VISIBLE : View.GONE);
    }

    public void setCustomView(View view) {
        mView.setCustomView(view);
        apply();
    }

    public void setCustomView(View view, LayoutParams layoutParams) { setCustomView(view); }

    public void setCustomView(int resId) {
        setCustomView(android.view.LayoutInflater.from(getThemedContext()).inflate(resId, mView, false));
    }

    public View getCustomView() { return mView.getCustomView(); }

    // ---- navigation tabs: a strip under the bar; selecting one runs its TabListener in a transaction

    private final java.util.List<TabImpl> mTabs = new java.util.ArrayList<>();
    private TabImpl mSelectedTab;

    private final class TabImpl extends Tab {
        private Drawable mIcon;
        private CharSequence mText;
        private CharSequence mDescription;
        private View mCustom;
        private Object mTag;
        private TabListener mListener;
        int mPosition = INVALID_POSITION;

        @Override public int getPosition() { return mPosition; }
        @Override public Drawable getIcon() { return mIcon; }
        @Override public CharSequence getText() { return mText; }
        @Override public Tab setIcon(Drawable icon) { mIcon = icon; refreshTabs(); return this; }
        @Override public Tab setIcon(int resId) { return setIcon(mView.getContext().getDrawable(resId)); }
        @Override public Tab setText(CharSequence text) { mText = text; refreshTabs(); return this; }
        @Override public Tab setText(int resId) { return setText(mView.getContext().getText(resId)); }
        @Override public Tab setCustomView(View view) { mCustom = view; refreshTabs(); return this; }
        @Override public Tab setCustomView(int layoutResId) {
            return setCustomView(android.view.LayoutInflater.from(getThemedContext()).inflate(layoutResId, null));
        }
        @Override public View getCustomView() { return mCustom; }
        @Override public Tab setTag(Object obj) { mTag = obj; return this; }
        @Override public Object getTag() { return mTag; }
        @Override public Tab setTabListener(TabListener listener) { mListener = listener; return this; }
        @Override public void select() { selectTab(this); }
        @Override public Tab setContentDescription(int resId) { mDescription = mView.getContext().getText(resId); return this; }
        @Override public Tab setContentDescription(CharSequence d) { mDescription = d; return this; }
        @Override public CharSequence getContentDescription() { return mDescription; }
    }

    public Tab newTab() { return new TabImpl(); }

    public void addTab(Tab tab) { addTab(tab, mTabs.isEmpty()); }
    public void addTab(Tab tab, boolean setSelected) { addTab(tab, mTabs.size(), setSelected); }
    public void addTab(Tab tab, int position) { addTab(tab, position, mTabs.isEmpty()); }

    public void addTab(Tab tab, int position, boolean setSelected) {
        TabImpl t = (TabImpl) tab;
        if (t.mListener == null) throw new IllegalStateException("Action Bar Tab must have a Callback");
        mTabs.add(position, t);
        renumber();
        refreshTabs();
        if (setSelected) selectTab(t);
    }

    public void removeTab(Tab tab) { removeTabAt(tab.getPosition()); }

    public void removeTabAt(int position) {
        if (position < 0 || position >= mTabs.size()) return;
        TabImpl removed = mTabs.remove(position);
        removed.mPosition = Tab.INVALID_POSITION;
        renumber();
        if (removed == mSelectedTab) selectTab(mTabs.isEmpty() ? null : mTabs.get(Math.max(0, position - 1)));
        refreshTabs();
    }

    public void removeAllTabs() {
        mTabs.clear();
        mSelectedTab = null;
        refreshTabs();
    }

    private void renumber() {
        for (int i = 0; i < mTabs.size(); i++) mTabs.get(i).mPosition = i;
    }

    public void selectTab(Tab tab) {
        TabImpl t = (TabImpl) tab;
        FragmentTransaction ft = mActivity.getFragmentManager().beginTransaction();
        if (mSelectedTab == t) {
            if (t != null && t.mListener != null) t.mListener.onTabReselected(t, ft);
        } else {
            if (mSelectedTab != null && mSelectedTab.mListener != null) mSelectedTab.mListener.onTabUnselected(mSelectedTab, ft);
            mSelectedTab = t;
            if (t != null && t.mListener != null) t.mListener.onTabSelected(t, ft);
        }
        if (!ft.isEmpty()) ft.commit();
        refreshTabs();
    }

    private void refreshTabs() {
        if (mView.getParent() instanceof DecorView) {
            ((DecorView) mView.getParent()).showTabs(mNavigationMode == NAVIGATION_MODE_TABS ? mTabs : null,
                    mSelectedTab, t -> selectTab(t));
        }
    }

    /** @hide What DecorView draws for a tab. */
    static CharSequence tabText(Tab t) { return t.getText(); }
    static Drawable tabIcon(Tab t) { return t.getIcon(); }
    static View tabCustomView(Tab t) { return t.getCustomView(); }

    public void setNavigationMode(int mode) {
        mNavigationMode = mode;
        refreshTabs();
    }

    public int getNavigationMode() { return mNavigationMode; }
    public void setListNavigationCallbacks(SpinnerAdapter adapter, OnNavigationListener callback) {}

    public void setSelectedNavigationItem(int position) {
        if (mNavigationMode == NAVIGATION_MODE_TABS && position >= 0 && position < mTabs.size()) selectTab(mTabs.get(position));
    }

    public int getSelectedNavigationIndex() {
        return mNavigationMode == NAVIGATION_MODE_TABS && mSelectedTab != null ? mSelectedTab.mPosition : -1;
    }

    public int getNavigationItemCount() { return mNavigationMode == NAVIGATION_MODE_TABS ? mTabs.size() : 0; }
    public int getTabCount() { return mTabs.size(); }
    public Tab getSelectedTab() { return mSelectedTab; }
    public Tab getTabAt(int index) { return index >= 0 && index < mTabs.size() ? mTabs.get(index) : null; }

    public void addOnMenuVisibilityListener(OnMenuVisibilityListener listener) { mMenuListeners.add(listener); }
    public void removeOnMenuVisibilityListener(OnMenuVisibilityListener listener) { mMenuListeners.remove(listener); }
    public void setHideOnContentScrollEnabled(boolean hideOnContentScroll) {}
    public boolean isHideOnContentScrollEnabled() { return false; }
    public int getHideOffset() { return 0; }
    public void setHideOffset(int offset) {}
}
