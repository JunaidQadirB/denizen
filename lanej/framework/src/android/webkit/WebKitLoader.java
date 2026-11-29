package android.webkit;

/**
 * @hide Opens the native side of android.webkit (libdenizen-webkit.dylib, which links WebKit) the
 * first time an app uses WebView or CookieManager, so apps without a WebView never load WebKit.
 */
final class WebKitLoader {
    private static boolean sLoaded;

    private WebKitLoader() {}

    static synchronized void ensure() {
        if (sLoaded) return;
        nativeLoad();  // throws UnsatisfiedLinkError, with the reason, when the library is missing
        sLoaded = true;
    }

    private static native void nativeLoad();
}
