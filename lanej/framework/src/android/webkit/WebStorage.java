package android.webkit;

import android.app.ActivityThread;
import java.util.Collections;
import java.util.Map;

/**
 * The Web Storage API's data (local storage, IndexedDB, Web SQL, app caches). WebKit keeps it in
 * the app's own WKWebsiteDataStore; deleteAllData removes it there. Per-origin usage and quota
 * queries are not answered by WebKit, so they report no origins and no usage.
 */
public class WebStorage {
    private static WebStorage sInstance;

    /** @hide */
    public WebStorage() {}

    public static synchronized WebStorage getInstance() {
        if (sInstance == null) sInstance = new WebStorage();
        return sInstance;
    }

    /** One origin's storage use. */
    public static class Origin {
        private final String mOrigin;
        private final long mQuota;
        private final long mUsage;

        protected Origin(String origin, long quota, long usage) {
            mOrigin = origin;
            mQuota = quota;
            mUsage = usage;
        }

        public String getOrigin() { return mOrigin; }
        public long getQuota() { return mQuota; }
        public long getUsage() { return mUsage; }
    }

    /** Callback for WebChromeClient's legacy quota requests. */
    @Deprecated
    public interface QuotaUpdater {
        void updateQuota(long newQuota);
    }

    public void getOrigins(ValueCallback<Map> callback) {
        if (callback != null) callback.onReceiveValue(Collections.emptyMap());
    }

    public void getUsageForOrigin(String origin, ValueCallback<Long> callback) {
        if (callback != null) callback.onReceiveValue(0L);
    }

    public void getQuotaForOrigin(String origin, ValueCallback<Long> callback) {
        if (callback != null) callback.onReceiveValue(0L);
    }

    @Deprecated public void setQuotaForOrigin(String origin, long quota) {}

    /** Per-origin removal is not wired to WebKit: this origin's data stays (deleteAllData removes it). */
    public void deleteOrigin(String origin) {}

    public void deleteAllData() {
        WebKitLoader.ensure();
        android.app.Application app = ActivityThread.currentApplication();
        nativeDeleteAllData(app == null ? "" : app.getPackageName());
    }

    private static native void nativeDeleteAllData(String packageName);
}
