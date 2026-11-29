package android.webkit;

import android.content.Context;

/**
 * A WebView's settings. JavaScript, the user agent and text zoom map onto the WKWebView; the
 * rest are kept and reported back, since WKWebView has no switch for them (DOM storage, for
 * one, is always on, in the app's own data store).
 */
public abstract class WebSettings {
    public static final int LOAD_DEFAULT = -1;
    public static final int LOAD_NORMAL = 0;
    public static final int LOAD_CACHE_ELSE_NETWORK = 1;
    public static final int LOAD_NO_CACHE = 2;
    public static final int LOAD_CACHE_ONLY = 3;
    public static final int MIXED_CONTENT_ALWAYS_ALLOW = 0;
    public static final int MIXED_CONTENT_NEVER_ALLOW = 1;
    public static final int MIXED_CONTENT_COMPATIBILITY_MODE = 2;

    public enum LayoutAlgorithm { NORMAL, SINGLE_COLUMN, NARROW_COLUMNS, TEXT_AUTOSIZING }

    public enum PluginState { ON, ON_DEMAND, OFF }

    /** @hide */
    protected WebSettings() {}

    /** WebKit's own user agent, as WebView reports it before any change. */
    public static String getDefaultUserAgent(Context context) { return WebView.defaultUserAgent(); }

    public abstract void setJavaScriptEnabled(boolean flag);
    public abstract boolean getJavaScriptEnabled();
    public abstract void setUserAgentString(String ua);
    public abstract String getUserAgentString();
    public abstract void setTextZoom(int textZoom);
    public abstract int getTextZoom();
    public abstract void setDomStorageEnabled(boolean flag);
    public abstract boolean getDomStorageEnabled();
    public abstract void setDatabaseEnabled(boolean flag);
    public abstract boolean getDatabaseEnabled();
    public abstract void setCacheMode(int mode);
    public abstract int getCacheMode();
    public abstract void setMixedContentMode(int mode);
    public abstract int getMixedContentMode();
    public abstract void setLoadWithOverviewMode(boolean overview);
    public abstract boolean getLoadWithOverviewMode();
    public abstract void setUseWideViewPort(boolean use);
    public abstract boolean getUseWideViewPort();
    public abstract void setSupportZoom(boolean support);
    public abstract boolean supportZoom();
    public abstract void setBuiltInZoomControls(boolean enabled);
    public abstract boolean getBuiltInZoomControls();
    public abstract void setDisplayZoomControls(boolean enabled);
    public abstract boolean getDisplayZoomControls();
    public abstract void setAllowFileAccess(boolean allow);
    public abstract boolean getAllowFileAccess();
    public abstract void setAllowContentAccess(boolean allow);
    public abstract boolean getAllowContentAccess();
    public abstract void setMediaPlaybackRequiresUserGesture(boolean require);
    public abstract boolean getMediaPlaybackRequiresUserGesture();
    public abstract void setJavaScriptCanOpenWindowsAutomatically(boolean flag);
    public abstract boolean getJavaScriptCanOpenWindowsAutomatically();
    public abstract void setSupportMultipleWindows(boolean support);
    public abstract boolean supportMultipleWindows();
    public abstract void setGeolocationEnabled(boolean flag);
    public abstract void setLoadsImagesAutomatically(boolean flag);
    public abstract boolean getLoadsImagesAutomatically();
    public abstract void setBlockNetworkImage(boolean flag);
    public abstract boolean getBlockNetworkImage();
    public abstract void setBlockNetworkLoads(boolean flag);
    public abstract boolean getBlockNetworkLoads();
    public abstract void setDefaultTextEncodingName(String encoding);
    public abstract String getDefaultTextEncodingName();
    public abstract void setLayoutAlgorithm(LayoutAlgorithm l);
    public abstract LayoutAlgorithm getLayoutAlgorithm();
    public abstract void setSaveFormData(boolean save);
    public abstract void setOffscreenPreRaster(boolean enabled);
    public abstract void setSafeBrowsingEnabled(boolean enabled);
    public abstract boolean getSafeBrowsingEnabled();
    public abstract void setAllowFileAccessFromFileURLs(boolean flag);
    public abstract void setAllowUniversalAccessFromFileURLs(boolean flag);
    public abstract void setMinimumFontSize(int size);
    public abstract int getMinimumFontSize();
    public abstract void setDefaultFontSize(int size);
    public abstract int getDefaultFontSize();
}
