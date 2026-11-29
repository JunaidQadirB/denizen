package android.content;

import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import java.io.FileNotFoundException;

/** A held connection to one provider (here: the provider itself, in-process). */
public class ContentProviderClient implements AutoCloseable {
    private final ContentProvider mProvider;
    private boolean mClosed;

    ContentProviderClient(ContentProvider provider) {
        mProvider = provider;
    }

    public Cursor query(Uri url, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return mProvider.query(url, projection, selection, selectionArgs, sortOrder);
    }

    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder,
            CancellationSignal cancellationSignal) {
        return mProvider.query(uri, projection, selection, selectionArgs, sortOrder, cancellationSignal);
    }

    public String getType(Uri url) { return mProvider.getType(url); }
    public Uri insert(Uri url, ContentValues initialValues) { return mProvider.insert(url, initialValues); }
    public int bulkInsert(Uri url, ContentValues[] initialValues) { return mProvider.bulkInsert(url, initialValues); }
    public int delete(Uri url, String selection, String[] selectionArgs) { return mProvider.delete(url, selection, selectionArgs); }

    public int update(Uri url, ContentValues values, String selection, String[] selectionArgs) {
        return mProvider.update(url, values, selection, selectionArgs);
    }

    public Bundle call(String method, String arg, Bundle extras) { return mProvider.call(method, arg, extras); }

    public Bundle call(String authority, String method, String arg, Bundle extras) {
        return mProvider.call(authority, method, arg, extras);
    }

    public ParcelFileDescriptor openFile(Uri url, String mode) throws FileNotFoundException {
        return mProvider.openFile(url, mode);
    }

    public ContentProvider getLocalContentProvider() { return mProvider; }

    @Override
    public void close() { mClosed = true; }

    public boolean release() {
        boolean wasOpen = !mClosed;
        mClosed = true;
        return wasOpen;
    }
}
