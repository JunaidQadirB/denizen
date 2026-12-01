package android.content;

import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Access to content providers: the app's own, created from its manifest (ActivityThread
 * installs them), reached in-process by authority. A URI no provider here serves is missing,
 * as on a device without that provider: queries return null, streams throw.
 */
public class ContentResolver {
    /** @hide The user this resolver acts for: there is one user here. */
    public int getUserId() { return 0; }

    public static final String SCHEME_CONTENT = "content";
    public static final String SCHEME_FILE = "file";
    public static final String SCHEME_ANDROID_RESOURCE = "android.resource";
    public static final String CURSOR_ITEM_BASE_TYPE = "vnd.android.cursor.item";
    public static final String CURSOR_DIR_BASE_TYPE = "vnd.android.cursor.dir";
    public static final String QUERY_ARG_SQL_SELECTION = "android:query-arg-sql-selection";
    public static final String QUERY_ARG_SQL_SELECTION_ARGS = "android:query-arg-sql-selection-args";
    public static final String QUERY_ARG_SQL_SORT_ORDER = "android:query-arg-sql-sort-order";
    public static final String QUERY_ARG_LIMIT = "android:query-arg-limit";
    public static final String QUERY_ARG_OFFSET = "android:query-arg-offset";

    private static final Map<String, ContentProvider> sProviders = new ConcurrentHashMap<>();

    /** @hide Makes a provider reachable under each of its ';'-separated authorities. */
    public static void installProvider(String authorities, ContentProvider provider) {
        if (authorities == null) return;
        for (String a : authorities.split(";")) {
            if (!a.isEmpty()) sProviders.put(a, provider);
        }
    }

    /**
     * @hide The provider serving uri's authority, or null. Contacts, SMS, MMS and the call log
     * are served empty (EmptySystemProvider), as on a phone with no such data.
     */
    public static ContentProvider providerFor(Uri uri) {
        if (uri == null || !SCHEME_CONTENT.equals(uri.getScheme()) || uri.getAuthority() == null) return null;
        ContentProvider p = sProviders.get(uri.getAuthority());
        return p != null ? p : emptySystemProvider(uri.getAuthority());
    }

    private static EmptySystemProvider sEmptySystemProvider;

    private static synchronized ContentProvider emptySystemProvider(String authority) {
        for (String a : EmptySystemProvider.AUTHORITIES) {
            if (a.equals(authority)) {
                if (sEmptySystemProvider == null) sEmptySystemProvider = new EmptySystemProvider();
                return sEmptySystemProvider;
            }
        }
        return null;
    }

    /** @hide */
    public ContentResolver(Context context) {}

    public final Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return query(uri, projection, selection, selectionArgs, sortOrder, null);
    }

    public final Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder,
            CancellationSignal cancellationSignal) {
        ContentProvider p = providerFor(uri);
        return p == null ? null : p.query(uri, projection, selection, selectionArgs, sortOrder, cancellationSignal);
    }

    public final Cursor query(Uri uri, String[] projection, Bundle queryArgs, CancellationSignal cancellationSignal) {
        ContentProvider p = providerFor(uri);
        return p == null ? null : p.query(uri, projection, queryArgs, cancellationSignal);
    }

    public final String getType(Uri url) {
        ContentProvider p = providerFor(url);
        return p == null ? null : p.getType(url);
    }

    public final Uri insert(Uri url, ContentValues values) {
        ContentProvider p = providerFor(url);
        return p == null ? null : p.insert(url, values);
    }

    public final Uri insert(Uri url, ContentValues values, Bundle extras) {
        ContentProvider p = providerFor(url);
        return p == null ? null : p.insert(url, values, extras);
    }

    public final int bulkInsert(Uri url, ContentValues[] values) {
        ContentProvider p = providerFor(url);
        return p == null ? 0 : p.bulkInsert(url, values);
    }

    public final int delete(Uri url, String where, String[] selectionArgs) {
        ContentProvider p = providerFor(url);
        return p == null ? 0 : p.delete(url, where, selectionArgs);
    }

    public final int update(Uri uri, ContentValues values, String where, String[] selectionArgs) {
        ContentProvider p = providerFor(uri);
        return p == null ? 0 : p.update(uri, values, where, selectionArgs);
    }

    public final Bundle call(Uri uri, String method, String arg, Bundle extras) {
        ContentProvider p = providerFor(uri);
        if (p == null) throw new IllegalArgumentException("Unknown URI " + uri);
        return p.call(uri.getAuthority(), method, arg, extras);
    }

    public final Bundle call(String authority, String method, String arg, Bundle extras) {
        return call(Uri.parse(SCHEME_CONTENT + "://" + authority), method, arg, extras);
    }

    public final ContentProviderClient acquireContentProviderClient(Uri uri) {
        ContentProvider p = providerFor(uri);
        return p == null ? null : new ContentProviderClient(p);
    }

    public final ContentProviderClient acquireContentProviderClient(String name) {
        return acquireContentProviderClient(Uri.parse(SCHEME_CONTENT + "://" + name));
    }

    public final ContentProviderClient acquireUnstableContentProviderClient(Uri uri) {
        return acquireContentProviderClient(uri);
    }

    public final ContentProviderClient acquireUnstableContentProviderClient(String name) {
        return acquireContentProviderClient(name);
    }

    public final ParcelFileDescriptor openFileDescriptor(Uri uri, String mode) throws FileNotFoundException {
        return openFileDescriptor(uri, mode, null);
    }

    public final ParcelFileDescriptor openFileDescriptor(Uri uri, String mode, CancellationSignal signal)
            throws FileNotFoundException {
        if (SCHEME_FILE.equals(uri.getScheme())) {
            return ParcelFileDescriptor.open(new java.io.File(uri.getPath()), ParcelFileDescriptor.parseMode(mode));
        }
        ContentProvider p = providerFor(uri);
        if (p == null) throw new FileNotFoundException("No content provider: " + uri);
        ParcelFileDescriptor pfd = p.openFile(uri, mode, signal);
        if (pfd == null) throw new FileNotFoundException("Provider gave no file for " + uri);
        return pfd;
    }

    public final InputStream openInputStream(Uri uri) throws FileNotFoundException {
        if (SCHEME_FILE.equals(uri.getScheme())) return new FileInputStream(uri.getPath());
        return new ParcelFileDescriptor.AutoCloseInputStream(openFileDescriptor(uri, "r"));
    }

    public final OutputStream openOutputStream(Uri uri) throws FileNotFoundException {
        return openOutputStream(uri, "w");
    }

    public final OutputStream openOutputStream(Uri uri, String mode) throws FileNotFoundException {
        if (SCHEME_FILE.equals(uri.getScheme())) return new FileOutputStream(uri.getPath(), mode.contains("a"));
        return new ParcelFileDescriptor.AutoCloseOutputStream(openFileDescriptor(uri, mode));
    }

    /** Grants persist only within the process here: there is no system to remember them. */
    public void takePersistableUriPermission(Uri uri, int modeFlags) {}
    public void releasePersistableUriPermission(Uri uri, int modeFlags) {}

    public final void registerContentObserver(Uri uri, boolean notifyForDescendants, ContentObserver observer) {}
    /** @hide For a user other than the app's own; there is one user here. */
    public final void registerContentObserver(Uri uri, boolean notifyForDescendants, ContentObserver observer, int userHandle) {
        registerContentObserver(uri, notifyForDescendants, observer);
    }

    /** @hide Android reports database corruption to the system; here it goes to the log. */
    public static void onDbCorruption(String tag, String message, Throwable stacktrace) {
        android.util.Log.e(tag, "database corruption: " + message, stacktrace);
    }
    public final void unregisterContentObserver(ContentObserver observer) {}
    public void notifyChange(Uri uri, ContentObserver observer) {}
    public void notifyChange(Uri uri, ContentObserver observer, boolean syncToNetwork) {}
    public void notifyChange(Uri uri, ContentObserver observer, int flags) {}
}
