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

    private android.content.res.Configuration overrideConfiguration;

    /** Recorded; the configuration is fixed while an app runs here, so resources do not change. */
    public void applyOverrideConfiguration(android.content.res.Configuration overrideConfiguration) {
        if (this.overrideConfiguration != null) {
            throw new IllegalStateException("Override configuration has already been set");
        }
        this.overrideConfiguration = new android.content.res.Configuration(overrideConfiguration);
    }

    /**
     * Android's initializeTheme: a copy of the base context's theme with this
     * wrapper's style applied on top, so an overlay style (a dialog's
     * ThemeOverlay) keeps everything it does not set.
     */
    @Override
    public Resources.Theme getTheme() {
        if (theme == null) {
            theme = getResources().newTheme();
            Context base = getBaseContext();
            Resources.Theme baseTheme = base == null ? null : base.getTheme();
            if (baseTheme != null) {
                theme.setTo(baseTheme);
            }
            if (themeResource != 0) {
                onApplyThemeResource(theme, themeResource, baseTheme == null);
            }
        }
        return theme;
    }

    /** Applies the wrapper's style to its theme; subclasses (AppCompat's activities) hook this. */
    protected void onApplyThemeResource(Resources.Theme theme, int resId, boolean first) {
        theme.applyStyle(resId, true);
    }
}
