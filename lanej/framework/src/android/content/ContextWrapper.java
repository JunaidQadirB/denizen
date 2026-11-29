package android.content;

import android.content.res.AssetManager;
import android.content.res.Resources;
import android.os.Looper;

/** A Context that delegates to another (its base). */
public class ContextWrapper extends Context {
    private Context base;

    public ContextWrapper(Context base) {
        this.base = base;
    }

    protected void attachBaseContext(Context base) {
        if (this.base != null) {
            throw new IllegalStateException("Base context already set");
        }
        this.base = base;
    }

    public Context getBaseContext() { return base; }

    @Override public Resources getResources() { return base.getResources(); }
    @Override public AssetManager getAssets() { return base.getAssets(); }
    @Override public String getPackageName() { return base.getPackageName(); }
    @Override public Context getApplicationContext() { return base.getApplicationContext(); }
    @Override public ClassLoader getClassLoader() { return base.getClassLoader(); }
    @Override public Looper getMainLooper() { return base.getMainLooper(); }
    @Override public Object getSystemService(String name) { return base.getSystemService(name); }
    @Override public java.io.File getFilesDir() { return base.getFilesDir(); }
    @Override public java.io.File getCacheDir() { return base.getCacheDir(); }
    @Override public Resources.Theme getTheme() { return base.getTheme(); }
    @Override public void setTheme(int resid) { base.setTheme(resid); }
    @Override public void startActivity(Intent intent) { base.startActivity(intent); }
}
