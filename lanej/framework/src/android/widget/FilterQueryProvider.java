package android.widget;

import android.database.Cursor;

/** Supplies a cursor adapter's filtered cursor for a constraint. */
public interface FilterQueryProvider {
    Cursor runQuery(CharSequence constraint);
}
