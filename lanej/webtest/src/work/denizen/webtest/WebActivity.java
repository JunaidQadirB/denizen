package work.denizen.webtest;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * Exercises android.webkit on the Mac: a local page that calls a @JavascriptInterface and logs
 * to the console, evaluateJavascript, shouldOverrideUrlLoading, CookieManager, and a drawn
 * button over the WebView (the click must reach the button, not the page under it).
 */
public class WebActivity extends Activity {
    private static final String TAG = "WebTest";
    private static final String BASE = "https://denizen.test/";
    // CSS px are points, as the window's dp: the top bar spans 0-120, the link sits at y 300.
    private static final String PAGE = "<!doctype html><html><head><title>Web Test Page</title>"
            + "<meta name=viewport content='width=device-width'><style>"
            + "body{margin:0;font:20px -apple-system,sans-serif;background:#e8f0ff}"
            + "#top{height:120px;background:#3b82f6;color:#fff;padding:16px;box-sizing:border-box}"
            + "#next{position:absolute;top:300px;left:20px;font-size:28px}</style></head><body>"
            + "<div id=top onclick=\"Denizen.clicked('top')\">Web page</div>"
            + "<a id=next href='denizen://next'>next</a>"
            + "<script>document.addEventListener('mousedown',function(e){console.log('mousedown at '+e.clientX+','+e.clientY)});"
            + "console.log('page ready, bridge says ' + Denizen.hello('web') + ', cookie ' + document.cookie);"
            + "</script></body></html>";

    /** What page JavaScript may call, as window.Denizen. */
    public static final class Bridge {
        @JavascriptInterface
        public String hello(String who) {
            return "hello " + who;
        }

        @JavascriptInterface
        public void clicked(String what) {
            Log.i(TAG, "web clicked: " + what);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.web);
        CookieManager cookies = CookieManager.getInstance();
        cookies.setCookie(BASE, "flavor=mint; Path=/");
        Log.i(TAG, "cookie: " + cookies.getCookie(BASE));

        final WebView web = findViewById(R.id.web);
        web.getSettings().setJavaScriptEnabled(true);
        web.addJavascriptInterface(new Bridge(), "Denizen");
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage m) {
                Log.i(TAG, "console: " + m.message());
                return true;
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Log.i(TAG, "override: " + request.getUrl());
                return true;  // the app handles denizen:// itself
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                Log.i(TAG, "page finished: " + url);
                view.evaluateJavascript("document.title", value -> Log.i(TAG, "evaluate: " + value));
            }
        });
        findViewById(R.id.native_button).setOnClickListener(v -> Log.i(TAG, "native button clicked"));
        web.loadDataWithBaseURL(BASE, PAGE, "text/html", "UTF-8", null);
    }
}
