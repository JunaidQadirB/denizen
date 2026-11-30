package android.webkit;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Android's special file URLs for a WebView, on a Mac: file:///android_asset/ (the APK's
 * assets/) and file:///android_res/ (its resources). WKWebView reads only real files, so
 * the APK's assets are extracted once per APK version into the app's cache, and resources
 * are copied out on first use. The WebView may read the app's data directory (its own
 * files and those copies) and nothing else.
 */
final class LocalFiles {
    private static final String ASSET = "file:///android_asset/";
    private static final String RES = "file:///android_res/";

    private LocalFiles() {}

    /** The directory WebKit may read: the app's data directory. */
    static String readRoot(Context context) {
        File data = context.getDataDir();
        return data == null ? "" : data.getAbsolutePath();
    }

    /** url with android_asset and android_res mapped onto real files. */
    static String resolve(Context context, String url) {
        try {
            if (url.startsWith(ASSET)) {
                File root = assets(context);
                return root == null ? url : fileUrl(new File(root, android.net.Uri.decode(stripQuery(url.substring(ASSET.length())))), url);
            }
            if (url.startsWith(RES)) {
                File f = resource(context, stripQuery(url.substring(RES.length())));
                return f == null ? url : fileUrl(f, url);
            }
        } catch (IOException | RuntimeException e) {
            android.util.Log.w("WebView", "cannot map " + url + ": " + e);
        }
        return url;
    }

    private static String stripQuery(String path) {
        int cut = path.length();
        for (char c : new char[] {'?', '#'}) {
            int i = path.indexOf(c);
            if (i >= 0 && i < cut) cut = i;
        }
        return path.substring(0, cut);
    }

    /** The real file's URL, keeping the original's query and fragment. */
    private static String fileUrl(File f, String original) {
        String tail = "";
        int q = original.indexOf('?');
        int h = original.indexOf('#');
        int cut = q >= 0 && (h < 0 || q < h) ? q : h;
        if (cut >= 0) tail = original.substring(cut);
        return android.net.Uri.fromFile(f).toString() + tail;
    }

    /** The APK's assets/, extracted under cache/denizen-webview-assets/<apk version>/. */
    private static synchronized File assets(Context context) throws IOException {
        String apk = context.getApplicationInfo().sourceDir;
        if (apk == null) return null;
        File apkFile = new File(apk);
        String version = apkFile.length() + "-" + apkFile.lastModified();
        File base = new File(context.getCacheDir(), "denizen-webview-assets");
        File root = new File(base, version);
        File done = new File(root, ".complete");
        if (done.isFile()) return root;
        deleteTree(base);
        root.mkdirs();
        try (ZipFile zip = new ZipFile(apkFile)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            String rootPath = root.getCanonicalPath() + File.separator;
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                String name = e.getName();
                if (!name.startsWith("assets/") || e.isDirectory()) continue;
                File out = new File(root, name.substring("assets/".length()));
                if (!out.getCanonicalPath().startsWith(rootPath)) continue;  // no ../ escapes
                out.getParentFile().mkdirs();
                try (InputStream in = zip.getInputStream(e); FileOutputStream os = new FileOutputStream(out)) {
                    copy(in, os);
                }
            }
        }
        new FileOutputStream(done).close();
        return root;
    }

    /** file:///android_res/<type>/<name.ext>: the resource of that type and name, copied out. */
    private static File resource(Context context, String path) throws IOException {
        int slash = path.indexOf('/');
        if (slash < 0) return null;
        String type = path.substring(0, slash);
        String file = path.substring(slash + 1);
        int dot = file.lastIndexOf('.');
        String name = dot > 0 ? file.substring(0, dot) : file;
        int id = context.getResources().getIdentifier(name, type, context.getPackageName());
        if (id == 0) return null;
        File out = new File(new File(context.getCacheDir(), "denizen-webview-res"), type + "/" + file);
        out.getParentFile().mkdirs();
        try (InputStream in = context.getResources().openRawResource(id); FileOutputStream os = new FileOutputStream(out)) {
            copy(in, os);
        }
        return out;
    }

    /** Writes a page loaded with a file: base URL next to the files it refers to; its URL. */
    static String writePage(Context context, String baseUrl, String html) throws IOException {
        String base = resolve(context, baseUrl);
        File dir = new File(android.net.Uri.parse(base).getPath());
        if (!base.endsWith("/")) dir = dir.getParentFile();
        if (dir == null || !dir.isDirectory()) dir = context.getCacheDir();
        File page = new File(dir, ".denizen-page-" + Integer.toHexString(html.hashCode()) + ".html");
        try (FileOutputStream os = new FileOutputStream(page)) {
            os.write(html.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        return android.net.Uri.fromFile(page).toString();
    }

    private static void copy(InputStream in, java.io.OutputStream out) throws IOException {
        byte[] buf = new byte[65536];
        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    }

    private static void deleteTree(File f) {
        File[] children = f.listFiles();
        if (children != null) for (File c : children) deleteTree(c);
        f.delete();
    }
}
