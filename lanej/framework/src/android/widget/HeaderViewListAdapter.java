package android.widget;

import android.database.DataSetObserver;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.List;

/** A ListAdapter with ListView's header rows before, and footer rows after, the wrapped adapter's items. */
public class HeaderViewListAdapter implements WrapperListAdapter {
    private final ListAdapter mAdapter;
    private final List<ListView.FixedViewInfo> mHeaders;
    private final List<ListView.FixedViewInfo> mFooters;

    public HeaderViewListAdapter(ArrayList<ListView.FixedViewInfo> headerViewInfos,
            ArrayList<ListView.FixedViewInfo> footerViewInfos, ListAdapter adapter) {
        this((List<ListView.FixedViewInfo>) headerViewInfos, footerViewInfos, adapter);
    }

    HeaderViewListAdapter(List<ListView.FixedViewInfo> headers, List<ListView.FixedViewInfo> footers, ListAdapter adapter) {
        mAdapter = adapter;
        mHeaders = headers == null ? new ArrayList<>() : headers;
        mFooters = footers == null ? new ArrayList<>() : footers;
    }

    public int getHeadersCount() { return mHeaders.size(); }
    public int getFootersCount() { return mFooters.size(); }
    @Override public ListAdapter getWrappedAdapter() { return mAdapter; }
    private int inner() { return mAdapter == null ? 0 : mAdapter.getCount(); }
    @Override public int getCount() { return mHeaders.size() + inner() + mFooters.size(); }
    @Override public boolean isEmpty() { return mAdapter == null || mAdapter.isEmpty(); }
    @Override public boolean areAllItemsEnabled() { return false; }

    private ListView.FixedViewInfo fixed(int position) {
        int h = mHeaders.size();
        if (position < h) return mHeaders.get(position);
        int f = position - h - inner();
        return f >= 0 ? mFooters.get(f) : null;
    }

    @Override
    public boolean isEnabled(int position) {
        ListView.FixedViewInfo info = fixed(position);
        return info != null ? info.isSelectable : mAdapter.isEnabled(position - mHeaders.size());
    }

    @Override
    public Object getItem(int position) {
        ListView.FixedViewInfo info = fixed(position);
        return info != null ? info.data : mAdapter.getItem(position - mHeaders.size());
    }

    @Override
    public long getItemId(int position) {
        return fixed(position) != null ? -1 : mAdapter.getItemId(position - mHeaders.size());
    }

    @Override public boolean hasStableIds() { return mAdapter != null && mAdapter.hasStableIds(); }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ListView.FixedViewInfo info = fixed(position);
        return info != null ? info.view : mAdapter.getView(position - mHeaders.size(), convertView, parent);
    }

    @Override
    public int getItemViewType(int position) {
        return fixed(position) != null ? AdapterView.ITEM_VIEW_TYPE_HEADER_OR_FOOTER
                : mAdapter.getItemViewType(position - mHeaders.size());
    }

    @Override public int getViewTypeCount() { return mAdapter == null ? 1 : mAdapter.getViewTypeCount(); }
    @Override public void registerDataSetObserver(DataSetObserver observer) { if (mAdapter != null) mAdapter.registerDataSetObserver(observer); }
    @Override public void unregisterDataSetObserver(DataSetObserver observer) { if (mAdapter != null) mAdapter.unregisterDataSetObserver(observer); }
}
