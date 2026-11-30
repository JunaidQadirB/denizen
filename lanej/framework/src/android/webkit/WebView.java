package android.webkit;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.Log;
import android.util.SparseArray;
import android.view.NativeOverlay;
import android.widget.AbsoluteLayout;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Web content, shown by a macOS WKWebView. The WKWebView is a native overlay (see
 * NativeOverlay): it sits behind the window's drawn tiles at this view's place, and onDraw
 * opens the hole it shows through, so drawn views can overlap it and parents clip it as they
 * would any view. Each app has its own website data store (cookies, local storage, caches).
 *
 * WebKit and the WKWebView come up after this view's first draw, so they never delay the
 * window's first frame: calls made before that are queued and run in order once the WKWebView
 * exists (a WebView that is never drawn gets it shortly after it is attached, or at once when
 * it is used off-window).
 *
 * Calls arrive and callbacks are made on the main thread. JavaScript interface methods run on
 * the main thread too (Android runs them on a binder thread); a method that blocks waiting for
 * the main thread would hang here.
 */
public class WebView extends AbsoluteLayout {
    private static final String TAG = "WebView";
    private static final String BRIDGE_PREFIX = "denizen-bridge:";
    private static final long CREATE_FALLBACK_MS = 250;  // a WebView attached but not drawn
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean sDebuggingEnabled;

    private long mNative;  // the WKWebView (an NSView), with callbacks into this object; 0 until made
    private NativeOverlay mOverlay;
    private final List<Runnable> mPending = new ArrayList<>();  // calls made before the WKWebView existed
    private final Runnable mCreate = this::ensureNative;
    private boolean mAttached;
    private boolean mDrawsBackground = true;
    private final Settings mSettings = new Settings();
    private WebViewClient mClient = new WebViewClient();
    private WebChromeClient mChrome;
    private DownloadListener mDownloadListener;
    private final Map<String, Object> mInterfaces = new LinkedHashMap<>();
    private final SparseArray<ValueCallback<String>> mEvalCallbacks = new SparseArray<>();
    private int mNextCallback = 1;
    private int mProgress;
    private boolean mDestroyed;
    private String mOriginalUrl;

    public WebView(Context context) { this(context, null); }
    public WebView(Context context, AttributeSet attrs) { this(context, attrs, 0); }

    public WebView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setWillNotDraw(false);
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    public WebView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        this(context, attrs, defStyleAttr);
    }

    /** As on Android: lets Safari's Web Inspector attach to WebViews created afterwards. */
    public static void setWebContentsDebuggingEnabled(boolean enabled) { sDebuggingEnabled = enabled; }

    // ---- static calls about the WebView provider (on Android, the WebView APK)

    /** The class loader of the WebView implementation: ours lives in the framework. */
    public static ClassLoader getWebViewClassLoader() { return WebView.class.getClassLoader(); }

    /** The WebView provider package. Here it is WebKit; apps compare the version, so give one. */
    public static android.content.pm.PackageInfo getCurrentWebViewPackage() {
        android.content.pm.PackageInfo info = new android.content.pm.PackageInfo();
        info.packageName = "com.android.webview";
        info.versionName = "120.0.6099.0";
        info.versionCode = 609900000;
        return info;
    }

    public static void setDataDirectorySuffix(String suffix) {}
    public static void disableWebView() {}
    public static void startSafeBrowsing(Context context, ValueCallback<Boolean> callback) {
        if (callback != null) callback.onReceiveValue(false);
    }
    public static void setSafeBrowsingAllowlist(java.util.Set<String> hosts, ValueCallback<Boolean> callback) {
        if (callback != null) callback.onReceiveValue(true);
    }
    public static android.net.Uri getSafeBrowsingPrivacyPolicyUrl() {
        return android.net.Uri.parse("https://policies.google.com/privacy");
    }
    public static void clearClientCertPreferences(Runnable onCleared) {
        if (onCleared != null) onCleared.run();
    }
    public static void enableSlowWholeDocumentDraw() {}

    public void setRendererPriorityPolicy(int rendererRequestedPriority, boolean waivedWhenNotVisible) {}
    public int getRendererRequestedPriority() { return 2; }
    public boolean getRendererPriorityWaivedWhenNotVisible() { return false; }

    /** @hide WebKit's own user agent string. */
    static String defaultUserAgent() {
        WebKitLoader.ensure();
        return nativeDefaultUserAgent();
    }

    /** Makes the WKWebView (loading WebKit first), applies what was set, runs the queued calls. */
    private void ensureNative() {
        if (mNative != 0 || mDestroyed) return;
        WebKitLoader.ensure();
        mNative = nativeCreate(this, getContext().getPackageName(), sDebuggingEnabled);
        mOverlay = new NativeOverlay(this, mNative);
        mSettings.apply();
        if (!mDrawsBackground) nativeSetDrawsBackground(mNative, false);
        if (mAttached) {
            mOverlay.attach();
            invalidate();  // the next frame opens the hole
        }
        List<Runnable> pending = new ArrayList<>(mPending);
        mPending.clear();
        for (Runnable op : pending) op.run();
    }

    /** Runs op on the WKWebView now, or once it exists. */
    private void whenNative(Runnable op) {
        checkAlive();
        if (mNative != 0) {
            op.run();
            return;
        }
        mPending.add(op);
        if (!mAttached) MAIN.post(mCreate);  // used off-window: loads at once, as on Android
    }

    // ---------------------------------------------------------------- view

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                getDefaultSize(getSuggestedMinimumHeight(), heightMeasureSpec));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mAttached = true;
        if (mDestroyed) return;
        if (mNative != 0) {
            mOverlay.attach();
        } else {
            MAIN.postDelayed(mCreate, CREATE_FALLBACK_MS);  // in case it is never drawn (hidden)
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        mAttached = false;
        MAIN.removeCallbacks(mCreate);
        if (mOverlay != null) mOverlay.detach();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mDestroyed) return;
        if (mNative == 0) {
            MAIN.post(mCreate);  // runs after this frame is shown
            return;
        }
        mOverlay.punch(canvas);
    }

    // ---------------------------------------------------------------- loading

    public void loadUrl(String url) { loadUrl(url, Collections.<String, String>emptyMap()); }

    public void loadUrl(String url, Map<String, String> additionalHttpHeaders) {
        checkAlive();
        if (url == null) return;
        if (url.startsWith("javascript:")) {
            evaluateJavascript(Uri.decode(url.substring("javascript:".length())), null);
            return;
        }
        mOriginalUrl = url;
        List<String> headers = new ArrayList<>();
        if (additionalHttpHeaders != null) {
            for (Map.Entry<String, String> e : additionalHttpHeaders.entrySet()) {
                headers.add(e.getKey());
                headers.add(e.getValue());
            }
        }
        String[] flat = headers.toArray(new String[0]);
        String served = servedByApp(url);
        android.util.Log.d("WebView", "loadUrl " + url + (served != null ? " (served by the app)" : ""));
        if (served != null) {
            whenNative(() -> nativeLoadUrl(mNative, served, flat, null));
            return;
        }
        if (url.startsWith("file:")) {
            final String local = LocalFiles.resolve(getContext(), url);
            final String root = LocalFiles.readRoot(getContext());
            whenNative(() -> nativeLoadFileUrl(mNative, local, root));
            return;
        }
        whenNative(() -> nativeLoadUrl(mNative, url, flat, null));
    }

    public void postUrl(String url, byte[] postData) {
        checkAlive();
        mOriginalUrl = url;
        whenNative(() -> nativeLoadUrl(mNative, url, new String[0], postData));
    }

    public void loadData(String data, String mimeType, String encoding) {
        loadDataWithBaseURL(null, data, mimeType, encoding, null);
    }

    public void loadDataWithBaseURL(String baseUrl, String data, String mimeType, String encoding, String historyUrl) {
        checkAlive();
        mOriginalUrl = baseUrl != null ? baseUrl : "about:blank";
        boolean base64 = "base64".equalsIgnoreCase(encoding);
        String body = data == null ? "" : data;
        String mime = mimeType == null ? "text/html" : mimeType;
        if (baseUrl != null && baseUrl.startsWith("file:") && !base64 && mime.startsWith("text/html")) {
            // WebKit lets a page read local files only when it was itself loaded from a file:
            // the page is written next to what it refers to and loaded from there.
            try {
                final String page = LocalFiles.writePage(getContext(), baseUrl, body);
                final String root = LocalFiles.readRoot(getContext());
                whenNative(() -> nativeLoadFileUrl(mNative, page, root));
                return;
            } catch (java.io.IOException e) {
                android.util.Log.w("WebView", "loadDataWithBaseURL(" + baseUrl + "): " + e);
            }
        }
        whenNative(() -> nativeLoadData(mNative, body, mime, base64, baseUrl));
    }

    public void reload() { whenNative(() -> nativeNavigate(mNative, NAV_RELOAD)); }
    public void stopLoading() { whenNative(() -> nativeNavigate(mNative, NAV_STOP)); }
    public boolean canGoBack() { return mNative != 0 && !mDestroyed && nativeCanGo(mNative, -1); }
    public boolean canGoForward() { return mNative != 0 && !mDestroyed && nativeCanGo(mNative, 1); }
    public void goBack() { whenNative(() -> nativeNavigate(mNative, NAV_BACK)); }
    public void goForward() { whenNative(() -> nativeNavigate(mNative, NAV_FORWARD)); }
    public boolean canGoBackOrForward(int steps) { return mNative != 0 && !mDestroyed && nativeCanGo(mNative, steps); }
    public void goBackOrForward(int steps) { whenNative(() -> nativeGoBy(mNative, steps)); }

    /** Before the WKWebView exists, the URL being loaded. */
    public String getUrl() {
        if (mDestroyed) return null;
        return mNative == 0 ? mOriginalUrl : appUrl(nativeGetString(mNative, STRING_URL));
    }

    public String getOriginalUrl() { return mOriginalUrl; }
    public String getTitle() { return mDestroyed || mNative == 0 ? null : nativeGetString(mNative, STRING_TITLE); }
    public int getProgress() { return mProgress; }
    public Bitmap getFavicon() { return null; }
    public float getScale() { return 1f; }
    public int getContentHeight() { return getHeight(); }

    public WebBackForwardList copyBackForwardList() {
        String[] flat = mDestroyed || mNative == 0 ? new String[0] : nativeBackForwardList(mNative);
        // flat: current index, then url, title per entry
        List<WebHistoryItem> items = new ArrayList<>();
        int current = flat.length > 0 ? Integer.parseInt(flat[0]) : -1;
        for (int i = 1; i + 1 < flat.length; i += 2) items.add(new WebHistoryItem(flat[i], flat[i], flat[i + 1]));
        return new WebBackForwardList(items, current);
    }

    /** WKWebView cannot drop its history; the list stays (an app sees it only through goBack). */
    public void clearHistory() {}

    public void clearCache(boolean includeDiskFiles) {
        if (!mDestroyed) whenNative(() -> nativeClearCache(mNative, includeDiskFiles));
    }

    public void clearFormData() {}
    public void clearSslPreferences() {}

    // ---------------------------------------------------------------- JavaScript

    public void evaluateJavascript(String script, ValueCallback<String> resultCallback) {
        checkAlive();
        int id = 0;
        if (resultCallback != null) {
            id = mNextCallback++;
            mEvalCallbacks.put(id, resultCallback);
        }
        int callbackId = id;
        whenNative(() -> nativeEvaluate(mNative, script, callbackId));
    }

    /**
     * Exposes obj's @JavascriptInterface methods to pages as window[name]. As on Android, pages
     * loaded from now on see it; the current page gets it too, at once.
     */
    public void addJavascriptInterface(Object object, String name) {
        checkAlive();
        if (object == null || name == null) return;
        mInterfaces.put(name, object);
        List<String> methods = new ArrayList<>();
        for (Method m : object.getClass().getMethods()) {
            if (m.isAnnotationPresent(JavascriptInterface.class) && !methods.contains(m.getName())) {
                methods.add(m.getName());
            }
        }
        StringBuilder names = new StringBuilder();
        for (String m : methods) {
            if (names.length() > 0) names.append(',');
            names.append(Json.quote(m));
        }
        String script = "(function(){var n=" + Json.quote(name) + ",o={};[" + names + "].forEach(function(k){"
                + "o[k]=function(){var r=prompt(" + Json.quote(BRIDGE_PREFIX) + "+JSON.stringify("
                + "{o:n,m:k,a:Array.prototype.slice.call(arguments)}));return r===null?undefined:JSON.parse(r).v;};});"
                + "window[n]=o;})();";
        whenNative(() -> nativeAddUserScript(mNative, script));
    }

    public void removeJavascriptInterface(String name) {
        mInterfaces.remove(name);
        if (!mDestroyed) whenNative(() -> nativeEvaluate(mNative, "delete window[" + Json.quote(name) + "];", 0));
    }

    // ---------------------------------------------------------------- clients and settings

    public WebSettings getSettings() { return mSettings; }
    public void setWebViewClient(WebViewClient client) { mClient = client != null ? client : new WebViewClient(); }
    public WebViewClient getWebViewClient() { return mClient; }
    public void setWebChromeClient(WebChromeClient client) { mChrome = client; }
    public WebChromeClient getWebChromeClient() { return mChrome; }
    public void setDownloadListener(DownloadListener listener) { mDownloadListener = listener; }

    /** Told about find-in-page matches. */
    public interface FindListener {
        void onFindResultReceived(int activeMatchOrdinal, int numberOfMatches, boolean isDoneCounting);
    }

    /** Find in page is not wired to WebKit yet: no results are reported. */
    public void setFindListener(FindListener listener) {}
    public void findAllAsync(String find) {}
    public void findNext(boolean forward) {}
    public void clearMatches() {}

    @Override
    public void setBackgroundColor(int color) {
        super.setBackgroundColor(color);
        mDrawsBackground = (color >>> 24) == 0xff;
        if (!mDestroyed && mNative != 0) nativeSetDrawsBackground(mNative, mDrawsBackground);
    }

    public void onPause() {}
    public void onResume() {}
    public void pauseTimers() {}
    public void resumeTimers() {}
    public void setInitialScale(int scaleInPercent) {}
    public boolean zoomIn() { return false; }
    public boolean zoomOut() { return false; }
    public void setNetworkAvailable(boolean networkUp) {}

    /** Releases the WKWebView. The WebView must not be used afterwards, as on Android. */
    public void destroy() {
        if (mDestroyed) return;
        mDestroyed = true;
        MAIN.removeCallbacks(mCreate);
        mPending.clear();
        mEvalCallbacks.clear();
        if (mOverlay != null) mOverlay.detach();
        if (mNative != 0) nativeDestroy(mNative);
    }


    private void checkAlive() {
        if (mDestroyed) throw new IllegalStateException("Calling View methods on a destroyed WebView");
    }

    // ---------------------------------------------------------------- shouldInterceptRequest

    private static final String SERVED = "x-denizen-";
    private final java.util.Set<String> mServedOrigins = new java.util.HashSet<>();
    private final Map<String, WebResourceResponse> mFirstAnswers = new java.util.HashMap<>();

    /**
     * An http(s) URL whose origin the app serves itself (its shouldInterceptRequest answers the
     * page), mapped to x-denizen-http(s)://, which the native side routes back to the app for
     * every request; null for an ordinary URL. WKWebView never offers http(s) requests to an app.
     */
    private String servedByApp(String url) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return null;
        Uri u = Uri.parse(url);
        // As Chromium does before asking the app: "https://host" is "https://host/".
        String path = u.getEncodedPath();
        if (path == null || path.isEmpty()) {
            url = u.buildUpon().encodedPath("/").build().toString();
            u = Uri.parse(url);
        }
        String origin = u.getScheme() + "://" + u.getAuthority();
        if (!mServedOrigins.contains(origin)) {
            WebResourceResponse r;
            try {
                r = mClient.shouldInterceptRequest(this, new Request(url, true, false, false, "GET"));
            } catch (RuntimeException e) {
                android.util.Log.w("WebView", "shouldInterceptRequest(" + url + "): " + e);
                r = null;
            }
            if (r == null) {
                android.util.Log.d("WebView", mClient.getClass().getName() + " does not serve " + url);
                return null;
            }
            mServedOrigins.add(origin);
            mFirstAnswers.put(url, r);
        }
        return SERVED + url;
    }

    /** A URL as the app knows it (without the x-denizen- prefix). */
    static String appUrl(String url) {
        return url != null && url.startsWith(SERVED) ? url.substring(SERVED.length()) : url;
    }

    /**
     * The native scheme handler's question: the app's answer to one request, as
     * {status, reason, mime, encoding, headers[], body}, or null to fetch it from the network.
     */
    private Object[] onIntercept(String url, String method, String[] headers, boolean mainFrame) {
        Map<String, String> h = new java.util.LinkedHashMap<>();
        for (int i = 0; i + 1 < headers.length; i += 2) h.put(headers[i], headers[i + 1]);
        WebResourceResponse r = mFirstAnswers.remove(url);
        if (r == null) {
            try {
                r = mClient.shouldInterceptRequest(this, new Request(url, mainFrame, false, false, method).withHeaders(h));
            } catch (RuntimeException e) {
                android.util.Log.w("WebView", "shouldInterceptRequest(" + url + "): " + e);
                return null;
            }
        }
        if (r == null) return null;
        byte[] body = new byte[0];
        if (r.getData() != null) {
            try (java.io.InputStream in = r.getData()) {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                body = out.toByteArray();
            } catch (java.io.IOException e) {
                android.util.Log.w("WebView", "reading the app's response for " + url + ": " + e);
            }
        }
        List<String> rh = new ArrayList<>();
        if (r.getResponseHeaders() != null) {
            for (Map.Entry<String, String> e : r.getResponseHeaders().entrySet()) {
                rh.add(e.getKey());
                rh.add(e.getValue());
            }
        }
        int status = r.getStatusCode() > 0 ? r.getStatusCode() : 200;
        return new Object[] {String.valueOf(status), r.getReasonPhrase(), r.getMimeType(), r.getEncoding(),
                rh.toArray(new String[0]), body};
    }

    // ---------------------------------------------------------------- callbacks from the WKWebView

    /** decidePolicyForNavigationAction: true cancels the navigation (the app handles it). */
    private boolean onShouldOverride(String url, boolean mainFrame, boolean gesture, boolean redirect, String method) {
        url = appUrl(url);
        Request request = new Request(url, mainFrame, gesture, redirect, method);
        if (mainFrame && mClient.shouldOverrideUrlLoading(this, request)) return true;
        // A page of an app-served origin reached by its http(s) URL: load it through the app.
        if (mainFrame && (url.startsWith("http://") || url.startsWith("https://"))) {
            Uri u = Uri.parse(url);
            if (mServedOrigins.contains(u.getScheme() + "://" + u.getAuthority())) {
                loadUrl(url);
                return true;
            }
        }
        return false;
    }

    private void onPageStarted(String url) { mClient.onPageStarted(this, appUrl(url), null); }

    private void onPageFinished(String url) {
        android.util.Log.d("WebView", "page finished " + appUrl(url));
        mClient.onPageFinished(this, appUrl(url));
    }

    private void onReceivedError(String url, boolean mainFrame, int code, String description) {
        android.util.Log.d("WebView", "error " + code + " " + description + " for " + appUrl(url));
        mClient.onReceivedError(this, new Request(appUrl(url), mainFrame, false, false, "GET"), new Error(code, description));
    }

    private void onProgress(int progress) {
        mProgress = progress;
        if (mChrome != null) mChrome.onProgressChanged(this, progress);
    }

    private void onTitle(String title) {
        if (mChrome != null) mChrome.onReceivedTitle(this, title);
    }

    private void onConsole(int level, String message, String source, int line) {
        ConsoleMessage.MessageLevel[] levels = ConsoleMessage.MessageLevel.values();
        ConsoleMessage msg = new ConsoleMessage(message, source, line,
                levels[Math.max(0, Math.min(levels.length - 1, level))]);
        if (mChrome == null || !mChrome.onConsoleMessage(msg)) {
            Log.i(TAG, "console: " + message + " (" + source + ":" + line + ")");
        }
    }

    private void onEvaluateResult(int id, String json) {
        ValueCallback<String> cb = mEvalCallbacks.get(id);
        mEvalCallbacks.remove(id);
        if (cb != null) cb.onReceiveValue(json);
    }

    private void onDownload(String url, String mimeType, long length) {
        if (mDownloadListener != null) {
            mDownloadListener.onDownloadStart(url, mSettings.getUserAgentString(), null, mimeType, length);
        }
    }

    /**
     * A page dialog. kind 0 alert, 1 confirm, 2 prompt (a bridge call when the text starts with
     * the bridge prefix). Returns what the dialog answers right away (the bridge's JSON result),
     * or null when the WebChromeClient took the dialog and will answer later through token;
     * "\u0000default" asks the native side to show its own dialog.
     */
    private String onJsDialog(int kind, String url, String message, String defaultValue, final long token) {
        if (kind == 2 && message != null && message.startsWith(BRIDGE_PREFIX)) {
            return bridgeCall(message.substring(BRIDGE_PREFIX.length()));
        }
        if (mChrome == null) return "\u0000default";
        JsResult.ResultReceiver receiver = r -> nativeJsDialogDone(token, r.getResult(),
                r instanceof JsPromptResult ? ((JsPromptResult) r).getStringResult() : null);
        boolean handled;
        if (kind == 0) {
            handled = mChrome.onJsAlert(this, url, message, new JsResult(receiver));
        } else if (kind == 1) {
            handled = mChrome.onJsConfirm(this, url, message, new JsResult(receiver));
        } else {
            handled = mChrome.onJsPrompt(this, url, message, defaultValue, new JsPromptResult(receiver));
        }
        return handled ? null : "\u0000default";
    }

    /** {o: name, m: method, a: [args]} from a page stub: calls the method, returns {"v": result}. */
    private String bridgeCall(String json) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> call = (Map<String, Object>) Json.parse(json);
            Object target = mInterfaces.get((String) call.get("o"));
            String name = (String) call.get("m");
            List<?> args = (List<?>) call.get("a");
            if (target == null) return "{\"v\":null}";  // never null: null means "answered later"
            for (Method m : target.getClass().getMethods()) {
                if (!m.getName().equals(name) || !m.isAnnotationPresent(JavascriptInterface.class)
                        || m.getParameterTypes().length != args.size() || Modifier.isStatic(m.getModifiers())) {
                    continue;
                }
                Object[] values = new Object[args.size()];
                Class<?>[] types = m.getParameterTypes();
                for (int i = 0; i < values.length; i++) values[i] = Json.toJava(args.get(i), types[i]);
                Object result = m.invoke(target, values);
                return "{\"v\":" + Json.of(m.getReturnType() == void.class ? null : result) + "}";
            }
            Log.w(TAG, "no @JavascriptInterface method " + name + " with " + args.size() + " arguments");
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w(TAG, "JavaScript interface call failed: " + json, e);
        }
        return "{\"v\":null}";
    }

    // ---------------------------------------------------------------- settings

    private final class Settings extends WebSettings {
        /** Sends what was set before the WKWebView existed. */
        void apply() {
            if (mJavaScript) nativeSetJavaScriptEnabled(mNative, true);
            if (mUserAgent != null) nativeSetUserAgent(mNative, mUserAgent);
            if (mTextZoom != 100) nativeSetTextZoom(mNative, mTextZoom);
        }

        private boolean mJavaScript;
        private String mUserAgent;
        private int mTextZoom = 100;
        private boolean mDomStorage;
        private boolean mDatabase;
        private int mCacheMode = LOAD_DEFAULT;
        private int mMixedContent = MIXED_CONTENT_NEVER_ALLOW;
        private boolean mOverview;
        private boolean mWideViewPort;
        private boolean mSupportZoom = true;
        private boolean mBuiltInZoom;
        private boolean mDisplayZoom = true;
        private boolean mFileAccess;
        private boolean mContentAccess = true;
        private boolean mGestureForMedia = true;
        private boolean mJsOpenWindows;
        private boolean mMultipleWindows;
        private boolean mLoadImages = true;
        private boolean mBlockImages;
        private boolean mBlockLoads;
        private String mEncoding = "UTF-8";
        private LayoutAlgorithm mLayout = LayoutAlgorithm.NARROW_COLUMNS;
        private boolean mSafeBrowsing = true;
        private int mMinFontSize = 8;
        private int mDefaultFontSize = 16;

        @Override
        public void setJavaScriptEnabled(boolean flag) {
            mJavaScript = flag;
            if (!mDestroyed && mNative != 0) nativeSetJavaScriptEnabled(mNative, flag);
        }

        @Override public boolean getJavaScriptEnabled() { return mJavaScript; }

        @Override
        public void setUserAgentString(String ua) {
            mUserAgent = ua == null || ua.isEmpty() ? null : ua;
            if (!mDestroyed && mNative != 0) nativeSetUserAgent(mNative, mUserAgent);
        }

        @Override public String getUserAgentString() { return mUserAgent != null ? mUserAgent : defaultUserAgent(); }

        @Override
        public void setTextZoom(int textZoom) {
            mTextZoom = textZoom;
            if (!mDestroyed && mNative != 0) nativeSetTextZoom(mNative, textZoom);
        }

        @Override public int getTextZoom() { return mTextZoom; }
        @Override public void setDomStorageEnabled(boolean flag) { mDomStorage = flag; }
        @Override public boolean getDomStorageEnabled() { return mDomStorage; }
        @Override public void setDatabaseEnabled(boolean flag) { mDatabase = flag; }
        @Override public boolean getDatabaseEnabled() { return mDatabase; }
        @Override public void setCacheMode(int mode) { mCacheMode = mode; }
        @Override public int getCacheMode() { return mCacheMode; }
        @Override public void setMixedContentMode(int mode) { mMixedContent = mode; }
        @Override public int getMixedContentMode() { return mMixedContent; }
        @Override public void setLoadWithOverviewMode(boolean overview) { mOverview = overview; }
        @Override public boolean getLoadWithOverviewMode() { return mOverview; }
        @Override public void setUseWideViewPort(boolean use) { mWideViewPort = use; }
        @Override public boolean getUseWideViewPort() { return mWideViewPort; }
        @Override public void setSupportZoom(boolean support) { mSupportZoom = support; }
        @Override public boolean supportZoom() { return mSupportZoom; }
        @Override public void setBuiltInZoomControls(boolean enabled) { mBuiltInZoom = enabled; }
        @Override public boolean getBuiltInZoomControls() { return mBuiltInZoom; }
        @Override public void setDisplayZoomControls(boolean enabled) { mDisplayZoom = enabled; }
        @Override public boolean getDisplayZoomControls() { return mDisplayZoom; }
        @Override public void setAllowFileAccess(boolean allow) { mFileAccess = allow; }
        @Override public boolean getAllowFileAccess() { return mFileAccess; }
        @Override public void setAllowContentAccess(boolean allow) { mContentAccess = allow; }
        @Override public boolean getAllowContentAccess() { return mContentAccess; }
        @Override public void setMediaPlaybackRequiresUserGesture(boolean require) { mGestureForMedia = require; }
        @Override public boolean getMediaPlaybackRequiresUserGesture() { return mGestureForMedia; }
        @Override public void setJavaScriptCanOpenWindowsAutomatically(boolean flag) { mJsOpenWindows = flag; }
        @Override public boolean getJavaScriptCanOpenWindowsAutomatically() { return mJsOpenWindows; }
        @Override public void setSupportMultipleWindows(boolean support) { mMultipleWindows = support; }
        @Override public boolean supportMultipleWindows() { return mMultipleWindows; }
        @Override public void setGeolocationEnabled(boolean flag) {}
        @Override public void setLoadsImagesAutomatically(boolean flag) { mLoadImages = flag; }
        @Override public boolean getLoadsImagesAutomatically() { return mLoadImages; }
        @Override public void setBlockNetworkImage(boolean flag) { mBlockImages = flag; }
        @Override public boolean getBlockNetworkImage() { return mBlockImages; }
        @Override public void setBlockNetworkLoads(boolean flag) { mBlockLoads = flag; }
        @Override public boolean getBlockNetworkLoads() { return mBlockLoads; }
        @Override public void setDefaultTextEncodingName(String encoding) { mEncoding = encoding; }
        @Override public String getDefaultTextEncodingName() { return mEncoding; }
        @Override public void setLayoutAlgorithm(LayoutAlgorithm l) { mLayout = l; }
        @Override public LayoutAlgorithm getLayoutAlgorithm() { return mLayout; }
        @Override public void setSaveFormData(boolean save) {}
        @Override public void setOffscreenPreRaster(boolean enabled) {}
        @Override public void setSafeBrowsingEnabled(boolean enabled) { mSafeBrowsing = enabled; }
        @Override public boolean getSafeBrowsingEnabled() { return mSafeBrowsing; }
        @Override public void setAllowFileAccessFromFileURLs(boolean flag) {}
        @Override public void setAllowUniversalAccessFromFileURLs(boolean flag) {}
        @Override public void setMinimumFontSize(int size) { mMinFontSize = size; }
        @Override public int getMinimumFontSize() { return mMinFontSize; }
        @Override public void setDefaultFontSize(int size) { mDefaultFontSize = size; }
        @Override public int getDefaultFontSize() { return mDefaultFontSize; }
    }

    // ---------------------------------------------------------------- request and error

    private static final class Request implements WebResourceRequest {
        private final Uri mUrl;
        private final boolean mMainFrame;
        private final boolean mGesture;
        private final boolean mRedirect;
        private final String mMethod;
        private Map<String, String> mHeaders = Collections.emptyMap();

        Request(String url, boolean mainFrame, boolean gesture, boolean redirect, String method) {
            mUrl = Uri.parse(url == null ? "" : url);
            mMainFrame = mainFrame;
            mGesture = gesture;
            mRedirect = redirect;
            mMethod = method == null ? "GET" : method;
        }

        Request withHeaders(Map<String, String> headers) {
            mHeaders = headers;
            return this;
        }

        @Override public Uri getUrl() { return mUrl; }
        @Override public boolean isForMainFrame() { return mMainFrame; }
        @Override public boolean isRedirect() { return mRedirect; }
        @Override public boolean hasGesture() { return mGesture; }
        @Override public String getMethod() { return mMethod; }
        @Override public Map<String, String> getRequestHeaders() { return mHeaders; }
    }

    private static final class Error extends WebResourceError {
        private final int mCode;
        private final String mDescription;

        Error(int code, String description) {
            mCode = code;
            mDescription = description == null ? "" : description;
        }

        @Override public int getErrorCode() { return mCode; }
        @Override public CharSequence getDescription() { return mDescription; }
    }

    // ---------------------------------------------------------------- native

    private static final int NAV_BACK = 0;
    private static final int NAV_FORWARD = 1;
    private static final int NAV_RELOAD = 2;
    private static final int NAV_STOP = 3;
    private static final int STRING_URL = 0;
    private static final int STRING_TITLE = 1;

    private static native long nativeCreate(WebView self, String packageName, boolean inspectable);
    private static native void nativeDestroy(long view);
    private static native void nativeLoadUrl(long view, String url, String[] headers, byte[] postData);
    private static native void nativeLoadFileUrl(long view, String url, String readRoot);
    private static native void nativeLoadData(long view, String data, String mimeType, boolean base64, String baseUrl);
    private static native void nativeNavigate(long view, int what);
    private static native boolean nativeCanGo(long view, int steps);
    private static native void nativeGoBy(long view, int steps);
    private static native String nativeGetString(long view, int which);
    private static native String[] nativeBackForwardList(long view);
    private static native void nativeClearCache(long view, boolean includeDiskFiles);
    private static native void nativeEvaluate(long view, String script, int callbackId);
    private static native void nativeAddUserScript(long view, String source);
    private static native void nativeJsDialogDone(long token, boolean confirmed, String text);
    private static native void nativeSetJavaScriptEnabled(long view, boolean enabled);
    private static native void nativeSetUserAgent(long view, String userAgent);
    private static native void nativeSetTextZoom(long view, int percent);
    private static native void nativeSetDrawsBackground(long view, boolean draws);
    private static native String nativeDefaultUserAgent();
}
