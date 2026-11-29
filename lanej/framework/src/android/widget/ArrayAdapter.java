package android.widget;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** An Adapter over a list of objects, each shown by toString() in a TextView of the given layout. */
public class ArrayAdapter<T> extends BaseAdapter implements ThemedSpinnerAdapter {
    private final Object mLock = new Object();
    private final LayoutInflater mInflater;
    private LayoutInflater mDropDownInflater;  // null: mInflater
    private final Context mContext;
    private final int mResource;
    private int mDropDownResource;
    private final int mFieldId;
    private List<T> mObjects;
    private boolean mNotifyOnChange = true;

    public ArrayAdapter(Context context, int resource) {
        this(context, resource, 0, new ArrayList<T>());
    }

    public ArrayAdapter(Context context, int resource, int textViewResourceId) {
        this(context, resource, textViewResourceId, new ArrayList<T>());
    }

    public ArrayAdapter(Context context, int resource, T[] objects) {
        this(context, resource, 0, Arrays.asList(objects));
    }

    public ArrayAdapter(Context context, int resource, int textViewResourceId, T[] objects) {
        this(context, resource, textViewResourceId, Arrays.asList(objects));
    }

    public ArrayAdapter(Context context, int resource, List<T> objects) {
        this(context, resource, 0, objects);
    }

    public ArrayAdapter(Context context, int resource, int textViewResourceId, List<T> objects) {
        mContext = context;
        mInflater = LayoutInflater.from(context);
        mResource = resource;
        mDropDownResource = resource;
        mObjects = objects;
        mFieldId = textViewResourceId;
    }

    public static ArrayAdapter<CharSequence> createFromResource(Context context, int textArrayResId, int textViewResId) {
        CharSequence[] strings = context.getResources().getTextArray(textArrayResId);
        return new ArrayAdapter<>(context, textViewResId, 0, strings);
    }

    /** The list is copied on first change when it was a fixed-size array view. */
    private List<T> mutable() {
        if (!(mObjects instanceof ArrayList)) mObjects = new ArrayList<>(mObjects);
        return mObjects;
    }

    public void add(T object) {
        synchronized (mLock) {
            mutable().add(object);
        }
        if (mNotifyOnChange) notifyDataSetChanged();
    }

    public void addAll(Collection<? extends T> collection) {
        synchronized (mLock) {
            mutable().addAll(collection);
        }
        if (mNotifyOnChange) notifyDataSetChanged();
    }

    @SafeVarargs
    public final void addAll(T... items) {
        synchronized (mLock) {
            Collections.addAll(mutable(), items);
        }
        if (mNotifyOnChange) notifyDataSetChanged();
    }

    public void insert(T object, int index) {
        synchronized (mLock) {
            mutable().add(index, object);
        }
        if (mNotifyOnChange) notifyDataSetChanged();
    }

    public void remove(T object) {
        synchronized (mLock) {
            mutable().remove(object);
        }
        if (mNotifyOnChange) notifyDataSetChanged();
    }

    public void clear() {
        synchronized (mLock) {
            mutable().clear();
        }
        if (mNotifyOnChange) notifyDataSetChanged();
    }

    public void sort(Comparator<? super T> comparator) {
        synchronized (mLock) {
            Collections.sort(mutable(), comparator);
        }
        if (mNotifyOnChange) notifyDataSetChanged();
    }

    @Override
    public void notifyDataSetChanged() {
        super.notifyDataSetChanged();
        mNotifyOnChange = true;
    }

    public void setNotifyOnChange(boolean notifyOnChange) { mNotifyOnChange = notifyOnChange; }
    public Context getContext() { return mContext; }
    @Override public int getCount() { return mObjects.size(); }
    @Override public T getItem(int position) { return mObjects.get(position); }
    public int getPosition(T item) { return mObjects.indexOf(item); }
    @Override public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        return createViewFromResource(mInflater, position, convertView, parent, mResource);
    }

    private View createViewFromResource(LayoutInflater inflater, int position, View convertView, ViewGroup parent,
            int resource) {
        View view = convertView != null ? convertView : inflater.inflate(resource, parent, false);
        TextView text;
        try {
            text = mFieldId == 0 ? (TextView) view : (TextView) view.findViewById(mFieldId);
            if (text == null) {
                throw new RuntimeException("Failed to find view with ID "
                        + mContext.getResources().getResourceName(mFieldId) + " in item layout");
            }
        } catch (ClassCastException e) {
            throw new IllegalStateException("ArrayAdapter requires the resource ID to be a TextView", e);
        }
        T item = getItem(position);
        text.setText(item instanceof CharSequence ? (CharSequence) item : String.valueOf(item));
        return view;
    }

    public void setDropDownViewResource(int resource) { mDropDownResource = resource; }

    @Override
    public void setDropDownViewTheme(android.content.res.Resources.Theme theme) {
        if (theme == null) {
            mDropDownInflater = null;
        } else if (theme == mInflater.getContext().getTheme()) {
            mDropDownInflater = mInflater;
        } else {
            mDropDownInflater = LayoutInflater.from(new android.view.ContextThemeWrapper(mContext, theme));
        }
    }

    @Override
    public android.content.res.Resources.Theme getDropDownViewTheme() {
        return mDropDownInflater == null ? null : mDropDownInflater.getContext().getTheme();
    }

    @Override
    public View getDropDownView(int position, View convertView, ViewGroup parent) {
        return createViewFromResource(mDropDownInflater != null ? mDropDownInflater : mInflater, position, convertView,
                parent, mDropDownResource);
    }

    @Override
    public CharSequence[] getAutofillOptions() {
        CharSequence[] explicit = super.getAutofillOptions();
        if (explicit != null) return explicit;
        CharSequence[] out = new CharSequence[mObjects.size()];
        for (int i = 0; i < out.length; i++) out[i] = String.valueOf(mObjects.get(i));
        return out;
    }
}
