package android.webkit;

import android.graphics.Bitmap;

/** One entry of a WebView's back/forward list. */
public class WebHistoryItem implements Cloneable {
    private final String mUrl;
    private final String mOriginalUrl;
    private final String mTitle;

    /** @hide */
    public WebHistoryItem(String url, String originalUrl, String title) {
        mUrl = url;
        mOriginalUrl = originalUrl;
        mTitle = title;
    }

    public String getUrl() { return mUrl; }
    public String getOriginalUrl() { return mOriginalUrl; }
    public String getTitle() { return mTitle; }
    public Bitmap getFavicon() { return null; }

    @Override
    protected WebHistoryItem clone() { return new WebHistoryItem(mUrl, mOriginalUrl, mTitle); }
}
