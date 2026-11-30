package android.content;

import android.database.Cursor;
import android.net.Uri;

/** Queries a ContentResolver in the background and reloads when the content changes. */
public class CursorLoader extends AsyncTaskLoader<Cursor> {
    private final ForceLoadContentObserver mObserver = new ForceLoadContentObserver();
    private Uri mUri;
    private String[] mProjection;
    private String mSelection;
    private String[] mSelectionArgs;
    private String mSortOrder;
    private Cursor mCursor;
    private android.os.CancellationSignal mCancellationSignal;

    public CursorLoader(Context context) {
        super(context);
    }

    public CursorLoader(Context context, Uri uri, String[] projection, String selection, String[] selectionArgs,
            String sortOrder) {
        super(context);
        mUri = uri;
        mProjection = projection;
        mSelection = selection;
        mSelectionArgs = selectionArgs;
        mSortOrder = sortOrder;
    }

    @Override
    public Cursor loadInBackground() {
        synchronized (this) {
            mCancellationSignal = new android.os.CancellationSignal();
        }
        try {
            Cursor cursor = getContext().getContentResolver().query(mUri, mProjection, mSelection, mSelectionArgs,
                    mSortOrder, mCancellationSignal);
            if (cursor != null) {
                try {
                    cursor.getCount();
                    cursor.registerContentObserver(mObserver);
                } catch (RuntimeException e) {
                    cursor.close();
                    throw e;
                }
            }
            return cursor;
        } finally {
            synchronized (this) {
                mCancellationSignal = null;
            }
        }
    }

    @Override
    public void cancelLoadInBackground() {
        synchronized (this) {
            if (mCancellationSignal != null) mCancellationSignal.cancel();
        }
    }

    @Override
    public void deliverResult(Cursor cursor) {
        if (isReset()) {
            if (cursor != null) cursor.close();
            return;
        }
        Cursor old = mCursor;
        mCursor = cursor;
        if (isStarted()) super.deliverResult(cursor);
        if (old != null && old != cursor && !old.isClosed()) old.close();
    }

    @Override
    protected void onStartLoading() {
        if (mCursor != null) deliverResult(mCursor);
        if (takeContentChanged() || mCursor == null) forceLoad();
    }

    @Override
    protected void onStopLoading() { cancelLoad(); }

    @Override
    public void onCanceled(Cursor cursor) {
        if (cursor != null && !cursor.isClosed()) cursor.close();
    }

    @Override
    protected void onReset() {
        super.onReset();
        onStopLoading();
        if (mCursor != null && !mCursor.isClosed()) mCursor.close();
        mCursor = null;
    }

    public Uri getUri() { return mUri; }
    public void setUri(Uri uri) { mUri = uri; }
    public String[] getProjection() { return mProjection; }
    public void setProjection(String[] projection) { mProjection = projection; }
    public String getSelection() { return mSelection; }
    public void setSelection(String selection) { mSelection = selection; }
    public String[] getSelectionArgs() { return mSelectionArgs; }
    public void setSelectionArgs(String[] selectionArgs) { mSelectionArgs = selectionArgs; }
    public String getSortOrder() { return mSortOrder; }
    public void setSortOrder(String sortOrder) { mSortOrder = sortOrder; }
}
