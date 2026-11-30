package android.widget;

import android.content.Context;
import android.content.res.Resources;
import android.database.Cursor;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

/** A CursorAdapter whose rows are inflated from a layout resource. */
public abstract class ResourceCursorAdapter extends CursorAdapter {
    private int mLayout;
    private int mDropDownLayout;
    private LayoutInflater mInflater;
    private LayoutInflater mDropDownInflater;

    @Deprecated
    public ResourceCursorAdapter(Context context, int layout, Cursor c) {
        super(context, c);
        setUp(context, layout);
    }

    @Deprecated
    public ResourceCursorAdapter(Context context, int layout, Cursor c, boolean autoRequery) {
        super(context, c, autoRequery);
        setUp(context, layout);
    }

    public ResourceCursorAdapter(Context context, int layout, Cursor c, int flags) {
        super(context, c, flags);
        setUp(context, layout);
    }

    private void setUp(Context context, int layout) {
        mLayout = mDropDownLayout = layout;
        mInflater = LayoutInflater.from(context);
        mDropDownInflater = mInflater;
    }

    @Override
    public void setDropDownViewTheme(Resources.Theme theme) {
        super.setDropDownViewTheme(theme);
        mDropDownInflater = theme == null ? mInflater
                : LayoutInflater.from(new ContextThemeWrapper(mContext, theme));
    }

    @Override
    public View newView(Context context, Cursor cursor, ViewGroup parent) {
        return mInflater.inflate(mLayout, parent, false);
    }

    @Override
    public View newDropDownView(Context context, Cursor cursor, ViewGroup parent) {
        return mDropDownInflater.inflate(mDropDownLayout, parent, false);
    }

    public void setViewResource(int layout) { mLayout = layout; }
    public void setDropDownViewResource(int dropDownLayout) { mDropDownLayout = dropDownLayout; }
}
