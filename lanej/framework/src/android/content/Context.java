package android.content;

import android.content.res.AssetManager;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.util.AttributeSet;

/** The app's view of its environment (the subset lane J needs so far). */
public abstract class Context {
    public static final String LAYOUT_INFLATER_SERVICE = "layout_inflater";
    public static final String WINDOW_SERVICE = "window";
    public static final String CLIPBOARD_SERVICE = "clipboard";
    public static final String INPUT_METHOD_SERVICE = "input_method";
    public static final int MODE_PRIVATE = 0;

    public abstract Resources getResources();
    public abstract AssetManager getAssets();
    public abstract String getPackageName();
    public abstract Context getApplicationContext();
    public abstract ClassLoader getClassLoader();
    public abstract Looper getMainLooper();
    public abstract Object getSystemService(String name);
    public abstract java.io.File getFilesDir();
    public abstract java.io.File getCacheDir();
    public abstract Resources.Theme getTheme();
    public abstract void setTheme(int resid);
    public abstract void startActivity(Intent intent);

    public boolean isRestricted() {
        return false;
    }

    public final String getString(int resId) {
        return getResources().getString(resId);
    }

    public final String getString(int resId, Object... formatArgs) {
        return getResources().getString(resId, formatArgs);
    }

    public final CharSequence getText(int resId) {
        return getResources().getText(resId);
    }

    public final int getColor(int id) {
        return getResources().getColor(id, getTheme());
    }

    public final ColorStateList getColorStateList(int id) {
        return getResources().getColorStateList(id, getTheme());
    }

    public final Drawable getDrawable(int id) {
        return getResources().getDrawable(id, getTheme());
    }

    public final TypedArray obtainStyledAttributes(int[] attrs) {
        return getTheme().obtainStyledAttributes(attrs);
    }

    public final TypedArray obtainStyledAttributes(int resid, int[] attrs) {
        return getTheme().obtainStyledAttributes(resid, attrs);
    }

    public final TypedArray obtainStyledAttributes(AttributeSet set, int[] attrs) {
        return getTheme().obtainStyledAttributes(set, attrs, 0, 0);
    }

    public final TypedArray obtainStyledAttributes(AttributeSet set, int[] attrs, int defStyleAttr,
            int defStyleRes) {
        return getTheme().obtainStyledAttributes(set, attrs, defStyleAttr, defStyleRes);
    }
}
