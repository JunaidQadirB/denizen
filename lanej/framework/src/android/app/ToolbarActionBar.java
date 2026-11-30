package android.app;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.Toolbar;

/**
 * The action bar an Activity gets from setActionBar(Toolbar): the Toolbar shows the
 * activity's title (unless the Toolbar had one of its own) and options menu, and its
 * navigation button is the Up button, as Android's ToolbarActionBar makes it.
 */
final class ToolbarActionBar extends ActionBar {
    private final Toolbar mToolbar;
    private final Activity mActivity;
    private int mOptions;
    private boolean mTitleSet;
    private CharSequence mTitle;
    private Drawable mUpIndicator;
    private Drawable mIcon;
    private Drawable mLogo;
    private View mCustomView;

    ToolbarActionBar(Toolbar toolbar, CharSequence windowTitle, Activity activity) {
        super(null, activity);
        mToolbar = toolbar;
        mActivity = activity;
        mTitle = toolbar.getTitle();
        mTitleSet = mTitle != null;
        mOptions = DISPLAY_SHOW_TITLE | (toolbar.getNavigationIcon() != null ? DISPLAY_HOME_AS_UP : 0);
        // As on Android, the navigation button now sends android.R.id.home to the activity.
        toolbar.setNavigationOnClickListener(v -> mActivity.navigateHome());
        setWindowTitle(windowTitle);
    }

    Toolbar toolbar() { return mToolbar; }

    /** The activity's title, shown unless the app set a title on the Toolbar or this bar. */
    void setWindowTitle(CharSequence title) {
        if (mTitleSet) return;
        mTitle = title;
        applyTitle();
    }

    private void applyTitle() {
        mToolbar.setTitle((mOptions & DISPLAY_SHOW_TITLE) != 0 ? mTitle : null);
    }

    @Override
    public void setTitle(CharSequence title) {
        mTitleSet = true;
        mTitle = title;
        applyTitle();
    }

    @Override public void setTitle(int resId) { setTitle(mToolbar.getContext().getText(resId)); }
    @Override public CharSequence getTitle() { return mTitle; }
    @Override public void setSubtitle(CharSequence subtitle) { mToolbar.setSubtitle(subtitle); }
    @Override public void setSubtitle(int resId) { setSubtitle(mToolbar.getContext().getText(resId)); }
    @Override public CharSequence getSubtitle() { return mToolbar.getSubtitle(); }
    @Override public void show() { mToolbar.setVisibility(View.VISIBLE); }
    @Override public void hide() { mToolbar.setVisibility(View.GONE); }
    @Override public boolean isShowing() { return mToolbar.getVisibility() == View.VISIBLE; }
    @Override public int getHeight() { return mToolbar.getHeight(); }
    @Override public void setBackgroundDrawable(Drawable d) { mToolbar.setBackground(d); }
    @Override public void setElevation(float elevation) { mToolbar.setElevation(elevation); }
    @Override public float getElevation() { return mToolbar.getElevation(); }
    @Override public Context getThemedContext() { return mToolbar.getContext(); }
    @Override public int getDisplayOptions() { return mOptions; }

    @Override
    public void setDisplayOptions(int options) {
        setDisplayOptions(options, 0xFFFFFFFF);
    }

    @Override
    public void setDisplayOptions(int options, int mask) {
        int old = mOptions;
        mOptions = (mOptions & ~mask) | (options & mask);
        int changed = old ^ mOptions;
        if ((changed & DISPLAY_HOME_AS_UP) != 0) {
            if ((mOptions & DISPLAY_HOME_AS_UP) != 0) {
                if (mUpIndicator == null) mUpIndicator = upIndicator();
                mToolbar.setNavigationIcon(mUpIndicator);
            } else {
                mToolbar.setNavigationIcon(null);
            }
        }
        if ((changed & (DISPLAY_SHOW_HOME | DISPLAY_USE_LOGO)) != 0) updateLogo();
        if ((changed & DISPLAY_SHOW_TITLE) != 0) applyTitle();
        if ((changed & DISPLAY_SHOW_CUSTOM) != 0 && mCustomView != null) {
            mCustomView.setVisibility((mOptions & DISPLAY_SHOW_CUSTOM) != 0 ? View.VISIBLE : View.GONE);
        }
    }

    private Drawable upIndicator() {
        return Toolbar.upIndicatorFor(mToolbar);
    }

    /** With DISPLAY_SHOW_HOME, the logo (DISPLAY_USE_LOGO) or icon shows at the start. */
    private void updateLogo() {
        Drawable d = null;
        if ((mOptions & DISPLAY_SHOW_HOME) != 0) d = (mOptions & DISPLAY_USE_LOGO) != 0 && mLogo != null ? mLogo : mIcon;
        mToolbar.setLogo(d);
    }

    @Override public void setIcon(int resId) { setIcon(resId == 0 ? null : mToolbar.getContext().getDrawable(resId)); }
    @Override public void setIcon(Drawable icon) { mIcon = icon; updateLogo(); }
    @Override public void setLogo(int resId) { setLogo(resId == 0 ? null : mToolbar.getContext().getDrawable(resId)); }
    @Override public void setLogo(Drawable logo) { mLogo = logo; updateLogo(); }
    @Override public void setHomeButtonEnabled(boolean enabled) {}

    @Override
    public void setHomeAsUpIndicator(Drawable indicator) {
        mUpIndicator = indicator != null ? indicator : upIndicator();
        if ((mOptions & DISPLAY_HOME_AS_UP) != 0) mToolbar.setNavigationIcon(mUpIndicator);
    }

    @Override
    public void setHomeAsUpIndicator(int resId) {
        setHomeAsUpIndicator(resId == 0 ? null : mToolbar.getContext().getDrawable(resId));
    }

    @Override
    public void setHomeActionContentDescription(CharSequence description) {
        mToolbar.setNavigationContentDescription(description);
    }

    @Override
    public void setHomeActionContentDescription(int resId) {
        mToolbar.setNavigationContentDescription(resId);
    }

    @Override
    public void setCustomView(View view) {
        if (mCustomView != null) mToolbar.removeView(mCustomView);
        mCustomView = view;
        if (view != null) {
            mToolbar.addView(view);
            view.setVisibility((mOptions & DISPLAY_SHOW_CUSTOM) != 0 ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    public void setCustomView(View view, LayoutParams layoutParams) {
        if (view != null) view.setLayoutParams(new Toolbar.LayoutParams(layoutParams));
        setCustomView(view);
    }

    @Override
    public void setCustomView(int resId) {
        setCustomView(android.view.LayoutInflater.from(getThemedContext()).inflate(resId, mToolbar, false));
    }

    @Override public View getCustomView() { return mCustomView; }
}
