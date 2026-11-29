package android.webkit;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** File extensions and MIME types, both ways (the common web types). */
public class MimeTypeMap {
    private static final String[] PAIRS = {
        "html", "text/html", "htm", "text/html", "css", "text/css", "js", "text/javascript",
        "json", "application/json", "txt", "text/plain", "xml", "text/xml", "csv", "text/csv",
        "png", "image/png", "jpg", "image/jpeg", "jpeg", "image/jpeg", "gif", "image/gif", "webp", "image/webp",
        "svg", "image/svg+xml", "ico", "image/x-icon", "bmp", "image/bmp", "pdf", "application/pdf",
        "zip", "application/zip", "apk", "application/vnd.android.package-archive", "mp3", "audio/mpeg",
        "ogg", "audio/ogg", "wav", "audio/x-wav", "mp4", "video/mp4", "webm", "video/webm",
        "woff", "font/woff", "woff2", "font/woff2", "ttf", "font/ttf", "otf", "font/otf",
        "wasm", "application/wasm", "doc", "application/msword", "epub", "application/epub+zip",
    };
    // After PAIRS: static fields initialise in order, and the constructor reads PAIRS.
    private static final MimeTypeMap SINGLETON = new MimeTypeMap();

    private final Map<String, String> mByExtension = new HashMap<>();
    private final Map<String, String> mByMime = new HashMap<>();

    private MimeTypeMap() {
        for (int i = 0; i < PAIRS.length; i += 2) {
            mByExtension.put(PAIRS[i], PAIRS[i + 1]);
            mByMime.putIfAbsent(PAIRS[i + 1], PAIRS[i]);
        }
    }

    public static MimeTypeMap getSingleton() { return SINGLETON; }

    /** The extension of a URL's path, without the dot, or "". */
    public static String getFileExtensionFromUrl(String url) {
        if (url == null) return "";
        String path = url.replaceAll("[?#].*$", "");
        int slash = path.lastIndexOf('/');
        String name = path.substring(slash + 1);
        int dot = name.lastIndexOf('.');
        return dot >= 0 && name.substring(dot + 1).matches("[a-zA-Z_0-9.\\-()%]+") ? name.substring(dot + 1) : "";
    }

    public boolean hasExtension(String extension) { return extension != null && mByExtension.containsKey(extension.toLowerCase(Locale.ROOT)); }
    public String getMimeTypeFromExtension(String extension) { return extension == null ? null : mByExtension.get(extension.toLowerCase(Locale.ROOT)); }
    public boolean hasMimeType(String mimeType) { return mimeType != null && mByMime.containsKey(mimeType.toLowerCase(Locale.ROOT)); }
    public String getExtensionFromMimeType(String mimeType) { return mimeType == null ? null : mByMime.get(mimeType.toLowerCase(Locale.ROOT)); }
}
