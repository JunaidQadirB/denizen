package android.content;

import android.content.res.AssetManager;
import android.content.res.Resources;
import android.os.Looper;

/** The app's view of its environment (the subset lane J2 needs). */
public abstract class Context {
    public static final String LAYOUT_INFLATER_SERVICE = "layout_inflater";
    public static final String WINDOW_SERVICE = "window";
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
        return getResources().getColor(id);
    }
}
