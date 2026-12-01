package android.widget;

import android.content.Context;
import android.content.res.Resources;
import android.net.Uri;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import java.util.List;
import java.util.Map;

/**
 * An adapter over a list of Maps: each row is the given layout, and the views with the
 * "to" ids show the values under the matching "from" keys. A Checkable takes a Boolean,
 * a TextView text, an ImageView a resource id or a URI string; a ViewBinder may bind
 * any view itself first.
 */
public class SimpleAdapter extends BaseAdapter implements Filterable, ThemedSpinnerAdapter {
    /** Binds one value to one view; return true when it did. */
    public interface ViewBinder {
        boolean setViewValue(View view, Object data, String textRepresentation);
    }

    private final LayoutInflater mInflater;
    private LayoutInflater mDropDownInflater;
    private final int mResource;
    private int mDropDownResource;
    private final int[] mTo;
    private final String[] mFrom;
    private ViewBinder mViewBinder;
    private List<? extends Map<String, ?>> mData;
    private java.util.ArrayList<Map<String, ?>> mUnfilteredData;
    private SimpleFilter mFilter;

    public SimpleAdapter(Context context, List<? extends Map<String, ?>> data, int resource, String[] from,
            int[] to) {
        mData = data;
        mResource = mDropDownResource = resource;
        mFrom = from;
        mTo = to;
        mInflater = LayoutInflater.from(context);
    }

    @Override public int getCount() { return mData.size(); }
    @Override public Object getItem(int position) { return mData.get(position); }
    @Override public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        return createViewFromResource(mInflater, position, convertView, parent, mResource);
    }

    private View createViewFromResource(LayoutInflater inflater, int position, View convertView, ViewGroup parent,
            int resource) {
        View v = convertView != null ? convertView : inflater.inflate(resource, parent, false);
        bindView(position, v);
        return v;
    }

    public void setDropDownViewResource(int resource) { mDropDownResource = resource; }

    @Override
    public void setDropDownViewTheme(Resources.Theme theme) {
        mDropDownInflater = theme == null ? null
                : LayoutInflater.from(new ContextThemeWrapper(mInflater.getContext(), theme));
    }

    @Override
    public Resources.Theme getDropDownViewTheme() {
        return mDropDownInflater == null ? null : mDropDownInflater.getContext().getTheme();
    }

    @Override
    public View getDropDownView(int position, View convertView, ViewGroup parent) {
        LayoutInflater inflater = mDropDownInflater == null ? mInflater : mDropDownInflater;
        return createViewFromResource(inflater, position, convertView, parent, mDropDownResource);
    }

    private void bindView(int position, View view) {
        final Map<String, ?> dataSet = mData.get(position);
        if (dataSet == null) return;
        final int count = mTo.length;
        for (int i = 0; i < count; i++) {
            final View v = view.findViewById(mTo[i]);
            if (v == null) continue;
            final Object data = dataSet.get(mFrom[i]);
            String text = data == null ? "" : data.toString();
            boolean bound = mViewBinder != null && mViewBinder.setViewValue(v, data, text);
            if (bound) continue;
            if (v instanceof Checkable) {
                if (data instanceof Boolean) {
                    ((Checkable) v).setChecked((Boolean) data);
                } else if (v instanceof TextView) {
                    setViewText((TextView) v, text);
                } else {
                    throw new IllegalStateException(v.getClass().getName() + " should be bound to a Boolean, not a "
                            + (data == null ? "<unknown type>" : data.getClass()));
                }
            } else if (v instanceof TextView) {
                setViewText((TextView) v, text);
            } else if (v instanceof ImageView) {
                if (data instanceof Integer) {
                    setViewImage((ImageView) v, (Integer) data);
                } else {
                    setViewImage((ImageView) v, text);
                }
            } else {
                throw new IllegalStateException(v.getClass().getName() + " is not a "
                        + " view that can be bounds by this SimpleAdapter");
            }
        }
    }

    public ViewBinder getViewBinder() { return mViewBinder; }
    public void setViewBinder(ViewBinder viewBinder) { mViewBinder = viewBinder; }

    public void setViewImage(ImageView v, int value) { v.setImageResource(value); }

    /** A resource id written as a number, else a URI. */
    public void setViewImage(ImageView v, String value) {
        try {
            v.setImageResource(Integer.parseInt(value));
        } catch (NumberFormatException nfe) {
            v.setImageURI(Uri.parse(value));
        }
    }

    public void setViewText(TextView v, String text) { v.setText(text); }

    @Override
    public Filter getFilter() {
        if (mFilter == null) mFilter = new SimpleFilter();
        return mFilter;
    }

    /** Keeps the rows where a word of some bound value starts with the constraint, ignoring case. */
    private final class SimpleFilter extends Filter {
        @Override
        protected FilterResults performFiltering(CharSequence prefix) {
            FilterResults results = new FilterResults();
            if (mUnfilteredData == null) mUnfilteredData = new java.util.ArrayList<>(mData);
            if (prefix == null || prefix.length() == 0) {
                java.util.ArrayList<Map<String, ?>> list = mUnfilteredData;
                results.values = list;
                results.count = list.size();
                return results;
            }
            String prefixString = prefix.toString().toLowerCase();
            java.util.ArrayList<Map<String, ?>> unfiltered = mUnfilteredData;
            java.util.ArrayList<Map<String, ?>> newValues = new java.util.ArrayList<>(unfiltered.size());
            for (Map<String, ?> h : unfiltered) {
                if (h == null) continue;
                boolean match = false;
                for (int j = 0; j < mTo.length && !match; j++) {
                    Object value = h.get(mFrom[j]);
                    if (value == null) continue;
                    for (String word : value.toString().split(" ")) {
                        if (word.toLowerCase().startsWith(prefixString)) {
                            match = true;
                            break;
                        }
                    }
                }
                if (match) newValues.add(h);
            }
            results.values = newValues;
            results.count = newValues.size();
            return results;
        }

        @Override
        @SuppressWarnings("unchecked")
        protected void publishResults(CharSequence constraint, FilterResults results) {
            mData = (List<Map<String, ?>>) results.values;
            if (results.count > 0) {
                notifyDataSetChanged();
            } else {
                notifyDataSetInvalidated();
            }
        }
    }
}
