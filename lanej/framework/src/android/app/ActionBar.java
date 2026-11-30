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
    public static final int NAVIGATION_MODE_STANDARD = 0;
    public static final int NAVIGATION_MODE_LIST = 1;
    public static final int NAVIGATION_MODE_TABS = 2;

    /** Told when an item of the list navigation is chosen (list navigation is not drawn yet). */
    public interface OnNavigationListener {
        boolean onNavigationItemSelected(int itemPosition, long itemId);
    }

    /** Layout parameters of a custom view in the action bar (custom views are not drawn yet). */
    public static class LayoutParams extends android.view.ViewGroup.MarginLayoutParams {
        public int gravity = android.view.Gravity.NO_GRAVITY;

        public LayoutParams(android.content.Context c, android.util.AttributeSet attrs) { super(c, attrs); }
        public LayoutParams(int width, int height) {
            super(width, height);
            gravity = android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START;
        }
        public LayoutParams(int width, int height, int gravity) { super(width, height); this.gravity = gravity; }
        public LayoutParams(int gravity) { this(WRAP_CONTENT, MATCH_PARENT, gravity); }
        public LayoutParams(LayoutParams source) { super(source); gravity = source.gravity; }
        public LayoutParams(android.view.ViewGroup.LayoutParams source) { super(source); }
    }

    private int mNavigationMode = NAVIGATION_MODE_STANDARD;
    private View mCustomView;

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
    public void setNavigationMode(int mode) { mNavigationMode = mode; }
    /** Kept for getCustomView; custom views are not drawn in the action bar yet. */
    public void setCustomView(View view) { mCustomView = view; }
    public void setCustomView(View view, LayoutParams layoutParams) { mCustomView = view; }
    public void setCustomView(int resId) {
        mCustomView = android.view.LayoutInflater.from(mView.getContext()).inflate(resId, null);
    }
    public View getCustomView() { return mCustomView; }
    public void setDisplayShowCustomEnabled(boolean showCustom) {}
    public int getNavigationMode() { return mNavigationMode; }
    public void setListNavigationCallbacks(android.widget.SpinnerAdapter adapter, OnNavigationListener callback) {}
}
