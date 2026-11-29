package android.app;

import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * The Activity's action bar: title, visibility and background. The home/up
 * affordance and navigation modes are accepted and not drawn yet.
 */
public class ActionBar {
    public static final int DISPLAY_HOME_AS_UP = 0x4;
    public static final int DISPLAY_SHOW_TITLE = 0x8;

    private final DecorView.ActionBarView mView;
    private CharSequence mSubtitle;

    ActionBar(DecorView.ActionBarView view) {
        mView = view;
    }

    public void setTitle(CharSequence title) { mView.setTitle(title); }
    public void setTitle(int resId) { mView.setTitle(mView.getContext().getText(resId)); }
    public CharSequence getTitle() { return mView.getTitle(); }
    public void setSubtitle(CharSequence subtitle) { mSubtitle = subtitle; }
    public CharSequence getSubtitle() { return mSubtitle; }
    public void show() { mView.setVisibility(View.VISIBLE); }
    public void hide() { mView.setVisibility(View.GONE); }
    public boolean isShowing() { return mView.getVisibility() == View.VISIBLE; }
    public int getHeight() { return mView.getHeight(); }
    public void setBackgroundDrawable(Drawable d) { mView.setBackground(d); }
    public void setElevation(float elevation) {}
    public void setDisplayHomeAsUpEnabled(boolean showHomeAsUp) {}
    public void setHomeButtonEnabled(boolean enabled) {}
    public void setDisplayShowHomeEnabled(boolean showHome) {}
    public void setDisplayShowTitleEnabled(boolean showTitle) {}
    public void setDisplayOptions(int options) {}
    public void setIcon(int resId) {}
    public void setLogo(int resId) {}
}
