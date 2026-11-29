package android.webkit;

import android.graphics.Bitmap;
import android.view.View;

/** Told about the page's title, progress and console, and asked to show its dialogs. */
public class WebChromeClient {
    public WebChromeClient() {}

    public void onProgressChanged(WebView view, int newProgress) {}
    public void onReceivedTitle(WebView view, String title) {}
    public void onReceivedIcon(WebView view, Bitmap icon) {}

    @Deprecated
    public void onConsoleMessage(String message, int lineNumber, String sourceID) {}

    public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
        onConsoleMessage(consoleMessage.message(), consoleMessage.lineNumber(), consoleMessage.sourceId());
        return false;
    }

    /** Return true and answer through result to show the dialog yourself; false lets the WebView show it. */
    public boolean onJsAlert(WebView view, String url, String message, JsResult result) { return false; }
    public boolean onJsConfirm(WebView view, String url, String message, JsResult result) { return false; }
    public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, JsPromptResult result) { return false; }
    public boolean onJsBeforeUnload(WebView view, String url, String message, JsResult result) { return false; }

    public void onShowCustomView(View view, CustomViewCallback callback) {}
    public void onHideCustomView() {}
    public Bitmap getDefaultVideoPoster() { return null; }
    public View getVideoLoadingProgressView() { return null; }

    /** Called back when a custom (fullscreen) view is dismissed. */
    public interface CustomViewCallback {
        void onCustomViewHidden();
    }
}
