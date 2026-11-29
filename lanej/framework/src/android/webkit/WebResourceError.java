package android.webkit;

/** Why a load failed: a WebViewClient.ERROR_* code and a description. */
public abstract class WebResourceError {
    public abstract int getErrorCode();
    public abstract CharSequence getDescription();

    /** @hide */
    public WebResourceError() {}
}
