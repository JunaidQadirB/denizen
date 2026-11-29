package android.webkit;

import java.util.Locale;

/** URL helpers apps use around WebView. */
public final class URLUtil {
    private URLUtil() {}

    public static boolean isHttpUrl(String url) { return url != null && url.toLowerCase(Locale.ROOT).startsWith("http://"); }
    public static boolean isHttpsUrl(String url) { return url != null && url.toLowerCase(Locale.ROOT).startsWith("https://"); }
    public static boolean isNetworkUrl(String url) { return isHttpUrl(url) || isHttpsUrl(url); }
    public static boolean isFileUrl(String url) { return url != null && url.startsWith("file://"); }
    public static boolean isContentUrl(String url) { return url != null && url.startsWith("content:"); }
    public static boolean isDataUrl(String url) { return url != null && url.startsWith("data:"); }
    public static boolean isAboutUrl(String url) { return url != null && url.startsWith("about:"); }
    public static boolean isJavaScriptUrl(String url) { return url != null && url.startsWith("javascript:"); }
    public static boolean isAssetUrl(String url) { return url != null && url.startsWith("file:///android_asset/"); }

    public static boolean isValidUrl(String url) {
        return url != null && !url.isEmpty() && (isNetworkUrl(url) || isFileUrl(url) || isContentUrl(url)
                || isDataUrl(url) || isAboutUrl(url) || isJavaScriptUrl(url));
    }

    /** As Android: http:// prepended to a URL without a scheme. */
    public static String guessUrl(String inUrl) {
        if (inUrl == null) return null;
        String s = inUrl.trim();
        if (s.isEmpty() || s.contains("://") || s.startsWith("about:") || s.startsWith("javascript:")
                || s.startsWith("data:")) {
            return s;
        }
        return "http://" + s;
    }

    /** A file name for a download: the Content-Disposition filename, else the URL's last segment. */
    public static String guessFileName(String url, String contentDisposition, String mimeType) {
        if (contentDisposition != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("filename\\*?=\"?(?:UTF-8'')?([^\";]+)\"?", java.util.regex.Pattern.CASE_INSENSITIVE)
                    .matcher(contentDisposition);
            if (m.find()) return m.group(1).trim();
        }
        String path = url == null ? "" : url.replaceAll("[?#].*$", "");
        String name = path.substring(path.lastIndexOf('/') + 1);
        if (name.isEmpty()) name = "downloadfile";
        if (name.indexOf('.') < 0) {
            String ext = mimeType == null ? null : android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType);
            name += "." + (ext != null ? ext : "bin");
        }
        return name;
    }
}
