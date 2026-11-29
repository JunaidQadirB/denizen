package android.app;

import android.content.Context;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.os.Looper;
import android.view.LayoutInflater;
import java.io.File;

/** The real Context behind Application and Activity. */
final class ContextImpl extends Context {
    private final Resources resources;
    private final String packageName;
    private final ClassLoader classLoader;
    private final File dataDir;
    private Context applicationContext;
    private LayoutInflater inflater;

    ContextImpl(Resources resources, String packageName, ClassLoader classLoader, File dataDir) {
        this.resources = resources;
        this.packageName = packageName;
        this.classLoader = classLoader;
        this.dataDir = dataDir;
    }

    void setApplicationContext(Context app) { applicationContext = app; }

    @Override public Resources getResources() { return resources; }
    @Override public AssetManager getAssets() { return resources.getAssets(); }
    @Override public String getPackageName() { return packageName; }
    @Override public Context getApplicationContext() { return applicationContext; }
    @Override public ClassLoader getClassLoader() { return classLoader; }
    @Override public Looper getMainLooper() { return Looper.getMainLooper(); }

    @Override
    public synchronized Object getSystemService(String name) {
        if (LAYOUT_INFLATER_SERVICE.equals(name)) {
            if (inflater == null) {
                inflater = LayoutInflater.create(this);
            }
            return inflater;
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
