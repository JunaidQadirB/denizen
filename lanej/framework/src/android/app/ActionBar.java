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

    public void setNavigationMode(int mode) { mNavigationMode = mode; }
    public int getNavigationMode() { return mNavigationMode; }
    public void setListNavigationCallbacks(SpinnerAdapter adapter, OnNavigationListener callback) {}
    public void setSelectedNavigationItem(int position) {}
    public int getSelectedNavigationIndex() { return -1; }
    public int getNavigationItemCount() { return 0; }
    public int getTabCount() { return 0; }
    public Tab getSelectedTab() { return null; }
    public Tab getTabAt(int index) { return null; }
    public void removeAllTabs() {}

    public void addOnMenuVisibilityListener(OnMenuVisibilityListener listener) { mMenuListeners.add(listener); }
    public void removeOnMenuVisibilityListener(OnMenuVisibilityListener listener) { mMenuListeners.remove(listener); }
    public void setHideOnContentScrollEnabled(boolean hideOnContentScroll) {}
    public boolean isHideOnContentScrollEnabled() { return false; }
    public int getHideOffset() { return 0; }
    public void setHideOffset(int offset) {}
}
