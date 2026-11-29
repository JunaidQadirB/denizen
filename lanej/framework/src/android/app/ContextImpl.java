package android.app;

import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.inputmethod.InputMethodManager;
import java.io.File;

/** The real Context behind Application and every Activity. */
final class ContextImpl extends Context {
    private final Resources resources;
    private final String packageName;
    private final ClassLoader classLoader;
    private final File dataDir;
    private int themeResource;
    private Resources.Theme theme;
    private Context applicationContext;
    private LayoutInflater inflater;
    private ClipboardManager clipboard;
    private InputMethodManager inputMethod;

    ContextImpl(Resources resources, String packageName, ClassLoader classLoader, File dataDir,
            int themeResource) {
        this.resources = resources;
        this.packageName = packageName;
        this.classLoader = classLoader;
        this.dataDir = dataDir;
        this.themeResource = themeResource;
    }

    void setApplicationContext(Context app) { applicationContext = app; }

    /** The application's theme (manifest, else the target-SDK default). */
    int themeResource() { return themeResource; }

    @Override public Resources getResources() { return resources; }
    @Override public AssetManager getAssets() { return resources.getAssets(); }
    @Override public String getPackageName() { return packageName; }
    @Override public Context getApplicationContext() { return applicationContext; }
    @Override public ClassLoader getClassLoader() { return classLoader; }
    @Override public Looper getMainLooper() { return Looper.getMainLooper(); }

    @Override
    public Resources.Theme getTheme() {
        if (theme == null) {
            theme = resources.newTheme();
            theme.applyStyle(themeResource, true);
        }
        return theme;
    }

    @Override
    public void setTheme(int resid) {
        themeResource = resid;
        theme = null;
    }

    /** From a non-Activity context (no caller to return a result to). */
    @Override
    public void startActivity(Intent intent) {
        ActivityThread.current().startActivity(null, intent, -1);
    }

    @Override
    public synchronized Object getSystemService(String name) {
        if (LAYOUT_INFLATER_SERVICE.equals(name)) {
            if (inflater == null) {
                inflater = LayoutInflater.create(this);
            }
            return inflater;
        }
        if (CLIPBOARD_SERVICE.equals(name)) {
            if (clipboard == null) {
                clipboard = new ClipboardManager();
            }
            return clipboard;
        }
        if (INPUT_METHOD_SERVICE.equals(name)) {
            if (inputMethod == null) {
                inputMethod = new InputMethodManager();
            }
            return inputMethod;
        }
        return null;
    }

    @Override
    public File getFilesDir() {
        return ensureDir(new File(dataDir, "files"));
    }

    @Override
    public File getCacheDir() {
        return ensureDir(new File(dataDir, "cache"));
    }

    private static File ensureDir(File dir) {
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IllegalStateException("Cannot create " + dir);
        }
        return dir;
    }
}
