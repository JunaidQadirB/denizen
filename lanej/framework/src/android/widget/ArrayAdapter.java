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

/**
 * An Adapter over a list of objects, each shown by toString() in a TextView of the given layout. Its filter
 * keeps the objects whose text, or a word of it, starts with the constraint (case-insensitively), as on
 * Android; while filtered, add, insert, remove, clear and sort change the unfiltered list.
 */
public class ArrayAdapter<T> extends BaseAdapter implements Filterable, ThemedSpinnerAdapter {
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

    private ArrayList<T> mOriginalValues;  // the unfiltered objects while a filter has run; guarded by mLock
    private ArrayFilter mFilter;

    /** The list changes go to: the unfiltered one while filtered; copied on first change from a fixed-size array view. */
    private List<T> mutable() {
        if (mOriginalValues != null) return mOriginalValues;
        if (!(mObjects instanceof ArrayList)) mObjects = new ArrayList<>(mObjects);
        return mObjects;
    }

    @Override
    public Filter getFilter() {
        if (mFilter == null) mFilter = new ArrayFilter();
        return mFilter;
    }

    /** Android's ArrayAdapter filter: a prefix match on the whole text or on any space-separated word. */
    private final class ArrayFilter extends Filter {
        @Override
        protected FilterResults performFiltering(CharSequence prefix) {
            FilterResults results = new FilterResults();
            ArrayList<T> values;
            synchronized (mLock) {
                if (mOriginalValues == null) mOriginalValues = new ArrayList<>(mObjects);
                values = new ArrayList<>(mOriginalValues);
            }
            if (prefix == null || prefix.length() == 0) {
                results.values = values;
                results.count = values.size();
                return results;
            }
            String prefixString = prefix.toString().toLowerCase();
            ArrayList<T> matches = new ArrayList<>();
            for (T value : values) {
                String valueText = String.valueOf(value).toLowerCase();
                if (valueText.startsWith(prefixString)) {
                    matches.add(value);
                    continue;
                }
                for (String word : valueText.split(" ")) {
                    if (word.startsWith(prefixString)) {
                        matches.add(value);
                        break;
                    }
                }
            }
            results.values = matches;
            results.count = matches.size();
            return results;
        }

        @Override
        @SuppressWarnings("unchecked")
        protected void publishResults(CharSequence constraint, FilterResults results) {
            synchronized (mLock) {
                mObjects = (List<T>) results.values;
            }
            if (results.count > 0) {
                notifyDataSetChanged();
            } else {
                notifyDataSetInvalidated();
            }
        }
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
