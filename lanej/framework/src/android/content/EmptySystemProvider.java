package android.content;

import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

/**
 * @hide The platform providers whose data is the user's personal information on a phone:
 * contacts, SMS and MMS, the call log, and the media library. The Mac's own contacts, messages
 * and photos are not shared with apps, so these answer as on a phone with none: queries return an
 * empty cursor with the asked columns, nothing is inserted (null), and nothing is updated or
 * deleted (0).
 */
final class EmptySystemProvider extends ContentProvider {
    /** The authorities answered: contacts, legacy contacts, SMS, MMS, both, call log, MediaStore. */
    static final String[] AUTHORITIES = {"com.android.contacts", "contacts", "sms", "mms", "mms-sms", "call_log", "media"};

    private static final String[] ID_ONLY = {"_id"};

    @Override
    public boolean onCreate() { return true; }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return new MatrixCursor(projection != null && projection.length > 0 ? projection : ID_ONLY, 0);
    }

    /** Android's MIME types for the common contact paths; null for the rest (no such row). */
    @Override
    public String getType(Uri uri) {
        String path = uri.getPath() == null ? "" : uri.getPath();
        if (!"com.android.contacts".equals(uri.getAuthority())) return null;
        if (path.equals("/contacts")) return "vnd.android.cursor.dir/contact";
        if (path.startsWith("/contacts/")) return "vnd.android.cursor.item/contact";
        if (path.equals("/raw_contacts")) return "vnd.android.cursor.dir/raw_contact";
        if (path.equals("/data")) return "vnd.android.cursor.dir/data";
        if (path.startsWith("/data/phones")) return "vnd.android.cursor.dir/phone_v2";
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) { return null; }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
