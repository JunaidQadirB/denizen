package android.webkit;

/** Settings for service workers' network loads (kept, as WKWebView manages them itself). */
public abstract class ServiceWorkerWebSettings {
    private int mCacheMode = WebSettings.LOAD_DEFAULT;
    private boolean mContentAccess = true;
    private boolean mFileAccess;
    private boolean mBlockNetworkLoads;

    public void setCacheMode(int mode) { mCacheMode = mode; }
    public int getCacheMode() { return mCacheMode; }
    public void setAllowContentAccess(boolean allow) { mContentAccess = allow; }
    public boolean getAllowContentAccess() { return mContentAccess; }
    public void setAllowFileAccess(boolean allow) { mFileAccess = allow; }
    public boolean getAllowFileAccess() { return mFileAccess; }
    public void setBlockNetworkLoads(boolean flag) { mBlockNetworkLoads = flag; }
    public boolean getBlockNetworkLoads() { return mBlockNetworkLoads; }
}
