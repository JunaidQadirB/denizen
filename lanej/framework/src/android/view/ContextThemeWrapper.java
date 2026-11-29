package android.view;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;

/** A Context with its own theme (Activities are one). */
public class ContextThemeWrapper extends ContextWrapper {
    private int themeResource;
    private Resources.Theme theme;

    public ContextThemeWrapper() {
        super(null);
    }

    public ContextThemeWrapper(Context base, int themeResId) {
        super(base);
        themeResource = themeResId;
    }

    /** @hide A wrapper with a ready-made theme (e.g. a theme plus an overlay). */
    public ContextThemeWrapper(Context base, Resources.Theme theme) {
        super(base);
        this.theme = theme;
    }

    private LayoutInflater inflater;

    /** The layout inflater is this context's own, so inflated views get this theme. */
    @Override
    public Object getSystemService(String name) {
        if (LAYOUT_INFLATER_SERVICE.equals(name)) {
            if (inflater == null) {
                inflater = LayoutInflater.create(this);
            }
            return inflater;
        }
        return super.getSystemService(name);
    }

    @Override
    public void setTheme(int resid) {
        if (themeResource != resid) {
            themeResource = resid;
            theme = null;
        }
    }

    /** @hide */
    public int getThemeResId() { return themeResource; }

    @Override
    public Resources.Theme getTheme() {
        if (theme == null) {
            theme = getResources().newTheme();
            if (themeResource != 0) {
                theme.applyStyle(themeResource, true);
            }
        }
        return theme;
    }
}
