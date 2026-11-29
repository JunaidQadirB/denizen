package android.widget;

import android.content.res.Resources;

/** A SpinnerAdapter whose drop-down views can use a theme of their own. */
public interface ThemedSpinnerAdapter extends SpinnerAdapter {
    void setDropDownViewTheme(Resources.Theme theme);
    Resources.Theme getDropDownViewTheme();
}
