package android.net.http;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.CacheRequest;
import java.net.CacheResponse;
import java.net.ResponseCache;
import java.net.URI;
import java.net.URLConnection;
import java.util.List;
import java.util.Map;

/**
 * Caches HttpURLConnection responses on disk, as Android's: install() makes one in a folder and
 * sets it as the default ResponseCache, which the platform's okhttp-based HttpURLConnection
 * consults. The cache itself is okhttp's (com.android.okhttp.AndroidShimResponseCache, on the
 * boot class path), reached by reflection because the framework is compiled without okhttp.
 */
public final class HttpResponseCache extends ResponseCache implements Closeable {
    private static final String SHIM = "com.android.okhttp.AndroidShimResponseCache";

    private final ResponseCache mDelegate;
    private final File mDirectory;
    private final long mMaxSize;

    private HttpResponseCache(ResponseCache delegate, File directory, long maxSize) {
        mDelegate = delegate;
        mDirectory = directory;
        mMaxSize = maxSize;
    }

    /** The installed cache, or null when the default ResponseCache is not one. */
    public static HttpResponseCache getInstalled() {
        ResponseCache installed = ResponseCache.getDefault();
        return installed instanceof HttpResponseCache ? (HttpResponseCache) installed : null;
    }

    /** Makes (or keeps, when the same folder and size are installed) the cache and sets it as the default. */
    public static synchronized HttpResponseCache install(File directory, long maxSize) throws IOException {
        HttpResponseCache installed = getInstalled();
        if (installed != null && installed.mDirectory.equals(directory) && installed.mMaxSize == maxSize) {
            return installed;
        }
        if (installed != null) installed.close();
        ResponseCache delegate = (ResponseCache) invokeStatic("create", new Class<?>[] {File.class, long.class},
                directory, maxSize);
        HttpResponseCache cache = new HttpResponseCache(delegate, directory, maxSize);
        ResponseCache.setDefault(cache);
        return cache;
    }

    @Override
    public CacheResponse get(URI uri, String requestMethod, Map<String, List<String>> requestHeaders)
            throws IOException {
        return mDelegate.get(uri, requestMethod, requestHeaders);
    }

    @Override
    public CacheRequest put(URI uri, URLConnection urlConnection) throws IOException {
        return mDelegate.put(uri, urlConnection);
    }

    public long size() {
        try {
            return (Long) invoke("size");
        } catch (IOException e) {
            return -1;  // as Android when the size cannot be read
        }
    }

    public long maxSize() { return mMaxSize; }

    public void flush() {
        try {
            invoke("flush");
        } catch (IOException e) {
            android.util.Log.w("HttpResponseCache", "flush failed: " + e);
        }
    }

    public int getNetworkCount() { return intStat("getNetworkCount"); }
    public int getHitCount() { return intStat("getHitCount"); }
    public int getRequestCount() { return intStat("getRequestCount"); }

    /** Uninstalls the cache (when installed) and closes it; its files stay. */
    @Override
    public void close() throws IOException {
        if (ResponseCache.getDefault() == this) ResponseCache.setDefault(null);
        invoke("close");
    }

    /** Uninstalls the cache (when installed) and deletes its files. */
    public void delete() throws IOException {
        if (ResponseCache.getDefault() == this) ResponseCache.setDefault(null);
        invoke("delete");
    }

    private int intStat(String name) {
        try {
            return (Integer) invoke(name);
        } catch (IOException e) {
            return 0;
        }
    }

    private Object invoke(String name) throws IOException {
        try {
            return mDelegate.getClass().getMethod(name).invoke(mDelegate);
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(SHIM + "." + name + " is missing", e);
        }
    }

    private static Object invokeStatic(String name, Class<?>[] types, Object... args) throws IOException {
        try {
            Method m = Class.forName(SHIM).getMethod(name, types);
            return m.invoke(null, args);
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(SHIM + "." + name + " is missing", e);
        }
    }

    /** The cause of a reflective call's failure, rethrown as what the method declared. */
    private static IOException rethrow(InvocationTargetException e) {
        Throwable cause = e.getCause();
        if (cause instanceof IOException) return (IOException) cause;
        if (cause instanceof RuntimeException) throw (RuntimeException) cause;
        if (cause instanceof Error) throw (Error) cause;
        return new IOException(cause);
    }
}
