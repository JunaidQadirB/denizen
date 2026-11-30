package android.widget;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.view.View;

/**
 * A ResourceCursorAdapter that copies columns into views: the "from" columns go to the
 * views with the "to" ids, as text for a TextView or as a resource id or URI for an
 * ImageView. A ViewBinder may bind any view itself first.
 */
public class SimpleCursorAdapter extends ResourceCursorAdapter {
    /** Binds one column to one view; return true when it did. */
    public interface ViewBinder {
        boolean setViewValue(View view, Cursor cursor, int columnIndex);
    }

    /** Turns a row into the text an AutoCompleteTextView shows for it. */
    public interface CursorToStringConverter {
        CharSequence convertToString(Cursor cursor);
    }

    protected int[] mFrom;
    protected int[] mTo;
    private int mStringConversionColumn = -1;
    private CursorToStringConverter mCursorToStringConverter;
    private ViewBinder mViewBinder;
    String[] mOriginalFrom;

    @Deprecated
    public SimpleCursorAdapter(Context context, int layout, Cursor c, String[] from, int[] to) {
        super(context, layout, c);
        mTo = to;
        mOriginalFrom = from;
        findColumns(c, from);
    }

    public SimpleCursorAdapter(Context context, int layout, Cursor c, String[] from, int[] to, int flags) {
        super(context, layout, c, flags);
        mTo = to;
        mOriginalFrom = from;
        findColumns(c, from);
    }

    @Override
    public void bindView(View view, Context context, Cursor cursor) {
        final ViewBinder binder = mViewBinder;
        final int count = mTo.length;
        final int[] from = mFrom;
        final int[] to = mTo;
        for (int i = 0; i < count; i++) {
            final View v = view.findViewById(to[i]);
            if (v == null) continue;
            boolean bound = binder != null && binder.setViewValue(v, cursor, from[i]);
            if (bound) continue;
            String text = cursor.getString(from[i]);
            if (text == null) text = "";
            if (v instanceof TextView) {
                setViewText((TextView) v, text);
            } else if (v instanceof ImageView) {
                setViewImage((ImageView) v, text);
            } else {
                throw new IllegalStateException(v.getClass().getName() + " is not a "
                        + " view that can be bounds by this SimpleCursorAdapter");
            }
        }
    }

    public ViewBinder getViewBinder() { return mViewBinder; }
    public void setViewBinder(ViewBinder viewBinder) { mViewBinder = viewBinder; }

    /** A resource id written as a number, else a URI. */
    public void setViewImage(ImageView v, String value) {
        try {
            v.setImageResource(Integer.parseInt(value));
        } catch (NumberFormatException nfe) {
            v.setImageURI(Uri.parse(value));
        }
    }

    public void setViewText(TextView v, String text) { v.setText(text); }

    public int getStringConversionColumn() { return mStringConversionColumn; }
    public void setStringConversionColumn(int stringConversionColumn) { mStringConversionColumn = stringConversionColumn; }
    public CursorToStringConverter getCursorToStringConverter() { return mCursorToStringConverter; }
    public void setCursorToStringConverter(CursorToStringConverter converter) { mCursorToStringConverter = converter; }

    @Override
    public CharSequence convertToString(Cursor cursor) {
        if (mCursorToStringConverter != null) return mCursorToStringConverter.convertToString(cursor);
        if (mStringConversionColumn > -1) return cursor.getString(mStringConversionColumn);
        return super.convertToString(cursor);
    }

    private void findColumns(Cursor c, String[] from) {
        if (c == null) {
            mFrom = null;
            return;
        }
        int count = from.length;
        if (mFrom == null || mFrom.length != count) mFrom = new int[count];
        for (int i = 0; i < count; i++) mFrom[i] = c.getColumnIndexOrThrow(from[i]);
    }

    @Override
    public Cursor swapCursor(Cursor c) {
        // Columns first: super notifies the list, which binds rows at once.
        findColumns(c, mOriginalFrom);
        return super.swapCursor(c);
    }

    /** Swaps in a cursor with new from/to columns, closing the old cursor. */
    public void changeCursorAndColumns(Cursor c, String[] from, int[] to) {
        mOriginalFrom = from;
        mTo = to;
        findColumns(c, mOriginalFrom);
        super.changeCursor(c);
    }
}
