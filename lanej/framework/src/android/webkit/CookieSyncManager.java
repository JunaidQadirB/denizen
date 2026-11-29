package android.webkit;

import android.content.Context;

/** Deprecated since API 21: cookies are kept in sync by CookieManager; this does nothing. */
@Deprecated
public final class CookieSyncManager {
    private static CookieSyncManager sInstance;

    private CookieSyncManager() {}

    public static synchronized CookieSyncManager createInstance(Context context) {
        if (sInstance == null) sInstance = new CookieSyncManager();
        return sInstance;
    }

    public static synchronized CookieSyncManager getInstance() {
        if (sInstance == null) throw new IllegalStateException("CookieSyncManager::createInstance() needs to be called");
        return sInstance;
    }

    public void sync() {}
    public void resetSync() {}
    public void startSync() {}
    public void stopSync() {}
}
