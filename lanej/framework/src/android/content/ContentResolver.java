package android.content;

import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Access to content providers. None are reachable here yet: queries return
 * null and streams throw FileNotFoundException, as for a missing provider.
 */
public class ContentResolver {
    public static final String SCHEME_CONTENT = "content";
    public static final String SCHEME_FILE = "file";
    public static final String SCHEME_ANDROID_RESOURCE = "android.resource";

    /** @hide */
    public ContentResolver(Context context) {}

    public final Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    public final InputStream openInputStream(Uri uri) throws FileNotFoundException {
        if (SCHEME_FILE.equals(uri.getScheme())) {
            return new java.io.FileInputStream(uri.toString().substring("file://".length()));
        }
        throw new FileNotFoundException("No content provider: " + uri);
    }

    public final OutputStream openOutputStream(Uri uri) throws FileNotFoundException {
        if (SCHEME_FILE.equals(uri.getScheme())) {
            return new java.io.FileOutputStream(uri.toString().substring("file://".length()));
        }
        throw new FileNotFoundException("No content provider: " + uri);
    }

    public final String getType(Uri url) { return null; }
    public final void registerContentObserver(Uri uri, boolean notifyForDescendants, ContentObserver observer) {}
    public final void unregisterContentObserver(ContentObserver observer) {}
    public void notifyChange(Uri uri, ContentObserver observer) {}
}
