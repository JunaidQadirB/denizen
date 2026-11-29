package android.content;

import android.content.pm.ProviderInfo;
import android.content.res.Configuration;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import java.io.FileNotFoundException;

/**
 * Data an app offers by URI. The app's own providers are created from its manifest before
 * Application.onCreate (as on Android), and ContentResolver reaches them in-process; there is
 * no other process to serve, so permissions and Binder plumbing are left out.
 */
public abstract class ContentProvider implements ComponentCallbacks2 {
    private Context mContext;
    private String[] mAuthorities;
    private boolean mExported;
    private String mReadPermission;
    private String mWritePermission;

    public ContentProvider() {}

    /** Called once, with the app's context and the manifest entry; then onCreate. */
    public void attachInfo(Context context, ProviderInfo info) {
        if (mContext != null) return;
        mContext = context;
        if (info != null) {
            setAuthorities(info.authority);
            mExported = info.exported;
        }
        onCreate();
    }

    public final Context getContext() { return mContext; }

    public final Context requireContext() {
        if (mContext == null) throw new IllegalStateException("Cannot find context from the provider.");
        return mContext;
    }

    protected final void setAuthorities(String authorities) {
        mAuthorities = authorities == null ? null : authorities.split(";");
    }

    public final String getAuthority() { return mAuthorities == null ? null : mAuthorities[0]; }
    protected final boolean isExported() { return mExported; }
    protected final void setReadPermission(String permission) { mReadPermission = permission; }
    public final String getReadPermission() { return mReadPermission; }
    protected final void setWritePermission(String permission) { mWritePermission = permission; }
    public final String getWritePermission() { return mWritePermission; }
    public final String getCallingPackage() { return mContext == null ? null : mContext.getPackageName(); }
    public final String getCallingAttributionTag() { return null; }

    public abstract boolean onCreate();

    public abstract Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs,
            String sortOrder);

    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder,
            CancellationSignal cancellationSignal) {
        return query(uri, projection, selection, selectionArgs, sortOrder);
    }

    /** The Bundle form (API 26): the SQL-ish arguments ContentResolver.QUERY_ARG_* carry. */
    public Cursor query(Uri uri, String[] projection, Bundle queryArgs, CancellationSignal cancellationSignal) {
        Bundle args = queryArgs != null ? queryArgs : Bundle.EMPTY;
        return query(uri, projection, args.getString(ContentResolver.QUERY_ARG_SQL_SELECTION),
                args.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS),
                args.getString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER), cancellationSignal);
    }

    public abstract String getType(Uri uri);

    public abstract Uri insert(Uri uri, ContentValues values);

    public Uri insert(Uri uri, ContentValues values, Bundle extras) {
        return insert(uri, values);
    }

    public abstract int delete(Uri uri, String selection, String[] selectionArgs);

    public int delete(Uri uri, Bundle extras) {
        Bundle args = extras != null ? extras : Bundle.EMPTY;
        return delete(uri, args.getString(ContentResolver.QUERY_ARG_SQL_SELECTION),
                args.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS));
    }

    public abstract int update(Uri uri, ContentValues values, String selection, String[] selectionArgs);

    public int update(Uri uri, ContentValues values, Bundle extras) {
        Bundle args = extras != null ? extras : Bundle.EMPTY;
        return update(uri, values, args.getString(ContentResolver.QUERY_ARG_SQL_SELECTION),
                args.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS));
    }

    public int bulkInsert(Uri uri, ContentValues[] values) {
        int n = 0;
        for (ContentValues v : values) {
            if (insert(uri, v) != null) n++;
        }
        return n;
    }

    public Bundle call(String method, String arg, Bundle extras) { return null; }

    public Bundle call(String authority, String method, String arg, Bundle extras) {
        return call(method, arg, extras);
    }

    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        throw new FileNotFoundException("No files supported by provider at " + uri);
    }

    public ParcelFileDescriptor openFile(Uri uri, String mode, CancellationSignal signal) throws FileNotFoundException {
        return openFile(uri, mode);
    }

    public String[] getStreamTypes(Uri uri, String mimeTypeFilter) { return null; }
    public Uri canonicalize(Uri url) { return null; }
    public Uri uncanonicalize(Uri url) { return url; }
    public boolean refresh(Uri uri, Bundle extras, CancellationSignal cancellationSignal) { return false; }
    public void shutdown() {}

    @Override
    public void onConfigurationChanged(Configuration newConfig) {}

    @Override
    public void onLowMemory() {}

    @Override
    public void onTrimMemory(int level) {}
}
