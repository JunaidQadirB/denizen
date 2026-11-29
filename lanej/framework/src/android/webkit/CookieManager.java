package android.webkit;

import android.app.ActivityThread;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.List;

/**
 * The app's web cookies: the WKHTTPCookieStore of its own website data store. Android's
 * getCookie answers at once, while WebKit's store answers asynchronously, so a mirror of the
 * store is kept here: the native side sends every change (WKHTTPCookieStoreObserver), and
 * setCookie writes both.
 */
public class CookieManager {
    private static CookieManager sInstance;

    static {
        WebKitLoader.ensure();
    }

    /** One cookie, as the mirror keeps it. */
    private static final class Cookie {
        final String domain;  // a leading '.' matches subdomains
        final String path;
        final String name;
        final String value;
        final boolean secure;
        final long expires;  // ms since the epoch, or -1 for a session cookie

        Cookie(String domain, String path, String name, String value, boolean secure, long expires) {
            this.domain = domain;
            this.path = path == null || path.isEmpty() ? "/" : path;
            this.name = name;
            this.value = value;
            this.secure = secure;
            this.expires = expires;
        }

        boolean matches(Uri uri, long now) {
            String host = uri.getHost();
            if (host == null || (expires >= 0 && expires <= now)) return false;
            if (secure && !"https".equals(uri.getScheme())) return false;
            String d = domain.startsWith(".") ? domain.substring(1) : domain;
            boolean hostOk = host.equalsIgnoreCase(d) || (host.toLowerCase().endsWith("." + d.toLowerCase()));
            String p = uri.getPath() == null || uri.getPath().isEmpty() ? "/" : uri.getPath();
            return hostOk && p.startsWith(path);
        }
    }

    private final List<Cookie> mCookies = new ArrayList<>();
    private boolean mAccept = true;
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private CookieManager() {}

    public static synchronized CookieManager getInstance() {
        if (sInstance == null) {
            sInstance = new CookieManager();
            android.app.Application app = ActivityThread.currentApplication();
            nativeInit(sInstance, app == null ? "" : app.getPackageName());
        }
        return sInstance;
    }

    public synchronized void setAcceptCookie(boolean accept) { mAccept = accept; }
    public synchronized boolean acceptCookie() { return mAccept; }
    public void setAcceptThirdPartyCookies(WebView webview, boolean accept) {}
    public boolean acceptThirdPartyCookies(WebView webview) { return false; }
    public static boolean allowFileSchemeCookies() { return false; }
    public static void setAcceptFileSchemeCookies(boolean accept) {}

    /** value: one Set-Cookie header ("name=value; Path=/; Max-Age=60"). */
    public void setCookie(String url, String value) { setCookie(url, value, null); }

    public void setCookie(String url, String value, ValueCallback<Boolean> callback) {
        if (!acceptCookie() || url == null || value == null) {
            reply(callback, false);
            return;
        }
        Cookie c = parse(Uri.parse(url), value);
        if (c == null) {
            reply(callback, false);
            return;
        }
        synchronized (this) {
            remember(c);  // readable at once, as on Android; the store's own report follows
        }
        nativeSetCookie(url, value);
        reply(callback, true);
    }

    /** A Set-Cookie header for a cookie from uri: name=value, then Domain, Path, Secure, Expires or Max-Age. */
    private static Cookie parse(Uri uri, String header) {
        String[] parts = header.split(";");
        int eq = parts[0].indexOf('=');
        if (eq <= 0 || uri.getHost() == null) return null;
        String name = parts[0].substring(0, eq).trim();
        String value = parts[0].substring(eq + 1).trim();
        String domain = uri.getHost();
        String path = "/";
        boolean secure = false;
        long expires = -1;
        for (int i = 1; i < parts.length; i++) {
            String p = parts[i].trim();
            int e = p.indexOf('=');
            String key = (e < 0 ? p : p.substring(0, e)).trim().toLowerCase(java.util.Locale.ROOT);
            String v = e < 0 ? "" : p.substring(e + 1).trim();
            switch (key) {
                case "domain": domain = v.startsWith(".") ? v : "." + v; break;
                case "path": path = v; break;
                case "secure": secure = true; break;
                case "max-age":
                    try {
                        expires = System.currentTimeMillis() + Long.parseLong(v) * 1000;
                    } catch (NumberFormatException ignored) {
                        // a malformed Max-Age is ignored, as browsers do
                    }
                    break;
                case "expires":
                    if (expires < 0) {
                        try {
                            expires = new java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz",
                                    java.util.Locale.US).parse(v).getTime();
                        } catch (java.text.ParseException ignored) {
                            // an unreadable date leaves a session cookie, as browsers do
                        }
                    }
                    break;
                default: break;  // HttpOnly, SameSite: not needed to answer getCookie
            }
        }
        return new Cookie(domain, path, name, value, secure, expires);
    }

    /** Adds c, replacing a cookie with the same name, domain and path. */
    private void remember(Cookie c) {
        for (int i = mCookies.size() - 1; i >= 0; i--) {
            Cookie o = mCookies.get(i);
            if (o.name.equals(c.name) && o.domain.equalsIgnoreCase(c.domain) && o.path.equals(c.path)) mCookies.remove(i);
        }
        mCookies.add(c);
    }

    /** "name=value; name2=value2" for the cookies a request to url would carry, or null. */
    public synchronized String getCookie(String url) {
        if (url == null) return null;
        Uri uri = Uri.parse(url);
        long now = System.currentTimeMillis();
        StringBuilder sb = new StringBuilder();
        for (Cookie c : mCookies) {
            if (!c.matches(uri, now)) continue;
            if (sb.length() > 0) sb.append("; ");
            sb.append(c.name).append('=').append(c.value);
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    public synchronized boolean hasCookies() {
        long now = System.currentTimeMillis();
        for (Cookie c : mCookies) {
            if (c.expires < 0 || c.expires > now) return true;
        }
        return false;
    }

    public void removeAllCookies(ValueCallback<Boolean> callback) {
        boolean had = hasCookies();
        nativeRemoveCookies(false);
        reply(callback, had);
    }

    public void removeSessionCookies(ValueCallback<Boolean> callback) {
        boolean had;
        synchronized (this) {
            had = false;
            for (Cookie c : mCookies) had |= c.expires < 0;
        }
        nativeRemoveCookies(true);
        reply(callback, had);
    }

    @Deprecated public void removeAllCookie() { removeAllCookies(null); }
    @Deprecated public void removeSessionCookie() { removeSessionCookies(null); }
    @Deprecated public void removeExpiredCookie() {}

    /** WebKit writes the store itself. */
    public void flush() {}

    private void reply(ValueCallback<Boolean> callback, boolean value) {
        if (callback != null) mHandler.post(() -> callback.onReceiveValue(value));
    }

    /**
     * From the native observer: the store's whole contents, six strings per cookie (domain,
     * path, name, value, "1" when secure, expiry in ms or "-1").
     */
    private synchronized void onCookiesChanged(String[] flat) {
        mCookies.clear();
        for (int i = 0; i + 5 < flat.length; i += 6) {
            mCookies.add(new Cookie(flat[i], flat[i + 1], flat[i + 2], flat[i + 3], "1".equals(flat[i + 4]),
                    Long.parseLong(flat[i + 5])));
        }
    }

    private static native void nativeInit(CookieManager self, String packageName);
    private static native void nativeSetCookie(String url, String setCookieHeader);
    private static native void nativeRemoveCookies(boolean sessionOnly);
}
