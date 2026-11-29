package android.view;

import android.graphics.drawable.Drawable;

/**
 * The Activity's window. On macOS the NSWindow itself is the window; the
 * flags, soft-input modes and system-bar colors apps set are accepted and
 * have no effect.
 */
public class Window {
    public static final int FEATURE_NO_TITLE = 1;
    public static final int FEATURE_ACTION_BAR = 8;

    private final View mDecor;

    /** @hide */
    public Window(View decor) {
        mDecor = decor;
    }

    public View getDecorView() { return mDecor; }
    public View peekDecorView() { return mDecor; }
    public void addFlags(int flags) {}
    public void clearFlags(int flags) {}
    public void setFlags(int flags, int mask) {}
    public void setSoftInputMode(int mode) {}
    public void setStatusBarColor(int color) {}
    public void setNavigationBarColor(int color) {}
    public void setBackgroundDrawable(Drawable drawable) { mDecor.setBackground(drawable); }
    public void setBackgroundDrawableResource(int resId) { mDecor.setBackgroundResource(resId); }
    public void setTitle(CharSequence title) {}
    public boolean requestFeature(int featureId) { return true; }

    public <T extends View> T findViewById(int id) {
        return mDecor.findViewById(id);
    }
}
